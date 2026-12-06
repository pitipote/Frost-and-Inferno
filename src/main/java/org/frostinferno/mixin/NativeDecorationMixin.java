package org.frostinferno.mixin;

import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.frostinferno.worldgen.NativeDecorationGuard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChunkGenerator.class)
public abstract class NativeDecorationMixin {
    @Inject(method="applyBiomeDecoration",at=@At("HEAD"),cancellable=true)
    private void frostinferno$begin(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,CallbackInfo ci) {
        if(org.frostinferno.worldgen.ArchitectureLab.matches((ChunkGenerator)(Object)this,chunk)){
            org.frostinferno.worldgen.ArchitectureLab.place(chunk);
            ci.cancel();
            return;
        }
        NativeDecorationGuard.begin(level,chunk,structures,(ChunkGenerator)(Object)this);
    }
    @Inject(method="applyBiomeDecoration",at=@At("TAIL"))
    private void frostinferno$finish(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,CallbackInfo ci) {
        NativeDecorationGuard.finish(level,chunk);
    }
}
