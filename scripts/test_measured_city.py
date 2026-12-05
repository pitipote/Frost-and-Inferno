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
city_center=None
def begin(i):
    global index, sample_deadline, next_probe, probes, hits, city, capture, audit, city_center, excavation
    index=i
    probes=[]
    hits=set()
    city=None
    city_center=None
    capture=False
    audit=None
    excavation=None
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
        if not ready:continue
        if "FROST_SURVEY_CAPTURE cave" in line and "INFO" in line:
            capture=True
        m=re.search(r"FROST_SURVEY_PROBE (-?\d+ -?\d+ -?\d+ minecraft:[a-z_]+)",line)
        if m and "INFO" in line and m.group(1) not in probes:
            probes.append(m.group(1))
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
                if excavation is not None: verified_excavations.append(excavation)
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
    if os.environ.get("FROST_REQUIRE_CLIFF")=="true" and not any(c>0 and r>0 and s>0 for c,r,s in verified_excavations):
        sys.exit("No verified rock-cut residences in the generated caverns")
finally:
    if p.poll() is None:p.kill()
