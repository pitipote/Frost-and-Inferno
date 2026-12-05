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
        var pos=new BlockPos.MutableBlockPos();
        return new TerrainSnapshot.CellReader() {
            private int lastX=Integer.MIN_VALUE,lastZ=Integer.MIN_VALUE,top;
            private ChunkAccess chunk;
            @Override public byte at(int x,int y,int z) {
                if(x!=lastX||z!=lastZ) {
                    lastX=x;lastZ=z;
                    int cx=Math.floorDiv(x,16),cz=Math.floorDiv(z,16);
                    chunk=available.get(new ChunkKey(cx,cz));
                    if(chunk!=null&&(chunk.getPos().getMinBlockX()!=cx*16||chunk.getPos().getMinBlockZ()!=cz*16))chunk=null;
                    top=chunk==null?Integer.MIN_VALUE:
                        chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,Math.floorMod(x,16),Math.floorMod(z,16))-24;
                }
                if(chunk==null||y<chunk.getMinY()+8||y>=chunk.getMinY()+chunk.getHeight()-8||y>top)
                    return TerrainSnapshot.BLOCKED;
            pos.set(x,y,z);
            if(protectedAt.test(pos))return TerrainSnapshot.BLOCKED;
            var state=chunk.getBlockState(pos);
            if(!state.getFluidState().isEmpty())return TerrainSnapshot.BLOCKED;
            if(state.isAir())return TerrainSnapshot.AIR;
            return CityPlacement.excavatableRock(state)?TerrainSnapshot.PLAIN_ROCK:
                CityPlacement.naturalRock(state)?TerrainSnapshot.NON_EXCAVATABLE_ROCK:TerrainSnapshot.BLOCKED;
            }
        };
    }
}
