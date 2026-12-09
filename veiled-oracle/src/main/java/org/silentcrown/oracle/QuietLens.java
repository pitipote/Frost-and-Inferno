package org.silentcrown.oracle;
import net.minecraft.world.item.Item;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.network.chat.Component;
/** Explicit voluntary quiet break. No induction, personalized conditioning or forced gaze. */
public final class QuietLens extends Item{
 public QuietLens(Properties p){super(p);}
 @Override public InteractionResult use(Level world,Player p,InteractionHand hand){
  if(!world.isClientSide()){
   if(!p.isCreative()||DreamTether.bound(p)){
    p.sendSystemMessage(Component.literal("Quiet Lens is available in Creative mode outside a curse."));
   }else{
    p.sendSystemMessage(Component.literal("Optional quiet break: hold the lens in your offhand near an idle Wraith for decorative particles. Look wherever you like. You can simply relax for a moment, or remove the lens and continue playing."));
   }
  }
  return InteractionResult.SUCCESS;
 }
}