package org.silentcrown.oracle.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.oracle.GazeRules.*;
/** Floating ancient mask with detached, angular fragments. No humanoid torso or arms. */
public final class OracleModel extends EntityModel<OracleState>{
 private final ModelPart core,mask,seal;
 private final ModelPart[] shards=new ModelPart[4],ribbons=new ModelPart[3];
 public OracleModel(ModelPart root){
  super(root);core=root.getChild("core");mask=core.getChild("mask");seal=mask.getChild("seal");
  for(int i=0;i<4;i++)shards[i]=core.getChild("shard"+i);
  for(int i=0;i<3;i++)ribbons[i]=core.getChild("ribbon"+i);
 }
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition c=root.addOrReplaceChild("core",CubeListBuilder.create().texOffs(0,0).addBox(-4,-5,-3,8,11,6)
    .texOffs(0,20).addBox(-3,6,-2,6,3,4),PartPose.offset(0,4,0));
  PartDefinition m=c.addOrReplaceChild("mask",CubeListBuilder.create()
    .texOffs(32,0).addBox(-5,-6,-5,10,9,2)
    .texOffs(32,13).addBox(-3,3,-4.5f,6,4,2)
    .texOffs(32,22).addBox(-4,-7,-4,8,1,4),PartPose.ZERO);
  m.addOrReplaceChild("seal",CubeListBuilder.create().texOffs(64,0).addBox(-2,-2,-.25f,4,4,1),PartPose.offset(0,-4,-5.5f));
  for(int i=0;i<4;i++){
   int sign=i%2==0?1:-1;float y=i<2?-3:5;
   c.addOrReplaceChild("shard"+i,CubeListBuilder.create().texOffs(64+i*16,12).addBox(-1.5f,-3,-1.5f,3,6,3)
     .texOffs(64+i*16,24).addBox(-1,3,-1,2,2,2),PartPose.offsetAndRotation(sign*(i<2?7:5.5f),y,1,0,0,sign*.15f));
  }
  for(int i=0;i<3;i++){
   float x=(i-1)*3;
   c.addOrReplaceChild("ribbon"+i,CubeListBuilder.create().texOffs(i*16,36).addBox(-1.5f,0,-1,3,8-i,2)
    .texOffs(i*16,48).addBox(-.5f,7-i,-.5f,1,4,1),PartPose.offsetAndRotation(x,9,1,.22f,0,(i-1)*.12f));
  }
  return LayerDefinition.create(mesh,128,128);
 }
 @Override public void setupAnim(OracleState s){
  super.setupAnim(s);float t=s.ageInTicks;
  float charge=s.action==GAZE?ease(s.elapsed/16f):s.action==LANCE?ease(s.elapsed/24f):s.action==SEAL?ease(s.elapsed/18f):s.action==DASH?ease(s.elapsed/16f):0;
  if(s.action==LANCE)charge*=1-ease((s.elapsed-32)/16f);
  if(s.action==SEAL)charge*=1-ease((s.elapsed-38)/14f);
  if(s.action==DASH)charge*=1-ease((s.elapsed-29)/13f);
  core.y-=.8f+.5f*Mth.sin(t*.05f);
  core.xRot=.04f*Mth.sin(t*.04f)+(s.action==DASH?.20f*charge:0);
  mask.yRot=s.yRot*Mth.DEG_TO_RAD*.55f;mask.xRot=s.xRot*Mth.DEG_TO_RAD*.35f;
  seal.visible=s.action==GAZE||s.action==LANCE||s.intensity>0;
  charge=Math.max(charge,s.intensity/(float)THRESHOLD);
  seal.xScale=seal.yScale=.2f+.8f*charge;
  seal.zRot=s.action==LANCE?0:s.elapsed*.012f;
  for(int i=0;i<4;i++){
   int sign=i%2==0?1:-1;float radius=(i<2?7:5.5f)+2.4f*charge;
   shards[i].x=sign*radius;shards[i].y=(i<2?-3:5)+.6f*Mth.sin(t*.055f+i);
   shards[i].z=1+.8f*Mth.cos(t*.045f+i);shards[i].zRot=sign*(.15f+.4f*charge);
   shards[i].yRot=.2f*Mth.sin(t*.035f+i);
  }
  for(int i=0;i<3;i++){
   ribbons[i].xRot=.22f+.13f*Mth.sin(t*.06f+i*.8f)+(s.action==DASH?.55f*charge:0);
   ribbons[i].zRot=(i-1)*.12f+.07f*Mth.cos(t*.05f+i);
  }
 }
}