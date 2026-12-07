package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** A versioned, deterministic kingdom start. The cave and city are planned from
 * a read-only geological forecast, never from neighboring loaded chunks.
 * A local worldgen adapter must still protect the actual terrain and structures.
 */
public final class SeededKingdom {
    public static final int GENERATION_VERSION=1;
    public record ChunkKey(int x,int z) {}
    @FunctionalInterface public interface Surface {int height(int x,int z);}
    @FunctionalInterface public interface Reservation {boolean blocked(int x,int y,int z);}
    public record Fragment(CityBlueprint.Piece geometry,CityBlueprint.RockWorks rockWorks) {}
    public record Plan(MegacaveField.Cavern cave,CityBlueprint.SurveyedCity city,Map<ChunkKey,Fragment> fragments) {
        public Plan {fragments=Map.copyOf(fragments);}
    }
    private SeededKingdom(){}
    public static ChunkKey key(Pos p){return new ChunkKey(Math.floorDiv(p.x(),16),Math.floorDiv(p.z(),16));}
    private static final class Part {
        final Map<Pos,StoneArchitecture.Stone> blocks=new HashMap<>();
        final Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>(),cuts=new HashSet<>(),replacements=new HashSet<>(),shell=new HashSet<>();
        Fragment freeze(){return new Fragment(new CityBlueprint.Piece(blocks,clear,anchors),
            new CityBlueprint.RockWorks(cuts,replacements,shell));}
    }
    /** The Silent Crown is abandoned: no working artificial light.
     * Remove both types of lantern from every final blueprint, including
     * the civic, residential, native and reference generation paths.
     * Retain the masonry brackets, pedestals and empty light niches. */
    static CityBlueprint.SurveyedCity extinguish(CityBlueprint.SurveyedCity city){
        var lights=city.geometry().blocks().entrySet().stream().filter(e->
            e.getValue()==StoneArchitecture.Stone.LANTERN||e.getValue()==StoneArchitecture.Stone.SOUL_LANTERN)
            .map(Map.Entry::getKey).toList();
        if(lights.isEmpty())return city;
        var blocks=new HashMap<>(city.geometry().blocks());
        var clear=new HashSet<>(city.geometry().clearance());
        var cuts=new HashSet<>(city.rockWorks().excavations());
        var replacements=new HashSet<>(city.rockWorks().replacements());
        for(var q:lights){
            blocks.remove(q);
            // A lamp previously substituted for geological rock must
            // become an explicitly excavated empty niche, not refill.
            if(replacements.remove(q)){cuts.add(q);clear.remove(q);}
            else clear.add(q);
        }
        clear.removeAll(cuts);
        System.out.println("V24_DARK_CITY removedLightBlocks="+lights.size()+" activeArtificialLights=0");
        return new CityBlueprint.SurveyedCity(city.districts(),city.routes(),
            new CityBlueprint.Piece(blocks,clear,city.geometry().anchors()),
            new CityBlueprint.RockWorks(cuts,replacements,city.rockWorks().retainedShell()));
    }
    public static Plan partition(MegacaveField.Cavern cave,CityBlueprint.SurveyedCity city) {
        city=extinguish(city);
        Map<ChunkKey,Part> parts=new HashMap<>();
        java.util.function.Function<Pos,Part> at=p->parts.computeIfAbsent(key(p),k->new Part());
        city.geometry().blocks().forEach((p,s)->at.apply(p).blocks.put(p,s));
        city.geometry().clearance().forEach(p->at.apply(p).clear.add(p));
        city.geometry().anchors().forEach(p->at.apply(p).anchors.add(p));
        city.rockWorks().excavations().forEach(p->at.apply(p).cuts.add(p));
        city.rockWorks().replacements().forEach(p->at.apply(p).replacements.add(p));
        city.rockWorks().retainedShell().forEach(p->at.apply(p).shell.add(p));
        Map<ChunkKey,Fragment> result=new HashMap<>();
        parts.forEach((k,p)->result.put(k,p.freeze()));
        return new Plan(cave,city,result);
    }
    /** Generator-derived ceiling per 16x16 tile. Used on both sides of
     * chunk borders during carving and planning; the extra 12 blocks of
     * margin account for variation between base height and real surface. */
    public static final class SurfaceCaps {
        private final Surface surface;
        private final Map<ChunkKey,Integer> caps;
        public SurfaceCaps(Surface surface){this(surface,new java.util.concurrent.ConcurrentHashMap<>());}
        public SurfaceCaps(Surface surface,Map<ChunkKey,Integer> cache){this.surface=Objects.requireNonNull(surface);this.caps=Objects.requireNonNull(cache);}
        public int cap(int x,int z) {
            var key=new ChunkKey(Math.floorDiv(x,16),Math.floorDiv(z,16));
            return caps.computeIfAbsent(key,k->{
                int top=Integer.MAX_VALUE;
                for(int dz:new int[]{0,8,15})for(int dx:new int[]{0,8,15})
                    top=Math.min(top,surface.height(k.x()*16+dx,k.z()*16+dz));
                return top-40;
            });
        }
        public boolean inside(MegacaveField.Cavern cave,int x,int y,int z,int minY,int maxY) {
            return MegacaveField.shouldCarve(cave,x,y,z,cap(x,z)+24,minY,maxY);
        }
    }
    /** Forecast the same dry envelope used during carving. The surface height
     * is sampled from the active generator, not from chunks or player edits.
     * Each 16x16 tile uses nine cached samples plus a sixteen-block safety margin.
     */
    public static TerrainSnapshot forecast(MegacaveField.Cavern cave,int minY,int maxY,Surface surface) {
        return forecast(cave,minY,maxY,surface,(x,y,z)->false);
    }
    public static TerrainSnapshot forecast(MegacaveField.Cavern cave,int minY,int maxY,Surface surface,Reservation reservation) {
        int cx=Math.floorDiv(cave.x(),16),cz=Math.floorDiv(cave.z(),16),r=7;
        int low=Math.max(minY+8,cave.y()-cave.ry()-6),high=Math.min(maxY-8,cave.y()+cave.ry()+6);
        if(high-low<48)throw new IllegalArgumentException("Insufficient geological height");
        var bounds=new CaveSurvey.Bounds((cx-r)*16,low,(cz-r)*16,(cx+r+1)*16-1,high,(cz+r+1)*16-1);
        var caps=new SurfaceCaps(surface);
        int[] tops=new int[225];
        CaveEnvelope[] envelopes=new CaveEnvelope[225];
        int i=0;
        for(int z=cz-r;z<=cz+r;z++)for(int x=cx-r;x<=cx+r;x++,i++) {
            tops[i]=caps.cap(x*16,z*16);
            envelopes[i]=new CaveEnvelope(x*16,z*16,low,high,
                (a,b,c)->caps.inside(cave,a,b,c,minY,maxY));
        }
        return TerrainSnapshot.captureCells(bounds,(x,y,z)->{
            int k=(Math.floorDiv(z,16)-cz+r)*15+Math.floorDiv(x,16)-cx+r;
            if(y>tops[k]||reservation.blocked(x,y,z))return TerrainSnapshot.BLOCKED;
            return envelopes[k].zone(x,y,z)==CaveEnvelope.Zone.INTERIOR
                ?TerrainSnapshot.AIR:TerrainSnapshot.PLAIN_ROCK;
        });
    }
    public static Optional<Plan> plan(MegacaveField.Cavern cave,int minY,int maxY,Surface surface) {
        return plan(cave,minY,maxY,surface,(x,y,z)->false);
    }
    public static Optional<Plan> plan(MegacaveField.Cavern cave,int minY,int maxY,Surface surface,Reservation reservation) {
        if(Math.min(maxY-8,cave.y()+cave.ry()+6)-Math.max(minY+8,cave.y()-cave.ry()-6)<48)
            return Optional.empty();
        var forecast=forecast(cave,minY,maxY,surface,reservation);
        var bounds=forecast.bounds();
        var core=CityBlueprint.planSurveyed(forecast,bounds,cave.seed(),10,cave.x(),cave.z(),45);
        if(core.isEmpty())core=CityBlueprint.planFlexible(forecast,bounds,cave.seed(),10,cave.x(),cave.z(),45);
        // A protected vanilla underground structure can occupy the central
        // pedestal. Try the surrounding natural terraces before abandoning.
        if(core.isEmpty())core=CityBlueprint.planFlexible(forecast,bounds,cave.seed(),10,cave.x(),cave.z(),72);
        if(core.isEmpty())core=CityBlueprint.planFlexible(forecast,bounds,cave.seed(),10,cave.x(),cave.z(),96);
        if(core.isEmpty())return Optional.empty();
        var royal=RoyalPrecinct.enrich(core.get(),forecast,cave.seed(),3);
        var housing=UrbanInfill.enrich(royal,forecast,cave.seed(),8);
        var streets=CityBlueprint.addStreetLinks(housing,forecast,cave.seed(),4);
        var city=CliffInfill.enrich(streets,forecast,cave.seed(),6,true);
        if(!Walkability.audit(city,forecast).complete())throw new IllegalStateException("Disconnected predicted kingdom");
        for(var p:city.geometry().blocks().keySet()) {
            boolean replacement=city.rockWorks().replacements().contains(p);
            if(replacement?!forecast.excavatable(p.x(),p.y(),p.z()):forecast.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)
                throw new IllegalStateException("Invalid predicted masonry "+p);
        }
        for(var p:city.geometry().clearance())if(forecast.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)
            throw new IllegalStateException("Invalid predicted clearance "+p);
        for(var p:city.rockWorks().excavations())if(!forecast.excavatable(p.x(),p.y(),p.z()))
            throw new IllegalStateException("Invalid predicted excavation "+p);
        for(var p:city.geometry().anchors())if(forecast.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)
            throw new IllegalStateException("Invalid predicted anchor "+p);
        for(var p:city.rockWorks().retainedShell())if(forecast.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)
            throw new IllegalStateException("Invalid predicted shell "+p);
        return Optional.of(partition(cave,city));
    }
}
