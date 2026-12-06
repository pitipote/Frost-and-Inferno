package org.frostinferno.worldgen;

import java.util.*;
import java.util.concurrent.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;

/** A disposable cache of pure seed-derived plans, shared by all native
 * sector starts for one kingdom. The actual persistence remains vanilla
 * StructureStart NBT; a cache miss recomputes the identical plan. */
public final class NativeMonumentalPlan {
    private NativeMonumentalPlan(){}
    private record Key(NoiseBasedChunkGenerator generator,RandomState random,long seed,MonumentalCavern.Profile profile,int min,int height){}
    public record Result(SeededKingdom.Plan plan,Map<KingdomSectors.Sector,Map<SeededKingdom.ChunkKey,SeededKingdom.Fragment>> sectors){}
    private static final Map<Key,CompletableFuture<Optional<Result>>> CACHE=new LinkedHashMap<>(4,0.75f,true);
    public static boolean enabled(){return NativeKingdomStructure.enabled()&&Boolean.getBoolean("frostinferno.monumentalCities");}
    public static Optional<Result> plan(Structure.GenerationContext context,NoiseBasedChunkGenerator generator,MonumentalCavern.Profile profile){
        var h=context.heightAccessor();
        var caps=WorldgenSurfaceCache.caps(generator,context.randomState(),h);
        var adapted=MonumentalCavern.fitDepth(profile,h.getMinY(),h.getMinY()+h.getHeight()-1,caps::cap);
        if(adapted.isEmpty())return Optional.empty();
        profile=adapted.get();
        var key=new Key(generator,context.randomState(),context.seed(),profile,h.getMinY(),h.getHeight());
        CompletableFuture<Optional<Result>> future;
        boolean owner=false;
        synchronized(CACHE){
            future=CACHE.get(key);
            if(future==null){
                future=new CompletableFuture<>();CACHE.put(key,future);owner=true;
                var it=CACHE.entrySet().iterator();
                while(CACHE.size()>3&&it.hasNext()){
                    var e=it.next();if(!e.getKey().equals(key)&&e.getValue().isDone())it.remove();
                }
            }
        }
        if(owner)try{
            long started=System.nanoTime();
            var state=generator.createState(context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET),context.randomState(),context.seed());
            int radius=(int)Math.ceil(Math.max(profile.rx(),profile.rz())*1.14/16)+1;
            var reservation=VanillaReservations.predict(context.registryAccess(),state,context.structureTemplateManager(),generator,
                context.randomState(),context.seed(),profile.cavern(),h,radius);
            var field=new MonumentalCavern.Field(profile,h.getMinY(),h.getMinY()+h.getHeight()-1,caps::cap,reservation);
            var result=MonumentalKingdom.plan(field).filter(p->p.city().districts().size()>=8&&p.city().geometry().blocks().size()>=100000);
            if(result.isPresent()&&Boolean.getBoolean("frostinferno.exportSeededPlan"))SeededCityPlacement.export(result.get());
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_MONUMENTAL_PLAN cave {},{} districts={} masonry={}",profile.x(),profile.z(),
                result.map(p->p.city().districts().size()).orElse(0),result.map(p->p.city().geometry().blocks().size()).orElse(0));
            future.complete(result.map(p->new Result(p,KingdomSectors.split(p))));
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_MONUMENTAL_DURATION cave {},{} ms={}",profile.x(),profile.z(),(System.nanoTime()-started)/1000000);
        }catch(Throwable failure){
            future.completeExceptionally(failure);
            synchronized(CACHE){CACHE.remove(key,future);}
        }
        return future.join();
    }
}
