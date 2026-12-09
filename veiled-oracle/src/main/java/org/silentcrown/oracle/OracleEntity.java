package org.silentcrown.oracle;
import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import static org.silentcrown.oracle.GazeRules.*;
public final class OracleEntity extends Monster {
 private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(OracleEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> TIME=SynchedEntityData.defineId(OracleEntity.class,EntityDataSerializers.INT);
 private int cooldown=30,last=IDLE;
 private int orbit=1,attackCount,wardCooldown;
 private UUID wardTarget;
 private int wardTicks;
 private Vec3 rayStart=Vec3.ZERO,rayDirection=Vec3.ZERO,sealCenter=Vec3.ZERO,dashDirection=Vec3.ZERO;
 private Vec3 idleAnchor,lastClear;
 private boolean wasPhasing;
 private final Map<UUID,Integer> exposure=new HashMap<>();
 private final Set<UUID> hit=new HashSet<>();
 private double ox,oy,oz;
 private static final EntityDataAccessor<Integer> INTENSITY=SynchedEntityData.defineId(OracleEntity.class,EntityDataSerializers.INT);
 @Override public void die(DamageSource source){if(level() instanceof ServerLevel s)DreamTether.sourceDied(s,getUUID());super.die(source);}
 public int intensity(){return entityData.get(INTENSITY);}
 public OracleEntity(EntityType<? extends OracleEntity> type,Level world){super(type,world);xpReward=18;setNoGravity(true);noPhysics=true;}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,56).add(Attributes.ARMOR,3).add(Attributes.MOVEMENT_SPEED,.24).add(Attributes.ATTACK_DAMAGE,7).add(Attributes.FOLLOW_RANGE,AGGRO_RADIUS).add(Attributes.KNOCKBACK_RESISTANCE,.4);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,IDLE);b.define(TIME,0);b.define(INTENSITY,0);}
 public int action(){return entityData.get(ACTION);}
 public int elapsed(){return entityData.get(TIME);}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(TIME,0);hit.clear();ox=getX();oy=getY();oz=getZ();rayStart=getEyePosition();rayDirection=Vec3.ZERO;dashDirection=Vec3.ZERO;sealCenter=position();}
 @Override protected void registerGoals(){goalSelector.addGoal(7,new RandomLookAroundGoal(this));targetSelector.addGoal(1,new HurtByTargetGoal(this));}
 private List<Player> players(ServerLevel s,double radius){return s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(radius),p->p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.distanceToSqr(this)<=radius*radius);}
 private void msg(Player p,String text){p.sendOverlayMessage(Component.literal(text));}
 private void announce(ServerLevel s,String text){for(Player p:players(s,LOCK_RADIUS))msg(p,text);}
 @Override public void tick(){
  noPhysics=true;setNoGravity(true);
  super.tick();
  if(!(level() instanceof ServerLevel s)||!isAlive())return;
  if(cooldown>0)cooldown--;if(wardCooldown>0)wardCooldown--;
  boolean phasing=!s.noCollision(this,getBoundingBox());
  if(!phasing)lastClear=position();
  if(phasing!=wasPhasing){s.sendParticles(ParticleTypes.CLOUD,getX(),getY()+.65,getZ(),4,.18,.25,.18,.008);wasPhasing=phasing;}
  if(tickCount%10==0||getTarget()==null){
   Player nearest=null;double best=AGGRO_RADIUS*AGGRO_RADIUS;
   for(Player candidate:players(s,AGGRO_RADIUS)){double dist=distanceToSqr(candidate);if(dist<best){nearest=candidate;best=dist;}}
   setTarget(nearest);
  }
  if(action()==IDLE&&tickCount%100==0&&getRandom().nextFloat()<.45f)playSound(OracleSounds.AMBIENT,.55f,.95f+getRandom().nextFloat()*.1f);
  if(tickCount%9==0){
   Vec3 v=getDeltaMovement();s.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX()-v.x*2,getY()+.30,getZ()-v.z*2,1,.12,.17,.12,.004);
   if(tickCount%27==0)s.sendParticles(ParticleTypes.END_ROD,getX(),getY()+.8,getZ(),1,.2,.3,.2,.003);
  }
  if(phasing&&action()!=IDLE)begin(IDLE);
  if(!phasing){updateGaze(s);updateWard(s);}else{exposure.clear();wardTarget=null;wardTicks=0;entityData.set(INTENSITY,0);}
  // The lens is a separate, optional cosmetic experience, only in creative and outside combat.
  // Removing it from the offhand ends new particles immediately. No input or camera changes.
  if(tickCount%5==0&&action()==IDLE&&getTarget()==null)for(Player p:s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(9),q->q.isCreative()&&!q.isSpectator()&&q.getOffhandItem().is(OracleMod.LENS))){
   if(p instanceof ServerPlayer sp&&p.hasLineOfSight(this))focus(s,sp);
  }
  if(action()!=IDLE){
   getNavigation().stop();setDeltaMovement(getDeltaMovement().scale(.28));
   int t=elapsed()+1;entityData.set(TIME,t);
   if(action()==GAZE){
    if(t==1){announce(s,"Veiled Oracle • Averted gaze breaks the spell");playSound(OracleSounds.GAZE,1.05f,1f);}
    if(t%12==0){
     // A sparse, fixed decorative spiral sigil in the world, not a screen-filling stimulus.
     Vec3 look=getViewVector(1);double flat=Math.hypot(look.x,look.z);
     if(flat>.01){
      double rx=-look.z/flat,rz=look.x/flat;
      for(int k=0;k<10;k++){double a=k*.72,rad=.08+k*.065;
       s.sendParticles(ParticleTypes.END_ROD,getX()+look.x*.65+rx*Math.cos(a)*rad,getEyeY()+Math.sin(a)*rad,getZ()+look.z*.65+rz*Math.cos(a)*rad,1,0,0,0,0);
      }
     }
    }
    if(t>=110){last=GAZE;begin(RECOVER); }
   }else if(action()==LANCE){
    LivingEntity target=getTarget();
    if(t==1){announce(s,"Soul lance — sidestep the marked ray");playSound(OracleSounds.GAZE,.95f,.8f);}
    if(t<=LANCE_LOCK&&target!=null){
     rayStart=getEyePosition();rayDirection=target.position().add(0,1,0).subtract(rayStart).normalize();
     getLookControl().setLookAt(target,16,16);
    }
    if(t>=LANCE_LOCK&&t<LANCE_FIRE&&t%4==0)drawRay(s,ParticleTypes.END_ROD,1.3);
    if(t==LANCE_FIRE){
     playSound(OracleSounds.WAVE,1.35f,.7f);drawRay(s,ParticleTypes.SOUL_FIRE_FLAME,.32);
     double length=rayLength(s);
     for(Player p:players(s,LOCK_RADIUS)){
      Vec3 d=p.position().add(0,.9,0).subtract(rayStart);double along=d.dot(rayDirection);
      if(beamHit(along,d.subtract(rayDirection.scale(along)).lengthSqr(),length)&&p.hasLineOfSight(this))
       p.hurtServer(s,damageSources().mobAttack(this),12f);
     }
    }
    if(t>=52){last=LANCE;begin(RECOVER);}
   }else if(action()==SEAL){
    LivingEntity target=getTarget();
    if(t==1){announce(s,"Grave seal — leave the circle");playSound(OracleSounds.TETHER,.9f,.85f);}
    if(t<=SEAL_LOCK&&target!=null)sealCenter=target.position();
    if(t>=SEAL_LOCK&&t<SEAL_FIRE&&t%4==0)sealRing(s,2.4,ParticleTypes.END_ROD);
    if(t==SEAL_FIRE){
     playSound(OracleSounds.CURSE,1.1f,.8f);sealRing(s,2.4,ParticleTypes.SOUL_FIRE_FLAME);
     for(Player p:players(s,LOCK_RADIUS)){
      Vec3 d=p.position().subtract(sealCenter);
      if(sealHit(d.x*d.x+d.z*d.z,d.y)&&p.hasLineOfSight(this)&&p.hurtServer(s,damageSources().mobAttack(this),10f)){
       p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,60,1));p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,60,1));
      }
     }
    }
    if(t>=55){last=SEAL;begin(RECOVER);}
   }else if(action()==DASH){
    LivingEntity target=getTarget();
    if(t==1){announce(s,"Spectral rush — move sideways");playSound(OracleSounds.STRIKE,.9f,.8f);}
    if(t<=12&&target!=null)dashDirection=target.position().add(0,.8,0).subtract(position()).normalize();
    if(t>=12&&t<DASH_FIRE&&t%4==0)for(int k=1;k<=8;k++){Vec3 v=position().add(dashDirection.scale(k*.8));s.sendParticles(ParticleTypes.END_ROD,v.x,v.y+.5,v.z,1,0,0,0,0);}
    if(t>=DASH_FIRE&&t<30){
     if(t==DASH_FIRE)playSound(OracleSounds.WAVE,1.1f,1.2f);
     setDeltaMovement(dashDirection.scale(.65));
     s.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY()+.65,getZ(),3,.2,.3,.2,.01);
     for(Player p:players(s,2.2))if(p.hasLineOfSight(this)&&hit.add(p.getUUID()))p.hurtServer(s,damageSources().mobAttack(this),10f);
    }
    if(t>=42){last=DASH;begin(RECOVER);}
   }else if(action()==RECOVER&&t>=20){begin(IDLE);cooldown=22;}
   return;
  }
  LivingEntity target=getTarget();
  if(!(target instanceof Player)||!target.isAlive()){
   getNavigation().stop();
   if(idleAnchor==null||position().distanceTo(idleAnchor)>5)idleAnchor=position();
   Vec3 goal=phasing&&lastClear!=null?lastClear:idleAnchor.add(Math.sin(tickCount*.023)*.65,Math.sin(tickCount*.036)*.32,Math.cos(tickCount*.023)*.65);
   fly(s,goal,.055);return;
  }
  idleAnchor=null;
  double d=distanceToSqr(target);
  getLookControl().setLookAt(target,30,30);
  getNavigation().stop();
  boolean visible=getSensing().hasLineOfSight(target);
  if(phasing||!visible||d>LOCK_RADIUS*LOCK_RADIUS){fly(s,target.position().add(0,1.3,0),.24);return;}
  if(cooldown==0){
   if(d<=LOCK_RADIUS*LOCK_RADIUS){begin(chooseAttack(last,Math.sqrt(d),DreamTether.bound((Player)target,getUUID()),attackCount++));return;}
  }
  Vec3 gap=position().subtract(target.position());double flat=Math.hypot(gap.x,gap.z);
  if(tickCount%100==0)orbit=getRandom().nextBoolean()?1:-1;
  double angle=Math.atan2(gap.z,gap.x)+orbit*.14;
  double radius=Math.max(3.2,Math.min(7.5,flat));
  fly(s,target.position().add(Math.cos(angle)*radius,1.1+.32*Math.sin(tickCount*.025),Math.sin(angle)*radius),.18);
 }
 private void updateGaze(ServerLevel s){
  var candidates=players(s,LOCK_RADIUS);Set<UUID> present=new HashSet<>();int max=0;
  for(Player p:candidates){
   UUID id=p.getUUID();present.add(id);
   if(!(p instanceof ServerPlayer sp)||DreamTether.recovering(p)||DreamTether.bound(p,getUUID())){exposure.remove(id);continue;}
   Vec3 delta=getEyePosition().subtract(p.getEyePosition());double dist=delta.length();
   double dot=dist<.1?0:p.getViewVector(1).dot(delta.scale(1/dist));
   int before=exposure.getOrDefault(id,0),after=exposure(before,looking(dot,dist,p.hasLineOfSight(this)));
   exposure.put(id,after);max=Math.max(max,after);
   if(after>=DAZE_THRESHOLD&&after<THRESHOLD)p.addEffect(new MobEffectInstance(OracleMod.DAZED,8,Math.min(3,after/10),false,false,true));
   if(hit(before,after)){
    p.removeEffect(OracleMod.DAZED);DreamTether.bind(sp,this);playSound(OracleSounds.CURSE,1.1f,1);
   }
  }
  exposure.keySet().retainAll(present);entityData.set(INTENSITY,max);
  if(max>0&&tickCount%8==0)spellSigil(s,1.2);
 }
 private void updateWard(ServerLevel s){
  if(wardCooldown>0)return;
  ServerPlayer victim=null;
  for(Player p:players(s,8))if(p instanceof ServerPlayer sp&&DreamTether.bound(p,getUUID())&&RemotePuppet.ready(sp)&&p.hasLineOfSight(this)){
   if(victim==null||p.distanceToSqr(this)<victim.distanceToSqr(this))victim=sp;
  }
  if(victim==null){wardTarget=null;wardTicks=0;return;}
  if(!victim.getUUID().equals(wardTarget)){wardTarget=victim.getUUID();wardTicks=0;victim.sendOverlayMessage(Component.literal("Wraith ward charging — retreat or break line of sight"));}
  wardTicks++;
  if(wardTicks%5==0){spellSigil(s,1.7);s.sendParticles(ParticleTypes.END_ROD,getX(),getEyeY(),getZ(),6,.45,.45,.45,.015);}
  if(wardTicks>=WARD_CHARGE){
   RemotePuppet.start(victim,getUUID(),true);
   // Defensive strength comes from a temporary ward, not longer player restraint.
   addEffect(new MobEffectInstance(MobEffects.RESISTANCE,100,2,false,false,true));
   playSound(OracleSounds.WAVE,1.15f,.85f);wardCooldown=WARD_COOLDOWN;wardTarget=null;wardTicks=0;
   begin(RECOVER);cooldown=40;
  }
 }
 private void spellSigil(ServerLevel s,double size){
  // Sparse world-space spiral-shaped magical sculpture, not a screen-filling stimulus.
  Vec3 look=getViewVector(1);double flat=Math.hypot(look.x,look.z);if(flat<.01)return;
  double rx=-look.z/flat,rz=look.x/flat;
  for(int k=0;k<16;k++){
   double a=k*.63,rad=(.08+k*.045)*size;
   double depth=.65+k*.012;
   s.sendParticles(ParticleTypes.END_ROD,getX()+look.x*depth+rx*Math.cos(a)*rad,getEyeY()+Math.sin(a)*rad,getZ()+look.z*depth+rz*Math.cos(a)*rad,1,0,0,0,0);
  }
 }
 private void fly(ServerLevel s,Vec3 goal,double speed){
  Vec3 diff=goal.subtract(position());double len=diff.length();
  Vec3 desired=len<.04?Vec3.ZERO:diff.scale(Math.min(speed,len)/len);
  // Only the mob bypasses terrain collision. Steering uses velocity, not teleportation.
  setDeltaMovement(getDeltaMovement().scale(.68).add(desired.scale(.32)));
 }
 @Override public boolean isInWall(){return false;}
 private double rayLength(ServerLevel s){
  Vec3 end=rayStart.add(rayDirection.scale(24));
  return Math.min(24,s.clip(new net.minecraft.world.level.ClipContext(rayStart,end,net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this)).getLocation().distanceTo(rayStart));
 }
 private void drawRay(ServerLevel s,net.minecraft.core.particles.SimpleParticleType type,double step){
  double length=rayLength(s);
  for(double k=.4;k<=length;k+=step){Vec3 v=rayStart.add(rayDirection.scale(k));s.sendParticles(type,v.x,v.y,v.z,1,.03,.03,.03,0);}
 }
 private void sealRing(ServerLevel s,double radius,net.minecraft.core.particles.SimpleParticleType type){
  for(int i=0;i<28;i++){double a=i*Math.PI/14;s.sendParticles(type,sealCenter.x+Math.cos(a)*radius,sealCenter.y+.12,sealCenter.z+Math.sin(a)*radius,1,0,0,0,0);}
 }
 private void ring(ServerLevel s,double rad){for(int i=0;i<28;i++){double a=i*Math.PI/14;s.sendParticles(ParticleTypes.END_ROD,ox+Math.cos(a)*rad,oy+.15,oz+Math.sin(a)*rad,1,0,0,0,0);}}
 private void focus(ServerLevel s,ServerPlayer p){
  Vec3 forward=p.getEyePosition().subtract(getEyePosition());double d=forward.length();if(d<2||d>9)return;
  // A low-density, low-speed world-space ornament, not a screen overlay or induction.
  double h=Math.hypot(forward.x,forward.z);if(h<.1)return;
  double rx=forward.z/h,rz=-forward.x/h;
  double turn=tickCount*.012;
  for(int i=0;i<18;i++){double a=turn+i*.42,rad=.08+i*.054;
   s.sendParticles(p,ParticleTypes.END_ROD,false,false,getX()+rx*Math.cos(a)*rad,getEyeY()+Math.sin(a)*rad,getZ()+rz*Math.cos(a)*rad,1,0,0,0,0);
  }
 }
}