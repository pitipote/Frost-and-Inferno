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

# Face and body material regions are explicitly matched to the model's UV offsets.
def cute(x,y):
 if 160<=x<172 and y<9:return (44,43,78,255)
 if 180<=x<188 and y<6:return (243,252,255,255)
 if 160<=x<170 and 16<=y<22:return (58,56,94,255)
 if 176<=x<188 and 16<=y<24:return (220,164,218,255)
 if 128<=x<144 and y<10:
  dx=x-132;dy=y-3.5;rad=math.hypot(dx,dy)
  v=.5+.5*math.sin(math.atan2(dy,dx)-rad*1.7)
  return (int(117+v*45),int(154+v*48),int(189+v*44),255)
 q=random.Random(x*8191+y*131);v=q.randrange(-3,4)
 if 96<=x<128:c=(174,225,238)
 elif 64<=x<96:c=(164,198,231)
 elif y>=48:c=(207,234,244)
 else:c=(188,217,242)
 return tuple(max(0,min(255,k+v+int(6*math.cos(y*.14)))) for k in c)+(255,)
png(Path("entity/oracle.png"),256,256,cute)
# A painted, nonflashing dreamscape vignette with a clear playable center.
def dream_art(x,y):
 dx=(x-255.5)/256;dy=(y-255.5)/256
 r=math.hypot(dx,dy)
 edge=min(1,max(0,(r-.22)/.8))
 cloud=.5+.5*math.sin(5*dx+3*math.sin(4*dy))*math.cos(7*dy-2*dx)
 arc=math.exp(-((math.hypot(dx+.48,dy+.25)-.72)/.035)**2)
 arc+=math.exp(-((math.hypot(dx-.42,dy-.3)-.77)/.045)**2)
 arc=min(1,arc)*edge
 fleck=0
 for xx,yy in ((65,112),(420,88),(453,350),(108,418),(360,454),(35,263),(300,55)):
  fleck+=math.exp(-((x-xx)**2+(y-yy)**2)/20)
 alpha=int(min(210,24+135*edge+36*cloud*edge+22*arc+45*fleck))
 return (int(64+40*cloud+52*arc+50*min(1,fleck)),int(57+47*cloud+66*arc+55*min(1,fleck)),int(119+49*cloud+47*arc),alpha)
png(Path("gui/dream_mist.png"),512,512,dream_art)

# Layered fantasy scenery: constellations, mist and decorative edge sigils.
star_rng=random.Random(3017)
stars=[]
for i in range(52):
 x=star_rng.randrange(15,497);y=star_rng.randrange(15,497)
 if math.hypot((x-256)/256,(y-256)/256)>.42:stars.append((x,y,star_rng.uniform(.65,1.8)))
def star_art(x,y):
 v=0
 for sx,sy,size in stars:
  dx=abs(x-sx);dy=abs(y-sy)
  if dx>8 or dy>8:continue
  v=max(v,math.exp(-(dx*dx+dy*dy)/(size*size*2)),.32*math.exp(-dx*1.6-dy*.27),.32*math.exp(-dy*1.6-dx*.27))
 return (188,222,255,int(170*min(1,v)))
def frame_art(x,y):
 dx=(x-255.5)/256;dy=(y-255.5)/256
 r=math.hypot(dx,dy);a=math.atan2(dy,dx)
 edge=min(1,max(0,(r-.63)/.32))
 ridge=math.exp(-((r-.91-.045*math.cos(6*a))/.018)**2)
 ridge2=math.exp(-((r-1.06-.065*math.sin(5*a))/.022)**2)
 wisp=.5+.5*math.cos(4*a+3*r)
 return (int(131+35*wisp),int(124+39*wisp),208,int(min(150,edge*(18+66*ridge+48*ridge2))))
png(Path("gui/dream_stars.png"),512,512,star_art)
png(Path("gui/dream_frame.png"),512,512,frame_art)

# V0.11 silver-blue spirit, deep violet hood, luminous-looking eye highlights.
def veiled(x,y):
 if 160<=x<172 and y<9:return (23,25,48,255)
 if 180<=x<188 and y<6:return (195,246,252,255)
 if 160<=x<170 and 16<=y<22:return (47,54,79,255)
 if 176<=x<188 and 16<=y<24:return (139,151,192,255)
 if 128<=x<144 and y<10:
  dx=x-132;dy=y-3.5;rad=math.hypot(dx,dy)
  v=.5+.5*math.sin(math.atan2(dy,dx)-rad*1.7)
  return (int(95+v*60),int(142+v*64),int(188+v*52),255)
 q=random.Random(x*8191+y*131);v=q.randrange(-4,5)
 if 64<=x<132 and 100<=y<165:c=(64,79,116)
 elif 96<=x<128:c=(149,207,225)
 elif 64<=x<96:c=(115,147,185)
 elif y>=48:c=(175,204,222)
 else:c=(141,172,211)
 return tuple(max(0,min(255,k+v+int(7*math.cos(y*.14)))) for k in c)+(255,)
png(Path("entity/oracle.png"),256,256,veiled)

# Golden liberation sigil, gently fading over a short gameplay transition.
def release_art(x,y):
 dx=(x-127.5)/128;dy=(y-127.5)/128
 rad=math.hypot(dx,dy);a=math.atan2(dy,dx)
 ring=math.exp(-((rad-.72)/.035)**2)
 arc=math.exp(-((rad-.88)/.024)**2)*(.5+.5*math.cos(8*a))**4
 spark=math.exp(-((rad-.48)/.12)**2)*(.5+.5*math.cos(8*a))**12
 return (255,219,146,int(min(220,175*ring+135*arc+75*spark)))
png(Path("gui/release.png"),256,256,release_art)
png(Path("mob_effect/liberated.png"),18,18,status_icon)

# V0.14: exact cuboid face UV islands, native-resolution pixel clusters.
# The same UV coordinates are used in OracleModel.java.
atlas=[[(0,0,0,0) for _ in range(128)] for _ in range(128)]
def paint_cube(u,v,w,h,d,base,kind):
 faces=[(u+d,v,w,d,"top"),(u+d+w,v,w,d,"bottom"),
        (u,v+d,d,h,"side"),(u+d,v+d,w,h,"front"),
        (u+d+w,v+d,d,h,"side"),(u+2*d+w,v+d,w,h,"back")]
 for x0,y0,fw,fh,face in faces:
  for y in range(fh):
   for x in range(fw):
    rng=random.Random((x0+x)//2*8191+(y0+y)//2*131)
    q=rng.choice((-4,0,0,0,4))
    shade={"top":8,"bottom":-10,"side":-5,"front":0,"back":-3}[face]
    if kind=="cloth":
     shade+=-9 if x in (0,fw-1) else 0
     if x==fw//2 and y>1:shade+=6
     if y==fh-1:shade-=9
    c=tuple(max(0,min(255,b+shade+q)) for b in base)
    if kind=="mask" and face=="front":
     c=(39,48,57) if y<=5 else (57,69,76)
     if y in (3,4) and x in (1,2,5,6):c=(151,198,195) if y==3 else (107,157,160)
     if y==2 and x in (1,2,5,6):c=(25,32,40)
    if kind=="seal" and face=="front":
     pattern=[".##.","#..#","#.#.",".##."]
     c=(140,187,190) if pattern[y][x]=="#" else (49,67,80)
    atlas[y0+y][x0+x]=c+(255,)
for u,v,w,h,d,base,kind in [
 (0,0,8,8,5,(92,113,125),"cloth"),
 (0,16,10,3,6,(110,127,137),"cloth"),
 (0,28,8,8,7,(55,67,77),"mask"),
 (32,0,10,2,10,(100,119,132),"cloth"),
 (32,14,10,10,2,(74,93,110),"cloth"),
 (32,27,1,10,8,(82,102,119),"cloth"),
 (52,27,1,10,8,(82,102,119),"cloth"),
 (32,47,8,2,8,(73,92,109),"cloth"),
 (112,0,4,4,1,(66,86,99),"seal"),
 (0,46,8,5,5,(89,110,126),"cloth"),
 (0,58,3,5,4,(76,97,116),"cloth"),
 (16,58,3,3,3,(82,105,121),"cloth"),
 (80,0,3,6,3,(90,111,125),"cloth"),
 (80,12,2,3,2,(108,130,140),"cloth"),
 (96,0,3,6,3,(90,111,125),"cloth"),
 (96,12,2,3,2,(108,130,140),"cloth")]:
 paint_cube(u,v,w,h,d,base,kind)
png(Path("entity/oracle.png"),128,128,lambda x,y:atlas[y][x])
# Restrained dream vignette, clear center, cool desaturated edge fog.
def refined_mist(x,y):
 dx=(x-255.5)/256;dy=(y-255.5)/256;r=math.hypot(dx,dy)
 e=max(0,min(1,(r-.42)/.76));e=e*e*(3-2*e)
 cloud=.5+.5*math.sin(4*dx+2*math.cos(3*dy))*math.cos(5*dy-2*dx)
 return (int(62+16*cloud),int(80+18*cloud),int(99+20*cloud),int(e*(68+30*cloud)))
png(Path("gui/dream_mist.png"),512,512,refined_mist)

# Possessed status: pale linked pixels on a transparent ground.
def possessed_icon(x,y):
 if (3<=x<=7 and 3<=y<=7 and (x in (3,7) or y in (3,7))) or (10<=x<=14 and 10<=y<=14 and (x in (10,14) or y in (10,14))) or (6<=x<=11 and abs(x-y)<=1):return (158,195,205,255)
 return (0,0,0,0)
png(Path("mob_effect/possessed.png"),18,18,possessed_icon)

# Small native pixel-art status icons.
def snare_icon(x,y):
 d=math.hypot(x-8.5,y-8.5)
 if 5.5<d<7.5 and (x in (3,4,8,9,13,14) or y in (3,4,8,9,13,14)):return (132,186,188,255)
 if 7<=x<=10 and 7<=y<=10:return (183,207,197,255)
 return (0,0,0,0)
def echo_icon(x,y):
 for cx,cy in ((6,7),(11,10)):
  if abs(x-cx)<=3 and cy-4<=y<=cy+4:
   if y==cy and abs(x-cx)==1:return (175,211,213,255)
   return (70,98,120,255)
 return (0,0,0,0)
png(Path("mob_effect/runic_snare.png"),18,18,snare_icon)
png(Path("mob_effect/echo_veil.png"),18,18,echo_icon)

# Dream puppet uses the same linked rune motif.
png(Path("mob_effect/dream_puppet.png"),18,18,possessed_icon)

# V0.18: mineral mask, suspended shale fragments and desaturated soul ribbons.
# Reuse exact native-pixel face UV painter, then add deliberate face markings.
atlas=[[(0,0,0,0) for _ in range(128)] for _ in range(128)]
for u,v,w,h,d,base,kind in [
 (0,0,8,11,6,(40,57,65),"cloth"),
 (0,20,6,3,4,(50,73,79),"cloth"),
 (32,0,10,9,2,(96,111,113),"stone"),
 (32,13,6,4,2,(76,91,97),"stone"),
 (32,22,8,1,4,(108,120,121),"stone"),
 (64,0,4,4,1,(47,77,85),"seal")]:
 paint_cube(u,v,w,h,d,base,kind)
# The mask front is x34..43, y2..10. Recessed eyes, irregular hairline cracks.
for y in range(9):
 for x in range(10):
  c=(93,107,110)
  if x in (0,9) or y==0:c=(121,134,133)
  if y in (3,4,5) and x in (1,2,3,6,7,8):c=(20,32,39)
  if y==4 and x in (2,3,6,7):c=(119,185,180)
  if (x,y) in ((5,0),(5,1),(4,2),(4,3),(8,7),(7,8)):c=(42,56,62)
  if y>=7 and 3<=x<=6:c=(58,72,78)
  atlas[2+y][34+x]=c+(255,)
for i in range(4):
 paint_cube(64+i*16,12,3,6,3,(70+i*5,87+i*4,94+i*4),"stone")
 paint_cube(64+i*16,24,2,2,2,(49,73,82),"stone")
for i in range(3):
 paint_cube(i*16,36,3,8-i,2,(64,103,112),"cloth")
 paint_cube(i*16,48,1,4,1,(47,77,88),"cloth")
png(Path("entity/oracle.png"),128,128,lambda x,y:atlas[y][x])
