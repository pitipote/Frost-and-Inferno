package org.frostinferno.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.frostinferno.worldgen.NativeDecorationGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldGenRegion.class)
public abstract class WorldGenRegionDecorationMixin {
    @Inject(method="setBlock",at=@At("HEAD"),cancellable=true)
    private void frostinferno$protect(BlockPos pos,BlockState state,int flags,int recursionLeft,CallbackInfoReturnable<Boolean> cir) {
        if(!NativeDecorationGuard.permits((WorldGenRegion)(Object)this,pos,state))cir.setReturnValue(false);
    }
}
