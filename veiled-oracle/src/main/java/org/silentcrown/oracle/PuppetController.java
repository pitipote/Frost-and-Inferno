package org.silentcrown.oracle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import static org.silentcrown.oracle.GazeRules.*;
/** Server-side magical character actions. Never injects input, rotates the camera,
 * takes inventory items, or attacks other players or their pets. */
public final class PuppetController {
 private PuppetController(){}
 public static void act(ServerLevel level,ServerPlayer p,OracleEntity source,int age,int pressure){
  if(!p.isAlive()||p.isCreative()||p.isSpectator()||p.isPassenger()||!source.isAlive()||!possessionRange(p.distanceTo(source),p.hasLineOfSight(source)))return;
  int action=puppetAction(age);
  if(action==1){
   // Only the dedicated, deliberately placed rune block can be mined.
   BlockPos origin=p.blockPosition();BlockPos best=null;double dist=9;
   for(int x=-3;x<=3;x++)for(int y=-1;y<=2;y++)for(int z=-3;z<=3;z++){
    BlockPos pos=origin.offset(x,y,z);
    if(!level.getBlockState(pos).is(OracleMod.PUPPET_RUNE))continue;
    double d=Vec3.atCenterOf(pos).distanceToSqr(p.getEyePosition());
    if(d>=dist)continue;
    var clip=level.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),Vec3.atCenterOf(pos),net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
    if(!clip.getBlockPos().equals(pos))continue;
    best=pos;dist=d;
   }
   if(best!=null){
    p.swing(InteractionHand.MAIN_HAND);
    if(p.gameMode.destroyBlock(best)){
     p.sendOverlayMessage(Component.literal("Puppet spell • shatters a rune"));
     level.sendParticles(ParticleTypes.END_ROD,best.getX()+.5,best.getY()+.5,best.getZ()+.5,12,.25,.25,.25,.03);
    }
    return;
   }
  }
  if(action==2){
   Monster target=null;double dist=9;
   for(Monster m:level.getEntitiesOfClass(Monster.class,p.getBoundingBox().inflate(3),m->m.isAlive()&&!(m instanceof OracleEntity)&&p.hasLineOfSight(m))){
    double d=p.distanceToSqr(m);if(d<dist){dist=d;target=m;}
   }
   if(target!=null){
    p.swing(InteractionHand.MAIN_HAND);p.attack(target);
    p.sendOverlayMessage(Component.literal("Puppet spell • strikes a hostile creature"));
    return;
   }
  }
  if(!p.onGround()||p.isInWater())return;
  Vec3 gap=source.position().subtract(p.position());double flat=Math.hypot(gap.x,gap.z);
  if(flat<=2.4)return;
  double speed=puppetSpeed(pressure);
  Vec3 step=new Vec3(gap.x/flat*speed,0,gap.z/flat*speed);
  var ahead=p.getBoundingBox().move(step.scale(2));
  boolean clear=level.noCollision(p,ahead),supported=!level.noCollision(p,ahead.move(0,-.55,0));
  Vec3 motion=p.getDeltaMovement();
  if(clear&&supported){
   p.setDeltaMovement(step.x,motion.y,step.z);
  }else if(!clear&&age%6==0&&level.noCollision(p,ahead.move(0,1.05,0))&&!level.noCollision(p,ahead.move(0,.45,0))&&level.noCollision(p,p.getBoundingBox().move(0,.65,0))){
   // Step-height obstacle only; never jump across an unsupported gap.
   p.setDeltaMovement(step.x,.42,step.z);
   p.sendOverlayMessage(Component.literal("Puppet spell • vaults an obstacle"));
  }else return;
  p.connection.send(new ClientboundSetEntityMotionPacket(p));
 }
}