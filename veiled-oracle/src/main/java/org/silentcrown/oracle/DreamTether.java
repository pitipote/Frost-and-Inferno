package org.silentcrown.oracle;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import static org.silentcrown.oracle.GazeRules.*;
/** Server-only encounter curse. No input, mouse, camera or settings modifications. */
public final class DreamTether {
 private record Link(OracleEntity source,int started){}
 private static final Map<UUID,Link> links=new HashMap<>();
 private static final Map<UUID,Integer> grace=new HashMap<>();
 public static void register(){ServerTickEvents.END_LEVEL_TICK.register(DreamTether::tick);}
 public static boolean bound(Player p){return links.containsKey(p.getUUID());}
 public static boolean recovering(Player p){return grace.getOrDefault(p.getUUID(),-1)>p.tickCount;}
 public static void bind(ServerPlayer p,OracleEntity source){
  if(bound(p)||recovering(p)||p.isCreative()||p.isSpectator())return;
  links.put(p.getUUID(),new Link(source,p.tickCount));
  p.addEffect(new MobEffectInstance(OracleMod.DREAMBOUND,DREAM_TICKS,0,false,false,true));
  p.sendOverlayMessage(Component.literal("DREAMBOUND — defeat the wraith to break the tether"));
 }
 private static void end(ServerPlayer p,String reason){
  links.remove(p.getUUID());grace.put(p.getUUID(),p.tickCount+120);
  p.removeEffect(OracleMod.DREAMBOUND);p.removeEffect(OracleMod.DAZED);
  if(p.isAlive())p.playSound(OracleSounds.RELEASE,.8f,1f);
  p.sendOverlayMessage(Component.literal(reason));
 }
 private static void tick(ServerLevel level){
  for(ServerPlayer p:level.players()){
   Link link=links.get(p.getUUID());
   if(link==null){if(grace.getOrDefault(p.getUUID(),-1)<=p.tickCount)grace.remove(p.getUUID());continue;}
   OracleEntity source=link.source();int age=p.tickCount-link.started();
   if(!p.isAlive()||p.isCreative()||p.isSpectator()||age<0||release(source.isAlive()&&!source.isRemoved(),source.level()==level,p.distanceTo(source),age)){
    end(p,"The spectral tether breaks.");continue;
   }
   if(!p.hasEffect(OracleMod.DREAMBOUND)){end(p,"The curse is dispelled.");continue;}
   if(p.tickCount%10==0){
    p.addEffect(new MobEffectInstance(OracleMod.DREAMBOUND,DREAM_TICKS,0,false,false,true));
    // Short, expiring debuffs do not leave persistent attribute changes.
    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,14,restrained(age)?5:1,false,false,true));
    if(restrained(age))p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,14,4,false,false,true));
   }
   if(age%CYCLE==0){source.playSound(OracleSounds.TETHER,.9f,1f);p.sendOverlayMessage(Component.literal("Spectral restraint — brace for the pull"));}
   if(age%CYCLE==RESTRAIN){source.playSound(OracleSounds.OPENING,.85f,1f);p.sendOverlayMessage(Component.literal("The tether weakens — attack now!"));}
   if(pull(age)&&p.hasLineOfSight(source)){
    Vec3 d=source.position().subtract(p.position());double flat=Math.hypot(d.x,d.z);
    if(flat>2.8){Vec3 v=p.getDeltaMovement();p.setDeltaMovement(d.x/flat*.52,Math.max(-.1,Math.min(.16,v.y)),d.z/flat*.52);p.connection.send(new ClientboundSetEntityMotionPacket(p));}
   }
   if(age%6==0&&p.hasLineOfSight(source)){
    Vec3 from=source.getEyePosition(),to=p.position().add(0,1,0);
    for(int k=1;k<12;k++){Vec3 v=from.lerp(to,k/12.0);level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,v.x,v.y,v.z,1,0,0,0,0);}
   }
  }
  if(level.getGameTime()%100==0){links.entrySet().removeIf(e->e.getValue().source().level()==level&&level.players().stream().noneMatch(p->p.getUUID().equals(e.getKey())));if(grace.size()>512)grace.clear();}
 }
}