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
   var liberation=p.getEffect(OracleMod.LIBERATED);
   if(liberation!=null&&p.tickCount%5==0){
    double rad=.25+(36-liberation.getDuration())*.085;
    for(int k=0;k<10;k++){double a=k*Math.PI/5;level.sendParticles(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*rad,p.getY()+.25+rad*.35,p.getZ()+Math.sin(a)*rad,1,0,0,0,0);}
   }
   // Explicit command-only diagnostic: amplifier 1, three seconds, no permanent mark.
   var test=p.getEffect(OracleMod.POSSESSED);
   if(test!=null&&test.getAmplifier()==1&&!RemotePuppet.running(p)){
    int remaining=Math.min(POSSESSION_TICKS,test.getDuration());
    int age=POSSESSION_TICKS-remaining;
    OracleEntity nearest=null;double best=POSSESSION_RADIUS*POSSESSION_RADIUS;
    for(OracleEntity e:level.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(POSSESSION_RADIUS),e->e.isAlive()&&possessionRange(p.distanceTo(e),p.hasLineOfSight(e)))){
     double d=p.distanceToSqr(e);if(d<best){best=d;nearest=e;}
    }
    if(nearest!=null)PuppetController.act(level,p,nearest,age,1,true);
    else if(age==12)p.sendSystemMessage(net.minecraft.network.chat.Component.literal("[Possession test] No visible Wraith within 24 blocks"));
   }
   var dream=p.getEffect(OracleMod.DREAMBOUND);
   if(dream!=null){
    int variant=manifestation(dream.getAmplifier());
    if(p.tickCount%10==0){
     if(variant==3)p.addEffect(new MobEffectInstance(OracleMod.RUNIC_SNARE,16,0,false,false,true));
     if(variant==4)p.addEffect(new MobEffectInstance(OracleMod.ECHO_VEIL,16,0,false,false,true));
    }
   }
   if(p.hasEffect(OracleMod.RUNIC_SNARE)){
    // Readable, stationary ground sigil; no screen pattern or input manipulation.
    if(p.tickCount%10==0){
     p.addEffect(new MobEffectInstance(MobEffects.GLOWING,15,0,false,false,false));
     for(int k=0;k<12;k++){
      double a=k*Math.PI/6;double rad=k%3==0?1.65:1.35;
      level.sendParticles(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*rad,p.getY()+.12,p.getZ()+Math.sin(a)*rad,1,0,0,0,0);
     }
    }
   }
   if(p.hasEffect(OracleMod.ECHO_VEIL)&&p.tickCount%10==0){
    p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,15,1,false,false,true));
    // Two sparse, world-space spectral remnants; no extra attacking entities.
    for(int k=0;k<2;k++){
     double x=p.getX()+(k==0?-1.8:1.8),z=p.getZ()+1.4;
     level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,p.getY()+.6,z,3,.12,.32,.12,.004);
     level.sendParticles(ParticleTypes.END_ROD,x-.14,p.getY()+1.35,z,1,0,0,0,0);
     level.sendParticles(ParticleTypes.END_ROD,x+.14,p.getY()+1.35,z,1,0,0,0,0);
    }
   }
   if(dream==null)continue;
   int age=Math.max(0,BURST_TICKS-dream.getDuration()),form=manifestation(dream.getAmplifier());
   int pressure=DreamTether.pressure(p);boolean trapped=pressure>0?DreamTether.restraint(p):restrained(age);
   if(p.tickCount%5==0&&!RemotePuppet.running(p)){
    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,9,stackedSlow(pressure,trapped),false,false,true));
    if(trapped){
     p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,9,Math.min(5,3+Math.max(1,pressure)),false,false,true));
     p.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE,9,Math.min(3,1+Math.max(1,pressure)),false,false,true));
    }
   }
   if(p.tickCount%15==0)p.addEffect(new MobEffectInstance(MobEffects.DARKNESS,40,0,false,false,false));
   if(p.tickCount%14!=0)continue;
   if(form==1){
    for(int k=0;k<3;k++){
     double a=k*Math.PI*2/3+p.tickCount*.008;
     double x=p.getX()+Math.cos(a)*3.2,z=p.getZ()+Math.sin(a)*3.2,y=p.getY()+.8;
     level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,x,y,z,2,.12,.22,.12,.004);
     level.sendParticles(ParticleTypes.END_ROD,x+.17,y+.52,z,1,0,0,0,0);
     level.sendParticles(ParticleTypes.END_ROD,x-.17,y+.52,z,1,0,0,0,0);
    }
   }else if(form==2){
    level.sendParticles(ParticleTypes.CLOUD,p.getX(),p.getY()+.35,p.getZ(),4,2.4,.22,2.4,.005);
    level.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1.3,p.getZ(),3,2.1,.8,2.1,.003);
   }else if(form==0){
    for(int i=0;i<5;i++){double a=i*Math.PI*2/5+p.tickCount*.025;level.sendParticles(ParticleTypes.END_ROD,p.getX()+Math.cos(a)*.75,p.getY()+.3+i*.12,p.getZ()+Math.sin(a)*.75,1,0,0,0,0);}
   }
  }
 });}
}