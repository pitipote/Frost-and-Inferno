"""Bounded terrain-aware approach search on serialized Minecraft blocks."""
from collections import deque
from audit_registry import DIR, paths
from check_release import edge, walk

def find_approach(block, start, axis, sign, deck, distance=10, radius=20, vertical=15, limit=30000):
    if axis not in (0,2) or sign not in (-1,1) or distance<1 or distance>radius:raise ValueError('invalid search bounds')
    if not walk(block,start):return None
    prev={start:None};queue=deque([start])
    while queue and len(prev)<=limit:
        a=queue.popleft()
        if sign*(a[axis]-start[axis])>=distance:
            path=[]
            while a is not None:path.append(a);a=prev[a]
            return path[::-1]
        for dx,dz in DIR.values():
            for dy in (0,-1,1):
                b=(a[0]+dx,a[1]+dy,a[2]+dz)
                if b in prev or (b in deck and abs(b[axis]-start[axis])>2):continue
                if max(abs(b[i]-start[i]) for i in (0,2))>radius or abs(b[1]-start[1])>vertical:continue
                if edge(block,a,b):prev[b]=a;queue.append(b)
    return None

def inspect(block,reg):
    results=[]
    for (name,axis,*_),(_,lanes,_) in zip(reg['bridges'],paths(reg)):
        deck={p for lane in lanes for p in lane}
        for sign,start in ((-1,lanes[1][0]),(1,lanes[1][-1])):
            path=find_approach(block,start,axis,sign,deck)
            results.append({'bridge':name,'end':sign,'path':path})
    return results
if __name__=='__main__':
    import argparse,json
    from audit_registry import REGISTRY
    from check_release import Save
    p=argparse.ArgumentParser();p.add_argument('archive');a=p.parse_args()
    r=inspect(Save(a.archive).block,json.loads(REGISTRY.read_text()));print(json.dumps(r,indent=2));raise SystemExit(any(x['path'] is None for x in r))
