package org.silentcrown.oracle;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
public final class ContemplationLens extends Item{
 public ContemplationLens(Properties properties){super(properties);}
 @Override public InteractionResult use(Level world,Player player,InteractionHand hand){
  if(!player.isCreative()||hand!=InteractionHand.OFF_HAND)return InteractionResult.PASS;
  if(player instanceof ServerPlayer sp)GuidedFocus.toggle(sp);
  return InteractionResult.SUCCESS;
 }
}