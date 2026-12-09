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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.tags.ItemTags;
import static org.silentcrown.oracle.GazeRules.*;
/** A short, server-directed combat status. No client input interception, camera takeover,
 * item transfers, drops, consumptions, attacks on players or arbitrary mining. */
public final class RemotePuppet {
 private RemotePuppet(){}
 private static final Map<UUID,Episode> active=new HashMap<>();
 private static final Map<UUID,Long> cooldown=new HashMap<>();
 private static final class Episode {
  final UUID source;final ServerLevel level;final int start,slot;final Vec3 origin;final boolean test;final double angle;
  Episode(ServerPlayer p,ServerLevel l,UUID source,boolean test){
   this.source=source;this.test=test;level=l;start=p.tickCount;slot=p.getInventory().getSelectedSlot();
   origin=p.position();angle=p.getRandom().nextDouble()*Math.PI*2;
  }
 }
 public static void register(){
  ServerLifecycleEvents.SERVER_STARTED.register(s->{active.clear();cooldown.clear();});
  ServerLifecycleEvents.SERVER_STOPPING.register(s->{for(var p:s.getPlayerList().getPlayers())end(p,false);active.clear();cooldown.clear();});
  ServerPlayConnectionEvents.DISCONNECT.register((handler,server)->{end(handler.player,false);cooldown.remove(handler.player.getUUID());});
  ServerTickEvents.END_LEVEL_TICK.register(RemotePuppet::tick);
  // Only game combat/block interactions are restricted. Item use (including cure),
  // inventory inspection, camera, chat, pause and exit retain their normal behaviour.
  AttackEntityCallback.EVENT.register((player,world,hand,entity,hit)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
  AttackBlockCallback.EVENT.register((player,world,hand,pos,dir)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
  UseBlockCallback.EVENT.register((player,world,hand,hit)->player.hasEffect(OracleMod.DREAM_PUPPET)?InteractionResult.FAIL:InteractionResult.PASS);
 }
 public static boolean running(ServerPlayer p){return active.containsKey(p.getUUID());}
 public static void start(ServerPlayer p,UUID source){
  ServerLevel l=p.level();
  if(!eligible(p)||running(p)||l.getGameTime()<cooldown.getOrDefault(p.getUUID(),0L))return;
  active.put(p.getUUID(),new Episode(p,l,source,false));
  p.addEffect(new MobEffectInstance(OracleMod.DREAM_PUPPET,REMOTE_TICKS,0,false,false,true));
  p.sendOverlayMessage(Component.literal("Dream possession — golden apple breaks the spell"));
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
  select(p,e.slot);cooldown.put(p.getUUID(),e.level.getGameTime()+REMOTE_RECOVERY);
  if(animation&&p.isAlive()){
   p.addEffect(new MobEffectInstance(OracleMod.LIBERATED,36,0,false,false,false));
   p.playSound(OracleSounds.RELEASE,.7f,1f);
   p.sendOverlayMessage(Component.literal("You regain control."));
  }
 }
 private static void chooseItem(ServerPlayer p,boolean mining,int age){
  // Never move stacks, access containers, or force item consumption.
  for(int i=0;i<9;i++){
   var stack=p.getInventory().getItem(i);
   if(mining?stack.is(ItemTags.PICKAXES):stack.is(ItemTags.SWORDS)){select(p,i);return;}
  }
  for(int k=0;k<9;k++){int i=Math.floorMod(age/20+k,9);
   if(!p.getInventory().getItem(i).isEmpty()){select(p,i);return;}
  }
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
 private static boolean walk(ServerLevel l,ServerPlayer p,Episode e,int age){
  if(!p.onGround()||p.isInWater())return false;
  Vec3 here=p.position();
  // Local route is selected from current terrain; no travel toward unloaded source.
  // Position changes are deliberately small and bounded, not raw velocity alone.
  double angle=e.angle+Math.floor(age/48.0)*Math.PI/2;
  double speed=.30*(.55+.45*ease(age/20f));
  for(int k=0;k<4;k++){
   double a=angle+k*Math.PI/2;
   Vec3 next=here.add(Math.cos(a)*speed,0,Math.sin(a)*speed);
   if(next.distanceToSqr(e.origin)>16||!walkable(l,p,next))continue;
   p.connection.teleport(next.x,next.y,next.z,p.getYRot(),p.getXRot());
   return true;
  }
  return false;
 }
 private static boolean attack(ServerLevel l,ServerPlayer p,int age){
  Monster target=null;double best=9;
  for(Monster m:l.getEntitiesOfClass(Monster.class,p.getBoundingBox().inflate(3),m->m.isAlive()&&!(m instanceof OracleEntity)&&p.hasLineOfSight(m))){
   double d=p.distanceToSqr(m);if(d<best){best=d;target=m;}
  }
  if(target==null)return false;
  chooseItem(p,false,age);p.swing(InteractionHand.MAIN_HAND);p.attack(target);return true;
 }
 private static boolean mine(ServerLevel l,ServerPlayer p,int age){
  BlockPos o=p.blockPosition(),best=null;double dist=9;
  for(int x=-3;x<=3;x++)for(int y=-1;y<=2;y++)for(int z=-3;z<=3;z++){
   BlockPos b=o.offset(x,y,z);if(!l.getBlockState(b).is(OracleMod.PUPPET_RUNE))continue;
   Vec3 center=Vec3.atCenterOf(b);double d=center.distanceToSqr(p.getEyePosition());
   if(d>=dist||!l.clip(new ClipContext(p.getEyePosition(),center,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getBlockPos().equals(b))continue;
   best=b;dist=d;
  }
  if(best==null)return false;
  chooseItem(p,true,age);p.swing(InteractionHand.MAIN_HAND);
  return p.gameMode.destroyBlock(best);
 }
 private static void tick(ServerLevel l){
  for(ServerPlayer p:l.players()){
   UUID id=p.getUUID();Episode e=active.get(id);
   var effect=p.getEffect(OracleMod.DREAM_PUPPET);
   if(e==null&&effect!=null&&effect.getAmplifier()==1&&eligible(p)){
    // Explicit, bounded diagnostic. It does not create a persistent mark.
    e=new Episode(p,l,null,true);active.put(id,e);
   }
   if(e==null)continue;
   int age=p.tickCount-e.start;
   if(!eligible(p)||e.level!=l||effect==null||age<0||age>=REMOTE_TICKS||(e.source!=null&&!DreamTether.bound(p,e.source))){
    end(p,true);continue;
   }
   // Ordinary Minecraft debuffs; manual block/combat interactions are gated by callbacks.
   // Short expiry makes the movement restriction release automatically.
   if(age%5==0)p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS,7,6,false,false,false));
   // Allow a manually started item use (notably a golden apple) to finish.
   if(p.isUsingItem())continue;
   int action=remoteAction(age);
   boolean acted=false;
   if(action==1)acted=mine(l,p,age);
   else if(action==2)acted=attack(l,p,age);
   else if(action==3){
    if(p.onGround()&&walkable(l,p,p.position())&&l.noCollision(p,p.getBoundingBox().move(0,.8,0))){
     p.setDeltaMovement(0,.42,0);p.connection.send(new ClientboundSetEntityMotionPacket(p));acted=true;
    }
   }else if(action==4){chooseItem(p,false,age);acted=true;}
   else if(action==5)acted=walk(l,p,e,age);
   if(e.test&&acted&&(action!=5||age%20==0))p.sendSystemMessage(Component.literal("[Dream puppet] action "+action+" at tick "+age+" • "+p.blockPosition()));
   if(age%15==0)l.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+.8,p.getZ(),2,.3,.5,.3,.005);
  }
 }
}