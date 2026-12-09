from pathlib import Path
import random, struct, zlib
root=Path("src/main/resources/assets/stone_sentinel/textures")
def png(path,w,h,pixel):
 path=root/path;path.parent.mkdir(parents=True,exist_ok=True)
 def chunk(t,d):return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 raw=b"".join(b"\0"+bytes(c for x in range(w) for c in pixel(x,y)) for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))
def stone(x,y):
 q=random.Random(x*8191+y*131);v=74+q.randrange(-14,15)+((x//5+y//6)%3)*8
 if (y%7==0 and x%13>4) or ((x+2*(y//7))%11==0 and y%7<4):v-=24
 if y in (45,46) and x in (10,11,14,15):return (157,204,192,255)
 return (v,max(0,v-3),max(0,v-1),255)
def key(x,y):
 if (3<=x<=8 and 2<=y<=7 and (x in (3,8) or y in (2,7))) or (5<=x<=6 and 7<=y<=14) or (6<=x<=10 and y in (11,14)):
  return (158+(x+y)%3*15,143,96,255)
 return (0,0,0,0)
def egg(x,y):
 if ((x-7.5)/5.5)**2+((y-8)/7)**2<1:
  v=73+((x*13+y*7)%27);return (v,v+2,v+5,255)
 return (0,0,0,0)
png(Path("entity/buried_sentinel.png"),128,128,stone)
png(Path("item/ancient_key.png"),16,16,key)
png(Path("item/buried_sentinel_spawn_egg.png"),16,16,egg)

# Three material atlases for the Sovereign: slate, fractured violet, molten amber.
def sovereign(phase):
 def pixel(x,y):
  q=random.Random(x*8191+y*131+phase*313)
  if x>=192 and y<120:
   pulse=(x+y)%5*9
   c=[(88,215,203),(182,95,246),(255,145,52)][phase-1]
   return tuple(min(255,k+pulse) for k in c)+(255,)
  if x>=144:
   base=(53,54,62)
  elif x>=96:
   base=(113,110,104)
  else:
   base=(59,63,70)
  n=q.randrange(-12,13)+((x//7+y//5)%3)*6
  seam=(y%8==0 and x%17>3) or ((x+3*(y//8))%17==0 and y%8<5)
  if seam:n-=24
  if phase>=2 and ((x+2*y)%31==0 or (3*x-y)%47==0) and q.random()<.78:
   return ((125,70,165,255) if phase==2 else (224,112,39,255))
  return tuple(max(0,min(255,k+n)) for k in base)+(255,)
 return pixel
for phase in (1,2,3):png(Path("entity/sovereign_%d.png"%phase),256,256,sovereign(phase))
def heart(x,y):
 if abs(x-7.5)+abs(y-7.5)<6.5:
  if abs(x-7.5)+abs(y-7.5)<3.5:return (255,172+(x+y)%5*12,61,255)
  return (83+(x*7+y*13)%28,53,79,255)
 return (0,0,0,0)
def boss_egg(x,y):
 if ((x-7.5)/5.5)**2+((y-8)/7)**2<1:
  if (x+y)%5==0:return (192,111,237,255)
  v=40+(x*13+y*7)%29;return (v,v+2,v+8,255)
 return (0,0,0,0)
png(Path("item/crownheart.png"),16,16,heart)
png(Path("item/sovereign_spawn_egg.png"),16,16,boss_egg)
