package org.silentcrown.arena.client;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import java.util.*;
import static org.silentcrown.arena.Combat.*;
public final class ChampionModel extends EntityModel<ChampionState>{
 private final Map<String,ModelPart> bones=new HashMap<>();
 public ChampionModel(ModelPart root){super(root);GeneratedRig.bind(root,bones);}
 public static LayerDefinition geometry(){return GeneratedRig.geometry();}
 private ModelPart b(String n){return bones.get(n);}
 @Override public void setupAnim(ChampionState s){
  super.setupAnim(s);GeneratedRig.visibility(bones,Math.max(1,s.phase));
  float gait=s.walkAnimationPos*.75f,amount=Math.min(1,s.walkAnimationSpeed)*.65f;
  if(s.action==IDLE||s.action==CHARGE){
   float step=Mth.cos(gait)*amount;
   b("thigh_l").xRot+=step;b("thigh_r").xRot-=step;
   b("shin_l").xRot+=Math.max(0,-step)*.85f;b("shin_r").xRot+=Math.max(0,step)*.85f;
   b("upper_r").xRot-=step*.25f;b("upper_l").xRot+=step*.25f;
   b("pelvis").y-=Math.abs(step)*1.25f;
  }
  b("head").yRot+=s.yRot*Mth.DEG_TO_RAD*.45f;b("head").xRot+=s.xRot*Mth.DEG_TO_RAD*.3f;
  b("cape_top").xRot+=.05f*Mth.sin(s.ageInTicks*.08f)+amount*.3f;
  b("cape_mid").xRot+=.06f*Mth.sin(s.ageInTicks*.08f-.5f)+amount*.2f;
  b("cape_tip").xRot+=.07f*Mth.sin(s.ageInTicks*.08f-1);
  GeneratedRig.animate(bones,s.action,s.elapsed);
 }
}