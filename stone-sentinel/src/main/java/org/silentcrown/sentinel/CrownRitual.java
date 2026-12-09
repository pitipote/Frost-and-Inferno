package org.silentcrown.sentinel;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
public final class CrownRitual {
 public static void register(){
  UseBlockCallback.EVENT.register((player,world,hand,hit)->{
   if(player.isSpectator()||!player.getItemInHand(hand).is(SentinelMod.ANCIENT_KEY)||!world.getBlockState(hit.getBlockPos()).is(Blocks.CHISELED_DEEPSLATE))return InteractionResult.PASS;
   if(!(world instanceof ServerLevel server))return InteractionResult.SUCCESS;
   var stack=player.getItemInHand(hand);
   if(stack.getCount()<3){player.displayClientMessage(Component.literal("The throne demands three Ancient Keys."),true);return InteractionResult.SUCCESS;}
   BlockPos pos=hit.getBlockPos().above();
   if(!server.getEntitiesOfClass(SovereignEntity.class,player.getBoundingBox().inflate(64),e->e.isAlive()).isEmpty()){player.displayClientMessage(Component.literal("A Sovereign already walks these halls."),true);return InteractionResult.SUCCESS;}
   SovereignEntity boss=SentinelMod.BOSS.create(server,EntitySpawnReason.TRIGGERED);
   if(boss==null)return InteractionResult.SUCCESS;
   boss.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
   if(!server.noCollision(boss)){player.displayClientMessage(Component.literal("The Sovereign needs a clear chamber above the altar."),true);return InteractionResult.SUCCESS;}
   if(server.addFreshEntity(boss)){
    if(!player.isCreative())stack.shrink(3);
    player.displayClientMessage(Component.literal("The mountain remembers its king."),false);
   }
   return InteractionResult.SUCCESS;
  });
 }
}