#!/usr/bin/env python3
"""Native sector smoke test in a deliberately simplified 2048-high world.
This reproduces V4's vertical bounds, not its real terrain or biome settings."""
import json
import os
import random
import collections
import pathlib
import shutil
import time
import test_seeded_city as harness

FULL=os.environ.get("FROST_FULL_AUDIT","false").lower()=="true"
V4=os.environ.get("FROST_LIVING_GEOLOGY_ZIP")
NAME="monumental-v4" if V4 else "monumental-deep-full" if FULL else "monumental-deep"
SEED=int(os.environ.get("FROST_TEST_SEED","42"))
if SEED!=42: NAME+=f"-seed-{SEED}"
if SEED!=42 and not os.environ.get("FROST_CAVE_CENTER"):raise ValueError("Select fixture from actual seed-dependent candidate scan")
CENTER=tuple(map(int,os.environ.get("FROST_CAVE_CENTER","-3023,1089").split(",")))  # MonumentalCavern.candidate(42, ..., -1024, 2048)
WORLD=harness.RUN/NAME
OUT=harness.RESULTS/NAME
PACK=WORLD/"datapacks"/"frost-deep-fixture"
EXTRA=("initial-enabled-packs=vanilla,file/living-geology.zip\nlevel-type=minecraft:amplified\n" if V4 else
       "initial-enabled-packs=vanilla,file/frost-deep-fixture\nlevel-type=minecraft:normal\n")
# Diagnostic only: this must not be interpreted as a gameplay optimization.
if V4: EXTRA+="max-tick-time=300000\n"

def write(name,value):
    p=PACK/name
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_text(json.dumps(value))

def fixture():
    if WORLD.exists():raise AssertionError("Refusing to overwrite an existing deep test world")
    if V4:
        destination=WORLD/"datapacks"/"living-geology.zip"
        destination.parent.mkdir(parents=True,exist_ok=True)
        shutil.copyfile(V4,destination)
        return
    write("pack.mcmeta",{"pack":{"min_format":[101,1],"max_format":[101,1],"description":"Deep native sector test fixture"}})
    write("data/minecraft/dimension_type/overworld.json",{
        "ambient_light":0.0,"attributes":{
            "minecraft:gameplay/bed_rule":{"can_set_spawn":"always","can_sleep":"when_dark","error_message":{"translate":"block.minecraft.bed.no_sleep"}},
            "minecraft:gameplay/nether_portal_spawns_piglin":True,
            "minecraft:gameplay/respawn_anchor_works":False,
            "minecraft:visual/cloud_height":390.0,"minecraft:visual/fog_color":"#c0d8ff","minecraft:visual/sky_color":"#78a7ff"
        },"coordinate_scale":1.0,"default_clock":"minecraft:overworld",
        "has_ceiling":False,"has_ender_dragon_fight":False,"has_skylight":True,
        "height":2048,"infiniburn":"#minecraft:infiniburn_overworld","logical_height":2048,"min_y":-1024,
        "monster_spawn_block_light_limit":0,"monster_spawn_light_level":{"type":"minecraft:uniform","min_inclusive":0,"max_inclusive":7},
        "timelines":"#minecraft:in_overworld"
    })
    router={k:0.0 for k in ("barrier","continents","depth","erosion","fluid_level_floodedness","fluid_level_spread",
        "lava","ridges","temperature","vegetation","vein_gap","vein_ridged","vein_toggle","preliminary_surface_level")}
    router["final_density"]={"type":"minecraft:y_clamped_gradient","from_y":-1024,"to_y":1023,"from_value":1.0,"to_value":-1.0}
    write("data/minecraft/worldgen/noise_settings/overworld.json",{
        "aquifers_enabled":False,"default_block":{"Name":"minecraft:stone"},
        "default_fluid":{"Name":"minecraft:lava","Properties":{"level":"0"}},
        "disable_mob_generation":True,"legacy_random_source":False,"noise":{"height":2048,"min_y":-1024,"size_horizontal":1,"size_vertical":2},
        "ore_veins_enabled":False,"sea_level":-970,"noise_router":router,
        "spawn_target":[{"temperature":[-2.0,2.0],"humidity":[-2.0,2.0],"continentalness":[-2.0,2.0],"erosion":[-2.0,2.0],"weirdness":[-2.0,2.0],"depth":0.0,"offset":0.0}],
        "surface_rule":{"type":"minecraft:block","result_state":{"Name":"minecraft:stone"}}
    })

def sector(key):
    cx,cz=CENTER[0]//16,CENTER[1]//16
    return (cx+((key[0]-cx+7)//15)*15,cz+((key[1]-cz+7)//15)*15)

def verify_starts(expected):
    groups=collections.defaultdict(set)
    for k in expected:groups[sector(k)].add(k)
    for (cx,cz),owners in groups.items():
        chunk=harness.read_chunk(WORLD,cx,cz)
        structures=chunk.get("structures",chunk.get("Structures",{}))
        starts=structures.get("starts",structures.get("Starts",{}))
        start=starts.get("frostinferno:silent_crown")
        if start is None:raise AssertionError(f"Missing native sector {(cx,cz)}")
        children=start.get("Children",start.get("children",[]))
        seen={(int(p["ChunkX"]),int(p["ChunkZ"])) for p in children}
        if seen!=owners:raise AssertionError(f"Sector owner mismatch {(cx,cz)}")
        if any(int(p["Version"])!=2 for p in children):raise AssertionError("Unexpected piece encoding")
    print(f"MONUMENTAL_NATIVE_STARTS {len(groups)} sectors, {len(expected)} owned fragments",flush=True)

def main():
    fixture()
    if harness.PLANS.exists():shutil.rmtree(harness.PLANS)
    OUT.mkdir(parents=True,exist_ok=True)
    srv=harness.Server(NAME,EXTRA,seed=SEED)
    center=(CENTER[0]//16,CENTER[1]//16)
    try:
        started=time.monotonic()
        srv.load([center])
        print(f"MONUMENTAL_FIRST_CHUNK_SECONDS {time.monotonic()-started:.3f}",flush=True)
        path=harness.PLANS/f"cave-{CENTER[0]}_{CENTER[1]}.tsv"
        geology=harness.PLANS/f"geology-{CENTER[0]}_{CENTER[1]}.tsv"
        def ready(line):
            if "FROST_MONUMENTAL_PLAN" in line and "districts=0" in line:
                raise AssertionError("No valid monumental plan in deep fixture")
            return path.is_file() and geology.is_file()
        srv.wait(ready,300)
        n,expected=harness.read_plan(path)
        geology_bytes=geology.read_bytes()
        (OUT/geology.name).write_bytes(geology_bytes)
        lines=geology_bytes.decode().splitlines()
        tag,x,y,z,rx,ry,rz=lines[0].split('\t')
        if tag!='#profile':raise AssertionError('Missing cavern profile')
        geo=collections.defaultdict(dict)
        groups_geo=set()
        for line in lines[1:]:
            ray,ring,x,y,z=map(int,line.split('\t'))
            geo[x//16,z//16][x,y,z]='#air'
            groups_geo.add((ray,ring))
        if len(groups_geo)<8 or len({ray for ray,ring in groups_geo})<6:
            raise AssertionError('Insufficient independent geology samples')
        print(f'MONUMENTAL_GEOLOGY_PROFILE radius={rx},{ry},{rz} samples={len(groups_geo)*3} chunks={len(geo)}',flush=True)
        plan_bytes=path.read_bytes()
        (OUT/path.name).write_bytes(plan_bytes)
        groups=collections.defaultdict(list)
        for k,positions in expected.items():groups[sector(k)].append((k,positions))
        masonry=sum(sum(not v.startswith("#") and v!="minecraft:cave_air" for v in m.values()) for m in expected.values())
        if n<8 or masonry<100000 or len(groups)<2:raise AssertionError("Monumental native prototype below minimum scale")
        srv.unload([center])
        samples=set()
        for start,members in sorted(groups.items()):
            # Save the owning native start and inspect two distinct fragments:
            # the densest and the most distant, exercising native references.
            srv.load([start]);srv.unload([start])
            members.sort(key=lambda t:(-len(t[1]),t[0]))
            samples.add(members[0][0])
            samples.add(max(members,key=lambda t:(abs(t[0][0]-start[0])+abs(t[0][1]-start[1]),t[0]))[0])
        keys=sorted(expected if FULL else samples)
        if FULL:random.Random(42).shuffle(keys)
        def visit(keys):
            for i in range(0,len(keys),8 if FULL else 1):
                batch=keys[i:i+(8 if FULL else 1)]
                srv.load(batch);srv.unload(batch)
                if FULL and i%80==0:print(f"MONUMENTAL_FULL_PROGRESS {i+len(batch)}/{len(keys)}",flush=True)
        # All independent geology samples, in groups of at most eight.
        for i in range(0,len(geo),8):
            batch=sorted(geo)[i:i+8];srv.load(batch);srv.unload(batch)
        visit(keys[:len(keys)//2])
        srv.stop();srv.close()
        srv=harness.Server(NAME,EXTRA,seed=SEED)
        visit(list(reversed(keys[len(keys)//2:])))
        srv.stop()
        if path.read_bytes()!=plan_bytes:raise AssertionError("Deep plan changed after restart")
        if geology.read_bytes()!=geology_bytes:raise AssertionError('Cavern samples changed after restart')
    finally:srv.close()
    if (WORLD/"frostinferno").exists():raise AssertionError("Unexpected persistent survey journal")
    verify_starts(expected)
    geo_counts=harness.audit(WORLD,geo)
    if geo_counts['checked']!=len(groups_geo)*3 or geo_counts['mismatch']:
        raise AssertionError('Independent cavern air audit failed')
    print(f'MONUMENTAL_GEOLOGY_SAVE_PASS checked={geo_counts["checked"]} chunks={len(geo)}',flush=True)
    checked=expected if FULL else {k:expected[k] for k in samples}
    counts=harness.audit(WORLD,checked)
    if counts["mismatch"]:raise AssertionError("Deep native sample differs from generated plan")
    print(f"MONUMENTAL_NATIVE_{'FULL' if FULL else 'SAMPLE'}_PASS seed={SEED} districts={n} masonry={masonry} checked_chunks={len(checked)} checked={counts['checked']}",flush=True)

if __name__=="__main__":main()
