package org.silentcrown.oracle.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.oracle.GazeRules.*;
/** A small spectral wraith, hovering silhouette with wisps rather than limbs. */
public final class OracleModel extends EntityModel<OracleState>{
 private final ModelPart body,head,disc,left,right,tail;
 private final ModelPart[] wisps=new ModelPart[6];
 public OracleModel(ModelPart root){super(root);body=root.getChild("body");head=body.getChild("head");disc=head.getChild("disc");left=body.getChild("left");right=body.getChild("right");tail=body.getChild("tail");for(int i=0;i<6;i++)wisps[i]=body.getChild("wisp"+i);}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition b=root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,-4,-3,10,9,6).texOffs(0,20).addBox(-7,-6,-2,14,4,4).texOffs(0,32).addBox(-4,5,-2,8,4,4),PartPose.offset(0,7,0));
  PartDefinition h=b.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,48).addBox(-7,-8,-6,14,14,12).texOffs(0,78).addBox(-8,-9,-5,16,3,10).texOffs(0,94).addBox(-5,5,-5,10,3,10),PartPose.offset(0,-10,0));
  for(int side:new int[]{-1,1})h.addOrReplaceChild("ear"+side,CubeListBuilder.create().texOffs(64,0).addBox(-2,-5,-2,4,8,4),PartPose.offsetAndRotation(side*6,-7,0,0,0,side*.4f));
  h.addOrReplaceChild("disc",CubeListBuilder.create().texOffs(128,0).addBox(-6,-6,-.5f,12,12,1),PartPose.offset(0,-1,-6.5f));
  PartDefinition t=b.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(64,20).addBox(-3,0,-2,6,6,4).texOffs(64,32).addBox(-2,6,-1.5f,4,4,3).texOffs(64,42).addBox(-1,10,-1,2,3,2),PartPose.offset(0,8,0));
  wing(b,"left",1);wing(b,"right",-1);
  for(int i=0;i<6;i++){double a=i*Math.PI/3;b.addOrReplaceChild("wisp"+i,CubeListBuilder.create().texOffs(96,0).addBox(-1.5f,-3,-1.5f,3,6,3).texOffs(96,14).addBox(-.5f,3,-.5f,1,4,1),PartPose.offset((float)Math.sin(a)*11,4,(float)Math.cos(a)*7));}
  return LayerDefinition.create(mesh,256,256);
 }
 private static void wing(PartDefinition b,String n,int sign){b.addOrReplaceChild(n,CubeListBuilder.create().texOffs(64,56).addBox(sign>0?0:-7,-2,-1.5f,7,4,3).texOffs(64,70).addBox(sign>0?5:-9,-1,-1,4,5,2).texOffs(64,82).addBox(sign>0?7:-10,3,-.5f,3,5,1),PartPose.offset(sign*6,-2,0));}
 @Override public void setupAnim(OracleState s){
  super.setupAnim(s);float time=s.ageInTicks;
  body.y-=1.1f+.7f*Mth.sin(time*.10f);tail.xRot=.22f*Mth.sin(time*.08f);tail.zRot=.13f*Mth.cos(time*.07f);
  head.xRot=s.xRot*Mth.DEG_TO_RAD*.55f;head.yRot=s.yRot*Mth.DEG_TO_RAD*.7f;
  float q=Math.min(1,s.intensity/(float)THRESHOLD);
  // Ordinary animated spell tell. No high-contrast flashing or viewer input changes.
  disc.zRot=s.action==GAZE?-.020f*s.elapsed-.00015f*s.elapsed*s.elapsed:0;
  disc.xScale=disc.yScale=1+.12f*q;
  left.zRot=-.15f+.18f*Mth.sin(time*.12f);right.zRot=-left.zRot;
  for(int i=0;i<6;i++){double a=i*Math.PI/3+time*.025;wisps[i].x=(float)Math.sin(a)*11;wisps[i].z=(float)Math.cos(a)*7;wisps[i].y=4+Mth.sin(time*.10f+i)*2;}
  if(s.action==GAZE){left.xRot=right.xRot=-.7f;left.zRot-=.5f*q;right.zRot+=.5f*q;}
  else if(s.action==WAVE){float v=ease(s.elapsed/15)*(1-ease((s.elapsed-20)/35));left.xRot=right.xRot=-1.4f*v;}
  else if(s.action==STRIKE)right.xRot=-1.5f*ease(s.elapsed/10)*(1-ease((s.elapsed-12)/13));
 }
}