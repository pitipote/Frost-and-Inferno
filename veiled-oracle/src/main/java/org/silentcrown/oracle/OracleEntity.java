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
 private final Map<UUID,Integer> exposure=new HashMap<>();
 private final Set<UUID> hit=new HashSet<>();
 private double ox,oy,oz;
 private static final EntityDataAccessor<Integer> INTENSITY=SynchedEntityData.defineId(OracleEntity.class,EntityDataSerializers.INT);
 @Override public void die(DamageSource source){if(level() instanceof ServerLevel s)DreamTether.sourceDied(s,getUUID());super.die(source);}
 public int intensity(){return entityData.get(INTENSITY);}
 public OracleEntity(EntityType<? extends OracleEntity> type,Level world){super(type,world);xpReward=18;setNoGravity(true);}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,48).add(Attributes.ARMOR,3).add(Attributes.MOVEMENT_SPEED,.24).add(Attributes.ATTACK_DAMAGE,7).add(Attributes.FOLLOW_RANGE,24).add(Attributes.KNOCKBACK_RESISTANCE,.4);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,IDLE);b.define(TIME,0);b.define(INTENSITY,0);}
 public int action(){return entityData.get(ACTION);}
 public int elapsed(){return entityData.get(TIME);}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(TIME,0);exposure.clear();hit.clear();entityData.set(INTENSITY,0);ox=getX();oy=getY();oz=getZ();}
 @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));goalSelector.addGoal(7,new RandomLookAroundGoal(this));targetSelector.addGoal(1,new HurtByTargetGoal(this));targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));}
 private List<Player> players(ServerLevel s,double radius){return s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(radius,4,radius),p->p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.distanceToSqr(this)<=radius*radius);}
 private void msg(Player p,String text){p.sendOverlayMessage(Component.literal(text));}
 private void announce(ServerLevel s,String text){for(Player p:players(s,16))msg(p,text);}
 @Override public void tick(){
  super.tick();
  if(!(level() instanceof ServerLevel s)||!isAlive())return;
  if(cooldown>0)cooldown--;
  if(action()==IDLE&&tickCount%100==0&&getRandom().nextFloat()<.45f)playSound(OracleSounds.AMBIENT,.55f,.95f+getRandom().nextFloat()*.1f);
  if(tickCount%7==0)s.sendParticles(ParticleTypes.END_ROD,getX(),getY()+.3,getZ(),2,.24,.14,.24,.012);
  // The lens is a separate, optional cosmetic experience, only in creative and outside combat.
  // Removing it from the offhand ends new particles immediately. No input or camera changes.
  if(tickCount%5==0&&action()==IDLE&&getTarget()==null)for(Player p:s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(9),q->q.isCreative()&&!q.isSpectator()&&q.getOffhandItem().is(OracleMod.LENS))){
   if(p instanceof ServerPlayer sp&&p.hasLineOfSight(this))focus(s,sp);
  }
  if(action()!=IDLE){
   getNavigation().stop();setDeltaMovement(Vec3.ZERO);
   int t=elapsed()+1;entityData.set(TIME,t);
   if(action()==GAZE){
    if(t==1){announce(s,"Veiled Oracle • Averted gaze breaks the spell");playSound(OracleSounds.GAZE,1.4f,1f);}
    if(t%8==0)s.sendParticles(ParticleTypes.END_ROD,getX(),getEyeY(),getZ(),8,.24,.25,.24,.015);
    if(active(t)){
     entityData.set(INTENSITY,0);
     var candidates=players(s,12);var present=new HashSet<UUID>();for(Player p:candidates)present.add(p.getUUID());exposure.keySet().retainAll(present);
     var target=getTarget();if(target!=null)getLookControl().setLookAt(target,30,30);
    }
    if(active(t))for(Player p:players(s,12)){
     if(DreamTether.bound(p)||DreamTether.recovering(p))continue;
     Vec3 delta=getEyePosition().subtract(p.getEyePosition());
     double d=delta.length();double dot=d<.1?0:p.getViewVector(1).dot(delta.scale(1/d));
     UUID id=p.getUUID();int before=exposure.getOrDefault(id,0);
     int after=exposure(before,looking(dot,d,p.hasLineOfSight(this)));exposure.put(id,after);
     entityData.set(INTENSITY,Math.max(entityData.get(INTENSITY),after));
     if(after>0&&t%8==0)msg(p,"Gaze exposure: "+after+" / "+THRESHOLD+" — look away");
     if(before<DAZE_THRESHOLD&&after>=DAZE_THRESHOLD)playSound(OracleSounds.DAZE,.85f,1f);
     if(after>=DAZE_THRESHOLD&&after<THRESHOLD){
      p.addEffect(new MobEffectInstance(OracleMod.DAZED,8,Math.min(3,after/10),false,false,true));
     }else if(after<DAZE_THRESHOLD)p.removeEffect(OracleMod.DAZED);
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
  if(!(target instanceof Player)||!target.isAlive()){getNavigation().stop();setDeltaMovement(Vec3.ZERO);return;}
  double d=distanceToSqr(target);
  getLookControl().setLookAt(target,30,30);
  getNavigation().stop();
  boolean visible=getSensing().hasLineOfSight(target);
  if(d>100||!visible){fly(s,target.position().add(0,.8,0),.20);return;}
  if(cooldown==0){int next=last!=GAZE&&!DreamTether.bound((Player)target)?GAZE:(d<9?STRIKE:WAVE);if(next==STRIKE&&d>7)next=WAVE;begin(next);return;}
  Vec3 gap=position().subtract(target.position());double flat=Math.hypot(gap.x,gap.z);
  if(tickCount%45==0)orbit=getRandom().nextBoolean()?1:-1;
  double angle=Math.atan2(gap.z,gap.x)+orbit*.24;
  double radius=Math.max(2.6,Math.min(5.5,flat));
  fly(s,target.position().add(Math.cos(angle)*radius,.55,Math.sin(angle)*radius),.15);
 }
 private void fly(ServerLevel s,Vec3 goal,double speed){
  Vec3 diff=goal.subtract(position());double len=diff.length();
  if(len<.08){setDeltaMovement(Vec3.ZERO);return;}
  Vec3 step=diff.scale(Math.min(speed,len)/len);
  if(s.noCollision(this,getBoundingBox().move(step))){setDeltaMovement(step);return;}
  for(double y:new double[]{.13,-.13,0}){
   Vec3 side=new Vec3(-step.z*orbit,y,step.x*orbit);
   if(s.noCollision(this,getBoundingBox().move(side))){setDeltaMovement(side);return;}
  }
  setDeltaMovement(Vec3.ZERO);orbit=-orbit;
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