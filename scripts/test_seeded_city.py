#!/usr/bin/env python3
"""Independent full-block audit of seeded generation in two chunk orders.
Only small groups of chunks are explicitly loaded. Reopen the first world
halfway through generation; no pending-city journal may be created.
"""
import collections
import gzip
import io
import os
import pathlib
import queue
import random
import re
import shutil
import struct
import subprocess
import threading
import time
import zlib

import nbtlib

RUN=pathlib.Path("run")
PLANS=RUN/"frost-seeded-plans"
RESULTS=pathlib.Path("build/seeded-results")
CAVES=((512,569),(1616,471))
AIR={"minecraft:air","minecraft:cave_air","minecraft:void_air"}
ROCK={"minecraft:"+x for x in (
    "stone","deepslate","granite","diorite","andesite","tuff","calcite",
    "basalt","smooth_basalt","blackstone","obsidian","dripstone_block",
    "raw_iron_block","raw_copper_block","coal_ore","iron_ore","copper_ore",
    "gold_ore","redstone_ore","lapis_ore","diamond_ore","emerald_ore",
    "deepslate_coal_ore","deepslate_iron_ore","deepslate_copper_ore",
    "deepslate_gold_ore","deepslate_redstone_ore","deepslate_lapis_ore",
    "deepslate_diamond_ore","deepslate_emerald_ore")}
RUN.mkdir(exist_ok=True)
RESULTS.mkdir(parents=True,exist_ok=True)
(RUN/"eula.txt").write_text("eula=true\n")

class Server:
    def __init__(self,world,extra_properties="",seed=42):
        (RUN/"server.properties").write_text(
            "server-ip=127.0.0.1\nonline-mode=true\nview-distance=3\n"
            f"simulation-distance=3\nlevel-seed={seed}\npause-when-empty-seconds=-1\n"
            "region-file-compression=deflate\nlevel-name="+world+"\n"+extra_properties)
        self.p=subprocess.Popen(["gradle","runServer","--console=plain"],stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
        self.q=queue.Queue()
        self.rejections=[]
        self.batch=0
        def reader():
            for line in self.p.stdout:
                print(line,end="",flush=True)
                self.q.put(line)
            self.q.put(None)
        threading.Thread(target=reader,daemon=True).start()
        self.wait(lambda line:"Done (" in line and "For help" in line,120)
    def send(self,s):
        self.p.stdin.write(s+"\n")
        self.p.stdin.flush()
    def line(self):
        if self.p.poll() is not None:raise RuntimeError("Server exited unexpectedly")
        try:line=self.q.get(timeout=1)
        except queue.Empty:return ""
        if line is None:raise RuntimeError("Server stdout closed")
        if "FROST_SEEDED_REJECT" in line:self.rejections.append(line.strip())
        if "FROST_SURVEY_CITY cave" in line:raise AssertionError("Late construction coordinator unexpectedly active")
        return line
    def wait(self,predicate,seconds):
        end=time.monotonic()+seconds
        while time.monotonic()<end:
            if predicate(self.line()):return
        raise TimeoutError("Server condition not reached")
    def load(self,chunks):
        assert len(chunks)<=8
        self.batch+=1
        for x,z in chunks:self.send(f"forceload add {x*16} {z*16}")
        done=set()
        deadline=time.monotonic()+int(os.environ.get("FROST_CHUNK_TIMEOUT","120"))
        next_probe=0
        while time.monotonic()<deadline:
            line=self.line()
            m=re.search(r"FROST_LOADED_(\d+)_(\d+)",line)
            if m and "[Server]" in line and int(m.group(1))==self.batch:done.add(int(m.group(2)))
            if len(done)==len(chunks):return
            if time.monotonic()>=next_probe:
                for i,(x,z) in enumerate(chunks):
                    if i not in done:self.send(f"execute if loaded {x*16} 0 {z*16} run say FROST_LOADED_{self.batch}_{i}")
                next_probe=time.monotonic()+3
        raise TimeoutError(f"Chunks not loaded: {chunks}")
    def unload(self,chunks):
        for x,z in chunks:self.send(f"forceload remove {x*16} {z*16}")
    def stop(self):
        self.send("stop")
        if self.p.wait(timeout=60)!=0:raise RuntimeError("Server failed to stop cleanly")
    def close(self):
        if self.p.poll() is None:self.p.kill()

def read_plan(path):
    lines=path.read_text().splitlines()
    label,count=lines[0].split("\t")
    assert label=="#districts"
    expected=collections.defaultdict(dict)
    for line in lines[1:]:
        xs,ys,zs,name=line.split("\t")
        x,y,z=map(int,(xs,ys,zs))
        old=expected[x//16,z//16].setdefault((x,y,z),name)
        if old!=name:raise AssertionError(f"Conflicting planned states at {(x,y,z)}")
    return int(count),dict(expected)

def read_chunk(world,cx,cz):
    filename=f"r.{cx//32}.{cz//32}.mca"
    paths=[world/"dimensions"/"minecraft"/"overworld"/"region"/filename,world/"region"/filename]
    path=next((p for p in paths if p.is_file()),None)
    if path is None:
        raise AssertionError(f"Missing overworld region {filename}; available: {list(world.rglob('*.mca'))[:20]}")
    with path.open("rb") as f:
        f.seek(4*((cx%32)+(cz%32)*32))
        entry=int.from_bytes(f.read(4),"big")
        sector=entry>>8
        if not sector:raise AssertionError(f"Chunk {cx},{cz} was not saved")
        f.seek(sector*4096)
        length=struct.unpack(">I",f.read(4))[0]
        compression=f.read(1)[0]
        if compression&128:
            raw=(path.parent/f"c.{cx}.{cz}.mcc").read_bytes()
            compression&=127
        else:raw=f.read(length-1)
    if compression==1:raw=gzip.decompress(raw)
    elif compression==2:raw=zlib.decompress(raw)
    elif compression!=3:raise AssertionError(f"Unsupported region compression {compression}")
    return nbtlib.File.parse(io.BytesIO(raw))

def palette_entry_at(sections,x,y,z):
    section=sections.get(y//16)
    if section is None:return {"Name":"minecraft:air"}
    states=section.get("block_states")
    if states is None:return {"Name":"minecraft:air"}
    palette=states["palette"]
    if len(palette)==1:return palette[0]
    bits=max(4,(len(palette)-1).bit_length())
    per_long=64//bits
    index=(y%16)*256+(z%16)*16+x%16
    packed=int(states["data"][index//per_long])&((1<<64)-1)
    return palette[(packed>>((index%per_long)*bits))&((1<<bits)-1)]

def state_at(sections,x,y,z):
    return str(palette_entry_at(sections,x,y,z)["Name"])

def audit(world,expected):
    errors=[]; counts=collections.Counter(); by_material=collections.Counter(); by_chunk=collections.Counter(); mismatch_locations=[]
    for (cx,cz),positions in sorted(expected.items()):
        chunk=read_chunk(world,cx,cz)
        sections={int(s["Y"]):s for s in chunk["sections"]}
        for (x,y,z),wanted in positions.items():
            actual=state_at(sections,x,y,z)
            ok=actual in AIR if wanted=="#air" else actual in ROCK if wanted=="#rock" else actual==wanted
            counts["checked"]+=1
            if wanted=="minecraft:cave_air":counts["excavations"]+=1
            elif not wanted.startswith("#"):counts["masonry"]+=1
            if not ok:
                counts["mismatch"]+=1
                if len(mismatch_locations)<1000:mismatch_locations.append((x,y,z,wanted,actual))
                by_material[(wanted,actual)]+=1
                by_chunk[(cx,cz)]+=1
                if len(errors)<20:errors.append((x,y,z,wanted,actual))
    print("SEEDED AUDIT",world,dict(counts),"examples",errors,flush=True)
    print("SEEDED MISMATCH TYPES",by_material.most_common(30),flush=True)
    print("SEEDED MISMATCH CHUNKS",by_chunk.most_common(20),flush=True)
    if mismatch_locations:
        # Keep a compact forensic sample, with fluid levels and planned cells.
        # This identifies water source/flow paths or falling blocks without
        # publishing an entire generated save world.
        out=RESULTS/world.name;out.mkdir(parents=True,exist_ok=True)
        cache={}
        with (out/"mismatch-neighborhood.tsv").open("w") as f:
            f.write("x\ty\tz\tactual\tproperties\tplanned\n")
            sampled=set()
            for x,y,z,_,_ in mismatch_locations[:50]:
                for yy in range(y-3,y+5):
                    for zz in range(z-3,z+4):
                        for xx in range(x-3,x+4):
                            pos=(xx,yy,zz)
                            if pos in sampled:continue
                            sampled.add(pos)
                            key=(xx//16,zz//16)
                            if key not in cache:
                                try:cache[key]={int(s["Y"]):s for s in read_chunk(world,*key)["sections"]}
                                except AssertionError:cache[key]=None
                            if cache[key] is None:continue
                            st=palette_entry_at(cache[key],xx,yy,zz)
                            name=str(st["Name"]);props=st.get("Properties",{})
                            intended=expected.get(key,{}).get(pos,"")
                            f.write(f"{xx}\t{yy}\t{zz}\t{name}\t{props}\t{intended}\n")
    return counts

def audit_native(world,out):
    for x,z in CAVES:
        path=out/f"cave-{x}_{z}.tsv"
        _,expected=read_plan(path)
        center=read_chunk(world,x//16,z//16)
        structures=center.get("structures",center.get("Structures",{}))
        starts=structures.get("starts",structures.get("Starts",{}))
        start=starts.get("frostinferno:silent_crown")
        if start is None:
            raise AssertionError(f"Native structure start missing at {x},{z}; keys {list(starts)}")
        children=start.get("Children",start.get("children",[]))
        if len(children)!=len(expected):
            raise AssertionError(f"Native piece count mismatch: {len(children)}/{len(expected)}")
        owners=set()
        for child in children:
            if str(child["id"])!="frostinferno:kingdom_fragment":
                raise AssertionError("Unexpected native piece type")
            owners.add((int(child["ChunkX"]),int(child["ChunkZ"])))
            if int(child["Version"])!=2:raise AssertionError("Invalid native piece version")
            # Validate the compact piece encoding against the exported plan;
            # verify chunk-local positions and material IDs, not just counts.
            cx,cz=int(child["ChunkX"]),int(child["ChunkZ"])
            base=int(child["BB"][1])
            materials=("deepslate_bricks","deepslate_tiles","polished_deepslate","stone_bricks","chiseled_stone_bricks","cobbled_deepslate","cracked_deepslate_bricks","cracked_deepslate_tiles","tuff_bricks","polished_tuff","deepslate_brick_slab","deepslate_brick_stairs","deepslate_brick_wall","polished_basalt","chiseled_tuff","anvil","cauldron","soul_lantern","lantern")
            seen={}
            for raw in child["Masonry"]:
                v=int(raw)
                m=v>>20
                if m<0 or m>=len(materials):raise AssertionError("Invalid packed material")
                pos=(cx*16+(v&15),base+((v&0xfffff)>>8),cz*16+((v>>4)&15))
                if pos in seen:raise AssertionError("Duplicate packed masonry")
                seen[pos]="minecraft:"+materials[m]
            want={p:v for p,v in expected[cx,cz].items() if v in {"minecraft:"+m for m in materials}}
            if seen!=want:raise AssertionError("Packed masonry differs from plan")
        if owners!=set(expected):raise AssertionError("Native piece ownership differs from plan")
        reference_count=0
        packed=((z//16&0xffffffff)<<32)|(x//16&0xffffffff)
        for cx,cz in expected:
            if (cx,cz)==(x//16,z//16):continue
            chunk=read_chunk(world,cx,cz)
            structure_data=chunk.get("structures",chunk.get("Structures",{}))
            refs=structure_data.get("References",structure_data.get("references",{}))
            if any((int(v)&((1<<64)-1))==packed for v in refs.get("frostinferno:silent_crown",[])):
                reference_count+=1
        required=len(expected)-int((x//16,z//16) in expected)
        if reference_count!=required:raise AssertionError(f"Missing native references: {reference_count}/{required}")
        print(f"NATIVE SAVE AUDIT {x},{z}: {len(children)} pieces, {reference_count} references",flush=True)

def generate(name,reverse=False):
    world=RUN/name
    if world.exists():raise AssertionError("Refusing to overwrite an existing test world")
    if PLANS.exists():shutil.rmtree(PLANS)
    out=RESULTS/name;out.mkdir(exist_ok=True)
    srv=Server(name)
    combined={}
    districts=[]
    try:
        caves=list(CAVES)
        if reverse:caves.reverse()
        for x,z in caves:
            initial=[(x//16,z//16)]
            srv.load(initial)
            path=PLANS/f"cave-{x}_{z}.tsv"
            def plan_ready(line):
                if f"FROST_NATIVE_EMPTY cave {x},{z}" in line:
                    raise AssertionError(f"No valid adaptive kingdom in fixture {x},{z}")
                return path.is_file()
            srv.wait(plan_ready,180)
            data=path.read_bytes()
            (out/path.name).write_bytes(data)
            n,expected=read_plan(path);districts.append(n)
            print(f"SEEDED PLAN {x},{z}: districts={n}, chunks={len(expected)}")
            srv.unload(initial)
            keys=sorted(expected)
            if reverse:keys.reverse()
            else:random.Random(42).shuffle(keys)
            halfway=max(8,len(keys)//16*8)
            for i in range(0,len(keys),8):
                group=keys[i:i+8]
                srv.load(group);srv.unload(group)
                if path.read_bytes()!=data:raise AssertionError("Plan changed after restart or cache eviction")
                if not reverse and i==halfway and (x,z)==CAVES[0]:
                    srv.stop();srv.close()
                    srv=Server(name)
                    print("SEEDED RESUMED halfway through chunk generation",flush=True)
            for key,positions in expected.items():
                target=combined.setdefault(key,{})
                for pos,value in positions.items():
                    assert target.setdefault(pos,value)==value
        srv.stop()
    finally:srv.close()
    if (world/"frostinferno").exists():
        raise AssertionError("Seeded generation must not depend on custom per-save journals")
    counts=audit(world,combined)
    if os.environ.get("FROST_REQUIRE_NATIVE")=="true":audit_native(world,out)
    return districts,counts

if __name__=="__main__":
    first,first_counts=generate("seeded-a")
    second,second_counts=generate("seeded-b",reverse=True)
    for x,z in CAVES:
        f=f"cave-{x}_{z}.tsv"
        if (RESULTS/"seeded-a"/f).read_bytes()!=(RESULTS/"seeded-b"/f).read_bytes():
            raise AssertionError("Kingdom plan depends on generation order")
    if first_counts["mismatch"] or second_counts["mismatch"]:
        raise AssertionError("Saved city geometry differs from the deterministic plan")
    if min(first+second)<18 or first_counts["masonry"]<24533 or first_counts["excavations"]<22:
        raise AssertionError("Seeded city falls below measured architecture baseline")
    print("SEEDED PASS: matching complete plans and saved geometry in two generation orders")
