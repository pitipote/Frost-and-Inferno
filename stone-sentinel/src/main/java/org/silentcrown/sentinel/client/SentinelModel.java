package org.silentcrown.sentinel.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;
import org.silentcrown.sentinel.CombatClock;
public final class SentinelModel extends EntityModel<SentinelState>{
 private final ModelPart assembly,torso,head,leftArm,rightArm,leftLeg,rightLeg;
 public SentinelModel(ModelPart root){super(root);assembly=root.getChild("assembly");torso=assembly.getChild("torso");head=torso.getChild("head");leftArm=torso.getChild("left_arm");rightArm=torso.getChild("right_arm");leftLeg=assembly.getChild("left_leg");rightLeg=assembly.getChild("right_leg");}
 public static LayerDefinition geometry(){
 MeshDefinition mesh=new MeshDefinition();PartDefinition root=mesh.getRoot();
 PartDefinition a=root.addOrReplaceChild("assembly",CubeListBuilder.create(),PartPose.ZERO);
 PartDefinition t=a.addOrReplaceChild("torso",CubeListBuilder.create().texOffs(0,0).addBox(-6.5f,-11,-4.5f,13,14,9).texOffs(48,0).addBox(-5,-7,-5.5f,10,8,2).texOffs(76,0).addBox(-6,2,-4,12,4,8).texOffs(0,26).addBox(-5,-13,-3.5f,10,3,7),PartPose.offset(0,7,0));
 t.addOrReplaceChild("head",CubeListBuilder.create().texOffs(0,40).addBox(-4,-8,-4,8,8,8).texOffs(36,40).addBox(-4.5f,-7,-4.5f,9,2,2).texOffs(64,40).addBox(-4,-3,-5,2,3,2).texOffs(76,40).addBox(2,-3,-5,2,3,2).texOffs(88,40).addBox(-1,-10,-2,2,3,5),PartPose.offset(0,-11,0));
 arm(t,"left_arm",1,0,60);arm(t,"right_arm",-1,64,60);
 leg(a,"left_leg",3.6f,0,96);leg(a,"right_leg",-3.6f,64,96);
 return LayerDefinition.create(mesh,128,128);}
 private static void arm(PartDefinition t,String n,int side,int u,int v){t.addOrReplaceChild(n,CubeListBuilder.create().texOffs(u,v).addBox(-3,-3,-4,6,9,8).texOffs(u+30,v).addBox(-3.5f,6,-3.5f,7,7,7).texOffs(u,v+18).addBox(-3.5f,12,-4,7,5,8).texOffs(u+32,v+16).addBox(side>0?1:-5,-5,-3,4,3,6),PartPose.offset(side*10,-8,0));}
 private static void leg(PartDefinition p,String n,float x,int u,int v){p.addOrReplaceChild(n,CubeListBuilder.create().texOffs(u,v).addBox(-3,0,-3.5f,6,8,7).texOffs(u+28,v).addBox(-2.5f,8,-3,5,5,6).texOffs(u,v+17).addBox(-3,11,-5,6,3,9),PartPose.offset(x,10,0));}
 @Override public void setupAnim(SentinelState s){
 super.setupAnim(s);
 float phase=s.walkAnimationPos*.75f,amount=Math.min(1,s.walkAnimationSpeed);
 head.xRot=s.xRot*Mth.DEG_TO_RAD*.55f;head.yRot=s.yRot*Mth.DEG_TO_RAD*.55f;
 if(s.action==CombatClock.IDLE){leftLeg.xRot=Mth.cos(phase)*.55f*amount;rightLeg.xRot=-leftLeg.xRot;leftArm.xRot=-leftLeg.xRot*.65f;rightArm.xRot=-rightLeg.xRot*.65f;torso.zRot=Mth.sin(phase)*.035f*amount;torso.y=-.3f*Mth.sin(s.ageInTicks*.075f)+7;}
 else if(s.action==CombatClock.EMERGE){float p=CombatClock.smooth(s.elapsed/40f);assembly.y=38*(1-p);torso.xRot=.32f*(1-p);leftArm.xRot=-.75f*(1-p);rightArm.xRot=leftArm.xRot;leftArm.zRot=-.35f*(1-p);rightArm.zRot=.35f*(1-p);head.xRot=.28f*(1-p);}
 else if(s.action==CombatClock.SWIPE){float t=s.elapsed;float pose=t<10?-1.7f*CombatClock.smooth(t/10):t<13?-1.7f+2.35f*CombatClock.smooth((t-10)/3):.65f*(1-CombatClock.smooth((t-13)/11));rightArm.xRot=pose;torso.yRot=-.32f*(float)Math.sin(Math.PI*Math.min(1,t/24));}
 else if(s.action==CombatClock.SLAM){float t=s.elapsed;float pose=t<20?-2.55f*CombatClock.smooth(t/20):t<25?-2.55f+3.1f*CombatClock.smooth((t-20)/5):.55f*(1-CombatClock.smooth((t-25)/17));leftArm.xRot=pose;rightArm.xRot=pose;torso.xRot=t<25?.45f*CombatClock.smooth((t-20)/5):.45f*(1-CombatClock.smooth((t-25)/17));}
 }
}