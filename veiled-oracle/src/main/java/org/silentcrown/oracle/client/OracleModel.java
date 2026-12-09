package org.silentcrown.oracle.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.oracle.GazeRules.*;
/** Chubby little spectral ghost with separate eyes, cheeks, crest and ribbon tail. */
public final class OracleModel extends EntityModel<OracleState>{
 private final ModelPart body,head,leftEye,rightEye,disc,left,right,tail;
 private final ModelPart[] wisps=new ModelPart[4];
 public OracleModel(ModelPart root){super(root);body=root.getChild("body");head=body.getChild("head");leftEye=head.getChild("left_eye");rightEye=head.getChild("right_eye");disc=head.getChild("disc");left=body.getChild("left");right=body.getChild("right");tail=body.getChild("tail");for(int i=0;i<4;i++)wisps[i]=body.getChild("wisp"+i);}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition b=root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-6,-4,-4,12,9,8).texOffs(0,20).addBox(-5,5,-3,10,4,6).texOffs(0,34).addBox(-3,9,-2,6,3,4),PartPose.offset(0,8,0));
  PartDefinition h=b.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,48).addBox(-8,-7,-6,16,13,12).texOffs(0,77).addBox(-7,-9,-5,14,3,10).texOffs(0,94).addBox(-6,6,-5,12,2,10),PartPose.offset(0,-7,0));
  h.addOrReplaceChild("hood",CubeListBuilder.create().texOffs(64,100).addBox(-9,-10,-5.5f,18,3,12).texOffs(64,120).addBox(-9,-7,4,18,15,3).texOffs(64,142).addBox(-9,-7,-4,2,12,8).texOffs(88,142).addBox(7,-7,-4,2,12,8),PartPose.ZERO);
  h.addOrReplaceChild("tuft",CubeListBuilder.create().texOffs(64,0).addBox(-2,-5,-2,4,6,4).texOffs(64,12).addBox(-1,-8,-1,2,4,2),PartPose.offsetAndRotation(1,-8,0,0,0,.26f));
  for(int side:new int[]{-1,1}){
   String eye=side==1?"left_eye":"right_eye";
   PartDefinition e=h.addOrReplaceChild(eye,CubeListBuilder.create().texOffs(160,0).addBox(-2,-2.5f,-.5f,4,5,1),PartPose.offset(side*4,-1,-6.2f));
   e.addOrReplaceChild("glint",CubeListBuilder.create().texOffs(180,0).addBox(-.6f,-.6f,-.25f,1,1,1),PartPose.offset(-.8f,-1.2f,-1));
   h.addOrReplaceChild("cheek"+side,CubeListBuilder.create().texOffs(176,16).addBox(-1.5f,-.5f,-.2f,3,1,1),PartPose.offset(side*5.5f,3,-6.1f));
  }
  h.addOrReplaceChild("mouth",CubeListBuilder.create().texOffs(160,16).addBox(-1,-.5f,-.5f,2,1,1),PartPose.offset(0,3,-6.2f));
  h.addOrReplaceChild("disc",CubeListBuilder.create().texOffs(128,0).addBox(-3,-3,-.5f,6,6,1),PartPose.offset(0,-6,-6.7f));
  PartDefinition t=b.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(64,24).addBox(-3,0,-2,6,5,4).texOffs(64,36).addBox(-2,5,-1.5f,4,4,3).texOffs(64,46).addBox(-1,9,-1,2,3,2),PartPose.offsetAndRotation(0,9,0,.3f,0,0));
  wing(b,"left",1);wing(b,"right",-1);
  for(int i=0;i<4;i++){double a=i*Math.PI/2;b.addOrReplaceChild("wisp"+i,CubeListBuilder.create().texOffs(96,0).addBox(-1,-2,-1,2,4,2).texOffs(96,10).addBox(-.5f,2,-.5f,1,2,1),PartPose.offset((float)Math.sin(a)*10,6,(float)Math.cos(a)*7));}
  return LayerDefinition.create(mesh,256,256);
 }
 private static void wing(PartDefinition b,String n,int sign){b.addOrReplaceChild(n,CubeListBuilder.create().texOffs(64,56).addBox(sign>0?0:-4,-2,-2,4,5,4).texOffs(64,70).addBox(sign>0?3:-6,0,-1.5f,3,4,3),PartPose.offset(sign*6,-1,0));}
 @Override public void setupAnim(OracleState s){
  super.setupAnim(s);float time=s.ageInTicks;
  body.y-=2.2f+1.1f*Mth.sin(time*.055f);
  tail.xRot=.52f+.28f*Mth.sin(time*.06f);tail.zRot=.18f*Mth.cos(time*.07f);
  head.xRot=s.xRot*Mth.DEG_TO_RAD*.55f;head.yRot=s.yRot*Mth.DEG_TO_RAD*.7f;head.zRot=.07f*Mth.sin(time*.04f);
  float q=Math.min(1,s.intensity/(float)THRESHOLD);
  float blink=time%105;float scale=blink<4?.12f+.88f*Math.abs(blink-2)/2:1;
  leftEye.yScale=rightEye.yScale=s.action==GAZE?1:scale;
  disc.visible=s.action==GAZE;
  disc.zRot=s.elapsed*-.018f;
  left.zRot=-.15f+.22f*Mth.sin(time*.13f);right.zRot=-left.zRot;
  for(int i=0;i<4;i++){double a=i*Math.PI/2+time*.02;wisps[i].x=(float)Math.sin(a)*10;wisps[i].z=(float)Math.cos(a)*7;wisps[i].y=5+Mth.sin(time*.08f+i)*2;}
  if(s.action==GAZE){left.xRot=right.xRot=-.65f;left.zRot-=.4f*q;right.zRot+=.4f*q;}
  else if(s.action==WAVE){float v=ease(s.elapsed/15)*(1-ease((s.elapsed-20)/35));left.xRot=right.xRot=-1.4f*v;}
  else if(s.action==STRIKE)right.xRot=-1.5f*ease(s.elapsed/10)*(1-ease((s.elapsed-12)/13));
 }
}