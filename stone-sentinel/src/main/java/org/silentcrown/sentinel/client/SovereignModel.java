package org.silentcrown.sentinel.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.sentinel.SovereignCombat.*;
/** Custom articulated monarch. Coordinates are model pixels, not blocks. */
public final class SovereignModel extends EntityModel<SovereignState>{
 private final ModelPart assembly,torso,head,left,right,leftLeg,rightLeg,crown,mantle,plate,blade,core;
 private final ModelPart[] shards=new ModelPart[6];
 public SovereignModel(ModelPart root){super(root);assembly=root.getChild("assembly");torso=assembly.getChild("torso");head=torso.getChild("head");left=torso.getChild("left");right=torso.getChild("right");leftLeg=assembly.getChild("left_leg");rightLeg=assembly.getChild("right_leg");crown=torso.getChild("crown");mantle=torso.getChild("mantle");plate=torso.getChild("plate");blade=right.getChild("blade");core=torso.getChild("core");for(int i=0;i<6;i++)shards[i]=crown.getChild("shard"+i);}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition a=root.addOrReplaceChild("assembly",CubeListBuilder.create(),PartPose.ZERO);
  PartDefinition t=a.addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0).addBox(-10,-25,-6,20,25,12).texOffs(0,42).addBox(-13,-24,-7,26,10,14).texOffs(0,70).addBox(-10,-6,-6.5f,20,8,13).texOffs(0,100).addBox(-7,-28,-5,14,4,10),PartPose.offset(0,-2,0));
  t.addOrReplaceChild("plate",CubeListBuilder.create().texOffs(96,0).addBox(-11,-22,-9,22,14,3).texOffs(96,24).addBox(-9,-7,-8,18,5,3).texOffs(96,36).addBox(-12,-19,-8,3,14,3).texOffs(96,36).addBox(9,-19,-8,3,14,3),PartPose.ZERO);
  t.addOrReplaceChild("core",CubeListBuilder.create().texOffs(192,0).addBox(-3,-17,-9.6f,6,9,2).texOffs(192,20).addBox(-1.5f,-20,-9.7f,3,14,1),PartPose.ZERO);
  PartDefinition h=t.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,128).addBox(-6,-11,-5.5f,12,11,11).texOffs(96,54).addBox(-7,-12,-6.5f,14,3,13).texOffs(96,74).addBox(-7,-8,-7,3,8,3).texOffs(96,74).addBox(4,-8,-7,3,8,3).texOffs(96,88).addBox(-2,-5,-7,4,7,3).texOffs(192,38).addBox(-5,-7,-6.6f,3,2,1).texOffs(192,38).addBox(2,-7,-6.6f,3,2,1),PartPose.offset(0,-27,0));
  h.addOrReplaceChild("crest",CubeListBuilder.create().texOffs(144,0).addBox(-2,-17,-3,4,7,6).texOffs(144,18).addBox(-5,-14,0,3,5,5).texOffs(144,18).addBox(2,-14,0,3,5,5),PartPose.ZERO);
  PartDefinition m=t.addOrReplaceChild("mantle",CubeListBuilder.create().texOffs(0,160).addBox(-13,-25,4,26,7,8).texOffs(0,182).addBox(-11,-20,7,22,16,3).texOffs(96,104).addBox(-15,-27,1,8,5,12).texOffs(96,104).addBox(7,-27,1,8,5,12),PartPose.ZERO);
  for(int sign:new int[]{-1,1})m.addOrReplaceChild("spine"+sign,CubeListBuilder.create().texOffs(144,40).addBox(-2,-13,-2,4,16,4).texOffs(144,64).addBox(-1,-18,-1,2,6,2),PartPose.offsetAndRotation(sign*10,-24,8,0,0,sign*.25f));
  PartDefinition c=t.addOrReplaceChild("crown",CubeListBuilder.create(),PartPose.offset(0,-39,0));
  for(int i=0;i<6;i++){double ang=i*Math.PI/3;c.addOrReplaceChild("shard"+i,CubeListBuilder.create().texOffs(144,80).addBox(-2,-6,-2,4,9,4).texOffs(192,50).addBox(-1,-4,-2.2f,2,5,1).texOffs(144,96).addBox(-1,-10,-1,2,5,2),PartPose.offsetAndRotation((float)Math.cos(ang)*12,-2+(i%2)*2,(float)Math.sin(ang)*12,0,(float)-ang,((i%2)*2-1)*.15f));}
  PartDefinition ra=arm(t,"right",-1),la=arm(t,"left",1);
  ra.addOrReplaceChild("blade",CubeListBuilder.create().texOffs(144,108).addBox(-2,0,-2,4,17,4).texOffs(96,130).addBox(-8,-2,-4,16,4,8).texOffs(96,150).addBox(-5,12,-2,10,30,4).texOffs(144,146).addBox(-3,41,-2,6,8,4).texOffs(192,72).addBox(-1,15,-2.4f,2,25,1).texOffs(144,208).addBox(-7,16,-1,2,23,2),PartPose.offsetAndRotation(0,17,-2,-1.58f,0,0));
  la.addOrReplaceChild("gauntlet",CubeListBuilder.create().texOffs(96,196).addBox(-6,8,-6,12,11,12).texOffs(144,228).addBox(-5,16,-7,3,5,4).texOffs(144,228).addBox(2,16,-7,3,5,4),PartPose.ZERO);
  leg(a,"left_leg",6.5f);leg(a,"right_leg",-6.5f);
  return LayerDefinition.create(mesh,256,256);
 }
 private static PartDefinition arm(PartDefinition t,String n,int sign){
  PartDefinition a=t.addOrReplaceChild(n,CubeListBuilder.create().texOffs(0,206).addBox(-4,-2,-4.5f,8,13,9).texOffs(96,104).addBox(-6,-5,-6,12,7,12).texOffs(0,230).addBox(-4.5f,10,-4.5f,9,12,9).texOffs(144,184).addBox(-5,19,-5,10,5,10),PartPose.offset(sign*16,-21,0));
  a.addOrReplaceChild("pauldron",CubeListBuilder.create().texOffs(144,40).addBox(-3,-8,-3,6,8,6).texOffs(144,64).addBox(-1.5f,-12,-1.5f,3,6,3),PartPose.offsetAndRotation(sign*3,-3,1,0,0,sign*.32f));
  return a;
 }
 private static void leg(PartDefinition a,String n,float x){a.addOrReplaceChild(n,CubeListBuilder.create().texOffs(0,42).addBox(-5,0,-5,10,12,10).texOffs(96,150).addBox(-5,11,-5.5f,10,12,11).texOffs(96,196).addBox(-5.5f,19,-8,11,5,14).texOffs(144,184).addBox(-6,9,-6,12,5,12),PartPose.offset(x,0,0));}
 private static float strike(float t,float wind,float impact,float end,float raised,float landed){return t<wind?raised*smooth(t/wind):t<impact?raised+(landed-raised)*smooth((t-wind)/(impact-wind)):landed*(1-smooth((t-impact)/(end-impact)));}
 @Override public void setupAnim(SovereignState s){
  super.setupAnim(s);float t=s.elapsed,walk=s.walkAnimationPos*.6f,amount=Math.min(1,s.walkAnimationSpeed);
  plate.visible=s.phase<3;mantle.visible=s.phase<2;
  core.xScale=core.yScale=core.zScale=1+.07f*Mth.sin(s.ageInTicks*.15f);
  crown.yRot=s.ageInTicks*(s.phase==3?.055f:.022f);
  for(int i=0;i<6;i++){shards[i].y+=Mth.sin(s.ageInTicks*.08f+i)*1.3f;shards[i].zRot+=Mth.sin(s.ageInTicks*.06f+i)*.18f;}
  head.xRot=s.xRot*Mth.DEG_TO_RAD*.35f;head.yRot=s.yRot*Mth.DEG_TO_RAD*.35f;
  right.zRot=.13f;left.zRot=-.13f;
  if(s.action==IDLE){leftLeg.xRot=Mth.cos(walk)*.38f*amount;rightLeg.xRot=-leftLeg.xRot;left.xRot=-leftLeg.xRot*.55f;right.xRot=-rightLeg.xRot*.35f;torso.y+=Mth.sin(s.ageInTicks*.09f)*.32f;right.xRot-=.2f;}
  else if(s.action==AWAKEN){float q=smooth(t/75);assembly.y=65*(1-q);torso.xRot=.4f*(1-q);left.xRot=-.8f*(1-q);right.xRot=-1.1f*(1-q);head.xRot=.25f*(1-q);crown.y-=8*(1-q);}
  else if(s.action==CLEAVE){right.xRot=strike(t,16,22,42,-2.1f,.8f);right.yRot=strike(t,16,22,42,.65f,-.7f);torso.yRot=strike(t,16,22,42,-.45f,.55f);left.xRot=-.6f*Mth.sin((float)Math.PI*t/42);}
  else if(s.action==CROSS){float q=t<27?t:t-18;right.xRot=strike(q,12,18,36,-1.9f,.8f);torso.yRot=(t<27?1:-1)*strike(q,12,18,36,-.65f,.85f);left.xRot=-.5f;}
  else if(s.action==QUake||s.action==JUDGMENT){int hit=s.action==QUake?24:30;right.xRot=strike(t,hit-5,hit,hit+20,-2.65f,.9f);left.xRot=right.xRot*.9f;torso.xRot=strike(t,hit-5,hit,hit+20,-.18f,.45f);}
  else if(s.action==CROWNFALL||s.action==ECLIPSE||s.action==TRANSITION){float q=(float)Math.sin(Math.PI*Math.min(1,t/(s.action==ECLIPSE?76:66)));right.xRot=-1.85f*q;left.xRot=-1.85f*q;right.zRot=.65f*q;left.zRot=-.65f*q;crown.y-=6*q;head.xRot=-.3f*q;torso.y-=1.5f*q;}
 }
}