"""R3: import legacy crossing hypotheses from immutable V51 provenance, verify
them against serialized block states, then protect observations independently of
candidate manifests. This inventory covers recorded segments, not all bridges.
"""
import argparse
from collections import Counter, deque
import hashlib
import json
from pathlib import Path
from check_release import BASELINE, Save, air, walk, edge, up
from route_search import find_approach

FIXTURE = Path(__file__).with_name('legacy_bridge_inventory.json')

def digest(path):
    return hashlib.sha256(Path(path).read_bytes()).hexdigest()

def point(s, i, lane=0, dy=0):
    x,y,z = s['start']; dx,dz = s['direction']
    return x+i*dx-lane*dz,y+dy,z+i*dz+lane*dx

def provenance(save):
    """Only call after authenticating the reference hash; metadata proposes
    positions, but no geometry claim is accepted without independent readback."""
    root=save.root.split('dimensions/')[0]
    m=json.loads(save.zip.read(root+'manifest.json'))
    result=[]
    for i,seg in enumerate(m['v48_highways']['segments']):
        if seg['type']!='bridge':continue
        s=dict(id=f'highway-{i:02d}',source='V48 highway',route=seg['route'],
               start=seg['from'],direction=seg['axis'],rows=seg['length'])
        if tuple(seg['to'])!=point(s,s['rows']-1):
            raise ValueError(f'provenance endpoint mismatch {s["id"]}')
        result.append(s)
    for i,a in enumerate(m['v51_validation']['arches']):
        start=[a['from'],a['deck_y'],a['fixed']] if a['axis']==0 else [a['fixed'],a['deck_y'],a['from']]
        result.append(dict(id=f'arch-{i+1:02d}',source='V51 arch',start=start,
                           direction=[1,0] if a['axis']==0 else [0,1],
                           rows=a['to']-a['from']+1))
    return result

def validate_spec(s):
    if tuple(s['direction']) not in ((1,0),(-1,0),(0,1),(0,-1)) or not 2<=s['rows']<=10000:
        raise ValueError('invalid crossing geometry')

def safe_block(block,p):
    floor=block(up(p,-1))['Name'].split(':')[-1]
    return floor not in ('water','lava','powder_snow','fire','soul_fire','bubble_column') and walk(block,p)

def seam(block,a,b):
    return safe_block(block,a) and safe_block(block,b) and abs(a[0]-b[0])+abs(a[2]-b[2])==1 and abs(a[1]-b[1])<=1 and edge(block,a,b)

def turning_approach(block, start, deck, distance=10, radius=20, vertical=15, limit=30000):
    """Allow a real turn at a bridge end without re-entering the deck's footprint.
    This proves only local onward reachability, not connection to a district."""
    if not safe_block(block,start):return None
    footprint={(x,z) for x,y,z in deck}
    prev={start:None};queue=deque([start])
    while queue and len(prev)<=limit:
        a=queue.popleft()
        if abs(a[0]-start[0])+abs(a[2]-start[2])>=distance:
            path=[]
            while a is not None:path.append(a);a=prev[a]
            return path[::-1]
        for dx,dz in ((1,0),(0,1),(-1,0),(0,-1)):
            for dy in (0,-1,1):
                b=a[0]+dx,a[1]+dy,a[2]+dz
                if b in prev or (b[0],b[2]) in footprint:continue
                if max(abs(b[i]-start[i]) for i in (0,2))>radius or abs(b[1]-start[1])>vertical:continue
                if seam(block,a,b):prev[b]=a;queue.append(b)
    return None

def inspect(block,s):
    validate_spec(s)
    valid=set(); edges=set(); row_widths=[]; obstacles=Counter(); details=[]
    for i in range(s['rows']):
        width=0
        for lane in (-1,0,1):
            p=point(s,i,lane)
            if safe_block(block,p):
                valid.add(p);width+=1;continue
            f,body,head=(block(up(p,h)) for h in (-1,0,1))
            alt=[up(p,h) for h in (-1,1) if safe_block(block,up(p,h))]
            if 'wall' in body['Name'] or 'fence' in body['Name']:
                kind='railing'
            elif alt:
                kind='different_elevation'
            elif air(f) and air(body):
                kind='missing_floor'
            elif not air(body) or not air(head):
                kind='obstruction'
            else:
                kind='nonwalkable_floor'
            obstacles[kind]+=1
            details.append({'expected':p,'lane':lane,'kind':kind,'floor':f,'body':body,'head':head,'alternate':alt})
        row_widths.append(width)
    for i in range(s['rows']):
        for lane in (-1,0,1):
            p=point(s,i,lane)
            for ii,ll in ((i+1,lane),(i,lane+1)):
                if ii>=s['rows'] or ll>1:continue
                q=point(s,ii,ll)
                if p in valid and q in valid and seam(block,p,q):edges.add((p,q))
    # Restrict span reachability to observed deck cells, not nearby architecture.
    neighbors={p:[] for p in valid}
    for a,b in edges:neighbors[a].append(b);neighbors[b].append(a)
    start=point(s,0);end=point(s,s['rows']-1)
    seen=set();todo=[start] if start in valid else []
    while todo:
        p=todo.pop()
        if p in seen:continue
        seen.add(p);todo.extend(q for q in neighbors[p] if q not in seen)
    # Approaches may turn and climb. Protect the exact baseline path once found.
    dx,dz=s['direction'];axis=0 if dx else 2;sign=dx or dz
    deck={point(s,i,l) for i in range(s['rows']) for l in (-1,0,1)}
    strict=[find_approach(block,p,axis,direction,deck) for p,direction in ((start,-sign),(end,sign))]
    approaches=[turning_approach(block,p,deck) for p in (start,end)]
    return dict(valid=sorted(valid),edges=sorted(edges),widths=row_widths,
                center_connected=end in seen,connected_cells=len(seen),approaches=approaches,
                strict_approaches=[p is not None for p in strict],defects=dict(obstacles),details=details)

def build_reference(archive):
    if digest(archive)!=BASELINE:raise ValueError('reference SHA-256 mismatch')
    save=Save(archive);rows=[]
    for spec in provenance(save):
        observed=inspect(save.block,spec)
        rows.append(dict(spec=spec,**observed))
    return {'schema':1,'baseline':BASELINE,'crossings':rows}

def audit(block,fixture):
    if fixture['schema']!=1 or fixture['baseline']!=BASELINE:raise ValueError('invalid reference')
    results=[];failures=[];counts=Counter()
    def check(kind,okay,where,id):
        counts[kind]+=1
        if not okay:failures.append(dict(id=id,kind=kind,position=where))
    for entry in fixture['crossings']:
        s=entry['spec'];id=s['id'];r=inspect(block,s)
        for p in entry['valid']:check('observed_deck_cell',safe_block(block,tuple(p)),p,id)
        for a,b in entry['edges']:check('observed_deck_edge',seam(block,tuple(a),tuple(b)),[a,b],id)
        for path in entry['approaches']:
            if path is None:continue
            for p in path:check('approach_cell',safe_block(block,tuple(p)),p,id)
            for a,b in zip(path,path[1:]):check('approach_edge',seam(block,tuple(a),tuple(b)),[a,b],id)
        if entry['center_connected']:check('span_connection',r['center_connected'],s['start'],id)
        results.append(dict(id=id,source=s['source'],start=s['start'],end=point(s,s['rows']-1),
                            rows=s['rows'],min_width=min(r['widths']),max_width=max(r['widths']),
                            center_connected=r['center_connected'],approaches=[p is not None for p in r['approaches']],
                            strict_approaches=r['strict_approaches'],defects=r['defects'],details=r['details']))
    return {'passed':not failures,'checks':dict(counts),'failures':failures,'crossings':results}

def main():
    p=argparse.ArgumentParser()
    p.add_argument('archive',type=Path);p.add_argument('--import-reference',type=Path)
    p.add_argument('--fixture',type=Path,default=FIXTURE)
    a=p.parse_args()
    if a.import_reference:
        if a.import_reference.exists():raise ValueError('refuse to overwrite fixture')
        r=build_reference(a.archive)
        a.import_reference.write_text(json.dumps(r,separators=(',',':'))+'\n')
        return 0
    r=audit(Save(a.archive).block,json.loads(a.fixture.read_text()))
    print(json.dumps({'sha256':digest(a.archive),**r},indent=2))
    return int(not r['passed'])
if __name__=='__main__':raise SystemExit(main())
