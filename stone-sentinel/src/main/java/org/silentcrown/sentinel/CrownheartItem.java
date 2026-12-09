package org.silentcrown.sentinel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
/** Reusable PvE relic. Server authoritative; no friendly fire or block damage. */
public final class CrownheartItem extends Item {
 public CrownheartItem(Properties properties){super(properties);}
 @Override public InteractionResult use(Level world,Player player,InteractionHand hand){
  var stack=player.getItemInHand(hand);
  if(player.getCooldowns().isOnCooldown(stack))return InteractionResult.PASS;
  if(world instanceof ServerLevel s){
   player.getCooldowns().addCooldown(stack,400);
   player.playSound(SoundEvents.IRON_GOLEM_ATTACK,1.4f,.55f);
   for(int k=0;k<3;k++)for(int i=0;i<32;i++){double a=i*Math.PI/16,rad=1.5+1.5*k;s.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,player.getX()+Math.cos(a)*rad,player.getY()+.2,player.getZ()+Math.sin(a)*rad,1,0,0,0,0);}
   for(Monster e:s.getEntitiesOfClass(Monster.class,player.getBoundingBox().inflate(5,2,5),m->m.isAlive())){
    if(e.distanceToSqr(player)>25||!player.hasLineOfSight(e))continue;
    if(e.hurtServer(s,player.damageSources().playerAttack(player),10))e.knockback(1.5,player.getX()-e.getX(),player.getZ()-e.getZ());
   }
   player.sendOverlayMessage(Component.literal("Crownheart • Rupture"));
  }
  return InteractionResult.SUCCESS;
 }
}