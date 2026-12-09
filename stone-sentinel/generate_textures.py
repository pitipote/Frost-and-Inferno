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
