package org.silentcrown.oracle;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.core.particles.ParticleTypes;
import static org.silentcrown.oracle.GazeRules.*;
/** Bounded, ordinary game debuffs and world-space spell particles. */
public final class DreamEffects{
 public static void register(){ServerTickEvents.END_LEVEL_TICK.register(level->{
  for(var p:level.players()){
   if(!p.isAlive()||p.isCreative()||p.isSpectator())continue;
   var dream=p.getEffect(OracleMod.DREAMBOUND);
   if(dream==null)continue;
   int age=Math.max(0,BURST_TICKS-dream.getDuration()),form=manifestation(dream.getAmplifier());
   boolean trapped=restrained(age);
   if(p.tickCount%5==0){
    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,9,trapped?6:1,false,false,true));
    if(trapped){
     p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,9,4,false,false,true));
     p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,9,2,false,false,true));
    }
   }
   if(p.tickCount%15==0)p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,40,0,false,false,false));
   if(p.tickCount%8!=0)continue;
   if(form==1){
    for(int k=0;k<3;k++){
     double a=k*Math.PI*2/3+p.tickCount*.008;
     double x=p.getX()+Math.cos(a)*3.2,z=p.getZ()+Math.sin(a)*3.2,y=p.getY()+.8;
     level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,4,.16,.28,.16,.008);
     level.sendParticles(ParticleTypes.END_ROD,x+.17,y+.52,z,1,0,0,0,0);
     level.sendParticles(ParticleTypes.END_ROD,x-.17,y+.52,z,1,0,0,0,0);
    }
   }else if(form==2){
    level.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.35,p.getZ(),9,2.4,.22,2.4,.009);
    level.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1.3,p.getZ(),6,2.1,.8,2.1,.006);
   }else{
    for(int i=0;i<8;i++){double a=i*Math.PI/4+p.tickCount*.025;level.sendParticles(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*.75,p.getY()+.3+i*.12,p.getZ()+Math.sin(a)*.75,1,0,0,0,0);}
   }
  }
 });}
}