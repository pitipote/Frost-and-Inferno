package org.frostinferno.mixin;

import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.OreFeature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import org.frostinferno.worldgen.NativeDecorationGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** OreFeature uses bulk section access rather than WorldGenRegion.setBlock.
 * Check its proposed material before it can replace native support rock.
 * The guard is inactive outside biome decoration. */
@Mixin(OreFeature.class)
public abstract class OreFeatureProtectionMixin {
    @Inject(method="canPlaceOre",at=@At("HEAD"),cancellable=true)
    private static void frostinferno$protect(BlockState existing,Function<BlockPos,BlockState> neighbors,
            RandomSource random,OreConfiguration config,OreConfiguration.TargetBlockState target,
            BlockPos.MutableBlockPos pos,CallbackInfoReturnable<Boolean> cir){
        if(!NativeDecorationGuard.permitsActive(pos,target.state))cir.setReturnValue(false);
    }
}
