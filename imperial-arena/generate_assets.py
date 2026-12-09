from pathlib import Path
import math,random,struct,zlib,wave,subprocess,tempfile
root=Path("src/main/resources/assets/imperial_arena")
def png(path,w,h,pixel):
 path=root/path;path.parent.mkdir(parents=True,exist_ok=True)
 def chunk(t,d):return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 raw=b"".join(b"\0"+bytes(c for x in range(w) for c in pixel(x,y)) for y in range(h))
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))
# Paint individual native-resolution cuboid faces, metal edges, cloth folds, stone cracks.
regions=[(0,0,18,21,10,"stone"),(0,34,22,6,12,"bronze"),(0,55,16,5,10,"bronze"),(76,0,14,12,2,"bronze"),(76,16,10,4,2,"gold"),(120,0,3,8,2,"red"),(0,76,12,11,10,"helmet"),(0,99,14,4,11,"bronze"),(0,116,10,5,2,"bronze"),(76,32,4,7,12,"red"),(76,53,3,3,8,"red"),(120,14,3,9,4,"bronze"),(144,0,20,26,4,"red"),(144,32,16,22,1,"shield"),(144,58,6,6,3,"gold"),(200,0,3,7,1,"gold"),(200,12,3,9,3,"dark"),(200,26,10,3,4,"gold"),(200,36,6,23,3,"blade"),(200,65,4,4,2,"blade"),(76,76,18,24,2,"red"),(76,104,14,5,2,"red")]
for u in (0,68):regions.extend([(u,136,8,12,8,"stone"),(u,158,10,6,10,"bronze"),(u,176,6,11,6,"bronze")])
for u in (0,72):regions.extend([(u,200,8,13,8,"stone"),(u,222,7,12,7,"bronze"),(u+32,222,8,4,11,"dark")])
# UV islands that share offsets intentionally share material. Keep every write in atlas.
for phase in (1,2,3):
 atlas=[[(0,0,0,0) for _ in range(256)] for _ in range(256)]
 palette={"stone":(91,91,87),"bronze":(136,102,57),"gold":(204,165,83),"red":(104,35,34),"helmet":(117,91,55),"shield":(125,43,39),"blade":(155,164,159),"dark":(55,52,47)}
 for u,v,w,h,d,kind in regions:
  base=palette[kind]
  faces=[(u+d,v,w,d,8),(u+d+w,v,w,d,-12),(u,v+d,d,h,-10),(u+d,v+d,w,h,0),(u+d+w,v+d,d,h,-7),(u+2*d+w,v+d,w,h,-4)]
  for face,(xx,yy,fw,fh,shade) in enumerate(faces):
   for y in range(fh):
    for x in range(fw):
     if xx+x>=256 or yy+y>=256:continue
     edge=x in (0,fw-1) or y in (0,fh-1)
     q=random.Random((xx+x)//2*8273+(yy+y)//2*117).choice((-5,0,0,4))
     if kind in ("bronze","gold","blade","helmet") and edge:q+=18 if y==0 or x==0 else -12
     if kind in ("red","shield"):q+=7 if x%4==0 else -5
     if kind=="stone" and phase>1 and (x+y*2)%17==0:q-=22
     c=tuple(max(0,min(255,b+shade+q)) for b in base)
     if kind=="helmet" and face==3 and 3<=y<=5 and (1<=x<=4 or 7<=x<=10):c=(25,22,20) if y!=4 else ((238,177,76) if phase<3 else (238,95,43))
     if kind=="shield" and face==3 and (x==fw//2 or y==fh//2):c=(190,145,67)
     if phase==3 and kind=="stone" and (x+y*2)%17==0:c=(168,74,35)
     atlas[yy+y][xx+x]=c+(255,)
 png(Path("textures/entity/aurelian_"+str(phase)+".png"),256,256,lambda x,y:atlas[y][x])
def seal(x,y):
 d=math.hypot(x-7.5,y-7.5)
 if 4.8<d<7:return (208,167,76,255)
 if d<=4.8:return (113,43,35,255) if x not in (7,8) else (219,184,96,255)
 return (0,0,0,0)
def laurel(x,y):
 d=math.hypot(x-7.5,y-7.5)
 return (202,170,75,255) if 4.8<d<7.2 and y>2 and (x+y)%3!=0 else (0,0,0,0)
png(Path("textures/item/imperial_seal.png"),16,16,seal)
png(Path("textures/item/victors_laurel.png"),16,16,laurel)
png(Path("textures/item/aurelian_spawn_egg.png"),16,16,lambda x,y:(146,101,56,255) if ((x-7.5)/5.5)**2+((y-8)/7)**2<1 else (0,0,0,0))
out=root/"sounds";out.mkdir(parents=True,exist_ok=True)
sr=24000
for n,(dur,lo,hi) in {"awaken":(3,62,92),"tell":(.55,160,100),"impact":(.8,100,35),"fracture":(2.4,95,42),"volley":(1.2,280,65),"charge":(1.4,64,140)}.items():
 samples=[];phase=0;rng=random.Random(741);noise=0
 for i in range(int(sr*dur)):
  t=i/sr;u=t/dur;phase+=2*math.pi*(lo+(hi-lo)*u)/sr;noise=.85*noise+.15*rng.uniform(-1,1)
  env=min(1,t/.04)*min(1,(dur-t)/.15)
  if n in ("impact","fracture","volley"):env*=math.exp(-2*u)
  v=(.38*math.sin(phase)+.17*math.sin(phase*1.5)+.12*math.sin(phase*2)+.24*noise)*env
  samples.append(int(32767*max(-.9,min(.9,v))))
 with tempfile.TemporaryDirectory() as d:
  file=Path(d)/"a.wav"
  with wave.open(str(file),"wb") as w:w.setparams((1,2,sr,0,"NONE","not compressed"));w.writeframes(struct.pack("<%dh"%len(samples),*samples))
  subprocess.run(["ffmpeg","-v","error","-y","-i",str(file),"-c:a","libvorbis","-q:a","4",str(out/(n+".ogg"))],check=True)
