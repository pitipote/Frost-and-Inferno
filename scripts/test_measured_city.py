#!/usr/bin/env python3
"""Exercise the opt-in measured-terrain city transaction on a real disposable world."""
import os
import pathlib
import queue
import re
import subprocess
import threading
import time
import sys

files=sorted(pathlib.Path("build/previews").glob("world-probes-*.txt"))
if len(files)<3:
    sys.exit("Missing independent cave fixtures")
fixtures=[]
for f in files:
    x0,z0,x1,z1=map(int,f.read_text().splitlines()[0].split())
    cx=(x0//16+x1//16)//2
    cz=(z0//16+z1//16)//2
    fixtures.append(f"{(cx-7)*16} {(cz-7)*16} {(cx+8)*16-1} {(cz+8)*16-1}")

# Optional interrupted-generation checkpoint test: load only a small central
# region, wait for a partial mask journal, stop cleanly, then resume normally.
if os.environ.get("FROST_REQUIRE_JOURNAL")=="true":
    x0,z0,x1,z1=map(int,fixtures[0].split())
    cx=(x0//16+x1//16)//2
    cz=(z0//16+z1//16)//2
    region=f"{(cx-1)*16} {(cz-1)*16} {(cx+2)*16-1} {(cz+2)*16-1}"
    warm=subprocess.Popen(["gradle","runServer","--console=plain"],stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
    wq=queue.Queue()
    def warm_reader():
        for line in warm.stdout:
            print(line,end="",flush=True)
            wq.put(line)
        wq.put(None)
    threading.Thread(target=warm_reader,daemon=True).start()
    def warm_send(command):
        warm.stdin.write(command+"\n")
        warm.stdin.flush()
    try:
        until=time.monotonic()+180
        started=False
        partial=None
        while time.monotonic()<until and warm.poll() is None:
            try: line=wq.get(timeout=1)
            except queue.Empty: continue
            if line is None:break
            if not started and "Done (" in line and "For help" in line:
                started=True
                warm_send("forceload add "+region)
            m=re.search(r"FROST_JOURNAL_SAVED cave (-?\d+),(-?\d+) masks=(\d+)",line)
            if m:
                x,z,count=map(int,m.groups())
                if x0<=x<=x1 and z0<=z<=z1 and 0<count<225:
                    partial=(x,z,count)
                    warm_send("forceload remove "+region)
                    warm_send("stop")
                    break
        if partial is None:sys.exit("No partial survey checkpoint generated")
        if warm.wait(timeout=45)!=0:sys.exit("Partial generation server did not stop cleanly")
        x,z,count=partial
        journal=pathlib.Path("run/world/frostinferno/pending-surveys-v1") / f"{x}_{z}.bin.gz"
        if not journal.is_file():sys.exit("Partial survey journal missing after shutdown")
        print(f"MEASURED INTERRUPTED: cave {x},{z} checkpointed {count} masks before restart")
    finally:
        if warm.poll() is None:warm.kill()

p=subprocess.Popen(["gradle","runServer","--console=plain"],stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
q=queue.Queue()
def reader():
    for line in p.stdout:
        print(line,end="",flush=True)
        q.put(line)
    q.put(None)
threading.Thread(target=reader,daemon=True).start()

def send(s):
    p.stdin.write(s+"\n")
    p.stdin.flush()

index=-1
ready=False
deadline=time.monotonic()+960
sample_deadline=0
next_probe=0
probes=[]
hits=set()
city=None
capture=False
audit=None
results=[]
verified_cities=[]
verified_excavations=[]
saved_probes=[]
incremental_caves=set()
restored_journal=False
city_center=None
def begin(i):
    global index, sample_deadline, next_probe, probes, hits, city, capture, audit, city_center, excavation, cut_probes
    index=i
    probes=[]
    hits=set()
    city=None
    city_center=None
    capture=False
    audit=None
    excavation=None
    cut_probes=[]
    send("forceload add "+fixtures[i])
    sample_deadline=time.monotonic()+240
    next_probe=time.monotonic()+5
    print(f"MEASURED TEST cavern {i+1}: {fixtures[i]}",flush=True)

try:
    while time.monotonic()<deadline and p.poll() is None:
        try: line=q.get(timeout=1)
        except queue.Empty: line=""
        if line is None:break
        if not ready and "Done (" in line and "For help" in line:
            ready=True
            begin(0)
        if "FROST_JOURNAL_RESTORED cave" in line:restored_journal=True
        if not ready:continue
        if "FROST_SURVEY_CAPTURE cave" in line and "INFO" in line:
            capture=True
            if "incremental=true" in line: incremental_caves.add(index)
        m=re.search(r"FROST_SURVEY_PROBE (-?\d+ -?\d+ -?\d+ minecraft:[a-z_]+)",line)
        if m and "INFO" in line and m.group(1) not in probes:
            probes.append(m.group(1))
        m=re.search(r"FROST_EXCAVATION_PROBE (-?\d+ -?\d+ -?\d+ minecraft:cave_air)",line)
        if m and "INFO" in line and m.group(1) not in cut_probes:
            cut_probes.append(m.group(1))
        m=re.search(r"FROST_SURVEY_EXCAVATION cave (-?\d+),(-?\d+) excavated=(\d+) replaced=(\d+) shell=(\d+)",line)
        if m and "INFO" in line:
            x,z,cuts,replaced,shell=map(int,m.groups())
            x0,z0,x1,z1=map(int,fixtures[index].split())
            if x0<=x<=x1 and z0<=z<=z1:
                excavation=(cuts,replaced,shell)
        m=re.search(r"FROST_SURVEY_AUDIT cave (-?\d+),(-?\d+) verified=(\d+)/(\d+)",line)
        if m and "INFO" in line:
            x,z,verified,total=map(int,m.groups())
            x0,z0,x1,z1=map(int,fixtures[index].split())
            if x0<=x<=x1 and z0<=z<=z1:
                audit=(verified,total)
        m=re.search(r"FROST_SURVEY_CITY cave (-?\d+),(-?\d+) districts=(\d+) blocks=(\d+)",line)
        if m and "INFO" in line:
            x,z,districts,blocks=map(int,m.groups())
            x0,z0,x1,z1=map(int,fixtures[index].split())
            if x0<=x<=x1 and z0<=z<=z1:
                city=(districts,blocks)
                city_center=(x,z)
        m=re.search(r"FROST_MEASURED_OK_(\d+)_(\d+)",line)
        if m and "[Server]" in line and int(m.group(1))==index:
            hits.add(int(m.group(2)))
        failed="FROST_SURVEY_EMPTY cave" in line or "FROST_SURVEY_REJECT cave" in line
        passed=(capture and city is not None and city[0]>=2 and len(hits)>=3
                and audit is not None and audit[0]==audit[1]==city[1] and audit[0]>0)
        if passed or failed or time.monotonic()>=sample_deadline:
            results.append(bool(passed))
            if passed:
                verified_cities.append(city_center)
                if excavation is not None:
                    verified_excavations.append(excavation)
                    if len(cut_probes)!=excavation[0]:
                        sys.exit("Excavation probe count differs from audited cuts")
                saved_probes.append((fixtures[index],list(probes),list(cut_probes)))
            print(f"MEASURED RESULT {index+1}: capture={capture}, city={city}, audit={audit}, verified_chunks={len(hits)}, passed={passed}",flush=True)
            send("forceload remove "+fixtures[index])
            if index+1>=len(fixtures):
                send("stop")
                break
            begin(index+1)
        elif city is not None and time.monotonic()>=next_probe:
            for i,probe in enumerate(probes):
                send("execute if block "+probe+" run say FROST_MEASURED_OK_"+str(index)+"_"+str(i))
            next_probe=time.monotonic()+8
    if len(results)<len(fixtures) and p.poll() is None:
        send("stop")
    code=p.wait(timeout=45)
    print(f"MEASURED SUMMARY {sum(results)}/{len(fixtures)} caverns validated")
    if code!=0 or len(results)!=len(fixtures) or sum(results)<2:
        sys.exit("Whole-cave survey integration test failed")
    for x,z in verified_cities:
        state=pathlib.Path("run/world/frostinferno/city-ledger-v1") / f"{x}_{z}.state"
        if not state.is_file() or state.read_bytes()!=b"\x02":
            sys.exit(f"Completed city ledger missing after server shutdown: {x},{z}")
    print(f"MEASURED LEDGER: {len(verified_cities)} completed cities recorded on disk")
    print(f"MEASURED CLIFF: {verified_excavations}")
    if os.environ.get("FROST_REQUIRE_JOURNAL")=="true" and not restored_journal:
        sys.exit("Pending survey was not restored on startup")
    if os.environ.get("FROST_REQUIRE_INCREMENTAL")=="true" and len(incremental_caves)<2:
        sys.exit("Incremental capture did not complete in two independent caverns")
    if os.environ.get("FROST_REQUIRE_CLIFF")=="true" and not any(c>0 and r>0 and s>0 for c,r,s in verified_excavations):
        sys.exit("No verified rock-cut residences in the generated caverns")
    # Reopen the exact same saved world, independently check sampled masonry
    # and every excavated air block. Never reconstruct any city for this test.
    restart=subprocess.Popen(["gradle","runServer","--console=plain"],stdin=subprocess.PIPE,
        stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,bufsize=1)
    rq=queue.Queue()
    def restart_reader():
        for line in restart.stdout:
            print(line,end="",flush=True)
            rq.put(line)
        rq.put(None)
    threading.Thread(target=restart_reader,daemon=True).start()
    def restart_send(command):
        restart.stdin.write(command+"\n")
        restart.stdin.flush()
    try:
        until=time.monotonic()+120
        ready_again=False
        while time.monotonic()<until and restart.poll() is None:
            try: line=rq.get(timeout=1)
            except queue.Empty: continue
            if line is None: break
            if "Done (" in line and "For help" in line:
                ready_again=True
                break
        if not ready_again: sys.exit("Could not reopen saved test world")
        total_verified_cuts=0
        for n,(region,masonry,cut) in enumerate(saved_probes):
            restart_send("forceload add "+region)
            checks=masonry+cut
            verified=set()
            until=time.monotonic()+90
            next_check=time.monotonic()+5
            while time.monotonic()<until and restart.poll() is None:
                try: line=rq.get(timeout=1)
                except queue.Empty: line=""
                if line is None:break
                if "FROST_SURVEY_CITY cave" in line:
                    sys.exit("Unexpected new city construction during restart verification")
                match=re.search(r"FROST_RESTART_OK_(\d+)_(\d+)",line)
                if match and "[Server]" in line and int(match.group(1))==n:
                    verified.add(int(match.group(2)))
                if len(verified)==len(checks):break
                if time.monotonic()>=next_check:
                    for m,probe in enumerate(checks):
                        if m not in verified:
                            restart_send(f"execute if block {probe} run say FROST_RESTART_OK_{n}_{m}")
                    next_check=time.monotonic()+8
            if len(verified)!=len(checks):
                sys.exit(f"Saved world mismatch in region {n}: {len(verified)}/{len(checks)}")
            total_verified_cuts+=len(cut)
            print(f"MEASURED RESTART {n+1}: {len(masonry)} masonry probes, {len(cut)} excavation blocks verified")
            restart_send("forceload remove "+region)
        if os.environ.get("FROST_REQUIRE_CLIFF")=="true" and total_verified_cuts==0:
            sys.exit("No excavated chamber survived restart verification")
        restart_send("stop")
        if restart.wait(timeout=45)!=0: sys.exit("Restart server did not stop cleanly")
    finally:
        if restart.poll() is None:restart.kill()
finally:
    if p.poll() is None:p.kill()
