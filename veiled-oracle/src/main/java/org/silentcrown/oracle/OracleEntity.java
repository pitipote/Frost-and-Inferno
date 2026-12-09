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
 private int orbit=1;
 private Vec3 idleAnchor,lastClear;
 private boolean wasPhasing;
 private final Map<UUID,Integer> exposure=new HashMap<>();
 private final Set<UUID> hit=new HashSet<>();
 private double ox,oy,oz;
 private static final EntityDataAccessor<Integer> INTENSITY=SynchedEntityData.defineId(OracleEntity.class,EntityDataSerializers.INT);
 @Override public void die(DamageSource source){if(level() instanceof ServerLevel s)DreamTether.sourceDied(s,getUUID());super.die(source);}
 public int intensity(){return entityData.get(INTENSITY);}
 public OracleEntity(EntityType<? extends OracleEntity> type,Level world){super(type,world);xpReward=18;setNoGravity(true);noPhysics=true;}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,48).add(Attributes.ARMOR,3).add(Attributes.MOVEMENT_SPEED,.24).add(Attributes.ATTACK_DAMAGE,7).add(Attributes.FOLLOW_RANGE,AGGRO_RADIUS).add(Attributes.KNOCKBACK_RESISTANCE,.4);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,IDLE);b.define(TIME,0);b.define(INTENSITY,0);}
 public int action(){return entityData.get(ACTION);}
 public int elapsed(){return entityData.get(TIME);}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(TIME,0);exposure.clear();hit.clear();entityData.set(INTENSITY,0);ox=getX();oy=getY();oz=getZ();}
 @Override protected void registerGoals(){goalSelector.addGoal(7,new RandomLookAroundGoal(this));targetSelector.addGoal(1,new HurtByTargetGoal(this));}
 private List<Player> players(ServerLevel s,double radius){return s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(radius),p->p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.distanceToSqr(this)<=radius*radius);}
 private void msg(Player p,String text){p.sendOverlayMessage(Component.literal(text));}
 private void announce(ServerLevel s,String text){for(Player p:players(s,LOCK_RADIUS))msg(p,text);}
 @Override public void tick(){
  noPhysics=true;setNoGravity(true);
  super.tick();
  if(!(level() instanceof ServerLevel s)||!isAlive())return;
  if(cooldown>0)cooldown--;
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
    if(active(t)){
     entityData.set(INTENSITY,0);
     var candidates=players(s,LOCK_RADIUS);var present=new HashSet<UUID>();for(Player p:candidates)present.add(p.getUUID());exposure.keySet().retainAll(present);
     var target=getTarget();if(target!=null)getLookControl().setLookAt(target,12,12);
    }
    if(active(t))for(Player p:players(s,LOCK_RADIUS)){
     if(DreamTether.bound(p,getUUID())||DreamTether.recovering(p))continue;
     Vec3 delta=getEyePosition().subtract(p.getEyePosition());
     double d=delta.length();double dot=d<.1?0:p.getViewVector(1).dot(delta.scale(1/d));
     UUID id=p.getUUID();int before=exposure.getOrDefault(id,0);
     int after=exposure(before,looking(dot,d,p.hasLineOfSight(this)));exposure.put(id,after);
     entityData.set(INTENSITY,Math.max(entityData.get(INTENSITY),after));
     if(before<DAZE_THRESHOLD&&after>=DAZE_THRESHOLD)playSound(OracleSounds.DAZE,.85f,1f);
     if(after>=DAZE_THRESHOLD&&after<THRESHOLD){
      p.addEffect(new MobEffectInstance(OracleMod.DAZED,8,Math.min(3,after/10),false,false,true));
     }
     if(hit(before,after)&&hit.add(id)){
      p.removeEffect(OracleMod.DAZED);
      if(p instanceof ServerPlayer sp)DreamTether.bind(sp,this);
      p.hurtServer(s,damageSources().mobAttack(this),4f);
      playSound(OracleSounds.CURSE,1.4f,1f);
     }
    }
    if(t>=110){last=GAZE;begin(RECOVER); }
   }else if(action()==WAVE){
    if(t==1)announce(s,"Echo wave • move clear or jump");
    if(t<20&&t%5==0)ring(s,2.5);
    if(t>=20&&t<=44){double rad=(t-20)*.4;if(t%3==0)ring(s,rad);
     for(Player p:players(s,12))if(p.getY()-oy<1.6&&p.getY()-oy>-2.5&&GazeRules.ring(Math.hypot(p.getX()-ox,p.getZ()-oz),t)&&p.hasLineOfSight(this)&&hit.add(p.getUUID()))if(p.hurtServer(s,damageSources().mobAttack(this),8))p.knockback(.8,ox-p.getX(),oz-p.getZ());
    }
    if(t==20)playSound(OracleSounds.WAVE,1.4f,1f);
    if(t>=55){last=WAVE;begin(RECOVER);}
   }else if(action()==STRIKE){
    if(t==12){LivingEntity target=getTarget();if(target!=null&&distanceToSqr(target)<9&&getSensing().hasLineOfSight(target))doHurtTarget(s,target);playSound(OracleSounds.STRIKE,1.1f,1f);}
    if(t>=25){last=STRIKE;begin(RECOVER);}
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
   if(last!=GAZE&&!DreamTether.bound((Player)target,getUUID())){begin(GAZE);return;}
   if(d<=100){begin(d<7?STRIKE:WAVE);return;}
  }
  Vec3 gap=position().subtract(target.position());double flat=Math.hypot(gap.x,gap.z);
  if(tickCount%100==0)orbit=getRandom().nextBoolean()?1:-1;
  double angle=Math.atan2(gap.z,gap.x)+orbit*.14;
  double radius=Math.max(3.2,Math.min(7.5,flat));
  fly(s,target.position().add(Math.cos(angle)*radius,1.1+.32*Math.sin(tickCount*.025),Math.sin(angle)*radius),.18);
 }
 private void fly(ServerLevel s,Vec3 goal,double speed){
  Vec3 diff=goal.subtract(position());double len=diff.length();
  Vec3 desired=len<.04?Vec3.ZERO:diff.scale(Math.min(speed,len)/len);
  // Only the mob bypasses terrain collision. Steering uses velocity, not teleportation.
  setDeltaMovement(getDeltaMovement().scale(.68).add(desired.scale(.32)));
 }
 @Override public boolean isInWall(){return false;}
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