package org.silentcrown.oracle;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;
import static org.silentcrown.oracle.GazeRules.*;
/** A short, server-directed combat status. No client input interception, camera takeover,
 * player attacks, forced consumption, container transfers or arbitrary mining. */
public final class RemotePuppet {
 private RemotePuppet(){}
 private static final Map<UUID,Episode> active=new HashMap<>();
 private static final Map<UUID,Long> cooldown=new HashMap<>();
 private static final class Episode {
  final UUID source;final ServerLevel level;final long start;final int slot;final Vec3 origin;final boolean test;
  final Set<UUID> provoked=new HashSet<>();
  boolean disarmed;
  int steps,strikes;boolean defensive;
  Mob target;
  int nextAttack,nextPlan;
  Episode(ServerPlayer p,ServerLevel l,UUID source,boolean test){
   this.source=source;this.test=test;level=l;start=l.getGameTime();slot=p.getInventory().getSelectedSlot();
   origin=p.position();nextPlan=0;nextAttack=20;
  }
 }
 public static void register(){
  ServerLifecycleEvents.SERVER_STARTED.register(s->{active.clear();cooldown.clear();});
  ServerLifecycleEvents.SERVER_STOPPING.register(s->{for(var p:s.getPlayerList().getPlayers())end(p,false);active.clear();cooldown.clear();});
  ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{end(handler.player,false);cooldown.remove(handler.player.getUUID());});
  ServerTickEvents.END_LEVEL_TICK.register(RemotePuppet::tick);
  CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(Commands.literal("wraith_test").executes(ctx->{
   ServerPlayer p=ctx.getSource().getPlayerOrException();
   if(!eligible(p)){p.sendSystemMessage(Component.literal("[Wraith 0.21] Test requires Survival or Adventure, not riding."));return 0;}
   end(p,false);
   Episode e=new Episode(p,p.level(),null,true);active.put(p.getUUID(),e);
   p.addEffect(new MobEffectInstance(OracleMod.DREAM_PUPPET,REMOTE_TICKS,1,false,false,true));
   p.sendSystemMessage(Component.literal("[Wraith 0.21] Started actual controller for 200 world ticks."));
   return 1;
  })));
  // Only game combat/block interactions are restricted. Item use (including cure),
  // inventory inspection, camera, chat, pause and exit retain their normal behaviour.
  AttackEntityCallback.EVENT.register((player,world,hand,entity,hit)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
  AttackBlockCallback.EVENT.register((player,world,hand,pos,dir)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
  UseBlockCallback.EVENT.register((player,world,hand,hit)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
 }
 public static boolean running(ServerPlayer p){return active.containsKey(p.getUUID());}
 public static boolean ready(ServerPlayer p){return eligible(p)&&!running(p)&&p.level().getGameTime()>=cooldown.getOrDefault(p.getUUID(),0L);}
 public static void start(ServerPlayer p,UUID source){start(p,source,false);}
 public static void start(ServerPlayer p,UUID source,boolean defensive){
  ServerLevel l=p.level();
  if(!eligible(p)||running(p)||l.getGameTime()<cooldown.getOrDefault(p.getUUID(),0L))return;
  Episode ep=new Episode(p,l,source,false);ep.defensive=defensive;active.put(p.getUUID(),ep);
  p.addEffect(new MobEffectInstance(OracleMod.DREAM_PUPPET,REMOTE_TICKS,0,false,false,true));
  p.sendOverlayMessage(Component.literal(defensive?"Wraith's ward — golden apple breaks the curse":"Dream possession — golden apple breaks the spell"));
  p.playSound(OracleSounds.TETHER,.7f,1f);
 }
 private static boolean eligible(ServerPlayer p){return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isPassenger();}
 private static void select(ServerPlayer p,int slot){
  if(slot<0||slot>=9||p.getInventory().getSelectedSlot()==slot)return;
  p.getInventory().setSelectedSlot(slot);p.connection.send(new ClientboundSetHeldSlotPacket(slot));
 }
 public static void end(ServerPlayer p,boolean animation){
  Episode e=active.remove(p.getUUID());
  p.removeEffect(OracleMod.DREAM_PUPPET);
  if(e==null)return;
  select(p,e.slot);if(e.test)p.sendSystemMessage(Component.literal("[Dream puppet] finished: "+e.steps+" movement steps, "+e.strikes+" successful strikes, disarm attempted="+e.disarmed));cooldown.put(p.getUUID(),e.level.getGameTime()+REMOTE_RECOVERY);
  if(animation&&p.isAlive()){
   p.addEffect(new MobEffectInstance(OracleMod.LIBERATED,36,0,false,false,false));
   p.playSound(OracleSounds.RELEASE,.7f,1f);
   p.sendOverlayMessage(Component.literal("You regain control."));
  }
 }
 private static int swordSlot(ServerPlayer p){
  int held=p.getInventory().getSelectedSlot();
  if(p.getInventory().getItem(held).is(ItemTags.SWORDS))return held;
  for(int i=0;i<9;i++)if(p.getInventory().getItem(i).is(ItemTags.SWORDS))return i;
  return -1;
 }
 private static void emptyHand(ServerPlayer p){
  for(int i=0;i<9;i++)if(p.getInventory().getItem(i).isEmpty()){select(p,i);return;}
  for(int i=0;i<9;i++){var stack=p.getInventory().getItem(i);if(!stack.is(ItemTags.SWORDS)&&!stack.is(ItemTags.AXES)){select(p,i);return;}}
 }
 private static boolean disarm(ServerLevel l,ServerPlayer p,Episode e){
  if(e.disarmed)return false;
  // Inventory actions do not depend on collision with mobs or grounded movement.
  if(p.isInWater()||!l.getFluidState(p.blockPosition()).isEmpty()||!l.getFluidState(p.blockPosition().below()).isEmpty())return false;
  int slot=swordSlot(p);if(slot<0){e.disarmed=true;emptyHand(p);if(e.test)p.sendSystemMessage(Component.literal("[Wraith 0.21] No sword in hotbar."));return false;}
  // Remove precisely the chosen stack and create a recoverable item entity.
  // Roll back if entity creation fails. Do not rely on selected-slot packets.
  ItemStack stack=p.getInventory().removeItem(slot,1);
  if(stack.isEmpty())return false;
  ItemEntity item=new ItemEntity(l,p.getX(),p.getY()+.65,p.getZ(),stack);
  // Prevent the dropped weapon from being picked up again during the spell.
  item.setPickUpDelay(REMOTE_TICKS+20);
  Vec3 direction=p.getViewVector(1);
  item.setDeltaMovement(direction.x*.28,.20,direction.z*.28);
  if(!l.addFreshEntity(item)){p.getInventory().setItem(slot,stack);return false;}
  e.disarmed=true;p.getInventory().setChanged();p.containerMenu.broadcastChanges();
  emptyHand(p);
  if(e.test)p.sendSystemMessage(Component.literal("[Wraith 0.21] Sword removed from slot "+slot+"; item entity spawned."));
  return true;
 }
 private static boolean walkable(ServerLevel l,ServerPlayer p,Vec3 at){
  if(!l.noCollision(p,p.getBoundingBox().move(at.subtract(p.position()))))return false;
  if(l.noCollision(p,p.getBoundingBox().move(at.subtract(p.position()).add(0,-.35,0))))return false;
  BlockPos pos=BlockPos.containing(at);
  if(!l.getFluidState(pos).isEmpty()||!l.getFluidState(pos.below()).isEmpty())return false;
  for(BlockPos b:new BlockPos[]{pos,pos.below(),pos.above()}){
   var state=l.getBlockState(b);
   if(state.is(Blocks.FIRE)||state.is(Blocks.SOUL_FIRE)||state.is(Blocks.MAGMA_BLOCK)||state.is(Blocks.CACTUS)||state.is(Blocks.POWDER_SNOW)||state.is(Blocks.CAMPFIRE)||state.is(Blocks.SOUL_CAMPFIRE)||state.is(Blocks.SWEET_BERRY_BUSH)||state.is(Blocks.WITHER_ROSE))return false;
  }
  return true;
 }
 private static int category(Mob m,ServerPlayer p){
  // Neutral retaliation is more valuable to the Wraith than harmless livestock.
  if(m instanceof OracleEntity)return -1;
  if(m instanceof TamableAnimal pet&&pet.isTame())return pet.isOwnedBy(p)?2:-1;
  if(m instanceof NeutralMob)return 4;
  if(m instanceof Monster)return 3;
  if(m instanceof Animal)return 1;
  return -1;
 }
 private static Mob plan(ServerLevel l,ServerPlayer p,Episode e){
  Mob best=null;double score=Double.NEGATIVE_INFINITY;
  for(Mob m:l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(12),m->m.isAlive()&&p.hasLineOfSight(m)&&!e.provoked.contains(m.getUUID()))){
   int type=category(m,p);if(type<0)continue;
   double d=p.distanceTo(m);if(d>10||Math.abs(m.getY()-p.getY())>1.5)continue;
   double value=provocationScore(type,d,m.getTarget()==p)+(d<=3?60:0);
   if(value>score){best=m;score=value;}
  }
  return best;
 }
 private static boolean walk(ServerLevel l,ServerPlayer p,Episode e,Vec3 goal,int age){
  if(p.isInWater()||!walkable(l,p,p.position()))return false;
  Vec3 here=p.position(),gap=goal.subtract(here);double flat=Math.hypot(gap.x,gap.z);
  if(flat<1.6)return false;
  double angle=Math.atan2(gap.z,gap.x),speed=.56*(.55+.45*ease(age/20f));
  double distance=here.distanceToSqr(goal);
  for(double offset:new double[]{0,.4,-.4,.8,-.8}){
   double a=angle+offset;
   Vec3 next=here.add(Math.cos(a)*speed,0,Math.sin(a)*speed);
   if(next.distanceToSqr(e.origin)>64||next.distanceToSqr(goal)>=distance||!walkable(l,p,here.lerp(next,.5))||!walkable(l,p,next))continue;
   p.connection.teleport(next.x,next.y,next.z,p.getYRot(),p.getXRot());
   e.steps++;return true;
  }
  // No random fallback or jumps into terrain.
  return false;
 }
 private static boolean provoke(ServerPlayer p,Episode e,Mob target){
  if(!target.isAlive()||category(target,p)<0||p.distanceToSqr(target)>9||!p.hasLineOfSight(target))return false;
  if(e.provoked.contains(target.getUUID()))return false;
  emptyHand(p);p.swing(InteractionHand.MAIN_HAND);
  // Direct game damage avoids the curse's own Weakness nullifying the scripted strike.
  if(!target.hurtServer(p.level(),p.damageSources().playerAttack(p),2f)){if(e.test)p.sendSystemMessage(Component.literal("[Wraith 0.21] Target refused damage: "+target.getName().getString()));return false;}
  e.provoked.add(target.getUUID());e.strikes++;
  // Retaliation uses Minecraft's own AI; no arbitrary aggro on unrelated entities.
  return true;
 }
 private static Vec3 wraithGoal(ServerLevel l,ServerPlayer p,Episode e){
  for(OracleEntity w:l.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(12),w->w.isAlive()&&p.hasLineOfSight(w)&&(e.source==null||e.source.equals(w.getUUID()))))return w.position();
  return null;
 }
 private static void tick(ServerLevel l){
  for(ServerPlayer p:l.players()){
   UUID id=p.getUUID();Episode e=active.get(id);
   var effect=p.getEffect(OracleMod.DREAM_PUPPET);
   if(e==null&&effect!=null&&effect.getAmplifier()==1&&eligible(p)){
    // Explicit, bounded diagnostic. It does not create a persistent mark.
    e=new Episode(p,l,null,true);active.put(id,e);p.sendSystemMessage(Component.literal("[Wraith 0.21] Effect command started controller."));
   }
   if(e==null){if(effect!=null&&effect.getAmplifier()!=1)p.removeEffect(OracleMod.DREAM_PUPPET);continue;}
   int age=(int)(l.getGameTime()-e.start);
   if(!eligible(p)||e.level!=l||effect==null||age<0||age>=REMOTE_TICKS||(e.source!=null&&!DreamTether.bound(p,e.source))){
    end(p,true);continue;
   }
   // Ordinary Minecraft debuffs; manual block/combat interactions are gated by callbacks.
   // Short expiry makes the movement restriction release automatically.
   if(age%5==0)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,7,4,false,false,false));
   // Allow a manually started item use (notably a golden apple) to finish.
   if(p.isUsingItem()&&(p.getUseItem().is(Items.GOLDEN_APPLE)||p.getUseItem().is(Items.ENCHANTED_GOLDEN_APPLE)))continue;
   if(age<8||age>=REMOTE_TICKS-8)continue;
   if(e.defensive&&age%5==0){
    Vec3 w=wraithGoal(l,p,e);
    if(w!=null&&w.distanceToSqr(p.position())<64){
     Vec3 away=p.position().subtract(w);double h=Math.hypot(away.x,away.z);
     if(h>.1)walk(l,p,e,p.position().add(away.x/h*4,0,away.z/h*4),age);
     continue;
    }
   }
   // Decision tree, not a random timed action list.
   if(!e.disarmed&&age>=12){
    if(disarm(l,p,e))p.sendOverlayMessage(Component.literal("Wraith possession — weapon discarded"));
   }
   if(age>=e.nextPlan||e.target!=null&&(!e.target.isAlive()||e.provoked.contains(e.target.getUUID()))){
    e.target=plan(l,p,e);e.nextPlan=age+10;
   }
   if(e.target!=null){
    if(p.distanceToSqr(e.target)<=9&&p.hasLineOfSight(e.target)){
     if(age>=e.nextAttack){
      e.nextAttack=age+24;
      if(provoke(p,e,e.target)){
      e.nextAttack=age+24;
      p.sendOverlayMessage(Component.literal("Wraith possession — strikes "+e.target.getName().getString()));
      if(e.test)p.sendSystemMessage(Component.literal("[Dream puppet] Provoked "+e.target.getName().getString()));
      e.target=null;
      }
     }
    }else if(age%5==0)walk(l,p,e,e.target.position(),age);
   }else if(age%5==0){
    Vec3 goal=wraithGoal(l,p,e);
    if(goal!=null)walk(l,p,e,goal,age);
    else emptyHand(p); // Disarm and deny combat rather than pointless wandering.
   }
   if(e.test&&age%20==0)p.sendSystemMessage(Component.literal("[Dream puppet] target="+(e.target==null?"none":e.target.getName().getString())+", steps="+e.steps+", strikes="+e.strikes));
   if(age%15==0)l.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+.8,p.getZ(),2,.3,.5,.3,.005);
  }
 }
}