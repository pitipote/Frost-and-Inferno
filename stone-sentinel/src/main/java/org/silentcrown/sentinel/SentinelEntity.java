package org.silentcrown.sentinel;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
public final class SentinelEntity extends Monster {
 private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(SentinelEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> ELAPSED=SynchedEntityData.defineId(SentinelEntity.class,EntityDataSerializers.INT);
 private int cooldown=0,slamCooldown=80;
 private LivingEntity committedTarget;
 public SentinelEntity(EntityType<? extends SentinelEntity> type,Level level){super(type,level);}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,44).add(Attributes.ARMOR,8).add(Attributes.MOVEMENT_SPEED,.23).add(Attributes.ATTACK_DAMAGE,7).add(Attributes.FOLLOW_RANGE,24).add(Attributes.KNOCKBACK_RESISTANCE,.8);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,CombatClock.EMERGE);b.define(ELAPSED,0);}
 public int action(){return entityData.get(ACTION);}
 public int elapsed(){return entityData.get(ELAPSED);}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(ELAPSED,0);}
 @Override protected void registerGoals(){
 goalSelector.addGoal(0,new FloatGoal(this));
 goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,8));
 goalSelector.addGoal(7,new RandomLookAroundGoal(this));
 targetSelector.addGoal(1,new HurtByTargetGoal(this));
 targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));
 }
 @Override public void tick(){
 super.tick();
 if(!(level() instanceof ServerLevel server)||!isAlive())return;
 if(cooldown>0)cooldown--;if(slamCooldown>0)slamCooldown--;
 if(action()!=CombatClock.IDLE){
 getNavigation().stop();Vec3 v=getDeltaMovement();setDeltaMovement(0,v.y,0);
 int t=elapsed()+1;entityData.set(ELAPSED,t);
 if(action()==CombatClock.EMERGE&&t%4==0)debris(server,14,.9);
 if(action()==CombatClock.EMERGE&&(t==1||t==20))playSound(SoundEvents.STONE_BREAK,1.3f,.6f);
 if(CombatClock.strikes(action(),t)){if(action()==CombatClock.SWIPE)swipe(server);else slam(server);}
 if(CombatClock.finished(action(),t)){begin(CombatClock.IDLE);committedTarget=null;cooldown=12;}
 return;
 }
 LivingEntity target=getTarget();
 if(target==null||!target.isAlive()){getNavigation().stop();return;}
 getLookControl().setLookAt(target,30,30);
 double d=distanceToSqr(target);
 int next=cooldown==0&&getSensing().hasLineOfSight(target)?CombatClock.chooseAttack(d,slamCooldown==0):CombatClock.IDLE;
 if(next!=CombatClock.IDLE){
 committedTarget=target;getNavigation().stop();begin(next);
 if(next==CombatClock.SLAM)slamCooldown=120;
 playSound(SoundEvents.STONE_HIT,1f,.6f);
 }else if(d>4){if(tickCount%5==0)getNavigation().moveTo(target,1.1);}else getNavigation().stop();
 }
 private void swipe(ServerLevel server){
 LivingEntity target=committedTarget;
 if(target!=null&&target.isAlive()&&distanceToSqr(target)<=9&&getSensing().hasLineOfSight(target))doHurtTarget(server,target);
 playSound(SoundEvents.IRON_GOLEM_ATTACK,1f,.7f);
 }
 private void slam(ServerLevel server){
 debris(server,70,2.1);playSound(SoundEvents.STONE_BREAK,2f,.45f);
 for(Player p:server.getEntitiesOfClass(Player.class,getBoundingBox().inflate(4,1,4))){
 if(p.isCreative()||p.isSpectator()||!p.isAlive()||distanceToSqr(p)>16||!getSensing().hasLineOfSight(p))continue;
 if(p.hurtServer(server,damageSources().mobAttack(this),9f))p.knockback(1.1,getX()-p.getX(),getZ()-p.getZ());
 }
 }
 private void debris(ServerLevel server,int n,double s){server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.DEEPSLATE.defaultBlockState()),getX(),getY()+.2,getZ(),n,s,.12,s,.08);}
 @Override public boolean hurtServer(ServerLevel server,DamageSource source,float amount){return !(action()==CombatClock.EMERGE&&source.getEntity()!=null)&&super.hurtServer(server,source,amount);}
 @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putInt("sentinel_action",action());out.putInt("sentinel_elapsed",elapsed());out.putInt("sentinel_slam_cd",slamCooldown);}
 @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);begin(in.getInt("sentinel_action").orElse(CombatClock.EMERGE)==CombatClock.EMERGE?CombatClock.EMERGE:CombatClock.IDLE);if(action()==CombatClock.EMERGE)entityData.set(ELAPSED,Math.max(0,Math.min(39,in.getInt("sentinel_elapsed").orElse(0))));slamCooldown=Math.max(0,in.getInt("sentinel_slam_cd").orElse(80));}
}