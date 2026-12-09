package org.silentcrown.sentinel;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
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
import static org.silentcrown.sentinel.SovereignCombat.*;
public final class SovereignEntity extends Monster {
 private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(SovereignEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> ELAPSED=SynchedEntityData.defineId(SovereignEntity.class,EntityDataSerializers.INT);
 private static final EntityDataAccessor<Integer> PHASE=SynchedEntityData.defineId(SovereignEntity.class,EntityDataSerializers.INT);
 private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Vharok • The Crownless Sovereign"),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.PROGRESS);
 private final Set<UUID> hitPlayers=new HashSet<>();
 private final List<Vec3> marks=new ArrayList<>();
 private int cooldown=24,last=IDLE,phase=1;
 private double fx=0,fz=1,ox,oy,oz;
 private boolean announced=false;
 public SovereignEntity(EntityType<? extends SovereignEntity> type,Level level){super(type,level);setPersistenceRequired();xpReward=150;bar.setDarkenScreen(true);}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,420).add(Attributes.ARMOR,12).add(Attributes.ARMOR_TOUGHNESS,4).add(Attributes.MOVEMENT_SPEED,.27).add(Attributes.ATTACK_DAMAGE,14).add(Attributes.FOLLOW_RANGE,48).add(Attributes.KNOCKBACK_RESISTANCE,1);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,AWAKEN);b.define(ELAPSED,0);b.define(PHASE,1);}
 public int action(){return entityData.get(ACTION);}
 public int elapsed(){return entityData.get(ELAPSED);}
 public int stage(){return entityData.get(PHASE);}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(ELAPSED,0);hitPlayers.clear();marks.clear();ox=getX();oy=getY();oz=getZ();}
 @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));targetSelector.addGoal(1,new HurtByTargetGoal(this));targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));}
 @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
 @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
 @Override public void die(DamageSource source){super.die(source);bar.removeAllPlayers();}
 @Override public boolean removeWhenFarAway(double distance){return false;}
 private List<Player> players(ServerLevel s,double radius){return s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(radius,8,radius),p->p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.distanceToSqr(this)<=radius*radius+64);}
 private void tell(ServerLevel s,String message){for(Player p:players(s,40))p.sendOverlayMessage(Component.literal(message));}
 private void aim(LivingEntity target){
  if(target==null)return;double dx=target.getX()-getX(),dz=target.getZ()-getZ(),d=Math.hypot(dx,dz);
  if(d>.001){fx=dx/d;fz=dz/d;float yaw=(float)Math.toDegrees(Math.atan2(-fx,fz));setYRot(yaw);yBodyRot=yaw;yHeadRot=yaw;}
 }
 private void lockFacing(){float yaw=(float)Math.toDegrees(Math.atan2(-fx,fz));setYRot(yaw);yBodyRot=yaw;yHeadRot=yaw;}
 @Override public void tick(){
  super.tick();
  if(!(level() instanceof ServerLevel s)||!isAlive())return;
  bar.setProgress(Math.max(0,Math.min(1,getHealth()/getMaxHealth())));
  if(cooldown>0)cooldown--;
  if(!announced){announced=true;ox=getX();oy=getY();oz=getZ();tell(s,"VHAROK — The Crownless Sovereign");}
  if(action()!=AWAKEN&&action()!=TRANSITION&&phase<phase(getHealth()/getMaxHealth())){
   phase++;entityData.set(PHASE,phase);begin(TRANSITION);
   bar.setName(Component.literal(phase==2?"Vharok • The Crown Shatters":"Vharok • Wrath of the Mountain"));
   bar.setColor(phase==2?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.YELLOW);
   tell(s,phase==2?"II — THE CROWN SHATTERS":"III — WRATH OF THE MOUNTAIN");
   playSound(SoundEvents.WARDEN_ROAR,2.4f,.55f);
  }
  if(action()!=IDLE){
   getNavigation().stop();Vec3 v=getDeltaMovement();setDeltaMovement(0,v.y,0);if(action()!=AWAKEN&&action()!=TRANSITION)lockFacing();
   int t=elapsed()+1;entityData.set(ELAPSED,t);
   perform(s,action(),t);
   if(t>=duration(action(),phase)){if(action()!=AWAKEN&&action()!=TRANSITION)last=action();begin(IDLE);cooldown=recovery(phase);}
   return;
  }
  LivingEntity target=getTarget();
  if(!(target instanceof Player)||!target.isAlive()){getNavigation().stop();return;}
  double d=Math.sqrt(distanceToSqr(target));
  aim(target);getLookControl().setLookAt(target,30,30);
  if(d>11||!getSensing().hasLineOfSight(target)){if(tickCount%5==0)getNavigation().moveTo(target,phase==3?1.30:1.04);if(d>19||!getSensing().hasLineOfSight(target))return;}
  else if(d>4.5&&cooldown>0){if(tickCount%5==0)getNavigation().moveTo(target,.9);}
  else getNavigation().stop();
  if(cooldown>0)return;
  int next=choose(phase,d,last,getRandom().nextInt(1000));begin(next);getNavigation().stop();
  if(next==CROWNFALL){
   List<Player> targets=new ArrayList<>(players(s,22));targets.sort(Comparator.comparingDouble(p->p.distanceToSqr(this)));
   for(Player p:targets){if(marks.size()>=4)break;marks.add(new Vec3(p.getX(),oy,p.getZ()));}
   Vec3 center=new Vec3(target.getX(),oy,target.getZ());
   if(marks.isEmpty())marks.add(center);
   if(phase>=2){marks.add(center.add(fz*3.1,0,-fx*3.1));marks.add(center.add(-fz*3.1,0,fx*3.1));}
   if(phase==3)marks.add(center.add(fx*4.2,0,fz*4.2));
  }
  String name=switch(next){case CLEAVE->"Stone Cleaver";case QUake->"Rupture";case JUDGMENT->"Faultline Judgment";case CROWNFALL->"Crownfall";case ECLIPSE->"Eclipse • run in, then out";case CROSS->"Twin Requiem";default->"";};
  tell(s,name);playSound(SoundEvents.STONE_HIT,1.8f,.55f);
 }
 private float scaled(float amount){return amount*(phase==3?1.22f:phase==2?1.10f:1f);}
 private void damage(ServerLevel s,Player p,float amount,double knock){
  if(!getSensing().hasLineOfSight(p)||!hitPlayers.add(p.getUUID()))return;
  if(p.hurtServer(s,damageSources().mobAttack(this),scaled(amount)))p.knockback(knock,ox-p.getX(),oz-p.getZ());
 }
 private double flat(Player p){return Math.hypot(p.getX()-ox,p.getZ()-oz);}
 private boolean ground(Player p){return p.getY()-oy<.80&&p.getY()-oy> -2;}
 private void point(ServerLevel s,SimpleParticleType type,double x,double y,double z){s.sendParticles(type,x,y,z,1,0,0,0,0);}
 private void ring(ServerLevel s,double x,double z,double radius,SimpleParticleType type,int count){
  for(int i=0;i<count;i++){double a=i*Math.PI*2/count;point(s,type,x+Math.cos(a)*radius,oy+.12,z+Math.sin(a)*radius);}
 }
 private void arc(ServerLevel s,double xdir,double zdir,double radius,SimpleParticleType type){
  double a=Math.atan2(zdir,xdir);
  for(int i=0;i<=16;i++){double q=a-1.10+2.20*i/16;point(s,type,ox+Math.cos(q)*radius,oy+.16,oz+Math.sin(q)*radius);}
 }
 private void lane(ServerLevel s,SimpleParticleType type){
  for(int i=1;i<=17;i++){for(int sign:new int[]{-1,1})point(s,type,ox+fx*i+sign*fz*1.65,oy+.16,oz+fz*i-sign*fx*1.65);}
 }
 private void debris(ServerLevel s,double x,double z,int n,double spread){s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.DEEPSLATE.defaultBlockState()),x,oy+.3,z,n,spread,.35,spread,.16);}
 private void boom(){playSound(SoundEvents.GENERIC_EXPLODE.value(),1.8f,.55f);playSound(SoundEvents.IRON_GOLEM_ATTACK,2,.55f);}
 private void cleave(ServerLevel s,double xdir,double zdir,float damage){
  boom();arc(s,xdir,zdir,5.7,ParticleTypes.SOUL_FIRE_FLAME);debris(s,ox+xdir*3,oz+zdir*3,50,1.8);
  for(Player p:players(s,8))if(Math.abs(p.getY()-oy)<3&&insideArc(p.getX()-ox,p.getZ()-oz,xdir,zdir,5.9,.45))damage(s,p,damage,1.2);
 }
 private void perform(ServerLevel s,int a,int t){
  if(a==AWAKEN){
   if(t%5==0){debris(s,ox,oz,22,1.6);ring(s,ox,oz,3.8,ParticleTypes.SOUL_FIRE_FLAME,24);}
   if(t==1||t==48)playSound(SoundEvents.WARDEN_ROAR,2,.52f);
   if(t==75){boom();debris(s,ox,oz,100,2.5);}
  }else if(a==TRANSITION){
   if(t%5==0){ring(s,ox,oz,4+t*.12,ParticleTypes.END_ROD,30);debris(s,ox,oz,30,1.8);}
   if(t==42){boom();summonGuards(s);}
  }else if(a==CLEAVE){
   if(t<22&&t%4==0)arc(s,fx,fz,5.9,ParticleTypes.SOUL_FIRE_FLAME);
   if(cleaveImpact(t))cleave(s,fx,fz,16);
  }else if(a==CROSS){
   if(t<18&&t%3==0)arc(s,fx,fz,5.9,ParticleTypes.SOUL_FIRE_FLAME);
   if(t>18&&t<36&&t%3==0)arc(s,-fx,-fz,5.9,ParticleTypes.SOUL_FIRE_FLAME);
   if(crossImpact(t)){hitPlayers.clear();cleave(s,t==18?fx:-fx,t==18?fz:-fz,15);}
  }else if(a==QUake){
   if(t<24&&t%4==0){ring(s,ox,oz,3,ParticleTypes.END_ROD,24);ring(s,ox,oz,14.4,ParticleTypes.SOUL_FIRE_FLAME,38);}
   if(t==24){boom();debris(s,ox,oz,80,2);}
   if(quakeActive(t)){double radius=quakeRadius(t);if(t%2==0)ring(s,ox,oz,radius,ParticleTypes.SOUL_FIRE_FLAME,Math.max(12,(int)(radius*4)));
    for(Player p:players(s,17))if(ground(p)&&insideRing(flat(p),radius,.85))damage(s,p,15,1.05);
   }
  }else if(a==JUDGMENT){
   if(t<30&&t%3==0)lane(s,ParticleTypes.END_ROD);
   if(judgmentImpact(t)){boom();for(int i=1;i<=17;i++){debris(s,ox+fx*i,oz+fz*i,9,.5);point(s,ParticleTypes.SOUL_FIRE_FLAME,ox+fx*i,oy+.6,oz+fz*i);}
    for(Player p:players(s,20))if(Math.abs(p.getY()-oy)<2.8&&insideLane(p.getX()-ox,p.getZ()-oz,fx,fz))damage(s,p,20,1.35);
   }
  }else if(a==CROWNFALL){
   if(t<34&&t%4==0)for(Vec3 m:marks){ring(s,m.x,m.z,2.65,ParticleTypes.END_ROD,18);point(s,ParticleTypes.SOUL_FIRE_FLAME,m.x,oy+1,m.z);}
   if(t>=24&&t<34&&t%2==0)for(Vec3 m:marks)point(s,ParticleTypes.END_ROD,m.x,oy+6-(t-24)*.5,m.z);
   if(crownImpact(t)){boom();for(Vec3 m:marks){debris(s,m.x,m.z,45,1.3);s.sendParticles(ParticleTypes.EXPLOSION,m.x,oy+1,m.z,1,0,0,0,0);}
    for(Player p:players(s,28))for(Vec3 m:marks)if(Math.hypot(p.getX()-m.x,p.getZ()-m.z)<=2.65&&Math.abs(p.getY()-oy)<3.5){damage(s,p,19,1);break;}
   }
  }else if(a==ECLIPSE){
   if(t<34&&t%4==0){ring(s,ox,oz,5.2,ParticleTypes.END_ROD,28);ring(s,ox,oz,15,ParticleTypes.SOUL_FIRE_FLAME,42);}
   if(t>34&&t<57&&t%3==0)ring(s,ox,oz,5.2,ParticleTypes.SOUL_FIRE_FLAME,32);
   if(eclipseImpact(t)){hitPlayers.clear();boom();boolean outer=t==34;for(double rr:outer?new double[]{6,8,10,12,14}:new double[]{1,3,5})ring(s,ox,oz,rr,ParticleTypes.SOUL_FIRE_FLAME,32);
    for(Player p:players(s,17)){double d=flat(p);if(Math.abs(p.getY()-oy)<2.5&&(outer?d>5.2&&d<=15:d<=5.2))damage(s,p,19,1.05);}
   }
  }
 }
 private void summonGuards(ServerLevel s){
  int existing=s.getEntitiesOfClass(SentinelEntity.class,getBoundingBox().inflate(24),e->e.isAlive()).size();
  int want=Math.min(phase==3?3:2,Math.max(0,4-existing));
  int made=0;for(int i=0;i<8&&made<want;i++){
   double a=i*Math.PI/4;double x=getX()+Math.cos(a)*6,z=getZ()+Math.sin(a)*6;
   BlockPos floor=BlockPos.containing(x,getY()-.2,z);
   if(!s.getBlockState(floor).isSolid())continue;
   SentinelEntity guard=SentinelMod.SENTINEL.create(s,EntitySpawnReason.TRIGGERED);
   if(guard==null)continue;guard.setPos(x,floor.getY()+1,z);
   if(s.noCollision(guard)&&s.addFreshEntity(guard)){guard.setTarget(getTarget());made++;}
  }
 }
 @Override public boolean hurtServer(ServerLevel s,DamageSource source,float amount){
  if((action()==AWAKEN||action()==TRANSITION)&&source.getEntity()!=null)return false;
  if(action()!=IDLE&&source.getEntity()!=null)amount*=.82f;
  return super.hurtServer(s,source,amount);
 }
 @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putInt("sovereign_phase",phase);out.putInt("sovereign_action",action());out.putInt("sovereign_elapsed",elapsed());}
 @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);phase=Math.max(1,Math.min(3,in.getInt("sovereign_phase").orElse(1)));entityData.set(PHASE,phase);if(phase>1){bar.setName(Component.literal(phase==2?"Vharok • The Crown Shatters":"Vharok • Wrath of the Mountain"));bar.setColor(phase==2?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.YELLOW);}int saved=in.getInt("sovereign_action").orElse(AWAKEN);begin(saved==AWAKEN?AWAKEN:IDLE);if(saved==AWAKEN)entityData.set(ELAPSED,Math.max(0,Math.min(89,in.getInt("sovereign_elapsed").orElse(0))));cooldown=20;}
}