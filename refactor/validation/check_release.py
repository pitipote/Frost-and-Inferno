"""Read Anvil/NBT directly from the release ZIP, independent of generator state.
Coverage: three previously repaired crossings, all three lanes and grade edges.
"""
import argparse, functools, hashlib, io, json, struct, zipfile, zlib, gzip
from pathlib import Path
BASELINE = '9c3366090cbbc94518d904a3c048eec1eb2968c60658f33457068de753dabefc'
BRIDGES = [
 ('Western viaduct',2,(-153,-527,-8),'01101101101101101101101101101101101110110110110110110110110110110110110'),
 ('Southern bridge',0,(-3,-522,131),'211112111112111121111211111211112111121111121111211112111112111121111211111211112'),
 ('Rear sanctuary',2,(-55,-537,-90),'01101101101110110110110'),
]
def nbt(data):
 f=io.BytesIO(data)
 def rd(fmt):return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))[0]
 def string():return f.read(rd('H')).decode('utf-8')
 def val(t):
  if t in (1,2,3,4,5,6):return rd({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[t])
  if t==8:return string()
  if t==7:return f.read(rd('i'))
  if t==9:
   tt=rd('B');return [val(tt) for _ in range(rd('i'))]
  if t==10:
   d={}
   while (tt:=rd('B'))!=0:
    k=string();d[k]=val(tt)
   return d
  if t in (11,12):
   n=rd('i');return struct.unpack('>'+str(n)+('i' if t==11 else 'Q'),f.read(n*(4 if t==11 else 8)))
  raise ValueError(t)
 if rd('B')!=10:raise ValueError('not compound NBT')
 string();return val(10)
class Save:
 def __init__(self,path):
  self.zip=zipfile.ZipFile(path)
  roots=[n[:-len('level.dat')] for n in self.zip.namelist() if n.endswith('/level.dat')]
  if len(roots)!=1 or self.zip.testzip():raise ValueError('invalid world ZIP')
  self.root=roots[0]+'dimensions/minecraft/overworld/region/'
 @functools.lru_cache(maxsize=8)
 def region(self,x,z):return self.zip.read(self.root+f'r.{x}.{z}.mca')
 @functools.lru_cache(maxsize=64)
 def chunk(self,x,z):
  r=self.region(x//32,z//32);i=(x%32+32*(z%32))*4;o=(int.from_bytes(r[i:i+4],'big')>>8)*4096
  if not o:raise ValueError(f'missing chunk {x},{z}')
  n=struct.unpack_from('>I',r,o)[0];t=r[o+4];raw=r[o+5:o+4+n]
  root=nbt({1:gzip.decompress,2:zlib.decompress,3:lambda x:x}[t](raw))
  return {s['Y']:s['block_states'] for s in root['sections'] if 'block_states' in s}
 def block(self,p):
  x,y,z=p;s=self.chunk(x//16,z//16).get(y//16)
  if s is None:return {'Name':'minecraft:air'}
  pal=s['palette']
  if len(pal)==1:return pal[0]
  bits=max(4,(len(pal)-1).bit_length());per=64//bits;i=(y%16)*256+(z%16)*16+x%16
  return pal[(s['data'][i//per]>>((i%per)*bits))&((1<<bits)-1)]
def up(p,h):return (p[0],p[1]+h,p[2])
def air(b):return b['Name'] in ('minecraft:air','minecraft:cave_air','minecraft:void_air')
def walk(block,p):
 f=block(up(p,-1));n=f['Name'];return air(block(p)) and air(block(up(p,1))) and not air(f) and not any(s in n for s in ('wall','lantern','slab','bars','door','chain','anvil','cauldron','button','carpet','trapdoor')) and ('stairs' not in n or f.get('Properties',{}).get('half')=='bottom')
def edge(block,a,b):
 if not walk(block,a) or not walk(block,b):return False
 if a[1]==b[1]:return True
 lo,hi=sorted((a,b),key=lambda p:p[1]);f=block(up(hi,-1));d=(hi[0]-lo[0],hi[2]-lo[2]);return air(block(up(lo,2))) and ('stairs' not in f['Name'] or f.get('Properties',{}).get('facing')=={(1,0):'east',(-1,0):'west',(0,1):'south',(0,-1):'north'}[d])
def check(block):
 results=[]
 for name,axis,start,grades in BRIDGES:
  path=[start]
  for g in grades:
   p=list(path[-1]);p[axis]+=1;p[1]+=int(g)-1;path.append(tuple(p))
  lanes=[[(x+s if axis==2 else x,y,z+s if axis==0 else z) for x,y,z in path] for s in (-1,0,1)]
  gaps=[p for lane in lanes for p in lane if not walk(block,p)];bad=[(a,b) for lane in lanes for a,b in zip(lane,lane[1:]) if not edge(block,a,b)]
  results.append(dict(name=name,cells=len(path)*3,edges=(len(path)-1)*3,gaps=gaps,bad_edges=bad))
 return results
def main():
 p=argparse.ArgumentParser();p.add_argument('archive',type=Path);p.add_argument('--baseline',action='store_true');a=p.parse_args()
 digest=hashlib.sha256(a.archive.read_bytes()).hexdigest()
 if a.baseline and digest!=BASELINE:raise SystemExit('reference archive SHA-256 mismatch')
 s=Save(a.archive);r=check(s.block);print(json.dumps(dict(sha256=digest,bridges=r),indent=2));return int(any(x['gaps'] or x['bad_edges'] for x in r))
if __name__=='__main__':raise SystemExit(main())
