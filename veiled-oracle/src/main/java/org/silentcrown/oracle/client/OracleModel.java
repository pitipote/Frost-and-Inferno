package org.silentcrown.oracle.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.oracle.GazeRules.*;
public final class OracleModel extends EntityModel<OracleState>{
 private final ModelPart body,mask,left,right,halo,disc;
 private final ModelPart[] shards=new ModelPart[8];
 public OracleModel(ModelPart root){super(root);body=root.getChild("body");mask=body.getChild("mask");left=body.getChild("left");right=body.getChild("right");halo=mask.getChild("halo");disc=mask.getChild("disc");for(int i=0;i<8;i++)shards[i]=halo.getChild("shard"+i);}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition b=root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-17,-3,10,19,6).texOffs(0,28).addBox(-7,-19,-4,14,5,8).texOffs(0,44).addBox(-6,0,-4,12,8,8).texOffs(0,64).addBox(-4,8,-3,8,9,6).texOffs(0,82).addBox(-2,17,-2,4,5,4),PartPose.offset(0,2,0));
  b.addOrReplaceChild("collar",CubeListBuilder.create().texOffs(64,0).addBox(-8,-20,1,16,7,5).texOffs(64,16).addBox(-3,-22,2,6,9,4),PartPose.ZERO);
  PartDefinition m=b.addOrReplaceChild("mask",CubeListBuilder.create().texOffs(0,96).addBox(-5,-9,-5,10,10,9).texOffs(64,32).addBox(-6,-10,-6,12,3,10).texOffs(64,48).addBox(-5,-3,-5.7f,3,4,2).texOffs(64,48).addBox(2,-3,-5.7f,3,4,2).texOffs(64,58).addBox(-2,-1,-5,4,3,2),PartPose.offset(0,-18,0));
  m.addOrReplaceChild("disc",CubeListBuilder.create().texOffs(128,0).addBox(-4,-4,-.5f,8,8,1),PartPose.offset(0,-5,-5.8f));
  PartDefinition h=m.addOrReplaceChild("halo",CubeListBuilder.create(),PartPose.offset(0,-5,2));
  for(int i=0;i<8;i++){double a=i*Math.PI/4;h.addOrReplaceChild("shard"+i,CubeListBuilder.create().texOffs(96,0).addBox(-1.5f,-3,-1.5f,3,6,3).texOffs(96,12).addBox(-.5f,-5,-.5f,1,2,1),PartPose.offsetAndRotation((float)Math.sin(a)*10,(float)Math.cos(a)*10,0,0,0,(float)-a));}
  arm(b,"left",1);arm(b,"right",-1);
  return LayerDefinition.create(mesh,256,256);
 }
 private static void arm(PartDefinition b,String n,int sign){b.addOrReplaceChild(n,CubeListBuilder.create().texOffs(64,72).addBox(-2,-2,-2.5f,4,11,5).texOffs(64,94).addBox(-2.5f,8,-2.5f,5,9,5).texOffs(96,32).addBox(-2,16,-3,4,5,5).texOffs(96,48).addBox(-3,-3,-3,6,5,6),PartPose.offset(sign*8,-16,0));}
 @Override public void setupAnim(OracleState s){
  super.setupAnim(s);
  body.y-=.6f*Mth.sin(s.ageInTicks*.065f);
  mask.xRot=s.xRot*Mth.DEG_TO_RAD*.5f;mask.yRot=s.yRot*Mth.DEG_TO_RAD*.6f;
  halo.zRot=s.ageInTicks*.014f;disc.zRot=-s.ageInTicks*.012f;
  for(int i=0;i<8;i++)shards[i].zRot+=.12f*Mth.sin(s.ageInTicks*.055f+i);
  float q=s.elapsed;
  left.zRot=-.15f;right.zRot=.15f;
  if(s.action==GAZE){float v=ease(q/15)*(1-ease((q-70)/12));left.xRot=-.65f*v;right.xRot=-.65f*v;left.zRot=-.5f*v;right.zRot=.5f*v;disc.z-=.8f*v;}
  else if(s.action==WAVE){float v=ease(q/15)*(1-ease((q-20)/35));left.xRot=-1.8f*v;right.xRot=-1.8f*v;}
  else if(s.action==STRIKE){right.xRot=q<12?-1.5f*ease(q/8):.7f*(1-ease((q-12)/13));}
  else {left.xRot=Mth.cos(s.walkAnimationPos*.6f)*.18f*s.walkAnimationSpeed;right.xRot=-left.xRot;}
 }
}