package org.frostinferno.worldgen;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import static org.frostinferno.worldgen.MinecraftTerrainSnapshot.ChunkKey;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Experimental whole-cave survey coordinator. Disabled by default.
 * Only considers observed carved chunks (optionally recovered from a journal) that are FULL and loaded.
 * Never forces chunk loads or overwrites non-air. Opt-in survival mode permits distant players only.
 * A restart discards uncheckpointed observations. Not yet a production survival lifecycle.
 */
public final class CitySurveyCoordinator {
    private static final Logger LOG=LoggerFactory.getLogger("frostinferno");
    public static final int CHUNK_RADIUS=7;
    public static int surveyRadius(MegacaveField.Cavern c){return MegacaveField.isAbyssal(c)?9:CHUNK_RADIUS;}
    private static final Map<ServerLevel,State> WORLDS=new WeakHashMap<>();
    private record Mask(int minY,int height,BitSet bits) {
        boolean protectedAt(int x,int y,int z) {
            int ly=y-minY;
            return ly<0||ly>=height||bits.get(ly*256+Math.floorMod(z,16)*16+Math.floorMod(x,16));
        }
    }
    private static final class Pending {
        final MegacaveField.Cavern cave;
        final int minCX,minCZ,side;
        final Map<ChunkKey,Mask> masks=new HashMap<>();
        CompletableFuture<Optional<CityBlueprint.SurveyedCity>> future;
        int attempts;
        long retryAfter;
        TerrainSnapshot.Builder capture;
        CaveSurvey.Bounds captureBounds;
        long captureStart,captureMaxNanos;
        int captureTicks;
        int journalCount;
        Pending(MegacaveField.Cavern c) {
            cave=c;int radius=surveyRadius(c);side=radius*2+1;minCX=Math.floorDiv(c.x(),16)-radius;minCZ=Math.floorDiv(c.z(),16)-radius;
        }
        boolean contains(int cx,int cz){return cx>=minCX&&cx<minCX+side&&cz>=minCZ&&cz<minCZ+side;}
    }
    private static final class State {
        final Map<MegacaveField.Cavern,Pending> pending=new LinkedHashMap<>();
        final Set<MegacaveField.Cavern> finished=new HashSet<>();
        boolean journalRestored;
    }
    private CitySurveyCoordinator(){}
    public static boolean enabled() {
        return (MegacaveField.abyssal()||Boolean.getBoolean("frostinferno.surveyCities"))&&!Boolean.getBoolean("frostinferno.disableCities")
            &&!Boolean.getBoolean("frostinferno.disableMegacaves");
    }
    public static synchronized void record(ServerLevel level,MegacaveField.Cavern cave,
                                           int x0,int z0,int minY,int height,boolean[] protection) {
        if(!enabled()||!MegacaveField.hasKingdom(cave))return;
        int cx=Math.floorDiv(x0,16),cz=Math.floorDiv(z0,16);
        int radius=surveyRadius(cave);
        if(Math.abs(cx-Math.floorDiv(cave.x(),16))>radius||Math.abs(cz-Math.floorDiv(cave.z(),16))>radius)return;
        var state=WORLDS.computeIfAbsent(level,l->new State());
        if(state.finished.contains(cave))return;
        var pending=state.pending.get(cave);
        if(pending==null) {
            if(state.pending.size()>=4)return;
            pending=new Pending(cave);state.pending.put(cave,pending);
        }
        var key=new ChunkKey(cx,cz);
        BitSet bits=new BitSet();
        for(int i=0;i<protection.length;i++)if(protection[i])bits.set(i);
        var previous=pending.masks.put(key,new Mask(minY,height,bits));
        if(previous!=null&&(previous.minY()!=minY||previous.height()!=height||!previous.bits().equals(bits)))pending.journalCount=-1;
    }
    private static synchronized List<Pending> pending(ServerLevel level) {
        var state=WORLDS.get(level);
        return state==null?List.of():List.copyOf(state.pending.values());
    }
    private static synchronized Map<ChunkKey,Mask> masks(Pending p) {
        return p.masks.size()==p.side*p.side?Map.copyOf(p.masks):Map.of();
    }
    private static void finish(ServerLevel level,Pending p) {
        synchronized(CitySurveyCoordinator.class) {
            var state=WORLDS.get(level);
            if(state!=null){state.pending.remove(p.cave);state.finished.add(p.cave);}
        }
        if(persistentEnabled())try{journal(level).remove(p.cave.x(),p.cave.z());}
        catch(java.io.IOException e){LOG.warn("Could not remove finished pending survey checkpoint",e);}
    }
    private static boolean persistentEnabled() {
        return MegacaveField.abyssal()||Boolean.getBoolean("frostinferno.persistentSurveys");
    }
    private static SurveyJournal journal(ServerLevel level) {
        return new SurveyJournal(level.getServer().getWorldPath(LevelResource.ROOT));
    }
    private static synchronized boolean needsRestore(ServerLevel level) {
        var state=WORLDS.computeIfAbsent(level,l->new State());
        if(state.journalRestored)return false;
        state.journalRestored=true;return true;
    }
    private static synchronized int mergeCheckpoint(ServerLevel level,SurveyJournal.Checkpoint cp) {
        var state=WORLDS.computeIfAbsent(level,l->new State());
        if(state.finished.contains(cp.cave()))return 0;
        var p=state.pending.get(cp.cave());
        if(p==null) {
            if(state.pending.size()>=4)return 0;
            p=new Pending(cp.cave());state.pending.put(cp.cave(),p);
        }
        int before=p.masks.size();
        for(var e:cp.entries())p.masks.putIfAbsent(new ChunkKey(e.x(),e.z()),new Mask(e.minY(),e.height(),e.protection()));
        p.journalCount=cp.entries().size();
        return p.masks.size()-before;
    }
    private static void restoreJournal(ServerLevel level) {
        if(!persistentEnabled()||!needsRestore(level))return;
        try {
            var j=journal(level);
            for(var path:j.files()) {
                try {
                    var cp=j.read(path);var c=cp.cave();
                    if(!MegacaveField.candidateAt(level.getSeed(),c.x(),c.z()).filter(c::equals).isPresent())continue;
                    if(ledger(level).status(c.x(),c.z())!=CityBuildLedger.Status.UNCLAIMED) {
                        j.remove(c.x(),c.z());continue;
                    }
                    int restored=mergeCheckpoint(level,cp);
                    if(restored>0)LOG.info("FROST_JOURNAL_RESTORED cave {},{} masks={}",c.x(),c.z(),restored);
                }catch(java.io.IOException|RuntimeException e){LOG.warn("Invalid pending survey ignored: "+path,e);}
            }
        }catch(java.io.IOException e){LOG.warn("Pending survey discovery failed",e);}
    }
    private static synchronized SurveyJournal.Checkpoint checkpoint(Pending p) {
        if(p.masks.isEmpty()||p.masks.size()==p.journalCount)return null;
        var entries=new ArrayList<SurveyJournal.Entry>();
        for(var e:p.masks.entrySet()) {
            var m=e.getValue();var k=e.getKey();
            entries.add(new SurveyJournal.Entry(k.x(),k.z(),m.minY,m.height,m.bits));
        }
        entries.sort(Comparator.comparingInt(SurveyJournal.Entry::x).thenComparingInt(SurveyJournal.Entry::z));
        return new SurveyJournal.Checkpoint(p.cave,entries);
    }
    public static void checkpointOnSave(ServerLevel level) {
        if(enabled()&&level.dimension().equals(Level.OVERWORLD))checkpointPending(level);
    }
    private static void checkpointPending(ServerLevel level) {
        if(!persistentEnabled())return;
        for(var p:pending(level)) {
            var cp=checkpoint(p);if(cp==null)continue;
            try {
                journal(level).write(cp);
                p.journalCount=cp.entries().size();
                LOG.info("FROST_JOURNAL_SAVED cave {},{} masks={}",p.cave.x(),p.cave.z(),p.journalCount);
            }catch(java.io.IOException e){LOG.warn("Pending survey checkpoint failed",e);}
        }
    }
    private static void permanentlySkip(ServerLevel level,Pending p) {
        if(!persistentEnabled())return;
        try {
            var l=ledger(level);
            if(l.claim(p.cave.x(),p.cave.z()))l.complete(p.cave.x(),p.cave.z(),false);
        }catch(java.io.IOException e){LOG.error("Could not persist skipped cave; removing pending checkpoint",e);}
    }
    private static Map<ChunkKey,ChunkAccess> loaded(ServerLevel level,Pending p) {
        Map<ChunkKey,ChunkAccess> out=new HashMap<>();
        for(int x=p.minCX;x<p.minCX+p.side;x++)for(int z=p.minCZ;z<p.minCZ+p.side;z++) {
            var c=level.getChunkSource().getChunkNow(x,z);
            if(c==null)return Map.of();
            out.put(new ChunkKey(x,z),c);
        }
        return out;
    }
    private static Predicate<BlockPos> protection(Pending p,Map<ChunkKey,Mask> masks) {
        Mask[] array=new Mask[p.side*p.side];
        for(var e:masks.entrySet())array[(e.getKey().z()-p.minCZ)*p.side+e.getKey().x()-p.minCX]=e.getValue();
        return pos->{
            int x=Math.floorDiv(pos.getX(),16)-p.minCX,z=Math.floorDiv(pos.getZ(),16)-p.minCZ;
            if(x<0||x>=p.side||z<0||z>=p.side)return true;
            Mask mask=array[z*p.side+x];
            return mask==null||mask.protectedAt(pos.getX(),pos.getY(),pos.getZ());
        };
    }
    private static CaveSurvey.Bounds bounds(Pending p,Map<ChunkKey,ChunkAccess> chunks) {
        var c=chunks.values().iterator().next();
        int y0=Math.max(c.getMinY()+8,p.cave.y()-p.cave.ry()-6);
        int y1=Math.min(c.getMinY()+c.getHeight()-9,p.cave.y()+p.cave.ry()+6);
        if(MegacaveField.isAbyssal(p.cave)) {
            // Bounded royal precinct survey: do not allocate a snapshot of the entire cavern.
            int floor=MegacaveField.royalFloor(p.cave);
            y0=Math.max(y0,floor-32);
            y1=Math.min(y1,floor+136);
        }
        return new CaveSurvey.Bounds(p.minCX*16,y0,p.minCZ*16,
            (p.minCX+p.side)*16-1,y1,(p.minCZ+p.side)*16-1);
    }
    private static boolean survivalEnabled() {
        return MegacaveField.abyssal()||Boolean.getBoolean("frostinferno.survivalCities");
    }
    private static boolean playerNear(ServerLevel level,Pending p) {
        for(var player:level.players()) {
            if(ConstructionGuard.near(p.minCX*16,(p.minCX+p.side)*16-1,
                p.cave.y()-p.cave.ry()-6,p.cave.y()+p.cave.ry()+6,
                p.minCZ*16,(p.minCZ+p.side)*16-1,player.getX(),player.getY(),player.getZ())) {
                int x=(int)Math.floor(player.getX()),z=(int)Math.floor(player.getZ());
                var chunk=level.getChunkSource().getChunkNow(Math.floorDiv(x,16),Math.floorDiv(z,16));
                Integer surface=chunk==null?null:chunk.getHeight(Heightmap.Types.OCEAN_FLOOR,
                    Math.floorMod(x,16),Math.floorMod(z,16));
                if(ConstructionGuard.underground(player.getY(),surface))return true;
            }
        }
        return false;
    }
    /** Server thread only, at end of level tick. */
    public static void tick(ServerLevel level) {
        if(!enabled()||!level.dimension().equals(Level.OVERWORLD))return;
        restoreJournal(level);
        if(!survivalEnabled()&&!level.players().isEmpty())return;
        if(survivalEnabled()) {
            // Observe every tick, not only the slower planning interval.
            // Never return to a candidate whose underground area has been visited.
            for(var p:pending(level))if(playerNear(level,p)) {
                if(p.future!=null)p.future.cancel(false);
                LOG.info("FROST_SURVEY_VISITED cave {},{}; candidate abandoned",p.cave.x(),p.cave.z());
                permanentlySkip(level,p);
                finish(level,p);
            }
        }
        if(level.getGameTime()%100==0)checkpointPending(level);
        var items=pending(level);
        // Keep only one active capture or plan per dimension. Resolve every
        // chunk again each tick; never retain live chunk references off-thread.
        for(var p:items)if(p.capture!=null) {
            var chunks=loaded(level,p);
            if(chunks.isEmpty()) {
                p.capture=null;p.captureBounds=null;p.retryAfter=level.getGameTime()+100;
                LOG.info("FROST_CAPTURE_PAUSED cave {},{} chunks unloaded",p.cave.x(),p.cave.z());
                return;
            }
            try {
                long start=System.nanoTime();
                var reader=MinecraftTerrainSnapshot.reader(p.captureBounds,chunks,protection(p,masks(p)));
                int budget=level.players().isEmpty()?8_000_000:3_000_000;
                int cap=level.players().isEmpty()?262144:65536;
                int read=0;
                do {read+=p.capture.step(reader,8192);}
                while(!p.capture.complete()&&read<cap&&System.nanoTime()-start<budget);
                p.captureTicks++;
                p.captureMaxNanos=Math.max(p.captureMaxNanos,System.nanoTime()-start);
                if(p.capture.complete()) {
                    var snapshot=p.capture.finish();var b=p.captureBounds;
                    p.capture=null;p.captureBounds=null;
                    p.attempts++;
                    LOG.info("FROST_SURVEY_CAPTURE cave {},{} chunks={} ms={} incremental=true",p.cave.x(),p.cave.z(),chunks.size(),
                        (System.nanoTime()-p.captureStart)/1_000_000);
                    LOG.info("FROST_CAPTURE_TIMING cave {},{} ticks={} maxSliceMs={}",p.cave.x(),p.cave.z(),p.captureTicks,p.captureMaxNanos/1_000_000.0);
                    var cave=p.cave;
                    p.future=CompletableFuture.supplyAsync(()->plan(snapshot,b,cave));
                }
            }catch(RuntimeException e) {
                LOG.error("Incremental terrain capture failed",e);
                finish(level,p);
            }
            return;
        }
        if(level.getGameTime()%100!=0)return;
        // Finish a running survey before starting another one in this world.
        for(var p:items)if(p.future!=null) {
            if(!p.future.isDone())return;
            var chunks=loaded(level,p);
            if(chunks.isEmpty()) {
                // A completed plan for unloaded terrain must not starve other candidates.
                p.future=null;p.attempts=0;p.retryAfter=level.getGameTime()+100;
                continue;
            }
            try {
                var result=p.future.join();
                if(result.isEmpty()) {
                    LOG.info("FROST_SURVEY_EMPTY cave {},{}",p.cave.x(),p.cave.z());
                } else {
                    CommitResult outcome=commit(level,p,result.get(),chunks,protection(p,masks(p)));
                    if(outcome==CommitResult.SUCCESS) {
                        LOG.info("FROST_SURVEY_CITY cave {},{} districts={} blocks={}",
                            p.cave.x(),p.cave.z(),result.get().districts().size(),result.get().geometry().blocks().size());
                    } else if(outcome==CommitResult.STALE&&p.attempts<3) {
                        LOG.info("FROST_SURVEY_RETRY cave {},{} attempt={}",p.cave.x(),p.cave.z(),p.attempts+1);
                        p.future=null;p.retryAfter=level.getGameTime()+100;
                        return;
                    } else LOG.warn("FROST_SURVEY_REJECT cave {},{} outcome={}",p.cave.x(),p.cave.z(),outcome);
                }
            } catch(RuntimeException e) {
                LOG.error("Measured city survey failed",e);
                LOG.warn("FROST_SURVEY_REJECT cave {},{} outcome=EXCEPTION",p.cave.x(),p.cave.z());
            }
            finish(level,p);
            return;
        }
        for(var p:items) {
            if(level.getGameTime()<p.retryAfter)continue;
            var mask=masks(p);if(mask.isEmpty())continue;
            var chunks=loaded(level,p);if(chunks.isEmpty())continue;
            try {
                if(ledger(level).status(p.cave.x(),p.cave.z())!=CityBuildLedger.Status.UNCLAIMED) {
                    LOG.info("FROST_SURVEY_ALREADY_CLAIMED cave {},{}",p.cave.x(),p.cave.z());
                    finish(level,p);continue;
                }
                long time=System.nanoTime();
                var b=bounds(p,chunks);
                if((survivalEnabled()&&!level.players().isEmpty()
                    ||Boolean.getBoolean("frostinferno.incrementalSurvey"))&&p.attempts<2) {
                    p.capture=new TerrainSnapshot.Builder(b);
                    p.captureBounds=b;p.captureStart=time;p.captureTicks=0;p.captureMaxNanos=0;
                    LOG.info("FROST_CAPTURE_BEGIN cave {},{} cells={}",p.cave.x(),p.cave.z(),p.capture.total());
                    return;
                }
                // With players online, never revert to an unbounded same-tick
                // capture after repeated failures. Instead retry incrementally.
                if(survivalEnabled()&&!level.players().isEmpty()) {
                    p.capture=new TerrainSnapshot.Builder(b);p.captureBounds=b;p.captureStart=time;p.captureTicks=0;p.captureMaxNanos=0;
                    return;
                }
                var snapshot=MinecraftTerrainSnapshot.capture(b,chunks,protection(p,mask));
                p.attempts++;
                LOG.info("FROST_SURVEY_CAPTURE cave {},{} chunks={} ms={}",p.cave.x(),p.cave.z(),chunks.size(),
                    (System.nanoTime()-time)/1_000_000);
                var cave=p.cave;
                if(p.attempts>=3&&level.players().isEmpty()) {
                    // Last bounded retry in an empty experimental world: snapshot, plan and
                    // preflight in one server tick. Avoid a further fluid-tick race.
                    // Deliberately not allowed when players are online.
                    if(!level.players().isEmpty())return;
                    LOG.info("FROST_SURVEY_SYNC_FINAL cave {},{}",cave.x(),cave.z());
                    var result=plan(snapshot,b,cave);
                    if(result.isEmpty())LOG.info("FROST_SURVEY_EMPTY cave {},{}",cave.x(),cave.z());
                    else {
                        CommitResult outcome=commit(level,p,result.get(),chunks,protection(p,mask));
                        if(outcome==CommitResult.SUCCESS)LOG.info("FROST_SURVEY_CITY cave {},{} districts={} blocks={}",
                            cave.x(),cave.z(),result.get().districts().size(),result.get().geometry().blocks().size());
                        else LOG.warn("FROST_SURVEY_REJECT cave {},{} outcome={}",cave.x(),cave.z(),outcome);
                    }
                    finish(level,p);
                } else p.future=CompletableFuture.supplyAsync(()->plan(snapshot,b,cave));
            }catch(RuntimeException|java.io.IOException e){LOG.error("Could not capture measured cave",e);finish(level,p);}
            return;
        }
    }
    private static Optional<CityBlueprint.SurveyedCity> plan(TerrainSnapshot snapshot,CaveSurvey.Bounds b,MegacaveField.Cavern cave) {
        var counts=snapshot.counts();
        LOG.info("FROST_SURVEY_COUNTS cave {},{} air={} rock={} blocked={}",cave.x(),cave.z(),counts.air(),counts.rock(),counts.blocked());
        if(Boolean.getBoolean("frostinferno.exportSurvey")) {
            try {
                snapshot.write(java.nio.file.Path.of("frost-surveys","cave-"+cave.x()+"_"+cave.z()+".bin.gz"));
            }catch(java.io.IOException e){LOG.warn("Survey export failed",e);}
        }
        var strict=MegacaveField.isAbyssal(cave)?Optional.<CityBlueprint.SurveyedCity>empty():CityBlueprint.planSurveyed(snapshot,b,cave.seed(),10,cave.x(),cave.z(),45);
        var core=strict.isPresent()?strict:CityBlueprint.planFlexible(snapshot,b,cave.seed(),MegacaveField.isAbyssal(cave)?12:10,cave.x(),cave.z(),45);
        return core.map(city->RoyalPrecinct.enrich(city,snapshot,cave.seed(),3))
            .map(city->UrbanInfill.enrich(city,snapshot,cave.seed(),8))
            .map(city->CityBlueprint.addStreetLinks(city,snapshot,cave.seed(),4))
            .map(city->(MegacaveField.isAbyssal(cave)||Boolean.getBoolean("frostinferno.cliffCities"))
                ?CliffInfill.enrich(city,snapshot,cave.seed(),6):city);
    }
    private static boolean matches(Map<ChunkKey,ChunkAccess> chunks,Predicate<BlockPos> protectedAt,Pos p,boolean rock) {
        var c=chunks.get(new ChunkKey(Math.floorDiv(p.x(),16),Math.floorDiv(p.z(),16)));
        var pos=new BlockPos(p.x(),p.y(),p.z());
        String reason=null;
        if(c==null)reason="missing chunk";
        else if(p.y()<c.getMinY()+8||p.y()>=c.getMinY()+c.getHeight()-8)reason="vertical bounds";
        else if(p.y()>c.getHeight(Heightmap.Types.OCEAN_FLOOR,Math.floorMod(p.x(),16),Math.floorMod(p.z(),16))-24)reason="surface buffer";
        else if(protectedAt.test(pos))reason="protected volume";
        else {
            var s=c.getBlockState(pos);
            if(!s.getFluidState().isEmpty())reason="fluid "+s;
            else if(!(rock?CityPlacement.naturalRock(s):s.isAir()))reason="unexpected block "+s;
        }
        if(reason!=null)LOG.warn("FROST_SURVEY_STALE at={} expected={} reason={}",p,rock?"rock":"air",reason);
        return reason==null;
    }
    private static CityBuildLedger ledger(ServerLevel level) {
        return new CityBuildLedger(level.getServer().getWorldPath(LevelResource.ROOT));
    }
    private enum CommitResult { SUCCESS, STALE, WRITE_FAILED, ALREADY_CLAIMED }
    private record Write(BlockPos pos,BlockState oldState,BlockState newState) {}
    private static boolean entityCollision(ServerLevel level,Pending p,Set<Pos> occupied) {
        var box=new AABB(p.minCX*16,p.cave.y()-p.cave.ry()-8,p.minCZ*16,
            (p.minCX+p.side)*16,p.cave.y()+p.cave.ry()+9,(p.minCZ+p.side)*16);
        for(var e:level.getEntities((Entity)null,box,entity->!entity.isSpectator())) {
            var b=e.getBoundingBox();
            int x0=Math.max(p.minCX*16,(int)Math.floor(b.minX));
            int x1=Math.min((p.minCX+p.side)*16-1,(int)Math.ceil(b.maxX)-1);
            int z0=Math.max(p.minCZ*16,(int)Math.floor(b.minZ));
            int z1=Math.min((p.minCZ+p.side)*16-1,(int)Math.ceil(b.maxZ)-1);
            int y0=Math.max(p.cave.y()-p.cave.ry()-8,(int)Math.floor(b.minY));
            int y1=Math.min(p.cave.y()+p.cave.ry()+8,(int)Math.ceil(b.maxY)-1);
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
                if(occupied.contains(new Pos(x,y,z)))return true;
        }
        return false;
    }
    private static CommitResult commit(ServerLevel level,Pending p,CityBlueprint.SurveyedCity city,
                                  Map<ChunkKey,ChunkAccess> chunks,Predicate<BlockPos> protectedAt) {
        if((!survivalEnabled()&&!level.players().isEmpty())||playerNear(level,p))return CommitResult.STALE;
        var geometry=city.geometry();
        var rock=city.rockWorks();
        Set<Pos> changed=new HashSet<>(geometry.blocks().keySet());changed.addAll(rock.excavations());
        for(var player:level.players())for(var q:changed)
            if(ConstructionGuard.nearMasonry(player.getX(),player.getY(),player.getZ(),q)) {
                LOG.info("FROST_SURVEY_DEFER cave {},{} player near masonry",p.cave.x(),p.cave.z());
                return CommitResult.STALE;
            }
        if(entityCollision(level,p,changed)) {
            LOG.info("FROST_SURVEY_DEFER cave {},{} entity intersects proposed masonry",p.cave.x(),p.cave.z());
            return CommitResult.STALE;
        }
        for(var q:geometry.anchors())if(!matches(chunks,protectedAt,q,true))return CommitResult.STALE;
        for(var q:rock.retainedShell())if(!matches(chunks,protectedAt,q,true))return CommitResult.STALE;
        var naturalCuts=new HashSet<>(rock.excavations());naturalCuts.addAll(rock.replacements());
        for(var q:naturalCuts) {
            if(!matches(chunks,protectedAt,q,true))return CommitResult.STALE;
            if(!CityPlacement.excavatableRock(level.getBlockState(new BlockPos(q.x(),q.y(),q.z())))) {
                LOG.warn("FROST_SURVEY_STALE at={} reason=non-excavatable stone",q);
                return CommitResult.STALE;
            }
        }
        for(var q:geometry.clearance())if(!matches(chunks,protectedAt,q,false))return CommitResult.STALE;
        var entries=new ArrayList<>(geometry.blocks().entrySet());
        entries.sort(Comparator.<Map.Entry<Pos,StoneArchitecture.Stone>>comparingInt(e->e.getKey().y())
            .thenComparingInt(e->e.getKey().x()).thenComparingInt(e->e.getKey().z()));
        List<Write> writes=new ArrayList<>();
        for(var e:entries) {
            var q=e.getKey();if(!matches(chunks,protectedAt,q,rock.replacements().contains(q)))return CommitResult.STALE;
            var pos=new BlockPos(q.x(),q.y(),q.z());
            writes.add(new Write(pos,level.getBlockState(pos),CityPlacement.material(e.getValue())));
        }
        // Install the lining and floor first, then open the chamber. All old
        // states were read during preflight on the same server thread.
        var excavations=new ArrayList<>(rock.excavations());
        excavations.sort(Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z));
        for(var q:excavations) {
            var pos=new BlockPos(q.x(),q.y(),q.z());
            writes.add(new Write(pos,level.getBlockState(pos),Blocks.CAVE_AIR.defaultBlockState()));
        }
        if(writes.isEmpty())return CommitResult.WRITE_FAILED;
        var ledger=ledger(level);
        try {
            if(!ledger.claim(p.cave.x(),p.cave.z()))return CommitResult.ALREADY_CLAIMED;
        }catch(java.io.IOException e) {
            LOG.error("Cannot persist city claim; no world blocks written",e);
            return CommitResult.WRITE_FAILED;
        }
        int applied=0;
        try {
            for(var w:writes) {
                if(!level.setBlock(w.pos,w.newState,2|16))throw new IllegalStateException("Block write refused");
                applied++;
            }
            // Verify every planned block before reporting success, not just probe samples.
            for(var w:writes)if(!level.getBlockState(w.pos).equals(w.newState))
                throw new IllegalStateException("Post-write verification failed at "+w.pos);
            for(var q:rock.retainedShell())if(!matches(chunks,protectedAt,q,true))
                throw new IllegalStateException("Retained rock shell changed at "+q);
            LOG.info("FROST_SURVEY_EXCAVATION cave {},{} excavated={} replaced={} shell={}",
                p.cave.x(),p.cave.z(),rock.excavations().size(),rock.replacements().size(),rock.retainedShell().size());
            LOG.info("FROST_SURVEY_AUDIT cave {},{} verified={}/{}",p.cave.x(),p.cave.z(),entries.size(),entries.size());
        } catch(RuntimeException failure) {
            // Best-effort rollback of only the blocks written by this transaction.
            for(int i=applied-1;i>=0;i--) {
                var w=writes.get(i);
                if(level.getBlockState(w.pos).equals(w.newState))level.setBlock(w.pos,w.oldState,2|16);
            }
            LOG.error("Measured city transaction failed; durable claim retained for manual inspection",failure);
            return CommitResult.WRITE_FAILED;
        }
        try {
            ledger.complete(p.cave.x(),p.cave.z(),true);
        }catch(java.io.IOException e) {
            LOG.error("City placed but ledger completion failed; claim retained",e);
            return CommitResult.WRITE_FAILED;
        }
        for(var q:excavations)LOG.info("FROST_EXCAVATION_PROBE {} {} {} minecraft:cave_air",q.x(),q.y(),q.z());
        Set<ChunkKey> sampled=new HashSet<>();
        for(int i=entries.size()-1;i>=0&&sampled.size()<12;i--) {
            var e=entries.get(i);var q=e.getKey();
            if(sampled.add(new ChunkKey(Math.floorDiv(q.x(),16),Math.floorDiv(q.z(),16))))
                LOG.info("FROST_SURVEY_PROBE {} {} {} minecraft:{}",q.x(),q.y(),q.z(),e.getValue().name().toLowerCase(Locale.ROOT));
        }
        return writes.isEmpty()?CommitResult.WRITE_FAILED:CommitResult.SUCCESS;
    }
}
