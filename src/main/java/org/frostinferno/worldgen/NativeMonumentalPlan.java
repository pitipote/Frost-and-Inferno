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
    // Retain only chunk-owned fragments, not the duplicate million-block aggregate.
    public record Result(Map<KingdomSectors.Sector,Map<SeededKingdom.ChunkKey,SeededKingdom.Fragment>> sectors){}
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
            if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_RESERVATION_DURATION ms={}",(System.nanoTime()-started)/1000000);
            var field=new MonumentalCavern.Field(profile,h.getMinY(),h.getMinY()+h.getHeight()-1,caps::cap,reservation);
            var result=MonumentalKingdom.plan(field).filter(p->p.city().districts().size()>=8&&p.city().geometry().blocks().size()>=100000);
            if(result.isPresent()&&Boolean.getBoolean("frostinferno.exportSeededPlan")){
                SeededCityPlacement.export(result.get());
                exportCavernProbes(field,result.get());
            }
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_MONUMENTAL_PLAN cave {},{} districts={} masonry={}",profile.x(),profile.z(),
                result.map(p->p.city().districts().size()).orElse(0),result.map(p->p.city().geometry().blocks().size()).orElse(0));
            future.complete(result.map(p->new Result(KingdomSectors.split(p))));
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_MONUMENTAL_DURATION cave {},{} ms={}",profile.x(),profile.z(),(System.nanoTime()-started)/1000000);
        }catch(Throwable failure){
            future.completeExceptionally(failure);
            synchronized(CACHE){CACHE.remove(key,future);}
        }
        return future.join();
    }
    /** Deterministic independent air samples distributed around the chamber.
     * Exclude every planned fragment and vanilla reservation: this tests the
     * surrounding geology, rather than architecture that restores its own air. */
    private static void exportCavernProbes(MonumentalCavern.Field field,SeededKingdom.Plan plan)
            throws java.io.IOException {
        var p=field.profile();
        var rows=new ArrayList<String>();
        rows.add("#profile\t"+p.x()+"\t"+p.y()+"\t"+p.z()+"\t"+p.rx()+"\t"+p.ry()+"\t"+p.rz());
        for(int ray=0;ray<12;ray++){
            double angle=ray*Math.PI/6;
            for(int ring=0;ring<3;ring++){
                double fraction=new double[]{0.45,0.65,0.83}[ring];
                for(int offset:new int[]{0,-16,16,-32,32}){
                    int x=p.x()+(int)Math.round(Math.cos(angle)*p.rx()*fraction-Math.sin(angle)*offset);
                    int z=p.z()+(int)Math.round(Math.sin(angle)*p.rz()*fraction+Math.cos(angle)*offset);
                    if(plan.fragments().containsKey(new SeededKingdom.ChunkKey(Math.floorDiv(x,16),Math.floorDiv(z,16))))continue;
                    var col=field.column(x,z);
                    int span=col.roof()-col.floor();
                    if(span<36)continue;
                    var probes=new ArrayList<String>();
                    for(int i=1;i<=3;i++){
                        int y=col.floor()+span*i/4;
                        if(field.at(x,y,z)!=CaveSurvey.Material.AIR)break;
                        probes.add(ray+"\t"+ring+"\t"+x+"\t"+y+"\t"+z);
                    }
                    if(probes.size()!=3)continue;
                    rows.addAll(probes);break;
                }
            }
        }
        var dir=java.nio.file.Path.of("frost-seeded-plans");
        java.nio.file.Files.createDirectories(dir);
        var target=dir.resolve("geology-"+p.x()+"_"+p.z()+".tsv");
        var tmp=java.nio.file.Files.createTempFile(dir,"geology-",".tmp");
        try{
            java.nio.file.Files.write(tmp,rows);
            java.nio.file.Files.move(tmp,target,java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }finally{java.nio.file.Files.deleteIfExists(tmp);}
    }
}
