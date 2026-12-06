package org.frostinferno.worldgen;

import java.util.*;
import java.util.function.Predicate;
import java.nio.file.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Chunk-generation-time adapter. It deliberately refuses any unsafe fragment
 * rather than modifying a protected vanilla structure or a previously saved chunk.
 * The deterministic forecast is shared; no reads or writes of neighboring chunks.
 */
public final class SeededCityPlacement {
    private SeededCityPlacement(){}
    private record Key(NoiseBasedChunkGenerator generator,RandomState random,MegacaveField.Cavern cave,int min,int max){}
    private static final Map<Key,Optional<SeededKingdom.Plan>> CACHE=new LinkedHashMap<>(8,0.75f,true);
    public static boolean enabled(){
        return !NativeKingdomStructure.enabled()&&Boolean.getBoolean("frostinferno.seededCities")&&!Boolean.getBoolean("frostinferno.disableCities")
            &&!Boolean.getBoolean("frostinferno.disableMegacaves");
    }
    private static synchronized Optional<SeededKingdom.Plan> plan(ServerLevel level,NoiseBasedChunkGenerator generator,
            RandomState random,MegacaveField.Cavern cave,ChunkAccess chunk) {
        int min=chunk.getMinY(),max=min+chunk.getHeight()-1;
        var key=new Key(generator,random,cave,min,max);
        var known=CACHE.get(key);
        if(known!=null)return known;
        long start=System.nanoTime();
        var reservation=VanillaReservations.predict(level,generator,random,cave,chunk);
        var result=SeededKingdom.plan(cave,min,max,(x,z)->generator.getBaseHeight(x,z,
            Heightmap.Types.OCEAN_FLOOR_WG,chunk,random),reservation);
        CACHE.put(key,result);
        while(CACHE.size()>4)CACHE.remove(CACHE.keySet().iterator().next());
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_SEEDED_START cave {},{} districts={} blocks={} fragments={} ms={}",
                cave.x(),cave.z(),result.map(p->p.city().districts().size()).orElse(0),
                result.map(p->p.city().geometry().blocks().size()).orElse(0),
                result.map(p->p.fragments().size()).orElse(0),(System.nanoTime()-start)/1_000_000);
        if(Boolean.getBoolean("frostinferno.exportSeededPlan")&&result.isPresent())export(result.get());
        return result;
    }
    static void export(SeededKingdom.Plan plan) {
        var path=Path.of("frost-seeded-plans","cave-"+plan.cave().x()+"_"+plan.cave().z()+".tsv");
        try {
            Files.createDirectories(path.getParent());
            var lines=new ArrayList<String>();
            plan.city().geometry().blocks().forEach((p,s)->lines.add(p.x()+"\t"+p.y()+"\t"+p.z()+"\tminecraft:"+s.name().toLowerCase(Locale.ROOT)));
            for(var p:plan.city().rockWorks().excavations())lines.add(p.x()+"\t"+p.y()+"\t"+p.z()+"\tminecraft:cave_air");
            for(var p:plan.city().geometry().clearance())lines.add(p.x()+"\t"+p.y()+"\t"+p.z()+"\t#air");
            var support=new HashSet<>(plan.city().geometry().anchors());support.addAll(plan.city().rockWorks().retainedShell());
            for(var p:support)lines.add(p.x()+"\t"+p.y()+"\t"+p.z()+"\t#rock");
            lines.sort(String::compareTo);
            lines.addFirst("#districts\t"+plan.city().districts().size());
            var tmp=Files.createTempFile(path.getParent(),"plan-",".tmp");
            try {
                Files.write(tmp,lines);
                Files.move(tmp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            }finally{Files.deleteIfExists(tmp);}
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static BlockPos pos(Pos p){return new BlockPos(p.x(),p.y(),p.z());}
    private static String unsafeReason(ChunkAccess c,Pos p,Predicate<BlockPos> protectedAt) {
        if(protectedAt.test(pos(p)))return "protected or outside native clip";
        int x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ();
        if(p.x()<x0||p.x()>=x0+16||p.z()<z0||p.z()>=z0+16)return "foreign chunk";
        if(p.y()<c.getMinY()+8||p.y()>=c.getMinY()+c.getHeight()-8)return "build height";
        return "surface height="+c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,p.x()-x0,p.z()-z0);
    }
    private static boolean safe(ChunkAccess c,Pos p,Predicate<BlockPos> protectedAt) {
        int x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ();
        return p.x()>=x0&&p.x()<x0+16&&p.z()>=z0&&p.z()<z0+16
            &&p.y()>=c.getMinY()+8&&p.y()<c.getMinY()+c.getHeight()-8
            &&p.y()<=c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,p.x()-x0,p.z()-z0)-24
            &&!protectedAt.test(pos(p));
    }
    private static boolean naturalFluid(BlockState s){return s.is(Blocks.WATER)||s.is(Blocks.LAVA);}
    private static boolean excavatableOrVoid(BlockState s) {
        return s.isAir()||naturalFluid(s)||CityPlacement.excavatableRock(s)
            ||s.is(Blocks.DIRT)||s.is(Blocks.GRAVEL)||s.is(Blocks.MAGMA_BLOCK)
            ||s.is(Blocks.CLAY)||s.is(Blocks.MOSS_BLOCK)||s.is(Blocks.BLUE_ICE)||s.is(Blocks.PACKED_ICE);
    }
    private static boolean reject(ChunkAccess c,Pos p,String reason) {
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").warn("FROST_SEEDED_REJECT chunk={} at={} reason={}",c.getPos(),p,reason);
        return false;
    }
    public static boolean place(ServerLevel level,NoiseBasedChunkGenerator generator,RandomState random,ChunkAccess chunk,
            MegacaveField.Cavern cave,Predicate<BlockPos> protectedAt) {
        int cx=Math.floorDiv(chunk.getPos().getMinBlockX(),16),cz=Math.floorDiv(chunk.getPos().getMinBlockZ(),16);
        if(Math.abs(cx-Math.floorDiv(cave.x(),16))>7||Math.abs(cz-Math.floorDiv(cave.z(),16))>7)return false;
        var plan=plan(level,generator,random,cave,chunk);
        if(plan.isEmpty())return false;
        var fragment=plan.get().fragments().get(new SeededKingdom.ChunkKey(cx,cz));
        if(fragment==null)return false;
        return placeFragment(chunk,fragment,protectedAt,cave.x(),cave.z());
    }
    static boolean placeFragment(ChunkAccess chunk,SeededKingdom.Fragment fragment,
            Predicate<BlockPos> protectedAt,int caveX,int caveZ) {
        int cx=Math.floorDiv(chunk.getPos().getMinBlockX(),16),cz=Math.floorDiv(chunk.getPos().getMinBlockZ(),16);
        var geometry=fragment.geometry();var rock=fragment.rockWorks();
        Map<Pos,BlockState> writes=new HashMap<>();
        // Restore only the precise support and shell required by the planned
        // structure where vanilla caves removed it. Never overwrite mineral veins.
        var supports=new HashSet<>(geometry.anchors());supports.addAll(rock.retainedShell());
        for(var p:supports) {
            if(!safe(chunk,p,protectedAt))return reject(chunk,p,"support "+unsafeReason(chunk,p,protectedAt));
            var s=chunk.getBlockState(pos(p));
            if(CityPlacement.naturalRock(s)&&s.getFluidState().isEmpty())continue;
            if(!excavatableOrVoid(s))return reject(chunk,p,"non-natural support");
            writes.put(p,(p.y()<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState());
        }
        var voids=new HashSet<>(geometry.clearance());voids.addAll(rock.excavations());
        for(var p:voids) {
            if(!safe(chunk,p,protectedAt))return reject(chunk,p,"opening "+unsafeReason(chunk,p,protectedAt));
            var s=chunk.getBlockState(pos(p));
            if(!excavatableOrVoid(s))return reject(chunk,p,"non-excavatable opening "+s);
            if(!s.isAir()||rock.excavations().contains(p))writes.put(p,Blocks.CAVE_AIR.defaultBlockState());
        }
        for(var e:geometry.blocks().entrySet()) {
            var p=e.getKey();
            if(!safe(chunk,p,protectedAt))return reject(chunk,p,"masonry "+unsafeReason(chunk,p,protectedAt));
            var s=chunk.getBlockState(pos(p));
            var intended=CityPlacement.material(e.getValue());
            if(s.equals(intended))continue;
            // During generation, neighboring stone can update the shape of
            // a previously placed stair or wall. Do not reject its fragment.
            if(!e.getValue().fullCube()&&s.is(intended.getBlock())){writes.put(p,intended);continue;}
            if(!excavatableOrVoid(s))return reject(chunk,p,"non-excavatable masonry "+s);
            writes.put(p,CityPlacement.material(e.getValue()));
        }
        // Preflight is complete. All writes are in this generation chunk.
        for(var e:writes.entrySet())chunk.setBlockState(pos(e.getKey()),e.getValue(),0);
        for(var e:writes.entrySet())if(!chunk.getBlockState(pos(e.getKey())).equals(e.getValue()))
            throw new IllegalStateException("Seeded fragment write mismatch "+e.getKey());
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_SEEDED_FRAGMENT cave {},{} chunk {},{} masonry={} excavations={}",
                caveX,caveZ,cx,cz,geometry.blocks().size(),rock.excavations().size());
        return !geometry.blocks().isEmpty()||!rock.excavations().isEmpty();
    }
}
