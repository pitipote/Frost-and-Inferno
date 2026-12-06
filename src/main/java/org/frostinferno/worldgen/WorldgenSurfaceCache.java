package org.frostinferno.worldgen;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/** Bounded, disposable cache for deterministic noise columns; never owns
 * terrain data or saved generation decisions. Separate random states and
 * dimension bounds cannot accidentally reuse one another's surface samples. */
public final class WorldgenSurfaceCache {
    private WorldgenSurfaceCache(){}
    private record Key(NoiseBasedChunkGenerator generator,RandomState random,int minY,int height){}
    private static final Map<Key,Map<SeededKingdom.ChunkKey,Integer>> WORLDS=new LinkedHashMap<>(4,0.75f,true);
    public static SeededKingdom.SurfaceCaps caps(NoiseBasedChunkGenerator generator,RandomState random,LevelHeightAccessor height){
        var key=new Key(generator,random,height.getMinY(),height.getHeight());
        Map<SeededKingdom.ChunkKey,Integer> map;
        synchronized(WORLDS){
            map=WORLDS.computeIfAbsent(key,k->new ConcurrentHashMap<>());
            while(WORLDS.size()>4)WORLDS.remove(WORLDS.keySet().iterator().next());
            if(map.size()>32768)map.clear();
        }
        return new SeededKingdom.SurfaceCaps((x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,height,random),map);
    }
}
