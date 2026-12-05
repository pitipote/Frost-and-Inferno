package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Chunk-indexed deterministic prototype. The geological field provides a predicted
 * snapshot; the actual Minecraft adapter must separately validate each chunk.
 * No global claim of real-world fit is made by this class. */
public final class CityBlueprint {
    public record Piece(Map<Pos,StoneArchitecture.Stone> blocks,Set<Pos> clearance,Set<Pos> anchors) {
        public Piece { blocks=Map.copyOf(blocks); clearance=Set.copyOf(clearance); anchors=Set.copyOf(anchors); }
    }
    private record Key(int x,int z) {}
    private record Path(Map<Pos,StoneArchitecture.Stone> deck,Set<Pos> clearance,Set<Pos> anchors) {}
    private static final Map<MegacaveField.Cavern,Map<Key,Piece>> CACHE=new LinkedHashMap<>(16,0.75f,true);
    private final MegacaveField.Cavern cave;
    private final CaveSurvey.Terrain terrain;
    private final long seed;
    private CityBlueprint(MegacaveField.Cavern cave) {
        this.cave=cave;this.seed=cave.seed();
        this.terrain=(x,y,z)->MegacaveField.shouldCarve(cave,x,y,z,320,-64,319)
            ?CaveSurvey.Material.AIR:CaveSurvey.Material.ROCK;
    }
    private CityBlueprint(CaveSurvey.Terrain terrain,long seed) {
        this.cave=null;this.terrain=Objects.requireNonNull(terrain);this.seed=seed;
    }
    private boolean air(int x,int y,int z) {
        return terrain.at(x,y,z)==CaveSurvey.Material.AIR;
    }
    private boolean air(Pos p) {return air(p.x(),p.y(),p.z());}
    private Optional<CityPlanner.Site> site(int id,int x,int y,int z,int radius,boolean cliff) {
        int clear=60,n=0,supported=0;
        for(int dx=-radius;dx<=radius;dx+=3) for(int dz=-radius;dz<=radius;dz+=3) {
            if(dx*dx+dz*dz>radius*radius) continue;
            n++;
            if(!air(x+dx,y-1,z+dz)&&!air(x+dx,y-3,z+dz)) supported++;
            int h=0;while(h<60&&air(x+dx,y+h,z+dz))h++;
            clear=Math.min(clear,h);
        }
        double support=(double)supported/n;
        if(clear<(id==0?42:12)||support<(id==0?0.85:0.7))return Optional.empty();
        return Optional.of(new CityPlanner.Site(id,x,y,z,radius,clear,support,cliff));
    }
    private Optional<Path> route(CityPlanner.Site a,CityPlanner.Site b) {return route(a,b,2);}
    private Optional<Path> route(CityPlanner.Site a,CityPlanner.Site b,int halfWidth) {
        double dist=Math.hypot((double)b.x()-a.x(),(double)b.z()-a.z());
        if(dist<1||dist>110) return Optional.empty();
        double begin=Math.min(a.radius(),dist/3),end=dist-Math.min(b.radius(),dist/3);
        if(end<=begin||Math.abs(b.y()-a.y())>(end-begin)/2.0) return Optional.empty();
        int n=(int)Math.ceil(dist*2);
        double nx=-(b.z()-a.z())/dist,nz=(b.x()-a.x())/dist;
        Map<Pos,StoneArchitecture.Stone> deck=new HashMap<>();
        Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>(),walkway=new HashSet<>(),rails=new HashSet<>();
        for(int i=0;i<=n;i++) {
            double t=(double)i/n, d=dist*t;
            double v=Math.max(0,Math.min(1,(d-begin)/(end-begin)));
            int y=(int)Math.round(a.y()+v*(b.y()-a.y()));
            int cx=(int)Math.round(a.x()+t*(b.x()-a.x())),cz=(int)Math.round(a.z()+t*(b.z()-a.z()));
            for(int w=-halfWidth;w<=halfWidth;w++) {
                int x=(int)Math.round(cx+nx*w),z=(int)Math.round(cz+nz*w);
                if(!air(x,y,z))return Optional.empty();
                deck.put(new Pos(x,y,z),DEEPSLATE_TILES);
                for(int h=1;h<=4;h++) {
                    var p=new Pos(x,y+h,z);if(!air(p))return Optional.empty();clear.add(p);
                    if(Math.abs(w)<=1)walkway.add(p);
                    if(h==1&&Math.abs(w)==2&&d>begin+2&&d<end-2&&i%3==0)rails.add(p);
                }
            }
            if(i%24==0||i==n) {
                int pierRadius=halfWidth==2?1:0;
                for(int dx=-pierRadius;dx<=pierRadius;dx++)for(int dz=-pierRadius;dz<=pierRadius;dz++) {
                    int x=cx+dx,z=cz+dz;
                    if(!pier(deck,anchors,x,y-1,z,35))return Optional.empty();
                }
            }
        }
        rails.removeAll(walkway);
        for(var p:rails)if(!deck.containsKey(p))deck.put(p,STONE_BRICKS);
        clear.removeAll(deck.keySet());
        return Optional.of(new Path(deck,clear,anchors));
    }
    /** One unique deck height per horizontal column; diagonal sampling never
     * stacks two competing floor blocks in the same walking column. */
    private Optional<Path> walkingRoute(CityPlanner.Site a,CityPlanner.Site b,int halfWidth) {
        double dx=(double)b.x()-a.x(),dz=(double)b.z()-a.z(),dist=Math.hypot(dx,dz);
        if(dist<1||dist>110)return Optional.empty();
        double begin=Math.min(a.radius(),dist/3),end=dist-Math.min(b.radius(),dist/3);
        if(end<=begin||Math.abs(b.y()-a.y())>(end-begin)/2.0)return Optional.empty();
        double ux=dx/dist,uz=dz/dist;
        int n=(int)Math.ceil(dist*2);
        Map<Column,Integer> heights=new HashMap<>();
        List<Column> centers=new ArrayList<>();
        for(int i=0;i<=n;i++) {
            double d=dist*i/n;
            int cx=(int)Math.round(a.x()+ux*d),cz=(int)Math.round(a.z()+uz*d);
            if(i%24==0||i==n)centers.add(new Column(cx,cz));
            for(int w=-halfWidth;w<=halfWidth;w++) {
                int x=(int)Math.round(cx-uz*w),z=(int)Math.round(cz+ux*w);
                double along=(x-a.x())*ux+(z-a.z())*uz;
                double t=Math.max(0,Math.min(1,(along-begin)/(end-begin)));
                heights.put(new Column(x,z),(int)Math.round(a.y()+t*(b.y()-a.y())));
            }
        }
        Map<Pos,StoneArchitecture.Stone> deck=new HashMap<>();
        Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>();
        for(var e:heights.entrySet()) {
            var p=e.getKey();int y=e.getValue();
            if(!air(p.x(),y,p.z()))return Optional.empty();
            deck.put(new Pos(p.x(),y,p.z()),DEEPSLATE_TILES);
            for(int h=1;h<=4;h++) {
                var q=new Pos(p.x(),y+h,p.z());
                if(!air(q))return Optional.empty();clear.add(q);
            }
        }
        for(var center:centers) {
            var y=heights.get(center);
            if(y==null||!pier(deck,anchors,center.x(),y-1,center.z(),35))return Optional.empty();
        }
        if(!Collections.disjoint(deck.keySet(),clear))return Optional.empty();
        var from=new Pos(a.x(),a.y(),a.z());var to=new Pos(b.x(),b.y(),b.z());
        if(!Walkability.connects(deck,terrain,from,to))return Optional.empty();
        return Optional.of(new Path(deck,clear,anchors));
    }
    private Optional<Path> flexibleRoute(CityPlanner.Site a,CityPlanner.Site b) {
        var direct=walkingRoute(a,b,2);
        if(direct.isPresent())return direct;
        direct=walkingRoute(a,b,1);
        if(direct.isPresent())return direct;
        double dx=(double)b.x()-a.x(),dz=(double)b.z()-a.z(),dist=Math.hypot(dx,dz);
        if(dist<12||dist>110)return Optional.empty();
        for(int offset:new int[]{8,-8,16,-16,24,-24}) {
            int x=(int)Math.round((a.x()+b.x())*0.5-dz/dist*offset);
            int z=(int)Math.round((a.z()+b.z())*0.5+dx/dist*offset);
            for(int dy:new int[]{0,3,-3}) {
                int y=(a.y()+b.y())/2+dy;
                var mid=new CityPlanner.Site(-1,x,y,z,0,5,1.0,false);
                var left=walkingRoute(a,mid,1);
                if(left.isEmpty())continue;
                var right=walkingRoute(mid,b,1);
                if(right.isEmpty())continue;
                Map<Pos,StoneArchitecture.Stone> deck=new HashMap<>(left.get().deck);
                deck.putAll(right.get().deck);
                Set<Pos> clear=new HashSet<>(left.get().clearance);clear.addAll(right.get().clearance);
                Set<Pos> anchors=new HashSet<>(left.get().anchors);anchors.addAll(right.get().anchors);
                if(!Collections.disjoint(deck.keySet(),clear))continue;
                anchors.removeAll(deck.keySet());
                if(!Walkability.connects(deck,terrain,new Pos(a.x(),a.y(),a.z()),new Pos(b.x(),b.y(),b.z())))continue;
                return Optional.of(new Path(deck,clear,anchors));
            }
        }
        return Optional.empty();
    }
    /** Extra pedestrian links between exposed, already reachable street edges.
     * The district tree remains the mandatory connectivity backbone. Extra
     * streets cannot remove masonry or consume the clearance of an existing
     * building, and are not represented as new districts. */
    public static SurveyedCity addStreetLinks(SurveyedCity base,CaveSurvey.Terrain terrain,long seed,int limit) {
        if(limit<0||limit>6)throw new IllegalArgumentException("Invalid street-link limit");
        if(limit==0)return base;
        var g=new CityBlueprint(terrain,seed);
        var royal=base.districts().getFirst().site();
        var root=new Pos(royal.x(),royal.y(),royal.z());
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var works=base.rockWorks();
        if(!works.excavations().isEmpty())throw new IllegalArgumentException("Add streets before cliff work");
        var floors=Walkability.reachable(blocks,terrain,root);
        List<Pos> ends=new ArrayList<>();
        for(var p:floors) {
            if(base.districts().stream().noneMatch(d->Math.abs(p.y()-d.site().y())<=2))continue;
            if(Math.hypot((double)p.x()-royal.x(),(double)p.z()-royal.z())<royal.radius()+3)continue;
            if(Math.floorMod(p.x()+p.z(),4)!=0)continue;
            if(!blocks.containsKey(new Pos(p.x()+1,p.y(),p.z()))||
               !blocks.containsKey(new Pos(p.x()-1,p.y(),p.z()))||
               !blocks.containsKey(new Pos(p.x(),p.y(),p.z()+1))||
               !blocks.containsKey(new Pos(p.x(),p.y(),p.z()-1)))ends.add(p);
        }
        ends.sort(Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y));
        if(ends.size()>512) {
            var sampled=new ArrayList<Pos>();
            for(int j=0;j<512;j++)sampled.add(ends.get(j*ends.size()/512));
            ends=sampled;
        }
        record Link(Pos a,Pos b,double length){}
        List<Link> options=new ArrayList<>();
        for(int j=0;j<ends.size();j++)for(int k=j+1;k<ends.size();k++) {
            var a=ends.get(j);var b=ends.get(k);
            double distance=Math.hypot((double)a.x()-b.x(),(double)a.z()-b.z());
            if(distance<10||distance>42||Math.abs(a.y()-b.y())>distance/3)continue;
            options.add(new Link(a,b,distance+Math.abs(a.y()-b.y())*2));
        }
        options.sort(Comparator.comparingDouble(Link::length)
            .thenComparing(l->l.a,Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y))
            .thenComparing(l->l.b,Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y)));
        int added=0,tried=0;
        Set<Pos> used=new HashSet<>();
        for(var option:options) {
            if(added>=limit||tried++>=1600)break;
            if(used.contains(option.a)||used.contains(option.b))continue;
            var a=new CityPlanner.Site(-1,option.a.x(),option.a.y(),option.a.z(),0,5,1,false);
            var b=new CityPlanner.Site(-2,option.b.x(),option.b.y(),option.b.z(),0,5,1,false);
            var route=g.walkingRoute(a,b,1);
            if(route.isEmpty())continue;
            var path=route.get();
            if(!Collections.disjoint(path.clearance,blocks.keySet()))continue;
            var fresh=new HashMap<>(path.deck);
            fresh.keySet().removeAll(blocks.keySet());
            if(fresh.size()<12||!Collections.disjoint(fresh.keySet(),clear)
                ||!Collections.disjoint(fresh.keySet(),anchors))continue;
            // Keep at least six genuinely new walkable floor cells so this is
            // an extra route rather than merely decorative foundation infill.
            int newFloors=0;
            for(var p:fresh.keySet())if(path.clearance.contains(new Pos(p.x(),p.y()+1,p.z())))newFloors++;
            if(newFloors<6)continue;
            var combined=new HashMap<>(blocks);combined.putAll(fresh);
            var nextClear=new HashSet<>(clear);nextClear.addAll(path.clearance);
            var nextAnchors=new HashSet<>(anchors);nextAnchors.addAll(path.anchors);
            var city=new SurveyedCity(base.districts(),base.routes(),new Piece(combined,nextClear,nextAnchors),works);
            if(!Walkability.audit(city,terrain).complete())continue;
            blocks=combined;clear=nextClear;anchors=nextAnchors;used.add(option.a);used.add(option.b);added++;
        }
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_STREET_LINKS added={} attempts={} extraBlocks={}",
                added,Math.min(tried,1600),blocks.size()-base.geometry().blocks().size());
        return new SurveyedCity(base.districts(),base.routes(),new Piece(blocks,clear,anchors),works);
    }
    private boolean pier(Map<Pos,StoneArchitecture.Stone> out,Set<Pos> anchors,int x,int y,int z,int maxDepth) {
        List<Pos> pending=new ArrayList<>();
        for(int d=0;d<=maxDepth;d++) {
            var p=new Pos(x,y-d,z);
            var material=terrain.at(p.x(),p.y(),p.z());
            if(material==CaveSurvey.Material.ROCK) {
                anchors.add(p);for(var q:pending)out.putIfAbsent(q,POLISHED_DEEPSLATE);return true;
            }
            if(material!=CaveSurvey.Material.AIR)return false;
            pending.add(p);
        }
        return false;
    }
    private Optional<Piece> building(CityPlanner.District d) {
        var site=d.site();
        Map<Pos,StoneArchitecture.Stone> out=new HashMap<>(StoneArchitecture.generate(d,seed).blocks());
        if(out.keySet().stream().anyMatch(p->!air(p)))return Optional.empty();
        Set<Pos> anchors=new HashSet<>(),clear=new HashSet<>();
        for(var p:List.copyOf(out.keySet())) {
            if(p.y()!=site.y())continue;
            // Each floor column is checked for solid support, and short gaps receive masonry.
            if(!pier(out,anchors,p.x(),p.y()-1,p.z(),12))return Optional.empty();
        }
        // Validate only real building interiors and local headroom, not the empty
        // sky above a low roof up to the tallest tower in the district.
        clear.addAll(buildingClearance(out,site.y()));
        if(clear.stream().anyMatch(p->!air(p)))return Optional.empty();
        return Optional.of(new Piece(out,clear,anchors));
    }
    private record Column(int x,int z) {}
    static Set<Pos> buildingClearance(Map<Pos,StoneArchitecture.Stone> masonry,int floorY) {
        Map<Column,Integer> top=new HashMap<>();
        for(var p:masonry.keySet()) {
            if(p.y()>=floorY)top.merge(new Column(p.x(),p.z()),p.y(),Math::max);
        }
        Set<Pos> clear=new HashSet<>();
        for(var p:masonry.keySet()) {
            if(p.y()!=floorY)continue;
            int ceiling=Math.max(floorY+4,top.get(new Column(p.x(),p.z())));
            for(int y=floorY+1;y<=ceiling;y++) {
                var q=new Pos(p.x(),y,p.z());
                if(!masonry.containsKey(q))clear.add(q);
            }
        }
        return clear;
    }
    private static long pair(int a,int b) {
        return ((long)Math.min(a,b)<<32)|(Math.max(a,b)&0xffffffffL);
    }
    private static boolean crosses(CityPlanner.Site a,CityPlanner.Site b,CityPlanner.Site other) {
        if(other.id()==a.id()||other.id()==b.id())return false;
        double dx=(double)b.x()-a.x(),dz=(double)b.z()-a.z(),den=dx*dx+dz*dz;
        if(den==0)return true;
        double t=((other.x()-a.x())*dx+(other.z()-a.z())*dz)/den;
        if(t<=0||t>=1)return false;
        double dist=Math.hypot(other.x()-a.x()-t*dx,other.z()-a.z()-t*dz);
        return dist<other.radius()+3;
    }
    private boolean cliff(CityPlanner.Site s) {
        int r=s.radius()+3;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            int rock=0;
            for(int y=1;y<=10;y++)if(!air(s.x()+d[0]*r,s.y()+y,s.z()+d[1]*r))rock++;
            if(rock>=8)return true;
        }
        return false;
    }
    private Map<Key,Piece> generate() {
        var center=site(0,cave.x(),cave.y()-14,cave.z(),28,false);
        if(center.isEmpty())center=site(0,cave.x(),cave.y()-14,cave.z(),24,false);
        if(center.isEmpty())return Map.of();
        var palace=center.get();
        List<CityPlanner.Site> sites=new ArrayList<>();sites.add(palace);
        List<CityPlanner.Route> routes=new ArrayList<>();
        Map<Long,Path> paths=new HashMap<>();
        int id=1;
        for(var t:MegacaveField.terraces(cave)) {
            var candidate=site(id++,t.x(),t.y(),t.z(),Math.min(t.radius()-2,18),false);
            if(candidate.isEmpty())continue;
            var s=candidate.get();
            if(cliff(s))s=new CityPlanner.Site(s.id(),s.x(),s.y(),s.z(),s.radius(),s.clearance(),s.support(),true);
            sites.add(s);
        }
        for(int i=0;i<sites.size();i++)for(int j=i+1;j<sites.size();j++) {
            var a=sites.get(i);var b=sites.get(j);
            double distance=Math.hypot((double)a.x()-b.x(),(double)a.z()-b.z());
            if(distance<a.radius()+b.radius()+4||distance>110)continue;
            if(sites.stream().anyMatch(s->crosses(a,b,s)))continue;
            var path=route(a,b);
            if(path.isEmpty())continue;
            paths.put(pair(a.id(),b.id()),path.get());
            routes.add(new CityPlanner.Route(a.id(),b.id(),distance+2*Math.abs(a.y()-b.y())));
        }
        var plan=CityPlanner.plan(sites,routes,cave.seed(),10);
        if(plan.isEmpty())return Map.of();
        var first=building(plan.get().districts().getFirst());
        if(first.isEmpty())return Map.of();
        Map<Pos,StoneArchitecture.Stone> blocks=new HashMap<>(first.get().blocks());
        Set<Pos> clear=new HashSet<>(first.get().clearance()),anchors=new HashSet<>(first.get().anchors());
        int districts=1;
        Set<Integer> built=new HashSet<>();built.add(palace.id());
        for(var d:plan.get().districts()) {
            if(d.kind()==CityPlanner.Kind.PALACE)continue;
            int did=d.site().id();
            var link=plan.get().connections().stream().filter(e->(e.from()==did&&built.contains(e.to()))||(e.to()==did&&built.contains(e.from()))).findFirst();
            if(link.isEmpty())continue;
            var b=building(d);var path=paths.get(pair(link.get().from(),link.get().to()));
            if(b.isEmpty()||path==null)continue;
            blocks.putAll(b.get().blocks());clear.addAll(b.get().clearance());anchors.addAll(b.get().anchors());
            for(var p:path.clearance)blocks.remove(p); // planned doorway, never an actual block removal
            blocks.putAll(path.deck);clear.addAll(path.clearance);anchors.addAll(path.anchors);districts++;built.add(did);
        }
        if(districts<2)return Map.of();
        clear.removeAll(blocks.keySet());anchors.removeAll(blocks.keySet());
        Map<Key,Map<Pos,StoneArchitecture.Stone>> byBlock=new HashMap<>();
        Map<Key,Set<Pos>> byClear=new HashMap<>(),byAnchor=new HashMap<>();
        for(var e:blocks.entrySet())byBlock.computeIfAbsent(key(e.getKey()),k->new HashMap<>()).put(e.getKey(),e.getValue());
        for(var p:clear)byClear.computeIfAbsent(key(p),k->new HashSet<>()).add(p);
        for(var p:anchors)byAnchor.computeIfAbsent(key(p),k->new HashSet<>()).add(p);
        Map<Key,Piece> result=new HashMap<>();
        Set<Key> keys=new HashSet<>(byBlock.keySet());keys.addAll(byClear.keySet());keys.addAll(byAnchor.keySet());
        for(var k:keys)result.put(k,new Piece(byBlock.getOrDefault(k,Map.of()),byClear.getOrDefault(k,Set.of()),byAnchor.getOrDefault(k,Set.of())));
        return Map.copyOf(result);
    }
    /** Complete connected blueprint for an immutable, measured terrain snapshot.
     * Unlike the legacy predicted chunk cache, this method selects sites from
     * actual survey data and rejects unsuitable buildings and corridors BEFORE returning.
     * The caller must guarantee a stable snapshot and perform a final atomic preflight.
     * This pure method never loads chunks or writes blocks.
     */
    public record RockWorks(Set<Pos> excavations,Set<Pos> replacements,Set<Pos> retainedShell) {
        public RockWorks {
            excavations=Set.copyOf(excavations);replacements=Set.copyOf(replacements);
            retainedShell=Set.copyOf(retainedShell);
            if(!Collections.disjoint(excavations,replacements)||!Collections.disjoint(excavations,retainedShell)
                ||!Collections.disjoint(replacements,retainedShell))
                throw new IllegalArgumentException("Overlapping cliff rock works");
        }
        public static RockWorks empty(){return new RockWorks(Set.of(),Set.of(),Set.of());}
    }
    public record SurveyedCity(List<CityPlanner.District> districts,
                              List<CityPlanner.Route> routes,Piece geometry,RockWorks rockWorks) {
        public SurveyedCity(List<CityPlanner.District> districts,List<CityPlanner.Route> routes,Piece geometry) {
            this(districts,routes,geometry,RockWorks.empty());
        }
        public SurveyedCity {
            districts=List.copyOf(districts);routes=List.copyOf(routes);
            Objects.requireNonNull(rockWorks);
            if(!geometry.blocks().keySet().containsAll(rockWorks.replacements())
                ||!Collections.disjoint(geometry.blocks().keySet(),rockWorks.excavations())
                ||!Collections.disjoint(geometry.blocks().keySet(),rockWorks.retainedShell())
                ||!Collections.disjoint(geometry.clearance(),rockWorks.excavations())
                ||!Collections.disjoint(geometry.anchors(),rockWorks.excavations())
                ||!Collections.disjoint(geometry.anchors(),rockWorks.replacements()))
                throw new IllegalArgumentException("Cliff works conflict with city geometry");
        }
    }
    public static Optional<SurveyedCity> planSurveyed(CaveSurvey.Terrain snapshot,
            CaveSurvey.Bounds bounds,long seed,int maximumDistricts) {
        return planSurveyed(snapshot,bounds,seed,maximumDistricts,
            (bounds.minX()+bounds.maxX())/2,(bounds.minZ()+bounds.maxZ())/2,80);
    }
    public static Optional<SurveyedCity> planSurveyed(CaveSurvey.Terrain snapshot,
            CaveSurvey.Bounds bounds,long seed,int maximumDistricts,int palaceX,int palaceZ,int palaceRadius) {
        if(maximumDistricts<2||maximumDistricts>12||palaceRadius<16||palaceRadius>128)
            throw new IllegalArgumentException("Invalid measured city bounds");
        CaveSurvey.Terrain bounded=(x,y,z)->bounds.contains(x,y,z)
            ?Objects.requireNonNullElse(snapshot.at(x,y,z),CaveSurvey.Material.BLOCKED)
            :CaveSurvey.Material.BLOCKED;
        var scan=CaveSurvey.scan(bounded,bounds);
        var g=new CityBlueprint(bounded,seed);
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_SURVEY_SITES sites={} large={} routes={}",scan.sites().size(),
                scan.sites().stream().filter(s->s.radius()>=24&&s.clearance()>=42).count(),scan.routes().size());
        // Keep alternative sites so failure of a large building does not invalidate the entire city.
        var candidates=scan.sites().stream().filter(s->s.radius()>=24&&s.clearance()>=42&&!s.cliff()
                &&Math.hypot((double)s.x()-palaceX,(double)s.z()-palaceZ)<=palaceRadius)
            .sorted(Comparator.<CityPlanner.Site>comparingDouble(s->Math.hypot((double)s.x()-palaceX,(double)s.z()-palaceZ)-s.radius())
                .thenComparing(Comparator.comparingInt(CityPlanner.Site::clearance).reversed())
                .thenComparingInt(CityPlanner.Site::id)).limit(12).toList();
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_SURVEY_PALACES candidates={}",candidates.size());
        SurveyedCity best=null;
        for(var palace:candidates) {
            var primary=new CityPlanner.District(palace,CityPlanner.Kind.PALACE);
            var first=g.building(primary);
            if(first.isEmpty())continue;
            List<CityPlanner.District> districts=new ArrayList<>();districts.add(primary);
            List<CityPlanner.Route> links=new ArrayList<>();
            Set<Integer> ids=new HashSet<>();ids.add(palace.id());
            Set<Integer> rejected=new HashSet<>();
            Map<Pos,StoneArchitecture.Stone> blocks=new HashMap<>(first.get().blocks());
            Set<Pos> clear=new HashSet<>(first.get().clearance()),anchors=new HashSet<>(first.get().anchors());
            Map<Integer,CityPlanner.Site> sites=new HashMap<>();
            for(var s:scan.sites())sites.put(s.id(),s);
            var edges=scan.routes().stream().sorted(Comparator.comparingDouble(CityPlanner.Route::cost)
                .thenComparingInt(CityPlanner.Route::from).thenComparingInt(CityPlanner.Route::to)).toList();
            while(districts.size()<maximumDistricts) {
                boolean added=false;
                for(var edge:edges) {
                    boolean from=ids.contains(edge.from()),to=ids.contains(edge.to());
                    if(from==to)continue;
                    var a=sites.get(from?edge.from():edge.to());
                    var b=sites.get(from?edge.to():edge.from());
                    if(rejected.contains(b.id()))continue;
                    if(districts.stream().anyMatch(d->{
                        var s=d.site();
                        return Math.hypot((double)s.x()-b.x(),(double)s.z()-b.z())<s.radius()+b.radius()+4;
                    }))continue;
                    if(districts.stream().anyMatch(d->crosses(a,b,d.site())))continue;
                    var path=g.flexibleRoute(a,b);
                    if(path.isEmpty())continue;
                    CityPlanner.Kind kind=b.cliff()?CityPlanner.Kind.CLIFF_HOMES:
                        districts.size()==1?CityPlanner.Kind.GATE:
                        districts.size()%4==3&&b.clearance()>=30?CityPlanner.Kind.TOWER:
                        districts.size()%4==2&&b.radius()>=12?CityPlanner.Kind.HALL:CityPlanner.Kind.RESIDENCES;
                    var district=new CityPlanner.District(b,kind);
                    var piece=g.building(district);
                    if(piece.isEmpty()) {
                        district=new CityPlanner.District(b,CityPlanner.Kind.RESIDENCES);
                        piece=g.building(district);
                    }
                    if(piece.isEmpty()){rejected.add(b.id());continue;}
                    var p=piece.get();var bridge=path.get();
                    if(p.blocks().keySet().stream().anyMatch(q->blocks.containsKey(q)||clear.contains(q)))continue;
                    if(p.clearance().stream().anyMatch(blocks::containsKey))continue;
                    // Existing masonry may only be opened in the corridor through its endpoint district.
                    boolean obstructed=false;
                    for(var q:bridge.clearance) {
                        if(blocks.containsKey(q)&&Math.hypot((double)q.x()-a.x(),(double)q.z()-a.z())>a.radius()) {
                            obstructed=true;break;
                        }
                    }
                    if(obstructed)continue;
                    blocks.putAll(p.blocks());clear.addAll(p.clearance());anchors.addAll(p.anchors());
                    bridge.clearance.forEach(blocks::remove);
                    blocks.putAll(bridge.deck);clear.addAll(bridge.clearance);anchors.addAll(bridge.anchors);
                    districts.add(district);links.add(edge);ids.add(b.id());added=true;break;
                }
                if(!added)break;
            }
            if(districts.size()<2)continue;
            clear.removeAll(blocks.keySet());anchors.removeAll(blocks.keySet());
            if(blocks.keySet().stream().anyMatch(p->!g.air(p))||clear.stream().anyMatch(p->!g.air(p))
                ||anchors.stream().anyMatch(p->bounded.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK))continue;
            var result=new SurveyedCity(districts,links,new Piece(blocks,clear,anchors));
            if(!Walkability.audit(result,bounded).complete())continue;
            if(best==null||result.districts().size()>best.districts().size())best=result;
            if(districts.size()==maximumDistricts)break;
        }
        return Optional.ofNullable(best);
    }
    private record FitKey(int id,CityPlanner.Kind kind) {}
    private record Attachment(CityPlanner.District from,CaveSurvey.RankedSite to,double cost) {}
    /** Exact adaptive placement on measured sites; compact variants and detours
     * are allowed, but never substitute unknown, water or protected blocks for air.
     */
    public static Optional<SurveyedCity> planFlexible(CaveSurvey.Terrain snapshot,CaveSurvey.Bounds bounds,
            long seed,int maximumDistricts,int palaceX,int palaceZ,int palaceRadius) {
        if(maximumDistricts<2||maximumDistricts>12)throw new IllegalArgumentException("Invalid district limit");
        CaveSurvey.Terrain bounded=(x,y,z)->bounds.contains(x,y,z)
            ?Objects.requireNonNullElse(snapshot.at(x,y,z),CaveSurvey.Material.BLOCKED)
            :CaveSurvey.Material.BLOCKED;
        var g=new CityBlueprint(bounded,seed);
        var scan=CaveSurvey.flexibleSites(bounded,bounds,palaceX,palaceZ,palaceRadius);
        var log=org.slf4j.LoggerFactory.getLogger("frostinferno");
        boolean debug=Boolean.getBoolean("frostinferno.worldgenDebug");
        if(debug)log.info("FROST_FLEXIBLE_SITES palaces={} districts={}",scan.palaces().size(),scan.districts().size());
        Map<FitKey,Optional<Piece>> fits=new HashMap<>();
        Map<Long,Optional<Path>> pathCache=new HashMap<>();
        SurveyedCity best=null;
        int validPalaces=0,routeAttempts=0;
        for(var royal:scan.palaces()) {
            var palace=royal.site();
            var primary=new CityPlanner.District(palace,CityPlanner.Kind.PALACE);
            var first=g.building(primary);
            if(first.isEmpty())continue;
            validPalaces++;
            List<CityPlanner.District> districts=new ArrayList<>();districts.add(primary);
            List<CityPlanner.Route> routes=new ArrayList<>();
            Set<Integer> ids=new HashSet<>();ids.add(palace.id());
            Map<Pos,StoneArchitecture.Stone> blocks=new HashMap<>(first.get().blocks());
            Set<Pos> clear=new HashSet<>(first.get().clearance()),anchors=new HashSet<>(first.get().anchors());
            int attempts=0;
            while(districts.size()<maximumDistricts&&attempts<120) {
                List<Attachment> options=new ArrayList<>();
                for(var from:districts)for(var candidate:scan.districts()) {
                    var a=from.site();var b=candidate.site();
                    if(ids.contains(b.id()))continue;
                    if(b.radius()>palace.radius()||b.clearance()>palace.clearance()-3)continue;
                    double distance=Math.hypot((double)a.x()-b.x(),(double)a.z()-b.z());
                    if(distance<a.radius()+b.radius()+3||distance>92||Math.abs(a.y()-b.y())>24)continue;
                    if(districts.stream().anyMatch(d->{
                        var s=d.site();
                        return Math.hypot((double)s.x()-b.x(),(double)s.z()-b.z())<s.radius()+b.radius()+3||crosses(a,b,s);
                    }))continue;
                    double cost=distance+Math.abs(a.y()-b.y())*2-b.radius()*1.25-candidate.quality()*0.06;
                    options.add(new Attachment(from,candidate,cost));
                }
                options.sort(Comparator.comparingDouble(Attachment::cost)
                    .thenComparingInt(a->a.from.site().id()).thenComparingInt(a->a.to.site().id()));
                boolean added=false;
                for(var option:options) {
                    if(attempts>=120)break;
                    var a=option.from.site();var b=option.to.site();
                    CityPlanner.Kind kind=b.cliff()?CityPlanner.Kind.CLIFF_HOMES:
                        districts.size()==1?CityPlanner.Kind.GATE:
                        districts.size()%4==3&&b.clearance()>=22?CityPlanner.Kind.TOWER:
                        districts.size()%4==2&&b.radius()>=10?CityPlanner.Kind.HALL:CityPlanner.Kind.RESIDENCES;
                    var d=new CityPlanner.District(b,kind);
                    var fit=fits.computeIfAbsent(new FitKey(b.id(),kind),key->g.building(new CityPlanner.District(b,key.kind)));
                    if(fit.isEmpty()) {
                        kind=CityPlanner.Kind.RESIDENCES;d=new CityPlanner.District(b,kind);
                        fit=fits.computeIfAbsent(new FitKey(b.id(),kind),key->g.building(new CityPlanner.District(b,key.kind)));
                    }
                    if(fit.isEmpty())continue;
                    var piece=fit.get();
                    if(piece.blocks().keySet().stream().anyMatch(q->blocks.containsKey(q)||clear.contains(q))
                        ||piece.clearance().stream().anyMatch(blocks::containsKey))continue;
                    var key=pair(a.id(),b.id());
                    attempts++;routeAttempts++;
                    var path=pathCache.computeIfAbsent(key,k->g.flexibleRoute(a,b));
                    if(path.isEmpty())continue;
                    var bridge=path.get();
                    boolean obstructed=false;
                    for(var q:bridge.clearance)if(blocks.containsKey(q)
                        &&Math.hypot((double)q.x()-a.x(),(double)q.z()-a.z())>a.radius()) {obstructed=true;break;}
                    if(obstructed)continue;
                    // Do not fill previously reserved route headroom outside the new approach.
                    for(var q:bridge.deck.keySet())if(clear.contains(q)
                        &&Math.hypot((double)q.x()-a.x(),(double)q.z()-a.z())>a.radius()) {obstructed=true;break;}
                    if(obstructed)continue;
                    Map<Pos,StoneArchitecture.Stone> trial=new HashMap<>(blocks);
                    trial.putAll(piece.blocks());
                    bridge.clearance.forEach(trial::remove);trial.putAll(bridge.deck);
                    List<CityPlanner.District> trialDistricts=new ArrayList<>(districts);trialDistricts.add(d);
                    List<CityPlanner.Route> trialRoutes=new ArrayList<>(routes);
                    trialRoutes.add(new CityPlanner.Route(a.id(),b.id(),Math.max(1,option.cost)));
                    var trialCity=new SurveyedCity(trialDistricts,trialRoutes,new Piece(trial,Set.of(),Set.of()));
                    if(!Walkability.audit(trialCity,bounded).complete())continue;
                    blocks.clear();blocks.putAll(trial);
                    clear.addAll(piece.clearance());anchors.addAll(piece.anchors());
                    clear.addAll(bridge.clearance);anchors.addAll(bridge.anchors);
                    districts.add(d);ids.add(b.id());
                    routes.add(trialRoutes.getLast());
                    added=true;break;
                }
                if(!added)break;
            }
            if(districts.size()<2)continue;
            clear.removeAll(blocks.keySet());anchors.removeAll(blocks.keySet());
            if(blocks.keySet().stream().anyMatch(p->!g.air(p))||clear.stream().anyMatch(p->!g.air(p))
                ||anchors.stream().anyMatch(p->bounded.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK))continue;
            var result=new SurveyedCity(districts,routes,new Piece(blocks,clear,anchors));
            if(best==null||result.districts().size()>best.districts().size()
                ||result.districts().size()==best.districts().size()
                &&result.geometry().blocks().size()>best.geometry().blocks().size())best=result;
            if(districts.size()==maximumDistricts||validPalaces>=10&&best!=null)break;
        }
        if(debug)log.info("FROST_FLEXIBLE_RESULT viablePalaces={} routeAttempts={} bestDistricts={}",
            validPalaces,routeAttempts,best==null?0:best.districts().size());
        return Optional.ofNullable(best);
    }
    private static Key key(Pos p) {return new Key(Math.floorDiv(p.x(),16),Math.floorDiv(p.z(),16));}
    public static synchronized Optional<Piece> piece(MegacaveField.Cavern cave,int chunkX,int chunkZ) {
        var pieces=CACHE.get(cave);
        if(pieces==null) {
            pieces=new CityBlueprint(cave).generate();CACHE.put(cave,pieces);
            while(CACHE.size()>4)CACHE.remove(CACHE.keySet().iterator().next());
        }
        return Optional.ofNullable(pieces.get(new Key(chunkX,chunkZ)));
    }
}
