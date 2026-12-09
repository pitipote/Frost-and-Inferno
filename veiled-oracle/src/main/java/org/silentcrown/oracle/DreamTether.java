package org.silentcrown.oracle;
import java.util.*;
import java.nio.file.Path;
import java.io.IOException;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.item.Items;
import net.minecraft.stats.Stats;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import static org.silentcrown.oracle.GazeRules.*;
/** Persistent fictional curse; only bounded gameplay debuffs are reapplied. */
public final class DreamTether {
 private static MarkStore store=new MarkStore();
 private static Path file;
 private record Pulse(int start,int next){}
 private record Possession(int start,int next){}
 private static final Map<UUID,Possession> possessions=new HashMap<>();
 private static final Map<UUID,Integer> episodes=new HashMap<>();
 private static final Map<UUID,Pulse> pulses=new HashMap<>();
 private static final Map<UUID,Integer> grace=new HashMap<>();
 private static final Set<UUID> released=new HashSet<>();
 private static boolean dirty;
 public static void register(){
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   store=new MarkStore();pulses.clear();possessions.clear();episodes.clear();grace.clear();released.clear();dirty=false;
   file=server.getWorldPath(LevelResource.ROOT).resolve("data/dream_wraith_marks.properties");
   try{store.load(file);}catch(IOException e){System.err.println("[Dream Wraith] Cannot load marks: "+e);}
  });
  ServerLifecycleEvents.SERVER_STOPPING.register(server->{save();pulses.clear();possessions.clear();episodes.clear();grace.clear();released.clear();file=null;});
  ServerTickEvents.END_LEVEL_TICK.register(DreamTether::tick);
 }
 private static void save(){if(file==null||!dirty)return;try{store.save(file);dirty=false;}catch(IOException e){System.err.println("[Dream Wraith] Cannot save marks: "+e);}}
 private static int apples(ServerPlayer p){return p.getStats().getValue(Stats.ITEM_USED.get(Items.GOLDEN_APPLE));}
 private static int enchanted(ServerPlayer p){return p.getStats().getValue(Stats.ITEM_USED.get(Items.ENCHANTED_GOLDEN_APPLE));}
 public static boolean bound(Player p){return store.contains(p.getUUID());}
 public static boolean recovering(Player p){return grace.getOrDefault(p.getUUID(),-1)>p.tickCount;}
 private static int delay(ServerPlayer p){return MIN_DELAY+p.getRandom().nextInt(MAX_DELAY-MIN_DELAY+1);}
 public static void bind(ServerPlayer p,OracleEntity source){
  if(bound(p)||recovering(p)||p.isCreative()||p.isSpectator())return;
  source.setPersistenceRequired();
  store.put(p.getUUID(),new MarkStore.Mark(source.getUUID(),apples(p),enchanted(p)));
  dirty=true;save();begin(p);
  p.sendOverlayMessage(Component.literal("WRAITH MARK — defeat the original wraith or eat a golden apple"));
 }
 public static void sourceDied(ServerLevel level,UUID source){
  Set<UUID> ids=store.removeSource(source);
  if(ids.isEmpty())return;
  released.addAll(ids);dirty=true;save();
  for(ServerPlayer p:level.players())if(ids.contains(p.getUUID()))clear(p,"The original wraith is defeated.");
 }
 private static void begin(ServerPlayer p){
  pulses.put(p.getUUID(),new Pulse(p.tickCount,p.tickCount+BURST_TICKS+delay(p)));
  int form=manifestation(episodes.merge(p.getUUID(),1,Integer::sum)-1);
  p.addEffect(new MobEffectInstance(OracleMod.DREAMBOUND,BURST_TICKS,form,false,false,true));
  p.playSound(OracleSounds.CURSE,.9f,1f);
  p.sendOverlayMessage(Component.literal(switch(form){case 1->"Dreambound — phantom echoes";case 2->"Dreambound — spectral mist";default->"Dreambound — spectral restraint";}));
 }
 private static void clear(ServerPlayer p,String reason){
  UUID id=p.getUUID();pulses.remove(id);possessions.remove(id);episodes.remove(id);released.remove(id);grace.put(id,p.tickCount+120);
  p.removeEffect(OracleMod.MARKED);p.removeEffect(OracleMod.DREAMBOUND);p.removeEffect(OracleMod.DAZED);
  if(p.isAlive())p.playSound(OracleSounds.RELEASE,.8f,1f);
  p.sendOverlayMessage(Component.literal(reason));
 }
 private static void localPossession(ServerLevel level,ServerPlayer p,UUID sourceId){
  UUID id=p.getUUID();int now=p.tickCount;
  Possession state=possessions.get(id);
  if(state==null||now<state.start()){state=new Possession(now-POSSESSION_TICKS,now+80);possessions.put(id,state);}
  boolean active=now-state.start()<POSSESSION_TICKS;
  if(!active&&now<state.next())return;
  var nearby=level.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(7),e->e.getUUID().equals(sourceId)&&e.isAlive()&&possessionRange(p.distanceTo(e),p.hasLineOfSight(e)));
  if(nearby.isEmpty()){
   if(active)possessions.put(id,new Possession(now-POSSESSION_TICKS,state.next()));
   return;
  }
  OracleEntity source=nearby.getFirst();
  if(!active){
   state=new Possession(now,now+POSSESSION_TICKS+POSSESSION_COOLDOWN);possessions.put(id,state);
   p.playSound(OracleSounds.TETHER,.9f,1f);
   p.sendOverlayMessage(Component.literal("Spectral possession — break the tether"));
  }
  int age=now-state.start();
  if(age>=12&&age%5==0){
   p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,9,5,false,false,true));
   p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,9,3,false,false,true));
  }
  if(possessionPull(age)&&p.onGround()){
   Vec3 delta=source.position().subtract(p.position());double flat=Math.hypot(delta.x,delta.z);
   if(flat>2.2){
    Vec3 step=new Vec3(delta.x/flat*.24,0,delta.z/flat*.24);
    // Do not pull into collision or over a ledge; ordinary game physics still apply.
    var box=p.getBoundingBox().move(step.scale(2));
    if(level.noCollision(p,box)&&!level.noCollision(p,box.move(0,-.55,0))){
     Vec3 v=p.getDeltaMovement();p.setDeltaMovement(step.x,v.y,step.z);p.connection.send(new ClientboundSetEntityMotionPacket(p));
    }
   }
  }
  if(age%6==0){
   Vec3 from=source.getEyePosition(),to=p.position().add(0,1,0);
   for(int k=1;k<10;k++){Vec3 v=from.lerp(to,k/10.0);level.sendParticles(ParticleTypes.END_ROD,v.x,v.y,v.z,1,0,0,0,0);}
  }
 }
 private static void tick(ServerLevel level){
  for(ServerPlayer p:level.players()){
   UUID id=p.getUUID();var mark=store.get(id);
   if(mark==null){
    if(released.contains(id)||p.hasEffect(OracleMod.MARKED))clear(p,"The spectral mark has been broken.");
    if(grace.getOrDefault(id,-1)<=p.tickCount)grace.remove(id);continue;
   }
   if(apples(p)>mark.apple()||enchanted(p)>mark.enchanted()){
    store.remove(id);dirty=true;save();clear(p,"The golden apple destroys the wraith mark.");continue;
   }
   if(!p.isAlive()||p.isCreative()||p.isSpectator()){pulses.remove(id);possessions.remove(id);continue;}
   if(p.tickCount%40==0||!p.hasEffect(OracleMod.MARKED))p.addEffect(new MobEffectInstance(OracleMod.MARKED,100,0,false,false,true));
   Pulse pulse=pulses.get(id);
   if(pulse==null||p.tickCount<pulse.start()){
    pulse=new Pulse(p.tickCount-BURST_TICKS,p.tickCount+delay(p));pulses.put(id,pulse);
   }
   if(p.tickCount>=pulse.next()){begin(p);pulse=pulses.get(id);}
   localPossession(level,p,mark.source());
   int age=p.tickCount-pulse.start();
   if(age>=BURST_TICKS)continue;
   // Milk interrupts the current episode but does not erase the world-saved mark.
   if(!p.hasEffect(OracleMod.DREAMBOUND)){pulses.put(id,new Pulse(p.tickCount-BURST_TICKS,p.tickCount+delay(p)));continue;}
   if(age%CYCLE==0){p.playSound(OracleSounds.TETHER,.7f,1f);p.sendOverlayMessage(Component.literal("Spectral restraint"));}
   if(age%CYCLE==RESTRAIN){p.playSound(OracleSounds.OPENING,.7f,1f);p.sendOverlayMessage(Component.literal("The tether weakens — move or attack"));}
   // Local-only pull; remote relapses never move players across the world.
   if(pull(age)||age%6==0){
    var nearby=level.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(20),e->e.getUUID().equals(mark.source())&&e.isAlive()&&p.hasLineOfSight(e));
    if(!nearby.isEmpty()){
     OracleEntity source=nearby.getFirst();
     if(pull(age)){Vec3 d=source.position().subtract(p.position());double flat=Math.hypot(d.x,d.z);
      if(flat>2.8){Vec3 v=p.getDeltaMovement();p.setDeltaMovement(d.x/flat*.52,Math.max(-.1,Math.min(.16,v.y)),d.z/flat*.52);p.connection.send(new ClientboundSetEntityMotionPacket(p));}}
     if(age%6==0){Vec3 from=source.getEyePosition(),to=p.position().add(0,1,0);for(int k=1;k<12;k++){Vec3 v=from.lerp(to,k/12.0);level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,v.x,v.y,v.z,1,0,0,0,0);}}
    }
   }
  }
  if(level.getGameTime()%100==0){save();if(grace.size()>512)grace.clear();}
 }
}