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
/** Independent source clocks, aggregate bounded character effects, no input changes. */
public final class DreamTether {
 private static MarkStore store=new MarkStore();
 private static Path file;
 private static boolean dirty;
 private static final Map<UUID,Session> sessions=new HashMap<>();
 private static final Map<UUID,Integer> grace=new HashMap<>();
 private static final Set<UUID> released=new HashSet<>();
 private static final class Clock{
  int start,next,possessStart,possessNext,episode;
  Clock(int now,int delay){start=now-BURST_TICKS;next=now+delay;possessStart=now-POSSESSION_TICKS;possessNext=now+20;}
 }
 private static final class Session{
  final Map<UUID,Clock> clocks=new HashMap<>();
  int lastTick=-1,active,possessing,form,windowStart;
  boolean rendered;
  OracleEntity puppetSource;
  int puppetAge;
  int nextLocal;
  UUID localSource;
 }
 public static void register(){
  ServerLifecycleEvents.SERVER_STARTED.register(server->{
   store=new MarkStore();sessions.clear();grace.clear();released.clear();dirty=false;
   file=server.getWorldPath(LevelResource.ROOT).resolve("data/dream_wraith_marks.properties");
   try{store.load(file);}catch(IOException e){System.err.println("[Dream Wraith] Cannot load marks: "+e);}
  });
  ServerLifecycleEvents.SERVER_STOPPING.register(server->{save();sessions.clear();grace.clear();released.clear();file=null;});
  ServerTickEvents.END_LEVEL_TICK.register(DreamTether::tick);
 }
 private static void save(){if(file==null||!dirty)return;try{store.save(file);dirty=false;}catch(IOException e){System.err.println("[Dream Wraith] Cannot save marks: "+e);}}
 private static int apples(ServerPlayer p){return p.getStats().getValue(Stats.ITEM_USED.get(Items.GOLDEN_APPLE));}
 private static int enchanted(ServerPlayer p){return p.getStats().getValue(Stats.ITEM_USED.get(Items.ENCHANTED_GOLDEN_APPLE));}
 public static boolean bound(Player p){return store.contains(p.getUUID());}
 public static boolean bound(Player p,UUID source){return store.contains(p.getUUID(),source);}
 public static boolean recovering(Player p){return grace.getOrDefault(p.getUUID(),-1)>p.tickCount;}
 private static int delay(ServerPlayer p){return MIN_DELAY+p.getRandom().nextInt(MAX_DELAY-MIN_DELAY+1);}
 private static Session session(ServerPlayer p){
  UUID id=p.getUUID();Session s=sessions.computeIfAbsent(id,k->new Session());
  if(s.lastTick>p.tickCount){s=new Session();sessions.put(id,s);}
  s.lastTick=p.tickCount;return s;
 }
 private static void begin(ServerPlayer p,UUID source,Clock c){
  c.start=p.tickCount;c.next=c.start+BURST_TICKS+delay(p);c.episode++;RemotePuppet.start(p,source);
 }
 public static void bind(ServerPlayer p,OracleEntity source){
  if(bound(p,source.getUUID())||recovering(p)||p.isCreative()||p.isSpectator())return;
  if(!store.put(p.getUUID(),new MarkStore.Mark(source.getUUID(),apples(p),enchanted(p))))return;
  source.setPersistenceRequired();dirty=true;save();
  Session s=session(p);Clock c=new Clock(p.tickCount,delay(p));s.clocks.put(source.getUUID(),c);begin(p,source.getUUID(),c);
  p.playSound(OracleSounds.CURSE,.9f,1f);
  p.sendOverlayMessage(Component.literal("Wraith marks: "+store.get(p.getUUID()).size()+" — golden apple breaks all marks"));
 }
 public static void sourceDied(ServerLevel level,UUID source){
  Set<UUID> ids=store.removeSource(source);if(ids.isEmpty())return;
  for(UUID id:ids){Session s=sessions.get(id);if(s!=null)s.clocks.remove(source);}
  released.addAll(ids);dirty=true;save();
 }
 private static void releaseVisual(ServerLevel level,ServerPlayer p,boolean all){
  if(!p.isAlive())return;
  p.addEffect(new MobEffectInstance(OracleMod.LIBERATED,36,all?1:0,false,false,false));
  p.playSound(OracleSounds.RELEASE,.8f,1f);
  p.sendOverlayMessage(Component.literal(all?"The curse is broken.":"One tether breaks — "+store.get(p.getUUID()).size()+" remain"));
 }
 private static void clear(ServerLevel level,ServerPlayer p){
  UUID id=p.getUUID();sessions.remove(id);released.remove(id);grace.put(id,p.tickCount+120);
  p.removeEffect(OracleMod.MARKED);p.removeEffect(OracleMod.DREAMBOUND);p.removeEffect(OracleMod.DAZED);p.removeEffect(OracleMod.POSSESSED);p.removeEffect(OracleMod.RUNIC_SNARE);p.removeEffect(OracleMod.ECHO_VEIL);
  RemotePuppet.end(p,false);
  releaseVisual(level,p,true);
 }
 private static Vec3 localPossession(ServerLevel level,ServerPlayer p,UUID sourceId,Clock c,Session s){
  int now=p.tickCount;boolean active=now-c.possessStart>=0&&now-c.possessStart<POSSESSION_TICKS&&sourceId.equals(s.localSource);
  if(!active&&(now<c.possessNext||now<s.nextLocal))return Vec3.ZERO;
  var nearby=level.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(POSSESSION_RADIUS),e->e.getUUID().equals(sourceId)&&e.isAlive()&&possessionRange(p.distanceTo(e),p.hasLineOfSight(e)));
  if(nearby.isEmpty()){if(active){c.possessStart=now-POSSESSION_TICKS;s.localSource=null;p.removeEffect(OracleMod.POSSESSED);}return Vec3.ZERO;}
  OracleEntity source=nearby.getFirst();
  if(!active){c.possessStart=now;c.possessNext=now+POSSESSION_TICKS+POSSESSION_COOLDOWN;s.nextLocal=now+POSSESSION_TICKS+GLOBAL_RECOVERY;s.localSource=sourceId;p.playSound(OracleSounds.TETHER,.6f,1f);p.sendOverlayMessage(Component.literal("Spectral possession — break line of sight"));}
  int age=now-c.possessStart;
  if(age%10==0){Vec3 from=source.getEyePosition(),to=p.position().add(0,1,0);for(int k=1;k<6;k++){Vec3 v=from.lerp(to,k/6.0);level.sendParticles(ParticleTypes.END_ROD,v.x,v.y,v.z,1,0,0,0,0);}}
  if(!puppetWindow(age))return Vec3.ZERO;
  s.possessing++;
  if(s.puppetSource==null||p.distanceToSqr(source)<p.distanceToSqr(s.puppetSource)){s.puppetSource=source;s.puppetAge=age;}
  if(!possessionPull(age)||!p.onGround())return Vec3.ZERO;
  Vec3 delta=source.position().subtract(p.position());double flat=Math.hypot(delta.x,delta.z);
  return flat>2.2?new Vec3(delta.x/flat*.32,0,delta.z/flat*.32):Vec3.ZERO;
 }
 private static void push(ServerLevel level,ServerPlayer p,Vec3 v){
  double length=v.length();if(length<.01)return;
  Vec3 step=v.scale(Math.min(length,.48)/length);
  var box=p.getBoundingBox().move(step.scale(2));
  if(level.noCollision(p,box)&&!level.noCollision(p,box.move(0,-.55,0))){
   p.setDeltaMovement(step.x,p.getDeltaMovement().y,step.z);p.connection.send(new ClientboundSetEntityMotionPacket(p));
  }
 }
 public static int pressure(ServerPlayer p){Session s=sessions.get(p.getUUID());return s==null?0:s.active+s.possessing;}
 public static boolean restraint(ServerPlayer p){Session s=sessions.get(p.getUUID());return s!=null&&s.active+s.possessing>0&&stackedRestraint(p.tickCount-s.windowStart,s.active+s.possessing);}
 private static void sync(ServerPlayer p,net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect,int ticks,int amp){
  var old=p.getEffect(effect);
  if(old!=null&&old.getAmplifier()!=amp){p.removeEffect(effect);old=null;}
  if(old==null||old.getDuration()<ticks-5)p.addEffect(new MobEffectInstance(effect,ticks,amp,false,false,true));
 }
 private static void tick(ServerLevel level){
  for(ServerPlayer p:level.players()){
   UUID id=p.getUUID();var marks=store.get(id);
   if(marks.isEmpty()){
    if(released.contains(id)||p.hasEffect(OracleMod.MARKED))clear(level,p);
    if(grace.getOrDefault(id,-1)<=p.tickCount)grace.remove(id);continue;
   }
   if(marks.stream().anyMatch(m->apples(p)>m.apple()||enchanted(p)>m.enchanted())){
    store.remove(id);dirty=true;save();clear(level,p);continue;
   }
   if(!p.isAlive()||p.isCreative()||p.isSpectator()){sessions.remove(id);p.removeEffect(OracleMod.POSSESSED);continue;}
   if(released.remove(id))releaseVisual(level,p,false);
   sync(p,OracleMod.MARKED,100,Math.min(254,marks.size()-1));
   Session s=session(p);int now=p.tickCount;
   boolean milk=s.rendered&&!p.hasEffect(OracleMod.DREAMBOUND);
   int prev=s.active+s.possessing;s.active=0;s.possessing=0;s.puppetSource=null;Vec3 pull=Vec3.ZERO;
   Set<UUID> live=new HashSet<>();
   int longest=0;
   for(var mark:marks){
    UUID source=mark.source();live.add(source);
    Clock c=s.clocks.computeIfAbsent(source,k->new Clock(now,delay(p)));
    if(milk&&now-c.start<BURST_TICKS){c.start=now-BURST_TICKS;c.next=now+delay(p);}
    if(now>=c.next&&RemotePuppet.ready(p)){begin(p,source,c);p.playSound(OracleSounds.CURSE,.5f,1f);}
    int age=now-c.start;
    if(age>=0&&age<BURST_TICKS){s.active++;int left=BURST_TICKS-age;if(left>longest){longest=left;s.form=manifestation(c.episode-1);}}
    // RemotePuppet is the sole controller for natural possession.
   }
   s.clocks.keySet().retainAll(live);
   int pressure=s.active+s.possessing;
   // The local action clock is independent of the remote dream cycle.
   if(s.puppetSource!=null){
    var effect=p.getEffect(OracleMod.POSSESSED);
    if(!RemotePuppet.running(p)&&(effect==null||effect.getAmplifier()==0)){
     sync(p,OracleMod.POSSESSED,12,0);
     PuppetController.act(level,p,s.puppetSource,s.puppetAge,pressure,false);
    }
   }else if(p.hasEffect(OracleMod.POSSESSED)&&p.getEffect(OracleMod.POSSESSED).getAmplifier()==0)p.removeEffect(OracleMod.POSSESSED);
   if(prev==0&&pressure>0)s.windowStart=now;
   if(RemotePuppet.running(p)){sync(p,OracleMod.DREAMBOUND,Math.max(12,longest),s.form);s.rendered=true;}
   else if(pressure>0){
    // A common recovery window prevents overlapping sources from removing every opportunity to act.
    // Character movement is handled once by the local controller above.
    sync(p,OracleMod.DREAMBOUND,Math.max(12,longest),s.form);s.rendered=true;
   }else if(s.rendered){p.removeEffect(OracleMod.DREAMBOUND);s.rendered=false;}
  }
  if(level.getGameTime()%100==0){save();if(grace.size()>512)grace.clear();}
 }
}