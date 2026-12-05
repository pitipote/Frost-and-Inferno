package org.frostinferno.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.frostinferno.worldgen.MegacaveField;
import org.frostinferno.worldgen.CityPlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Experimental chunk-local carving pass after vanilla carvers, before decoration.
 * No neighbor chunk loads, world saves, renderer hooks or replacement of noise settings.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class MegacaveCarverMixin {
    @Inject(method="applyCarvers", at=@At("TAIL"))
    private void frostinferno$carve(WorldGenRegion region,long seed,RandomState random,
            BiomeManager biomes,StructureManager structures,ChunkAccess chunk,CallbackInfo ci) {
        if(!region.getLevel().dimension().equals(Level.OVERWORLD)) return;
        if(chunk.isUpgrading() || chunk.isOldNoiseGeneration()) return;
        if(Boolean.getBoolean("frostinferno.disableMegacaves")) return;
        int x0=chunk.getPos().getMinBlockX(), z0=chunk.getPos().getMinBlockZ();
        var candidate=MegacaveField.candidateAt(seed,x0,z0);
        if(candidate.isEmpty()) return;
        var cave=candidate.get();
        if(x0>cave.x()+cave.rx()*1.16 || x0+15<cave.x()-cave.rx()*1.16 ||
           z0>cave.z()+cave.rz()*1.16 || z0+15<cave.z()-cave.rz()*1.16) return;
        // References also include distant/surface structures. Only protect starts intersecting
        // this chunk's underground carving interval; unrelated surface villages are harmless.
        int min=chunk.getMinY(), max=min+chunk.getHeight()-1;
        int low=Math.max(min+8,cave.y()-(int)Math.ceil(cave.ry()*1.16));
        int high=Math.min(max-8,cave.y()+(int)Math.ceil(cave.ry()*1.16));
        var starts=new java.util.ArrayList<>(structures.startsForStructure(chunk.getPos(),s->true));
        starts.addAll(chunk.getAllStarts().values());
        for(var start:starts) {
            if(!start.isValid())continue;
            var box=start.getBoundingBox();
            if(box.maxX()+4>=x0&&box.minX()-4<=x0+15&&box.maxZ()+4>=z0&&box.minZ()-4<=z0+15
                &&box.maxY()+4>=low&&box.minY()-4<=high) {
                if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                    org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_PROTECTED chunk {},{}",x0,z0);
                return;
            }
        }
        var pos=new BlockPos.MutableBlockPos();
        var air=Blocks.CAVE_AIR.defaultBlockState();
        int carved=0;
        for(int dx=0;dx<16;dx++) for(int dz=0;dz<16;dz++) {
            int x=x0+dx,z=z0+dz;
            int surface=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,dx,dz);
            for(int y=low;y<=Math.min(high,surface-24);y++) {
                pos.set(x,y,z);
                BlockState state=chunk.getBlockState(pos);
                if(!frostinferno$carvable(state)||!state.getFluidState().isEmpty()) continue;
                if(MegacaveField.shouldCarve(cave,x,y,z,surface,min,max)) {
                    chunk.setBlockState(pos,air,0);carved++;
                }
            }
        }
        boolean placed=CityPlacement.place(chunk,cave);
        if(Boolean.getBoolean("frostinferno.worldgenDebug")&&(carved>0||placed))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_WORLDGEN chunk {},{} carved={} city={}",x0,z0,carved,placed);
    }
    @org.spongepowered.asm.mixin.Unique
    private static boolean frostinferno$carvable(BlockState s) {
        return s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.GRANITE)
            ||s.is(Blocks.DIORITE)||s.is(Blocks.ANDESITE)||s.is(Blocks.TUFF)
            ||s.is(Blocks.CALCITE)||s.is(Blocks.GRAVEL)||s.is(Blocks.DIRT)
            ||s.is(Blocks.COAL_ORE)||s.is(Blocks.DEEPSLATE_COAL_ORE)
            ||s.is(Blocks.COPPER_ORE)||s.is(Blocks.DEEPSLATE_COPPER_ORE)
            ||s.is(Blocks.IRON_ORE)||s.is(Blocks.DEEPSLATE_IRON_ORE)
            ||s.is(Blocks.GOLD_ORE)||s.is(Blocks.DEEPSLATE_GOLD_ORE)
            ||s.is(Blocks.REDSTONE_ORE)||s.is(Blocks.DEEPSLATE_REDSTONE_ORE)
            ||s.is(Blocks.LAPIS_ORE)||s.is(Blocks.DEEPSLATE_LAPIS_ORE)
            ||s.is(Blocks.DIAMOND_ORE)||s.is(Blocks.DEEPSLATE_DIAMOND_ORE)
            ||s.is(Blocks.EMERALD_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE);
    }
}
