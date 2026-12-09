from pathlib import Path
import json,math,random,struct,zlib,uuid
rig=json.loads(Path("art/aurelian_rig.json").read_text())
bones=rig["bones"];W,H=rig["texture"]
def num(n):return str(float(n))+"f"
def vec(v):return ",".join(num(n) for n in v)
# Shelf-pack complete cube UV islands with padding, no overlapping faces.
x=y=row=0;regions=[]
for b in bones:
 for c in b["cubes"]:
  w,h,d=[math.ceil(v) for v in c["box"][3:]]
  uw,uh=2*(w+d)+2,h+d+2
  if x+uw>W:x=0;y+=row;row=0
  if y+uh>H:raise ValueError("atlas overflow")
  c["uv"]=[x,y];x+=uw;row=max(row,uh);regions.append((c,w,h,d))
def png(path,atlas):
 def chunk(t,d):return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 raw=b"".join(b"\0"+bytes(c for pix in line for c in pix) for line in atlas)
 path.parent.mkdir(parents=True,exist_ok=True)
 path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",W,H,8,6,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b""))
palette={"blackstone":(49,47,45),"bronze":(116,84,48),"gold":(186,142,69),"red":(83,31,29),"core":(195,83,29),"visor":(239,170,67),"blade":(119,135,138)}
for phase in (1,2,3):
 atlas=[[(0,0,0,0)]*W for _ in range(H)]
 for c,w,h,d in regions:
  u,v=c["uv"];kind=c["material"];base=palette[kind]
  faces=[(u+d,v,w,d,12),(u+d+w,v,w,d,-16),(u,v+d,d,h,-12),(u+d,v+d,w,h,0),(u+d+w,v+d,d,h,-8),(u+2*d+w,v+d,w,h,-5)]
  for face,(xx,yy,fw,fh,shade) in enumerate(faces):
   rng=random.Random(xx*319+yy)
   for iy in range(fh):
    for ix in range(fw):
     q=rng.choice((-4,-2,0,0,3))
     if kind in ("bronze","gold","blade"):
      if iy==0 or ix==0:q+=17
      if iy==fh-1 or ix==fw-1:q-=16
      if kind=="bronze" and ix%5==1 and iy%7==2:q+=9
     if kind=="red":q+=5 if ix%3==0 else -5
     col=tuple(max(0,min(255,n+shade+q)) for n in base)
     if kind=="blackstone" and phase>1 and (ix*2+iy*3+xx)%19==0:col=(95,60,37) if phase==2 else (219,91,32)
     if kind=="core":col=(133,57,26) if phase==1 else (233,125,44) if phase==2 else (255,177,70)
     atlas[yy+iy][xx+ix]=col+(255,)
 png(Path("src/main/resources/assets/imperial_arena/textures/entity/aurelian_"+str(phase)+".png"),atlas)
# Bind pose, geometry, animation tracks all generated from asset, not hand-written model rotations.
lines=['package org.silentcrown.arena.client;', 'import net.minecraft.client.model.geom.PartPose;', 'import net.minecraft.client.model.geom.builders.*;', 'import net.minecraft.client.model.geom.ModelPart;', 'import java.util.*;', 'import static org.silentcrown.arena.Combat.*;', 'final class GeneratedRig {',' static LayerDefinition geometry(){',' MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();']
for b in bones:
 builder='CubeListBuilder.create()'
 for c in b["cubes"]:builder+='.texOffs('+','.join(map(str,c["uv"]))+').addBox('+vec(c["box"])+')'
 lines.append(' PartDefinition '+b["name"]+'='+b["parent"]+'.addOrReplaceChild("'+b["name"]+'",'+builder+',PartPose.offsetAndRotation('+vec(b["pivot"]+b["rotation"])+'));')
lines+=[' return LayerDefinition.create(mesh,'+str(W)+','+str(H)+');}', ' static void bind(ModelPart root,Map<String,ModelPart> parts){']
for b in bones:
 parent='root' if b["parent"]=="root" else 'parts.get("'+b["parent"]+'")'
 lines.append(' parts.put("'+b["name"]+'",'+parent+'.getChild("'+b["name"]+'"));')
lines+=[' }',' static void visibility(Map<String,ModelPart> parts,int phase){']
for b in bones:
 if b["phase"]!=[1,3]:lines.append(' parts.get("'+b["name"]+'").visible=phase>='+str(b["phase"][0])+'&&phase<='+str(b["phase"][1])+';')
lines+=[' }',' static void animate(Map<String,ModelPart> p,int action,float t){switch(action){']
for action,tracks in rig["clips"].items():
 lines.append(' case '+action+' -> {')
 for name,keys in tracks.items():
  values=[k+[0]*(7-len(k)) for k in keys]
  lines.append(' track(p.get("'+name+'"),t,new float[][]{'+','.join('{'+vec(k)+'}' for k in values)+'});')
 lines.append(' }')
lines+=[' default -> {}',' }}',' private static void track(ModelPart p,float t,float[][] keys){int i=0;while(i+1<keys.length&&t>keys[i+1][0])i++;float[] a=keys[i],b=keys[Math.min(i+1,keys.length-1)];float q=a==b?0:smooth((t-a[0])/(b[0]-a[0]));p.xRot+=a[1]+(b[1]-a[1])*q;p.yRot+=a[2]+(b[2]-a[2])*q;p.zRot+=a[3]+(b[3]-a[3])*q;p.x+=a[4]+(b[4]-a[4])*q;p.y+=a[5]+(b[5]-a[5])*q;p.z+=a[6]+(b[6]-a[6])*q;}','}']
dst=Path("src/main/java/org/silentcrown/arena/client/GeneratedRig.java");dst.write_text("\n".join(lines))
print("Rig: "+str(len(bones))+" articulated bones, "+str(len(regions))+" cubes, "+str(len(rig["clips"]))+" animation clips; packed atlas height "+str(y+row))
# Export an editable Blockbench free model using identical bind geometry and UVs.
def uid(s):return str(uuid.uuid5(uuid.NAMESPACE_URL,"aurelian/"+s))
elements=[];groups={};positions={"root":[0,0,0]}
for b in bones:
 origin=[positions[b["parent"]][i]+b["pivot"][i] for i in range(3)];positions[b["name"]]=origin
 group={"name":b["name"],"uuid":uid(b["name"]),"origin":[origin[0],24-origin[1],origin[2]],"rotation":[-math.degrees(b["rotation"][0]),math.degrees(b["rotation"][1]),-math.degrees(b["rotation"][2])],"children":[]}
 groups[b["name"]]=group
 for k,c in enumerate(b["cubes"]):
  x0,y0,z0,w,h,d=c["box"];u,v=c["uv"];eid=uid(b["name"]+"/"+str(k))
  elements.append({"name":b["name"]+"_"+str(k),"uuid":eid,"type":"cube","from":[origin[0]+x0,24-origin[1]-y0-h,origin[2]+z0],"to":[origin[0]+x0+w,24-origin[1]-y0,origin[2]+z0+d],"origin":group["origin"],"box_uv":True,"uv_offset":[u,v],"faces":{n:{"uv":[0,0,0,0],"texture":0} for n in ["north","east","south","west","up","down"]}})
  group["children"].append(eid)
 if b["parent"]!="root":groups[b["parent"]]["children"].append(group)
import base64
texture=Path("src/main/resources/assets/imperial_arena/textures/entity/aurelian_1.png").read_bytes()
Path("art/aurelian.bbmodel").write_text(json.dumps({"meta":{"format_version":"4.10","model_format":"free","box_uv":True},"name":"Aurelian","resolution":{"width":W,"height":H},"elements":elements,"outliner":[groups[b["name"]] for b in bones if b["parent"]=="root"],"textures":[{"name":"aurelian_1.png","id":"0","uuid":uid("texture"),"source":"data:image/png;base64,"+base64.b64encode(texture).decode(),"width":W,"height":H,"uv_width":W,"uv_height":H}]}))
