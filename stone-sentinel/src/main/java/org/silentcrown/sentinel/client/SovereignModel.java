package org.silentcrown.sentinel.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import static org.silentcrown.sentinel.SovereignCombat.*;
/** A levitating cathedral automaton: no human head, legs, or handheld sword. */
public final class SovereignModel extends EntityModel<SovereignState>{
 private final ModelPart assembly,body,eye,iris,halo,lower,outerLeft,outerRight,innerLeft,innerRight,shields,spires;
 private final ModelPart[] crown=new ModelPart[8];
 public SovereignModel(ModelPart root){super(root);assembly=root.getChild("assembly");body=assembly.getChild("body");eye=body.getChild("eye");iris=eye.getChild("iris");halo=body.getChild("halo");lower=assembly.getChild("lower");outerLeft=body.getChild("outer_left");outerRight=body.getChild("outer_right");innerLeft=body.getChild("inner_left");innerRight=body.getChild("inner_right");shields=body.getChild("shields");spires=body.getChild("spires");for(int i=0;i<8;i++)crown[i]=halo.getChild("shard"+i);}
 public static LayerDefinition geometry(){
  MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
  PartDefinition a=root.addOrReplaceChild("assembly",CubeListBuilder.create(),PartPose.ZERO);
  PartDefinition b=a.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-10,-13,-6,20,25,12).texOffs(0,42).addBox(-14,-9,-5,28,12,10).texOffs(0,70).addBox(-8,-18,-5,16,6,10).texOffs(0,90).addBox(-7,12,-5,14,7,10),PartPose.offset(0,-23,0));
  // The lens is a faceted circular aperture surrounded by sculpted stone voussoirs.
  PartDefinition eye=b.addOrReplaceChild("eye",CubeListBuilder.create().texOffs(96,0).addBox(-8,-8,-9,16,16,4).texOffs(144,0).addBox(-5,-5,-11,10,10,3),PartPose.offset(0,2,0));
  for(int i=0;i<8;i++){double q=i*Math.PI/4;eye.addOrReplaceChild("rim"+i,CubeListBuilder.create().texOffs(96,25).addBox(-3,-2,-2,6,4,4),PartPose.offsetAndRotation((float)Math.sin(q)*8,(float)Math.cos(q)*8,-10,0,0,(float)-q));}
  PartDefinition iris=eye.addOrReplaceChild("iris",CubeListBuilder.create().texOffs(192,0).addBox(-4,-4,-1,8,8,2).texOffs(192,20).addBox(-1,-6,-2,2,12,1),PartPose.offset(0,0,-12));
  PartDefinition sh=b.addOrReplaceChild("shields",CubeListBuilder.create(),PartPose.ZERO);
  for(int side:new int[]{-1,1}){
   sh.addOrReplaceChild("shield"+side,CubeListBuilder.create().texOffs(96,46).addBox(-4,-10,-3,8,20,6).texOffs(144,32).addBox(-3,-15,-2,6,6,4).texOffs(144,50).addBox(-2,10,-2,4,8,4),PartPose.offsetAndRotation(side*13,1,-1,0,side*.4f,side*.22f));
  }
  // Twin Gothic flying buttresses sweep up into a ring of detached stone.
  PartDefinition sp=b.addOrReplaceChild("spires",CubeListBuilder.create(),PartPose.ZERO);
  for(int side:new int[]{-1,1}){
   sp.addOrReplaceChild("arch"+side,CubeListBuilder.create().texOffs(96,82).addBox(-3,-21,-3,6,22,6).texOffs(144,70).addBox(-2,-28,-2,4,9,4).texOffs(144,84).addBox(-1,-34,-1,2,7,2),PartPose.offsetAndRotation(side*11,-5,6,0,0,side*.38f));
   sp.addOrReplaceChild("buttress"+side,CubeListBuilder.create().texOffs(0,112).addBox(-3,-12,-4,6,24,8).texOffs(144,100).addBox(-2,-17,-2,4,7,4),PartPose.offsetAndRotation(side*8,-3,9,.42f,0,side*.28f));
  }
  PartDefinition h=b.addOrReplaceChild("halo",CubeListBuilder.create(),PartPose.offset(0,-3,10));
  for(int i=0;i<8;i++){double q=i*Math.PI/4;h.addOrReplaceChild("shard"+i,CubeListBuilder.create().texOffs(144,118).addBox(-3,-5,-2,6,10,4).texOffs(192,38).addBox(-1,-4,-2.3f,2,8,1).texOffs(144,136).addBox(-1,-8,-1,2,4,2),PartPose.offsetAndRotation((float)Math.sin(q)*20,(float)Math.cos(q)*20,0,0,0,(float)-q));}
  arm(b,"outer_left",1,true);arm(b,"outer_right",-1,true);arm(b,"inner_left",1,false);arm(b,"inner_right",-1,false);
  PartDefinition low=a.addOrReplaceChild("lower",CubeListBuilder.create().texOffs(0,146).addBox(-8,-4,-6,16,8,12).texOffs(0,168).addBox(-6,7,-4,12,8,8).texOffs(0,188).addBox(-4,18,-3,8,6,6).texOffs(144,152).addBox(-2,26,-2,4,6,4),PartPose.offset(0,-9,0));
  for(int i=0;i<4;i++){double q=i*Math.PI/2;low.addOrReplaceChild("fin"+i,CubeListBuilder.create().texOffs(96,120).addBox(-2,-1,-3,4,15,6).texOffs(144,170).addBox(-1,13,-2,2,7,4),PartPose.offsetAndRotation((float)Math.sin(q)*8,4,(float)Math.cos(q)*7,0,(float)q,.2f));}
  return LayerDefinition.create(mesh,256,256);
 }
 private static void arm(PartDefinition b,String name,int side,boolean outer){
  PartDefinition a=b.addOrReplaceChild(name,CubeListBuilder.create().texOffs(0,204).addBox(-3,-3,-3,6,13,6).texOffs(96,150).addBox(-5,-5,-4,10,7,8).texOffs(0,228).addBox(-4,13,-3,8,10,6),PartPose.offsetAndRotation(side*(outer?17:10),outer?-7:8,outer?0:-4,0,0,side*(outer?-.25f:-.4f)));
  if(outer){
   a.addOrReplaceChild("scythe",CubeListBuilder.create().texOffs(96,174).addBox(-4,0,-3,8,18,6).texOffs(144,190).addBox(-2,16,-2,4,10,4).texOffs(192,64).addBox(-1,2,-3.3f,2,19,1),PartPose.offsetAndRotation(0,19,-3,-.55f,0,side*.3f));
  }else{
   for(int k=-1;k<=1;k++)a.addOrReplaceChild("claw"+k,CubeListBuilder.create().texOffs(144,218).addBox(-1.5f,0,-1.5f,3,7,3),PartPose.offsetAndRotation(k*3,21,-2,-.55f,0,k*.3f));
  }
 }
 private static float strike(float t,float wind,float hit,float end,float raised,float landed){return t<wind?raised*smooth(t/wind):t<hit?raised+(landed-raised)*smooth((t-wind)/(hit-wind)):landed*(1-smooth((t-hit)/(end-hit)));}
 @Override public void setupAnim(SovereignState s){
  super.setupAnim(s);float t=s.elapsed;
  assembly.y-=1.4f*Mth.sin(s.ageInTicks*.075f);lower.y+=.8f*Mth.sin(s.ageInTicks*.05f);
  halo.zRot=s.ageInTicks*(s.phase==3?.045f:.018f);
  for(int i=0;i<8;i++){crown[i].zRot+=Mth.sin(s.ageInTicks*.09f+i)*.15f;}
  shields.visible=s.phase<3;spires.visible=s.phase<2;
  iris.zRot=s.ageInTicks*.032f;
  float sway=Mth.sin(s.ageInTicks*.065f);
  outerLeft.zRot=-.35f+.08f*sway;outerRight.zRot=.35f-.08f*sway;
  innerLeft.xRot=-.28f;innerRight.xRot=-.28f;
  if(s.action==AWAKEN){assembly.y+=70*(1-smooth(t/75));body.xRot=.4f*(1-smooth(t/75));}
  else if(s.action==BEAM||s.action==PRISON){
   float fire=s.action==BEAM?64:34;float q=smooth(t/(fire-8))*(1-smooth((t-(s.action==BEAM?75:65))/18));
   outerLeft.zRot=-.35f-.95f*q;outerRight.zRot=.35f+.95f*q;innerLeft.xRot=-1.4f*q;innerRight.xRot=-1.4f*q;
   iris.xScale=iris.yScale=1+.48f*q;iris.zScale=1+.2f*q;halo.zRot+=q*.8f;body.xRot=-.06f*q;
  }else if(s.action==CLEAVE||s.action==CROSS){
   float q=s.action==CROSS&&t>=27?t-18:t;float hit=s.action==CROSS?18:22;outerRight.xRot=strike(q,hit-6,hit,hit+20,-2.1f,.9f);body.yRot=strike(q,hit-6,hit,hit+20,-.35f,.48f);outerLeft.xRot=s.action==CROSS&&t>=27?outerRight.xRot:0;
  }else if(s.action==QUake||s.action==JUDGMENT){
   int hit=s.action==QUake?24:30;outerLeft.xRot=outerRight.xRot=strike(t,hit-5,hit,hit+20,-2.4f,.9f);body.xRot=strike(t,hit-5,hit,hit+20,-.15f,.4f);
  }else if(s.action==CROWNFALL||s.action==ECLIPSE||s.action==TRANSITION){
   float q=(float)Math.sin(Math.PI*Math.min(1,t/(s.action==ECLIPSE?76:66)));outerLeft.zRot=-.4f-q;outerRight.zRot=.4f+q;innerLeft.xRot=innerRight.xRot=-1.3f*q;assembly.y-=3*q;
  }
 }
}