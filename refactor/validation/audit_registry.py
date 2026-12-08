"""Independent release gate for imported, verified V51 bridge geometry.
Registry is version-controlled outside the world. Never trust candidate manifests.
"""
import argparse, hashlib, json
from pathlib import Path
from check_release import Save, air, walk, edge
REGISTRY=Path(__file__).with_name('bridge_registry.json')
DIR={'N':(0,-1),'S':(0,1),'W':(-1,0),'E':(1,0)}
def approach(start,steps):
    p=[start]
    for token in steps.split():
        dx,dz=DIR[token[0]]
        for _ in range(int(token[1:])):
            x,y,z=p[-1];p.append((x+dx,y,z+dz))
    return p
def paths(reg):
    for name,axis,start,grades,left,right in reg['bridges']:
        p=[tuple(start)]
        for g in grades:
            q=list(p[-1]);q[axis]+=1;q[1]+=int(g)-1;p.append(tuple(q))
        lanes=[[(x+s if axis==2 else x,y,z+s if axis==0 else z) for x,y,z in p] for s in (-1,0,1)]
        yield name, lanes, [approach(p[0],left),approach(p[-1],right)]
def audit(block,reg):
    if reg['schema']!=1:raise ValueError('unsupported registry')
    counts={};issues=[]
    def checked(kind,ok,loc):
        counts[kind]=counts.get(kind,0)+1
        if not ok:issues.append({'kind':kind,'location':loc})
    for name,lanes,approaches in paths(reg):
        for kind,group in [('deck',lanes),('approach',approaches)]:
            for path in group:
                for p in path:checked(kind+'_cell',walk(block,p),[name,p])
                for a,b in zip(path,path[1:]):checked(kind+'_edge',abs(a[0]-b[0])+abs(a[2]-b[2])==1 and abs(a[1]-b[1])<=1 and edge(block,a,b),[name,a,b])
    for x,z,bottom,top,minimum in reg['piers']:
        for y in range(bottom,top+1):
            p=(x,y,z);n=sum(not air(block((x+dx,y,z+dz))) for dx,dz in DIR.values())
            checked('pier_section',not air(block(p)) and n>=minimum,p)
    for x,z,bottom,top in reg['removed']:
        for y in range(bottom,top-18):
            p=(x,y,z);checked('removed_shaft',air(block(p)),p)
    for p in reg['floor_repairs']:checked('floor_repair',walk(block,tuple(p)),p)
    return {'checks':counts,'failures':issues,'passed':not issues}
def main():
    p=argparse.ArgumentParser();p.add_argument('archive',type=Path);p.add_argument('--baseline',action='store_true');a=p.parse_args()
    reg=json.loads(REGISTRY.read_text());digest=hashlib.sha256(a.archive.read_bytes()).hexdigest()
    if a.baseline and digest!=reg['baseline']:raise SystemExit('reference archive SHA-256 mismatch')
    s=Save(a.archive);result=audit(s.block,reg);print(json.dumps({'sha256':digest,**result},indent=2));return int(not result['passed'])
if __name__=='__main__':raise SystemExit(main())
