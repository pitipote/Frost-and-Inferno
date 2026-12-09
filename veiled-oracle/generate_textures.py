from pathlib import Path
import math, random, struct, zlib
root=Path("src/main/resources/assets/veiled_oracle/textures")
def png(path,w,h,pixel):
 path=root/path;path.parent.mkdir(parents=True,exist_ok=True)
 def chunk(t,d):return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 raw=b"".join(b"\0"+bytes(c for x in range(w) for c in pixel(x,y)) for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))
def stone(x,y):
 if 129<=x<137 and 1<=y<9:
  dx=x-132.5;dy=y-4.5
  v=math.sin(math.atan2(dy,dx)-math.hypot(dx,dy)*1.8)
  return (122+int(v*18),111+int(v*16),155+int(v*20),255)
 q=random.Random(x*8191+y*131);v=q.randrange(-8,9)
 c=(96,92,104) if x>=64 else (49,46,61)
 if x>=96:c=(122,109,146)
 if (y%7==0 and x%13>4):v-=14
 return tuple(max(0,min(255,k+v)) for k in c)+(255,)
def lens(x,y):
 d=math.hypot(x-7.5,y-7.5)
 if 4.5<d<6.8:return (137,118,167,255)
 if d<=4.5:return (72+x*3,84+y*2,120+x*3,255)
 return (0,0,0,0)
def egg(x,y):
 if ((x-7.5)/5.5)**2+((y-8)/7)**2<1:
  v=(x*13+y*7)%29;return (70+v,63+v,90+v,255)
 return (0,0,0,0)
png(Path("entity/oracle.png"),256,256,stone)
png(Path("item/contemplation_lens.png"),16,16,lens)
png(Path("item/oracle_spawn_egg.png"),16,16,egg)

def status_icon(x,y):
 d=math.hypot(x-8.5,y-8.5)
 if 6.5<d<8.5:return (153,131,185,255)
 if d<6.5:
  q=math.sin(math.atan2(y-8.5,x-8.5)-d*1.5)
  return (141+int(q*22),116+int(q*20),177+int(q*23),255)
 return (0,0,0,0)
for name in ("dreambound","dazed"):
 png(Path("mob_effect/"+name+".png"),18,18,status_icon)

# UV atlas: spectral blue-lilac body, softly shaded wisps, carved spiral face.
def ghost(x,y):
 if 129<=x<141 and 1<=y<13:
  dx=x-134.5;dy=y-6.5;rad=math.hypot(dx,dy)
  if rad>5.9:return (62,81,104,255)
  v=.5+.5*math.sin(math.atan2(dy,dx)-rad*1.65)
  return (int(79+v*66),int(120+v*45),int(149+v*46),255)
 q=random.Random(x*8191+y*131);v=q.randrange(-6,7)
 if x>=96:c=(112,167,190)
 elif x>=64:c=(77,129,161)
 elif y>=48:c=(96,147,178)
 else:c=(61,108,143)
 return tuple(max(0,min(255,k+v+int(9*math.sin(y*.19)))) for k in c)+(255,)
png(Path("entity/oracle.png"),256,256,ghost)

# Smooth translucent, static fantasy fog and curling magical ribbons; no flashing.
def mist(x,y):
 dx=(x-255.5)/256;dy=(y-255.5)/256
 r=math.hypot(dx,dy);a=math.atan2(dy,dx)
 edge=min(1,max(0,(r-.35)/.8))
 cloud=.5+.5*math.sin(9*dx+5*math.sin(4*dy))*math.cos(7*dy-2*dx)
 ribbon=math.exp(-((math.sin(a-3.8*r+.35*math.sin(3*a)))**2)/.08)*min(1,r*2)
 alpha=int(min(100,16+42*edge+25*edge*cloud+24*ribbon))
 return (int(75+38*ribbon),int(87+55*ribbon),int(139+49*ribbon),alpha)
png(Path("gui/dream_mist.png"),512,512,mist)
png(Path("mob_effect/wraith_mark.png"),18,18,status_icon)
