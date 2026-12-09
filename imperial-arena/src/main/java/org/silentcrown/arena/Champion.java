package org.silentcrown.arena;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.*;
import net.minecraft.world.phys.Vec3;
import static org.silentcrown.arena.Combat.*;
public final class Champion extends Monster{
 private static final EntityDataAccessor<Integer> ACTION=SynchedEntityData.defineId(Champion.class,EntityDataSerializers.INT),TIME=SynchedEntityData.defineId(Champion.class,EntityDataSerializers.INT),PHASE=SynchedEntityData.defineId(Champion.class,EntityDataSerializers.INT);
 private static final ResourceKey<DamageType> IMPERIAL=ResourceKey.create(Registries.DAMAGE_TYPE,ArenaMod.id("imperial_judgment"));
 private final ServerBossEvent bar=new ServerBossEvent(UUID.randomUUID(),Component.literal("Aurelian — The Last Imperator"),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.PROGRESS);
 private final Set<UUID> hit=new HashSet<>();private final List<Vec3> marks=new ArrayList<>();
 private int stage=1,last=IDLE,cd=7,count,guardCharge,guardCooldown,clock;private double previousDistance=Double.NaN;private boolean landed;private double fx=0,fz=1,ox,oy,oz;
 private Vec3 home;private boolean announced;
 public Champion(EntityType<? extends Champion> t,Level l){super(t,l);setPersistenceRequired();xpReward=350;}
 public static AttributeSupplier.Builder attributes(){return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,380).add(Attributes.ARMOR,15).add(Attributes.ARMOR_TOUGHNESS,6).add(Attributes.MOVEMENT_SPEED,.37).add(Attributes.ATTACK_DAMAGE,20).add(Attributes.FOLLOW_RANGE,64).add(Attributes.KNOCKBACK_RESISTANCE,1);}
 @Override protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(ACTION,INTRO);b.define(TIME,0);b.define(PHASE,1);}
 public int action(){return entityData.get(ACTION);}public int elapsed(){return entityData.get(TIME);}public int stage(){return entityData.get(PHASE);}
 @Override protected void registerGoals(){goalSelector.addGoal(0,new FloatGoal(this));targetSelector.addGoal(1,new HurtByTargetGoal(this));targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,Player.class,true));}
 @Override public boolean removeWhenFarAway(double d){return false;}
 @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
 @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
 @Override public void die(DamageSource s){super.die(s);bar.removeAllPlayers();}
 private List<Player> players(ServerLevel s,double r){return s.getEntitiesOfClass(Player.class,getBoundingBox().inflate(r,8,r),p->p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&p.distanceToSqr(this)<=r*r+64);}
 private void tell(ServerLevel s,String message){for(Player p:players(s,60))p.sendOverlayMessage(Component.literal(message));}
 private void aim(LivingEntity p){if(p==null)return;double dx=p.getX()-getX(),dz=p.getZ()-getZ(),d=Math.hypot(dx,dz);if(d>.01){fx=dx/d;fz=dz/d;face();}}
 private void face(){float y=(float)Math.toDegrees(Math.atan2(-fx,fz));setYRot(y);yBodyRot=y;yHeadRot=y;}
 private void begin(int a){entityData.set(ACTION,a);entityData.set(TIME,0);clock=0;hit.clear();marks.clear();landed=false;guardCharge=0;ox=getX();oy=getY();oz=getZ();}
 @Override public void tick(){
  super.tick();if(!(level() instanceof ServerLevel s)||!isAlive())return;
  if(home==null)home=position();if(!announced){announced=true;begin(INTRO);tell(s,"AURELIAN — THE LAST IMPERATOR");}
  bar.setProgress(getHealth()/getMaxHealth());if(cd>0)cd--;if(guardCooldown>0)guardCooldown--;
  if(action()!=INTRO&&action()!=TRANSITION&&stage<phase(getHealth()/getMaxHealth())){
   stage++;entityData.set(PHASE,stage);begin(TRANSITION);bar.setName(Component.literal(stage==2?"Aurelian — The Broken Standard":"Aurelian — The Final Triumph"));bar.setColor(stage==2?BossEvent.BossBarColor.RED:BossEvent.BossBarColor.PURPLE);tell(s,stage==2?"II — THE BROKEN STANDARD":"III — THE FINAL TRIUMPH");playSound(ArenaSounds.FRACTURE,2.4f,1);
  }
  if(action()!=IDLE){
   int a=action();
   getNavigation().stop();Vec3 v=getDeltaMovement();
   // Only the charging portion may retain horizontal momentum.
   if(a!=CHARGE||elapsed()<20||elapsed()>=36)setDeltaMovement(0,v.y,0);
   if(elapsed()<lockTick(a))aim(getTarget());else face();
   clock+=rate(a,stage);
   while(clock>=100&&action()==a){
    clock-=100;int t=elapsed()+1;entityData.set(TIME,t);perform(s,a,t);
    if(action()!=a)break;
    if(t>=duration(a,stage)){
     if(a!=INTRO&&a!=TRANSITION&&a!=STAGGER)last=a;
     if((a==DUEL||a==CHARGE||a==COUNTER)&&!landed){begin(STAGGER);tell(s,"Aurelian is exposed!");playSound(ArenaSounds.FRACTURE,1,.75f);}
     else{begin(IDLE);cd=recovery(stage);}
     break;
    }
   }
   return;
  }
  LivingEntity target=getTarget();
  if(!(target instanceof Player)||!target.isAlive()){getNavigation().stop();return;}
  double d=distanceTo(target);aim(target);getLookControl().setLookAt(target,60,45);
  boolean retreating=Double.isFinite(previousDistance)&&d>previousDistance+.35;previousDistance=d;
  boolean visible=getSensing().hasLineOfSight(target);
  if(d>6||!visible){if(tickCount%2==0)getNavigation().moveTo(target,stage==3?1.65:stage==2?1.45:1.25);}
  else getNavigation().stop();
  if(d>30||!visible||cd>0)return;
  int a=reaction(stage,d,last,getRandom().nextInt(1000),retreating);
  if(stage==1&&d<5.8&&guardCooldown==0&&last!=GUARD&&count%5==3){a=GUARD;guardCooldown=180;}
  if(stage>1&&d<6.5&&count%4==3&&last!=DUEL)a=DUEL;count++;
  begin(a);aim(target);
  if(a==RAIN){for(Player p:players(s,32)){if(marks.size()>=4)break;marks.add(p.position());}
   if(marks.isEmpty())marks.add(target.position());
   Vec3 v=target.position();marks.add(v.add(fz*3.4,0,-fx*3.4));marks.add(v.add(-fz*3.4,0,fx*3.4));if(stage==3)marks.add(v.add(fx*4,0,fz*4));}
  tell(s,switch(a){case SWEEP->"GLADIUS — sweeping cut";case THRUST->"PILUM — dodge the spear lane";case RAIN->"LEGION VOLLEY — leave the marked circles";case QUAKE->"EARTHBREAKER — jump the shockwave";case DUEL->"LAST STAND — two cuts, then thrust";case CHARGE->"IMPERIAL CHARGE — sidestep";case GUARD->"Imperial guard — circle behind him";default->"";});
  playSound(ArenaSounds.TELL,1.8f,1);
 }
 private void point(ServerLevel s,SimpleParticleType type,double x,double y,double z){s.sendParticles(type,x,y,z,1,0,0,0,0);}
 private void ringAt(ServerLevel s,Vec3 v,double radius,SimpleParticleType type,int n){for(int k=0;k<n;k++){double a=k*Math.PI*2/n;point(s,type,v.x+Math.cos(a)*radius,v.y+.12,v.z+Math.sin(a)*radius);}}
 private void arcVisual(ServerLevel s,double dx,double dz,SimpleParticleType type){double a=Math.atan2(dz,dx);for(int k=0;k<=24;k++){double q=a-1.3+2.6*k/24;point(s,type,ox+Math.cos(q)*5.8,oy+.15,oz+Math.sin(q)*5.8);}}
 private void laneVisual(ServerLevel s,SimpleParticleType type,double len){for(int k=1;k<=len;k++)for(int side:new int[]{-1,1})point(s,type,ox+fx*k+side*fz*1.35,oy+.18,oz+fz*k-side*fx*1.35);}
 private void impact(ServerLevel s,Vec3 p){playSound(ArenaSounds.IMPACT,2.3f,1);s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Blocks.SANDSTONE.defaultBlockState()),p.x,p.y+.35,p.z,32,1,.25,1,.14);}
 private void damage(ServerLevel s,Player p,float n,boolean piercing){
  if(!p.hasLineOfSight(this)||!hit.add(p.getUUID()))return;
  DamageSource source=piercing?new DamageSource(s.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(IMPERIAL),this):damageSources().mobAttack(this);
  if(p.hurtServer(s,source,n*scale(stage))){landed=true;p.knockback(.75,ox-p.getX(),oz-p.getZ());}
 }
 private void sweep(ServerLevel s,double dx,double dz,float n){
  hit.clear();impact(s,position());arcVisual(s,dx,dz,ParticleTypes.FLAME);
  for(Player p:players(s,8))if(Math.abs(p.getY()-oy)<2.8&&arc(p.getX()-ox,p.getZ()-oz,dx,dz,5.8,.26))damage(s,p,n,false);
 }
 private void thrust(ServerLevel s,float n){
  hit.clear();impact(s,position());laneVisual(s,ParticleTypes.FLAME,25);
  for(Player p:players(s,30))if(Math.abs(p.getY()-oy)<2.8&&lane(p.getX()-ox,p.getZ()-oz,fx,fz,25,1.35))damage(s,p,n,true);
 }
 private void perform(ServerLevel s,int a,int t){
  Vec3 center=new Vec3(ox,oy,oz);
  if(a==INTRO||a==TRANSITION){
   if(t==1&&a==INTRO)playSound(ArenaSounds.AWAKEN,2,1);
   if(t%6==0)ringAt(s,center,2+t*.11,ParticleTypes.END_ROD,36);
   if(t==42||t==72)impact(s,center);
  }else if(a==GUARD){
   if(t==10)playSound(ArenaSounds.CHARGE,1.2f,.75f);
   if(t>=12&&t<=36&&t%8==0)arcVisual(s,fx,fz,ParticleTypes.END_ROD);
   if(t>=10&&guardCharge>=1){begin(COUNTER);tell(s,"Counterattack — dodge!");}
  }else if(a==COUNTER){
   if(t<15&&t%3==0)arcVisual(s,fx,fz,ParticleTypes.END_ROD);
   if(t==15)sweep(s,fx,fz,34);
  }else if(a==STAGGER){
   if(t%12==0)s.sendParticles(ParticleTypes.CLOUD,getX(),getY()+1.8,getZ(),5,.3,.3,.3,.01);
  }else if(a==SWEEP){
   if(t<22&&t%4==0)arcVisual(s,fx,fz,ParticleTypes.END_ROD);
   if(t==22)sweep(s,fx,fz,29);
  }else if(a==THRUST){
   if(t<30&&t%4==0)laneVisual(s,ParticleTypes.END_ROD,25);
   if(t==30)thrust(s,25);
  }else if(a==RAIN){
   if(t<35&&t%5==0)for(Vec3 m:marks)ringAt(s,m,2.7,ParticleTypes.END_ROD,22);
   if(t>=25&&t<35&&t%3==0)for(Vec3 m:marks)point(s,ParticleTypes.FLAME,m.x,m.y+6-(t-25)*.5,m.z);
   if(t==35){playSound(ArenaSounds.VOLLEY,2,1);for(Vec3 m:marks){impact(s,m);ringAt(s,m,2.7,ParticleTypes.FLAME,24);}
    for(Player p:players(s,38))for(Vec3 m:marks)if(Math.abs(p.getY()-m.y)<3&&circle(p.getX()-m.x,p.getZ()-m.z,2.7)){damage(s,p,24,true);break;}}
  }else if(a==QUAKE){
   if(t<22&&t%4==0)ringAt(s,center,17.55,ParticleTypes.END_ROD,48);
   if(t==22)impact(s,center);
   if(t>=22&&t<=49){
    if(t%2==0)ringAt(s,center,ring(t),ParticleTypes.FLAME,Math.max(12,(int)(ring(t)*3)));
    for(Player p:players(s,22))if(shock(Math.hypot(p.getX()-ox,p.getZ()-oz),p.getY()-oy,t))damage(s,p,27,true);
   }
  }else if(a==DUEL){
   if(t<18&&t%4==0)arcVisual(s,fx,fz,ParticleTypes.END_ROD);
   if(t>18&&t<34&&t%4==0)arcVisual(s,-fx,-fz,ParticleTypes.END_ROD);
   if(t>34&&t<50&&t%4==0)laneVisual(s,ParticleTypes.END_ROD,25);
   if(t==18)sweep(s,fx,fz,24);if(t==34)sweep(s,-fx,-fz,24);if(t>=35&&t<=40)aim(getTarget());if(t==50)thrust(s,25);
  }else if(a==CHARGE){
   if(t<20&&t%4==0)laneVisual(s,ParticleTypes.END_ROD,14);
   if(t==20)playSound(ArenaSounds.CHARGE,2,1);
   if(t>=20&&t<36){
    Vec3 v=new Vec3(fx*.92,getDeltaMovement().y,fz*.92);
    if(s.noCollision(this,getBoundingBox().move(v.x,0,v.z)))setDeltaMovement(v);
    s.sendParticles(ParticleTypes.CLOUD,getX(),getY()+.25,getZ(),5,.5,.15,.5,.015);
    for(Player p:players(s,3.2))damage(s,p,28,false);
   }
  }
 }
 @Override public boolean hurtServer(ServerLevel s,DamageSource source,float amount){
  if((action()==INTRO||action()==TRANSITION)&&source.getEntity()!=null)return false;
  // The intact shield resists frontal attacks, exposing rear and recovery windows.
  if(exposed(action(),elapsed()))amount*=1.35f;
  else if(stage==1&&source.getEntity()!=null){Vec3 d=source.getEntity().position().subtract(position());double len=Math.hypot(d.x,d.z);if(len>.01&&(d.x*fx+d.z*fz)/len>.5){if(action()==GUARD&&elapsed()>=10&&elapsed()<=36){guardCharge++;playSound(ArenaSounds.TELL,.8f,.65f);amount*=.15f;}else if(action()!=IDLE)amount*=.65f;}}
  boolean damaged=super.hurtServer(s,source,amount);
  if(damaged&&action()==IDLE&&source.getEntity() instanceof Player p&&p.isAlive()&&!p.isCreative()&&!p.isSpectator()){setTarget(p);aim(p);cd=Math.min(cd,2);}
  return damaged;
 }
 @Override protected void addAdditionalSaveData(ValueOutput out){super.addAdditionalSaveData(out);out.putInt("phase",stage);out.putInt("awakened",announced?1:0);}
 @Override protected void readAdditionalSaveData(ValueInput in){super.readAdditionalSaveData(in);stage=Math.max(1,Math.min(3,in.getInt("phase").orElse(1)));entityData.set(PHASE,stage);announced=in.getInt("awakened").orElse(0)==1;begin(announced?IDLE:INTRO);}
}