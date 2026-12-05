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
        return TerrainSnapshot.captureCells(bounds,reader(bounds,chunks,protectedAt));
    }
    static TerrainSnapshot.CellReader reader(CaveSurvey.Bounds bounds,
            Map<ChunkKey,? extends ChunkAccess> chunks,Predicate<BlockPos> protectedAt) {
        Objects.requireNonNull(protectedAt);
        var available=Map.copyOf(chunks);
        int width=bounds.maxX()-bounds.minX()+1,depth=bounds.maxZ()-bounds.minZ()+1;
        if((long)width*depth*(bounds.maxY()-bounds.minY()+1)>16_000_000L)
            throw new IllegalArgumentException("Snapshot too large");
        ChunkAccess[] columns=new ChunkAccess[width*depth];
        int[] tops=new int[columns.length];
        for(int z=bounds.minZ();z<=bounds.maxZ();z++)for(int x=bounds.minX();x<=bounds.maxX();x++) {
            int idx=(z-bounds.minZ())*width+x-bounds.minX();
            var chunk=available.get(new ChunkKey(Math.floorDiv(x,16),Math.floorDiv(z,16)));
            if(chunk==null||chunk.getPos().getMinBlockX()!=Math.floorDiv(x,16)*16
                    ||chunk.getPos().getMinBlockZ()!=Math.floorDiv(z,16)*16)continue;
            columns[idx]=chunk;
            tops[idx]=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,Math.floorMod(x,16),Math.floorMod(z,16))-24;
        }
        var pos=new BlockPos.MutableBlockPos();
        return (x,y,z)->{
            int idx=(z-bounds.minZ())*width+x-bounds.minX();
            var chunk=columns[idx];
            if(chunk==null||y<chunk.getMinY()+8||y>=chunk.getMinY()+chunk.getHeight()-8||y>tops[idx])
                return TerrainSnapshot.BLOCKED;
            pos.set(x,y,z);
            if(protectedAt.test(pos))return TerrainSnapshot.BLOCKED;
            var state=chunk.getBlockState(pos);
            if(!state.getFluidState().isEmpty())return TerrainSnapshot.BLOCKED;
            if(state.isAir())return TerrainSnapshot.AIR;
            return CityPlacement.excavatableRock(state)?TerrainSnapshot.PLAIN_ROCK:
                CityPlacement.naturalRock(state)?TerrainSnapshot.NON_EXCAVATABLE_ROCK:TerrainSnapshot.BLOCKED;
        };
    }
}
