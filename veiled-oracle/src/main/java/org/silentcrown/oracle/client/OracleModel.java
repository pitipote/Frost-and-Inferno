package org.silentcrown.oracle.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.oracle.GazeRules.*;
/** Low-resolution cuboid spirit: recessed mask, squared mantle and split shroud. */
public final class OracleModel extends EntityModel<OracleState>{
 private final ModelPart body,head,disc,left,right,tail,hemA,hemB;
 public OracleModel(ModelPart root){
  super(root);body=root.getChild("body");head=body.getChild("head");disc=head.getChild("disc");
  left=body.getChild("left");right=body.getChild("right");tail=body.getChild("tail");
  hemA=tail.getChild("hem_a");hemB=tail.getChild("hem_b");
 }
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition b=root.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-4,-2,-2.5f,8,8,5).texOffs(0,16).addBox(-5,-3,-3,10,3,6),PartPose.offset(0,10,0));
  PartDefinition h=b.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,28).addBox(-4,-5,-3.5f,8,8,7),PartPose.offset(0,-6,0));
  h.addOrReplaceChild("hood",CubeListBuilder.create()
   .texOffs(32,0).addBox(-5,-7,-5,10,2,10)
   .texOffs(32,14).addBox(-5,-5,3,10,10,2)
   .texOffs(32,27).addBox(-5,-5,-5,1,10,8)
   .texOffs(52,27).addBox(4,-5,-5,1,10,8)
   .texOffs(32,47).addBox(-4,3,-4.5f,8,2,8),PartPose.ZERO);
  h.addOrReplaceChild("disc",CubeListBuilder.create() .texOffs(112,0).addBox(-2,-2,-.25f,4,4,1),PartPose.offset(0,-4,-4.4f));
  PartDefinition t=b.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(0,46).addBox(-4,0,-2.5f,8,5,5),PartPose.offset(0,6,0));
  t.addOrReplaceChild("hem_a",CubeListBuilder.create().texOffs(0,58).addBox(-3,0,-2,3,5,4),PartPose.offset(-.5f,4,0));
  t.addOrReplaceChild("hem_b",CubeListBuilder.create().texOffs(16,58).addBox(0,0,-1.5f,3,3,3),PartPose.offset(.5f,4,0));
  arm(b,"left",1,80);arm(b,"right",-1,96);
  return LayerDefinition.create(mesh,128,128);
 }
 private static void arm(PartDefinition b,String name,int sign,int u){
  b.addOrReplaceChild(name,CubeListBuilder.create().texOffs(u,0).addBox(-1.5f,0,-1.5f,3,6,3)
   .texOffs(u,12).addBox(-1,5,-1,2,3,2),PartPose.offset(sign*5,-1,0));
 }
 @Override public void setupAnim(OracleState s){
  super.setupAnim(s);float time=s.ageInTicks;
  float charge=s.action==GAZE?ease(s.elapsed/16f):0;
  float release=s.action==RECOVER?1-ease(s.elapsed/20f):0;
  float still=1-.65f*charge;
  body.y-=.65f+.45f*Mth.sin(time*.045f)*still;
  tail.xRot=.18f+.13f*Mth.sin(time*.055f);
  tail.zRot=.065f*Mth.cos(time*.043f);
  hemA.xRot=.10f+.12f*Mth.sin(time*.055f-.6f);
  hemB.xRot=.14f+.10f*Mth.sin(time*.055f-1.1f);
  head.xRot=s.xRot*Mth.DEG_TO_RAD*.55f;
  head.yRot=s.yRot*Mth.DEG_TO_RAD*.7f;
  head.zRot=.025f*Mth.sin(time*.036f)*still;
  disc.visible=s.action==GAZE;
  float scale=.15f+.85f*charge;
  disc.xScale=disc.yScale=scale;
  disc.zRot=s.elapsed*-.012f;
  left.zRot=-.08f+.065f*Mth.sin(time*.085f);right.zRot=-left.zRot;
  if(s.action==GAZE){left.xRot=right.xRot=-.40f*charge;left.zRot-=.18f*charge;right.zRot+=.18f*charge;}
  else if(s.action==WAVE){float v=ease(s.elapsed/20f)*(1-ease((s.elapsed-20)/35f));left.xRot=right.xRot=-1.05f*v;}
  else if(s.action==STRIKE)right.xRot=-1.25f*ease(s.elapsed/12f)*(1-ease((s.elapsed-12)/13f));
  else if(s.action==RECOVER){left.xRot=right.xRot=-.18f*release;}
 }
}