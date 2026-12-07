#!/usr/bin/env python3
"""V22 isolated voxel study. Not a survival generator or Minecraft screenshot.
Requires Pillow. Exports exact block coordinates, material IDs, views and metrics.
"""
from collections import deque
from math import sin, cos, sqrt, hypot
from pathlib import Path
import gzip, json, sys
from PIL import Image, ImageDraw, ImageFont

P = 'minecraft:'
BRICK='deepslate_bricks'; TILE='deepslate_tiles'; TRIM='polished_deepslate'
DARK='polished_blackstone_bricks'; TUFF='tuff_bricks'; ROCK='deepslate'
PALETTE={BRICK:(91,94,101),TILE:(64,68,78),TRIM:(120,124,133),DARK:(48,50,59),TUFF:(116,116,103),ROCK:(63,68,76),'cobbled_deepslate':(72,75,82),'polished_basalt':(80,84,93),'chiseled_tuff_bricks':(132,132,118),'cracked_deepslate_bricks':(83,85,91)}
DIR=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
XZ=((1,0),(-1,0),(0,1),(0,-1))
def add(a,b): return tuple(x+y for x,y in zip(a,b))
class Study:
    def __init__(self,mode,seed=42):
        self.mode=mode;self.seed=seed;self.b={};self.cuts=set();self.landings=[];self.street=[];self.out=[];self.foot=set();self.rooms=[]
    def edge(self,z): return round(12+5*sin(z/15+self.seed*.13)+3*cos(z/8)+2*sin(z/4))
    def height(self,x,z):
        # Same irregular natural host for each treatment; a different seed changes the contour.
        edge=self.edge(z); base=7+4*sin(z/20+self.seed*.17)+2*cos(z/7)+2*sin(x/9)
        lip=max(0,x-edge); back=max(0,-x-38); ends=max(0,abs(z)-48)
        return round(max(-62,base-lip*5.7-back*3.8-ends*4.2+sin(x*1.41+z*.71)*1.3+cos(z*1.62-x*.7)*.7))
    def rock(self,p): return p[1]<=self.height(p[0],p[2]) and p not in self.cuts
    def put(self,x,y,z,m):
        q=(x,y,z);self.b[q]=m;self.cuts.discard(q)
    def cut(self,x,y,z):
        q=(x,y,z);self.b.pop(q,None)
        if y<=self.height(x,z):self.cuts.add(q)
    def deck(self,x,z,y,m=TILE):
        self.put(x,y,z,m)
        for h in range(1,4):self.cut(x,y+h,z)
    def box(self,x0,x1,y0,y1,z0,z1,m):
        for x in range(x0,x1+1):
            for y in range(y0,y1+1):
                for z in range(z0,z1+1):self.put(x,y,z,m)
    def build(self):
        # Shared frontage: surveyed parcels, not a row of identical buildings.
        specs=[(-39,13,2,'dome'),(-21,15,3,'gable'),(0,19,4,'dome'),(21,15,3,'flat'),(39,13,2,'gable')]
        grade={};parcels=[]
        for cz,w,levels,roof in specs:
            z0=cz-w//2;z1=cz+w//2
            edge=min(self.edge(z) for z in range(z0,z1+1));x0=-8+(cz%3);x1=edge+{'A':1,'B':5,'C':7}[self.mode]
            y=max(self.height(-16,z) for z in range(z0,z1+1))+1
            for z in range(z0,z1+1):grade[z]=y
            parcels.append((x0,x1,z0,z1,y,levels,roof))
        keys=sorted(grade)
        for z in range(-48,49):
            if z in grade:continue
            lo=max((a for a in keys if a<z),default=keys[0]);hi=min((a for a in keys if a>z),default=keys[-1]);grade[z]=round(grade[lo]+(grade[hi]-grade[lo])*(z-lo)/max(1,hi-lo)) if lo!=hi else grade[lo]
        # Slope limited envelope raises low steps rather than breaking continuity.
        for z in range(-47,49):grade[z]=max(grade[z],grade[z-1]-1)
        for z in range(47,-49,-1):grade[z]=max(grade[z],grade[z+1]-1)
        for z in range(-48,49):
            for x in range(-19,-12):
                phase=z%8;ac=abs(x+16)
                stone=TRIM if x in (-19,-13) else TUFF if ac+abs(phase-4)==2 else DARK if phase==0 or ac==2 else TILE
                self.deck(x,z,grade[z],stone);self.foot.add((x,grade[z],z))
            self.street.append((-16,grade[z],z))
        self.root=self.street[0]
        for x0,x1,z0,z1,y,levels,roof in parcels:
            cz=(z0+z1)//2;y=grade[cz]
            # Keep street level and entry joined even when local terrace rises.
            for z in range(cz-2,cz+3):
                for x in range(-13,x0+2):self.deck(x,z,y);self.foot.add((x,y,z))
            self.hall(x0,x1,z0,z1,y,levels,roof)
        # Public cliffside galleries join the neighbouring ground floors.
        # Short stepped decks trace the cliff, instead of an enormous flat apron.
        for left,right in zip(parcels,parcels[1:]):
            lx0,lx1,lz0,lz1,ly,*_=left;rx0,rx1,rz0,rz1,ry,*_=right
            ly=grade[(lz0+lz1)//2];ry=grade[(rz0+rz1)//2]
            gx=min(lx1,rx1)-3
            for z in range(lz1,rz0+1):
                yy=round(ly+(ry-ly)*(z-lz1)/(rz0-lz1))
                for x in range(gx-1,gx+2):self.deck(x,z,yy);self.foot.add((x,yy,z))
                if lz1<z<rz0:
                    self.put(gx+2,yy,z,TRIM);self.foot.add((gx+2,yy,z));self.put(gx+2,yy+1,z,DARK)
            self.landings.extend([(gx,ly,lz1),(gx,ry,rz0)])
        # Higher royal landmark set landward, above the connected civic frontage.
        self.hall(-37,-24,-10,10,grade[0],6,'dome',rear=True)
        for x in range(-24,-15):
            for z in range(-2,3):self.deck(x,z,grade[0]);self.foot.add((x,grade[0],z))
        # Foundations only beneath intended floor columns. Overhanging decks
        # use inward-stepping corbels, never a shaft descending into the abyss.
        for x,y,z in sorted(self.foot):
            if self.rock((x,y-1,z)):continue
            for depth in range(1,32):
                xx=x-(depth//2 if x>self.edge(z)-1 else 0)
                q=(xx,y-depth,z)
                if self.rock(q):break
                # close the horizontal transition between successive corbel layers
                self.b.setdefault(q,BRICK if depth%5 else TRIM)
                if xx<x and depth%2==0:self.b.setdefault((xx+1,y-depth,z),BRICK)
            else:raise AssertionError(('unrooted foundation',x,y,z))
        return self
    def hall(self,x0,x1,z0,z1,y,levels,roof,rear=False):
        cz=(z0+z1)//2;cx=(x0+x1)//2;top=y+8*levels;stairz=z0+2
        for x in range(x0,x1+1):
            for z in range(z0,z1+1):
                self.foot.add((x,y,z))
                for yy in range(y+1,top):self.cut(x,yy,z)
        # Layered floor bands. In C the upper two storeys step backward.
        for l in range(levels+1):
            yy=y+8*l;outer=x1-(2 if self.mode=='C' and l>=2 and not rear else 0)
            for x in range(x0,outer+1):
                for z in range(z0,z1+1):self.put(x,yy,z,TILE)
            # Both sill and projecting cornice. A deeper public balcony at mid-height.
            proj=1 if rear or self.mode=='A' else (3 if l in (1,levels-1) else 2)
            for z in range(z0,z1+1):
                for x in range(outer+1,outer+proj+1):self.put(x,yy,z,TRIM if x==outer+proj else TILE)
                if l>0:
                    self.put(outer+1,yy-1,z,BRICK)
                    if proj>1:self.put(outer+2,yy-1,z,BRICK)
                if l<levels and l>0 and proj>1 and (z-z0)%3!=1:self.put(outer+proj,yy+1,z,DARK)
            if l==0 and not rear:
                for x in range(outer+1,outer+proj+1):
                    for z in range(z0,z1+1):self.foot.add((x,yy,z))
            if not rear:self.out.append((outer+proj,yy,cz))
        for l in range(levels):
            yy=y+8*l;outer=x1-(2 if self.mode=='C' and l>=2 and not rear else 0)
            for h in range(1,8):
                for x in range(x0,outer+1):
                    for z in range(z0,z1+1):
                        if x not in (x0,outer) and z not in (z0,z1):continue
                        axis=z-cz if x in (x0,outer) else x-cx
                        bay=abs((axis+3)%6-3);corner=x in (x0,outer) and z in (z0,z1)
                        opening=not corner and bay<=(0 if h>=6 else 1 if h>=5 else 2) and 2<=h<=6
                        if l==0 and abs(z-cz)<=1 and h<=5 and x==(outer if rear else x0):opening=True
                        if x==outer and l>0 and abs(z-cz)<=1 and h<=5:opening=True
                        if opening:continue
                        self.put(x,yy+h,z,TRIM if h==7 else BRICK)
                        if x==outer and (corner or bay==3):
                            self.put(x+1,yy+h,z,TRIM if h in (1,6,7) else 'polished_basalt')
            # Functional stone seats and niches away from the access spine.
            for z in range(z1-3,z1-1):self.put(x0+2,yy+1,z,TUFF)
            self.rooms.append((x0+2,yy,cz))
        # Roofs: dark dome, stepped ridge, or battlements; not repeated boxes.
        outer=x1-(2 if self.mode=='C' and levels>=2 and not rear else 0)
        if roof=='dome':
            cx=(x0+outer)//2;rx=min((outer-x0)//2-1,(z1-z0)//2-1);rz=rx
            # Open octagonal drum and tall pointed dome, inspired by the reference silhouette.
            for h in range(1,7):
                for x in range(cx-rx,cx+rx+1):
                    for z in range(cz-rz,cz+rz+1):
                        dx=abs(x-cx);dz=abs(z-cz);d=hypot(dx,dz)
                        if not rx-1.6<=d<=rx+.4:continue
                        if h in (1,6) or min(dx,dz)<=1 or abs(dx-dz)<=1:self.put(x,top+h,z,TRIM if h in (1,6) else BRICK)
            dh=max(5,round(rx*1.35))
            prev=rx
            for h in range(dh+1):
                r=rx*(max(0,1-(h/(dh+1))**1.45))**.62
                for x in range(cx-rx,cx+rx+1):
                    for z in range(cz-rz,cz+rz+1):
                        d=hypot(x-cx,z-cz)
                        if max(0,r-1.7)<=d<=prev+.4:self.put(x,top+7+h,z,DARK if h%4 else TRIM)
                prev=r
            self.box(cx,cx,top+dh+7,top+dh+10,cz,cz,TRIM)
        elif roof=='gable':
            for i in range((z1-z0)//2+1):
                for x in range(x0,outer+1):
                    self.put(x,top+i+1,z0+i,DARK);self.put(x,top+i+1,z1-i,DARK)
                    if x in (x0,outer):
                        for z in range(z0+i,z1-i+1):self.put(x,top+i+1,z,BRICK)
        else:
            for x in range(x0,outer+1):
                for z in range(z0,z1+1):
                    if (x in (x0,outer) or z in (z0,z1)) and (x+z)%3!=0:self.put(x,top+1,z,DARK)
        # Final circulation pass: alternating two-lane stairs. Each tread has a
        # contiguous stone riser; both flights share a five-cell landing.
        for l in range(levels):
            yy=y+8*l;lane=stairz+3*(l%2)
            for i in range(9):
                x=x0+2+(i if l%2==0 else 8-i)
                for z in (lane,lane+1):
                    if i:self.put(x,yy+i-1,z,BRICK)
                    self.deck(x,z,yy+i,TRIM)
            end=x0+2+(8 if l%2==0 else 0)
            for z in range(stairz,stairz+5):self.deck(end,z,yy+8,TRIM)
            self.landings.append((end,yy+8,stairz+2))
        # The ground entrance must be open after facade and furniture.
        for z in range(cz-1,cz+2):
            for h in range(1,5):self.cut(outer if rear else x0,y+h,z)
    def audit(self):
        def air(q):return q not in self.b and not self.rock(q)
        floors={q for q in self.b if air(add(q,(0,1,0))) and air(add(q,(0,2,0)))}
        assert self.root in floors
        reached={self.root};todo=deque([self.root])
        while todo:
            q=todo.popleft()
            for dx,dz in XZ:
                for dy in (-1,0,1):
                    n=add(q,(dx,dy,dz));low=q if dy>0 else n
                    if n in floors and n not in reached and (not dy or air(add(low,(0,3,0)))):reached.add(n);todo.append(n)
        rooted={q for q in self.b if any(self.rock(add(q,d)) and add(q,d) not in self.b for d in DIR)};todo=deque(rooted)
        while todo:
            q=todo.popleft()
            for d in DIR:
                n=add(q,d)
                if n in self.b and n not in rooted:rooted.add(n);todo.append(n)
        missing=[q for q in self.street+self.landings+self.rooms if q not in reached]
        return dict(variant=self.mode,seed=self.seed,masonry=len(self.b),excavated_rock=len(self.cuts),reachable_floor_cells=len(reached),street_cells_reached=sum(q in reached for q in self.street),street_cells=len(self.street),landings_reached=sum(q in reached for q in self.landings),landings=len(self.landings),rooms_reached=sum(q in reached for q in self.rooms),rooms=len(self.rooms),unrooted_voxels=len(self.b)-len(rooted),max_overhang=max(x-self.edge(z) for x,y,z in self.out),missing=missing[:12])
    def export(self,out):
        out.mkdir(parents=True,exist_ok=True)
        with gzip.open(out/'blocks.tsv.gz','wt') as f:
            f.write('x\ty\tz\tblock\n')
            for (x,y,z),m in sorted(self.b.items()):f.write(f'{x}\t{y}\t{z}\t{P+m}\n')
        with gzip.open(out/'excavations.tsv.gz','wt') as f:
            for x,y,z in sorted(self.cuts):f.write(f'{x}\t{y}\t{z}\n')
        metrics=self.audit();(out/'metrics.json').write_text(json.dumps(metrics,indent=2));print(json.dumps(metrics));return metrics

def render(s,path,angle=.32,elev=.30):
    # Orthographic exact exposed-voxel renderer with natural rock, matched cameras.
    # Render only host skin; hidden rock is queried by the analytic solid.
    vx,vy,vz=cos(angle),elev,sin(angle);ux,uz=-sin(angle),cos(angle)
    def project(p):
        x,y,z=p;return ux*x+uz*z,y-elev*(vx*x+vz*z),vx*x+vy*y+vz*z
    faces=[]
    def material(q):
        if q in s.b:return s.b[q]
        return ROCK if -47<=q[0]<=37 and -64<=q[2]<=64 and -63<=q[1] and s.rock(q) else None
    sides=[((1,0,0),((1,0,0),(1,1,0),(1,1,1),(1,0,1)),.82),((0,1,0),((0,1,0),(1,1,0),(1,1,1),(0,1,1)),1.18),((0,0,1 if vz>=0 else -1),((0,0,int(vz>=0)),(1,0,int(vz>=0)),(1,1,int(vz>=0)),(0,1,int(vz>=0))),.67)]
    def emit(q,m):
        for d,vertices,shade in sides:
            if material(add(q,d)) is not None:continue
            pp=[project(add(q,v)) for v in vertices];depth=sum(p[2] for p in pp)/4
            base=PALETTE[m];noise=0.93+((q[0]*73+q[1]*97+q[2]*37)%13)*.011
            color=tuple(min(255,round(c*shade*noise)) for c in base)
            faces.append((depth,pp,color))
    for q,m in s.b.items():emit(q,m)
    for x in range(-47,38):
        for z in range(-64,65):
            h=s.height(x,z)
            low=max(-63,min(s.height(x+1,z),s.height(x,z+(1 if vz>=0 else -1)),h)-1)
            if x==37 or abs(z)==64:low=-63
            for y in range(low,h+1):
                q=(x,y,z)
                if q not in s.b and s.rock(q):emit(q,ROCK)
    faces.sort(key=lambda f:f[0]);w,h=1800,1400
    im=Image.new('RGB',(w,h),(27,36,49));d=ImageDraw.Draw(im)
    # Fixed scale, shared geometry framing for matched-angle comparisons.
    scale=7.6;ox=w/2;oy=760
    for _,pp,c in faces:d.polygon([(round(ox+u*scale),round(oy-v*scale)) for u,v,_ in pp],fill=c)
    d.text((34,30),f'FROST & INFERNO | V22 CONTOUR STUDY {s.mode} | HOST {s.seed}',fill=(220,227,233),font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',26))
    d.text((34,66),'Exact experimental block geometry with host rock - not an in-game screenshot',fill=(167,182,193),font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20))
    im.save(path)

def street_render(s,path):
    # Player-height camera at the start of the actual audited street.
    # Perspective projection and near-plane clipping of the same block faces.
    import math
    eye=(-16.0,s.street[3][1]+2.65,-44.5)
    yaw=.10;pitch=.12
    fw=(math.sin(yaw)*math.cos(pitch),math.sin(pitch),math.cos(yaw)*math.cos(pitch))
    right=(-math.cos(yaw),0,math.sin(yaw));up=(-math.sin(yaw)*math.sin(pitch),math.cos(pitch),-math.cos(yaw)*math.sin(pitch))
    def dot(a,b):return sum(x*y for x,y in zip(a,b))
    def camera(q):
        r=tuple(q[i]-eye[i] for i in range(3));return dot(r,right),dot(r,up),dot(r,fw)
    def clip(pp):
        out=[];prev=pp[-1]
        for q in pp:
            if (prev[2]>=.24)!=(q[2]>=.24):
                f=(.24-prev[2])/(q[2]-prev[2]);out.append(tuple(prev[i]+(q[i]-prev[i])*f for i in range(3)))
            if q[2]>=.24:out.append(q)
            prev=q
        return out
    vertices=[((1,0,0),((1,0,0),(1,1,0),(1,1,1),(1,0,1)),.76),((-1,0,0),((0,0,0),(0,0,1),(0,1,1),(0,1,0)),.87),((0,1,0),((0,1,0),(1,1,0),(1,1,1),(0,1,1)),1.12),((0,-1,0),((0,0,0),(0,0,1),(1,0,1),(1,0,0)),.58),((0,0,1),((0,0,1),(0,1,1),(1,1,1),(1,0,1)),.78),((0,0,-1),((0,0,0),(1,0,0),(1,1,0),(0,1,0)),.94)]
    faces=[]
    def solid(q):return q in s.b or s.rock(q)
    def emit(q,m):
        for direction,verts,shade in vertices:
            if solid(add(q,direction)) or dot(direction,tuple(eye[i]-q[i]-.5 for i in range(3)))<=0:continue
            pp=clip([camera(add(q,v)) for v in verts])
            if len(pp)<3:continue
            depth=sum(v[2] for v in pp)/len(pp);fade=min(.48,max(0,depth/180))
            rgb=tuple(round(min(255,c*shade)*(1-fade)+bg*fade) for c,bg in zip(PALETTE[m],(75,90,107)))
            faces.append((depth,pp,rgb))
    for q,m in s.b.items():emit(q,m)
    for x in range(-42,30):
        for z in range(-49,52):
            for y in range(s.height(x,z)-3,s.height(x,z)+1):
                q=(x,y,z)
                if q not in s.b and s.rock(q):emit(q,ROCK)
    w,h=1800,1200;im=Image.new('RGB',(w,h),(63,78,94));d=ImageDraw.Draw(im);focal=840
    for _,pp,c in sorted(faces,key=lambda v:-v[0]):
        d.polygon([(round(w/2+x*focal/z),round(h/2-y*focal/z)) for x,y,z in pp],fill=c)
    d.rectangle((0,0,w,100),fill=(27,36,49))
    d.text((34,30),f'V22 | PLAYER-HEIGHT STUDY {s.mode} | HOST {s.seed}',fill=(220,227,233),font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',26))
    d.text((34,66),'Exact experimental block geometry - perspective from the audited street',fill=(167,182,193),font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf',20))
    im.save(path)

if __name__=='__main__':
    out=Path(sys.argv[1] if len(sys.argv)>1 else 'build/contour-study')
    for mode,seed in [('A',42),('B',42),('C',42),('C',57),('C',93)]:
        s=Study(mode,seed).build();sub=out/(mode if seed==42 else f'{mode}-{seed}');m=s.export(sub)
        if m['missing'] or m['unrooted_voxels']:raise AssertionError(m)
        render(s,sub/'cliff.png');render(s,sub/'oblique.png',-.66,.40);street_render(s,sub/'street.png')
