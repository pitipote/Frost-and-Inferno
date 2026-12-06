package org.frostinferno.worldgen;

import java.util.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Predict vanilla structure starts with vanilla's placement and piece builders.
 * No generated chunk is requested. Select the weighted alternative with the
 * same large-feature seed as vanilla; reserve only the first valid start.
 * The eight-chunk reference halo mirrors the vanilla reference search.
 */
public final class VanillaReservations {
    private VanillaReservations(){}
    public static SeededKingdom.Reservation predict(ServerLevel level,NoiseBasedChunkGenerator generator,
            RandomState random,MegacaveField.Cavern cave,ChunkAccess height) {
        return predict(level.registryAccess(),level.getChunkSource().getGeneratorState(),level.getStructureManager(),
            generator,random,level.getSeed(),cave,height);
    }
    public static SeededKingdom.Reservation predict(RegistryAccess registries,ChunkGeneratorStructureState state,
            StructureTemplateManager templates,NoiseBasedChunkGenerator generator,RandomState random,long seed,
            MegacaveField.Cavern cave,LevelHeightAccessor height) {
        return predict(registries,state,templates,generator,random,seed,cave,height,7);
    }
    public static SeededKingdom.Reservation predict(RegistryAccess registries,ChunkGeneratorStructureState state,
            StructureTemplateManager templates,NoiseBasedChunkGenerator generator,RandomState random,long seed,
            MegacaveField.Cavern cave,LevelHeightAccessor height,int radius) {
        if(radius<1||radius>46)throw new IllegalArgumentException("Invalid reservation radius");
        int cx=Math.floorDiv(cave.x(),16),cz=Math.floorDiv(cave.z(),16);
        int side=radius*2+1,extent=side*16;
        int x0=(cx-radius)*16,z0=(cz-radius)*16;
        int margin=cave.ry()>=170?64:24;
        int y0=Math.max(height.getMinY(),cave.y()-cave.ry()-margin);
        int top=Math.min(height.getMinY()+height.getHeight()-1,cave.y()+cave.ry()+margin),h=top-y0+1;
        BitSet[] chunks=new BitSet[side*side];
        int starts=0,pieces=0;
        for(var holder:state.possibleStructureSets()) {
            var set=holder.value();
            if(set.structures().stream().allMatch(e->e.structure().value() instanceof NativeKingdomStructure))continue;
            for(int x=cx-radius-8;x<=cx+radius+8;x++)for(int z=cz-radius-8;z<=cz+radius+8;z++) {
                if(!set.placement().isStructureChunk(state,x,z))continue;
                var entries=new ArrayList<>(set.structures());
                entries.removeIf(e->e.structure().value() instanceof NativeKingdomStructure);
                if(entries.isEmpty())continue;
                int total=entries.stream().mapToInt(e->e.weight()).sum();
                var selection=new WorldgenRandom(new LegacyRandomSource(0L));
                selection.setLargeFeatureSeed(state.getLevelSeed(),x,z);
                StructureStart start=StructureStart.INVALID_START;
                while(!entries.isEmpty()) {
                    int roll=selection.nextInt(total),index=0;
                    while(roll>=entries.get(index).weight())roll-=entries.get(index++).weight();
                    var entry=entries.get(index);var structure=entry.structure();
                    start=structure.value().generate(structure,Level.OVERWORLD,registries,
                        generator,generator.getBiomeSource(),random,templates,
                        seed,new ChunkPos(x,z),0,height,structure.value().biomes()::contains);
                    if(start.isValid())break;
                    total-=entry.weight();entries.remove(index);
                }
                if(!start.isValid())continue;
                {
                    starts++;
                    for(var piece:start.getPieces()) {
                        var b=piece.getBoundingBox();
                        int bx0=Math.max(x0,b.minX()-3),bx1=Math.min(x0+extent-1,b.maxX()+3);
                        int bz0=Math.max(z0,b.minZ()-3),bz1=Math.min(z0+extent-1,b.maxZ()+3);
                        int by0=Math.max(y0,b.minY()-3),by1=Math.min(top,b.maxY()+3);
                        if(bx1<bx0||bz1<bz0||by1<by0)continue;
                        pieces++;
                        for(int xx=bx0;xx<=bx1;xx++)for(int zz=bz0;zz<=bz1;zz++) {
                            int k=((zz-z0)/16)*side+(xx-x0)/16;
                            var bits=chunks[k];if(bits==null){bits=new BitSet(h*256);chunks[k]=bits;}
                            int offset=Math.floorMod(zz,16)*16+Math.floorMod(xx,16);
                            for(int yy=by0;yy<=by1;yy++)bits.set((yy-y0)*256+offset);
                        }
                    }
                }
            }
        }
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_VANILLA_RESERVATIONS cave {},{} starts={} pieces={}",cave.x(),cave.z(),starts,pieces);
        return (x,y,z)->{
            if(x<x0||x>=x0+extent||z<z0||z>=z0+extent||y<y0||y>top)return true;
            var bits=chunks[((z-z0)/16)*side+(x-x0)/16];
            return bits!=null&&bits.get((y-y0)*256+Math.floorMod(z,16)*16+Math.floorMod(x,16));
        };
    }
}
