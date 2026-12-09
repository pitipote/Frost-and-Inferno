package org.silentcrown.arena.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.arena.Combat.*;
/** Colossal armored statue: Corinthian helmet, segmented cuirass, scutum and gladius. */
public final class ChampionModel extends EntityModel<ChampionState>{
 private final ModelPart torso,head,crest,shield,left,right,legL,legR,cape,blade;
 public ChampionModel(ModelPart root){super(root);torso=root.getChild("torso");head=torso.getChild("head");crest=head.getChild("crest");left=torso.getChild("left");right=torso.getChild("right");shield=left.getChild("shield");blade=right.getChild("blade");legL=root.getChild("leg_l");legR=root.getChild("leg_r");cape=torso.getChild("cape");}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition b=root.addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0).addBox(-9,-16,-5,18,21,10).texOffs(0,34).addBox(-11,-15,-6,22,6,12).texOffs(0,55).addBox(-8,5,-5,16,5,10),PartPose.offset(0,-12,0));
  b.addOrReplaceChild("breast",CubeListBuilder.create().texOffs(76,0).addBox(-7,-12,-6.5f,14,12,2).texOffs(76,16).addBox(-5,0,-6,10,4,2),PartPose.ZERO);
  for(int i=0;i<5;i++)b.addOrReplaceChild("skirt"+i,CubeListBuilder.create().texOffs(120,0).addBox(-1.5f,0,-1,3,7+(i%2),2),PartPose.offsetAndRotation((i-2)*3.2f,9,-4.5f,.14f,0,(i-2)*.08f));
  PartDefinition h=b.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,76).addBox(-6,-11,-5,12,11,10).texOffs(0,99).addBox(-7,-12,-5.5f,14,4,11).texOffs(0,116).addBox(-5,-5,-6,10,5,2),PartPose.offset(0,-16,0));
  h.addOrReplaceChild("crest",CubeListBuilder.create().texOffs(76,32).addBox(-2,-18,-6,4,7,12).texOffs(76,53).addBox(-1.5f,-20,-2,3,3,8),PartPose.ZERO);
  for(int side:new int[]{-1,1})h.addOrReplaceChild("cheek"+side,CubeListBuilder.create().texOffs(120,14).addBox(-1.5f,-7,-2,3,9,4),PartPose.offset(side*5,-1,-4));
  PartDefinition l=arm(b,"left",1,0,136),rr=arm(b,"right",-1,68,136);
  PartDefinition sh=l.addOrReplaceChild("shield",CubeListBuilder.create().texOffs(144,0).addBox(-10,-13,-2,20,26,4).texOffs(144,32).addBox(-8,-11,-3,16,22,1).texOffs(144,58).addBox(-3,-3,-5,6,6,3),PartPose.offset(0,12,-6));
  for(int i=0;i<4;i++){double a=i*Math.PI/2;sh.addOrReplaceChild("eagle"+i,CubeListBuilder.create().texOffs(200,0).addBox(-1.5f,-6,-.5f,3,7,1),PartPose.offsetAndRotation((float)Math.sin(a)*4,(float)Math.cos(a)*4,-3.3f,0,0,(float)-a));}
  rr.addOrReplaceChild("blade",CubeListBuilder.create().texOffs(200,12).addBox(-1.5f,-2,-1.5f,3,9,3).texOffs(200,26).addBox(-5,6,-2,10,3,4).texOffs(200,36).addBox(-3,9,-1.5f,6,23,3).texOffs(200,65).addBox(-2,32,-1,4,4,2),PartPose.offsetAndRotation(0,18,0,-1.45f,0,0));
  b.addOrReplaceChild("cape",CubeListBuilder.create().texOffs(76,76).addBox(-9,0,0,18,24,2).texOffs(76,104).addBox(-7,24,0,14,5,2),PartPose.offsetAndRotation(0,-13,5,.12f,0,0));
  leg(root,"leg_l",5,0);leg(root,"leg_r",-5,72);
  return LayerDefinition.create(mesh,256,256);
 }
 private static PartDefinition arm(PartDefinition b,String name,int side,int u,int v){return b.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,v).addBox(-4,-3,-4,8,12,8).texOffs(u,v+22).addBox(-5,-5,-5,10,6,10).texOffs(u,v+40).addBox(-3,10,-3,6,11,6),PartPose.offset(side*12,-12,0));}
 private static void leg(PartDefinition root,String name,int x,int u){root.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,200).addBox(-4,0,-4,8,13,8).texOffs(u,222).addBox(-3.5f,13,-3.5f,7,12,7).texOffs(u+32,222).addBox(-4,23,-7,8,4,11),PartPose.offset(x,-2,0));}
 private static float swing(float t,int hit,int end){return t<hit-5?-2.25f*smooth(t/(hit-5f)):t<hit?-2.25f+3.1f*smooth((t-hit+5)/5):.85f*(1-smooth((t-hit)/(end-hit)));}
 @Override public void setupAnim(ChampionState s){
  super.setupAnim(s);float t=s.elapsed;
  head.yRot=s.yRot*Mth.DEG_TO_RAD*.5f;head.xRot=s.xRot*Mth.DEG_TO_RAD*.4f;
  float step=Mth.cos(s.ageInTicks*.2f)*.35f;
  if(s.action==IDLE||s.action==CHARGE){legL.xRot=step;legR.xRot=-step;}
  cape.xRot=.13f+.07f*Mth.sin(s.ageInTicks*.06f);left.xRot=-.35f;right.xRot=-.15f;
  shield.visible=s.phase==1;crest.visible=s.phase<3;
  if(s.action==INTRO){torso.y+=9*(1-smooth(t/70));torso.xRot=.28f*(1-smooth(t/70));}
  if(s.action==SWEEP){right.xRot=swing(t,22,43);torso.yRot=.48f*swing(t,22,43);}
  if(s.action==THRUST){right.xRot=-1.3f*smooth(t/24)*(1-smooth((t-30)/18));blade.xRot=-1.55f;}
  if(s.action==DUEL){float q=t<26?t:t<42?t-16:t-32;right.xRot=swing(q,18,34);torso.yRot=(t<26?1:-1)*.35f*right.xRot;}
  if(s.action==QUAKE){right.xRot=swing(t,22,50);left.xRot=right.xRot;torso.xRot=.16f*right.xRot;}
  if(s.action==RAIN||s.action==TRANSITION){float q=(float)Math.sin(Math.PI*Math.min(1,t/65));right.xRot=-2.6f*q;left.xRot=-1.4f*q;cape.xRot=.35f*q;}
  if(s.action==CHARGE){torso.xRot=.22f;left.xRot=-.9f;right.xRot=-.6f;cape.xRot=.65f;}
 }
}