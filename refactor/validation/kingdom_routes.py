"""Recompute paths on a candidate from immutable V51 targets. No candidate metadata."""
from check_release import Save, BASELINE, up, air, walk, edge
from collections import deque
from functools import lru_cache
import hashlib,sys,json
from pathlib import Path
def routes(reference, candidate):
    if hashlib.sha256(Path(reference).read_bytes()).hexdigest()!=BASELINE:
        raise ValueError('wrong V51 archive')
    ref=Save(reference)
    targets=json.loads(ref.zip.read('V51/manifest.json'))['destinations']
    world=Save(candidate)
    @lru_cache(450000)
    def block(p):
        try:return world.block(p)
        except ValueError as ex:
            if str(ex).startswith('missing chunk'):return {'Name':'minecraft:wall'}
            raise
    @lru_cache(350000)
    def valid(p):
        name=block(up(p,-1))['Name'].split(':')[-1]
        return name not in ('deepslate','stone','tuff','granite','diorite','andesite','water','lava','bedrock','calcite','dripstone_block','basalt','smooth_basalt') and walk(block,p)
    start=tuple(targets['palace'])
    if not valid(start):raise ValueError('palace obstructed')
    prev={start:None};queue=deque([start])
    while queue:
        a=queue.popleft();x,y,z=a
        for dx,dz in ((1,0),(-1,0),(0,1),(0,-1)):
            for dy in (0,-1,1):
                p=x+dx,y+dy,z+dz
                if p not in prev and valid(p) and (not dy or edge(block,a,p)):
                    prev[p]=a;queue.append(p)
        if len(prev)>500000:raise ValueError('search budget exceeded')
    result={};missing=[]
    for name,p in targets.items():
        p=tuple(p)
        if p not in prev:missing.append(name);continue
        path=[]
        while p is not None:path.append(p);p=prev[p]
        result[name]=path[::-1]
    ref.zip.close();world.zip.close()
    return dict(visited=len(prev),missing=missing,paths=result)
if __name__=='__main__':
    r=routes(sys.argv[1],sys.argv[2])
    if len(sys.argv)>3:Path(sys.argv[3]).write_text(json.dumps(r['paths']))
    print(json.dumps(dict(visited=r['visited'],reached=len(r['paths']),missing=r['missing'])))
    sys.exit(bool(r['missing']))
