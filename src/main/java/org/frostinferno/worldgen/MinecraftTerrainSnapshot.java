package org.frostinferno.worldgen;

import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** Read-only adapter for already available, stable Minecraft chunks.
 * Does not load chunks, touch neighbors outside the supplied set, or place blocks.
 * The caller must capture on a thread that owns the supplied chunk data.
 */
public final class MinecraftTerrainSnapshot {
    private MinecraftTerrainSnapshot() {}
    public record ChunkKey(int x,int z) {}
    public static TerrainSnapshot capture(CaveSurvey.Bounds bounds,
            Map<ChunkKey,? extends ChunkAccess> chunks,Predicate<BlockPos> protectedAt) {
        Objects.requireNonNull(protectedAt);
        var available=Map.copyOf(chunks);
        var pos=new BlockPos.MutableBlockPos();
        return TerrainSnapshot.capture(bounds,(x,y,z)->{
            var chunk=available.get(new ChunkKey(Math.floorDiv(x,16),Math.floorDiv(z,16)));
            if(chunk==null||chunk.getPos().getMinBlockX()!=Math.floorDiv(x,16)*16
                    ||chunk.getPos().getMinBlockZ()!=Math.floorDiv(z,16)*16)
                return CaveSurvey.Material.BLOCKED;
            if(y<chunk.getMinY()+8||y>=chunk.getMinY()+chunk.getHeight()-8
                    ||y>chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,Math.floorMod(x,16),Math.floorMod(z,16))-24)
                return CaveSurvey.Material.BLOCKED;
            pos.set(x,y,z);
            if(protectedAt.test(pos))return CaveSurvey.Material.BLOCKED;
            var state=chunk.getBlockState(pos);
            if(!state.getFluidState().isEmpty())return CaveSurvey.Material.BLOCKED;
            if(state.isAir())return CaveSurvey.Material.AIR;
            return CityPlacement.naturalRock(state)?CaveSurvey.Material.ROCK:CaveSurvey.Material.BLOCKED;
        });
    }
}
