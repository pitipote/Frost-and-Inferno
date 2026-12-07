package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Attach substantial excavated neighborhoods to reachable urban streets.
 * Every accepted gallery must preserve existing architecture, supporting
 * rock and previous galleries. Candidate ordering is seed-deterministic. */
public final class MonumentalCliffDistricts {
    private MonumentalCliffDistricts(){}
    private record Candidate(Pos street,int dx,int dz,int front,int height,long rank){}
    private static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);
    }
    private static boolean intersects(Set<Pos> small,Set<Pos> large){
        for(var p:small)if(large.contains(p))return true;return false;
    }
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,long seed,int limit){
        return enrich(base,terrain,seed,limit,false);
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,long seed,int limit,boolean flankPriority){
        if(limit<0||limit>16)throw new IllegalArgumentException("Invalid cliff district limit");
        if(limit==0)return base;
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var cuts=new HashSet<>(base.rockWorks().excavations());
        var replaced=new HashSet<>(base.rockWorks().replacements());
        var shell=new HashSet<>(base.rockWorks().retainedShell());
        var districts=new ArrayList<>(base.districts());
        var routes=new ArrayList<>(base.routes());
        var palace=districts.getFirst().site();
        var root=new Pos(palace.x(),palace.y(),palace.z());
        var reached=Walkability.reachableCity(base,terrain);
        // Spatial stratification: keep the best approach to each distinct
        // face/elevation cell, rather than spending the entire budget on
        // hundreds of adjacent treads around one inaccessible cliff.
        record FaceCell(int x,int y,int z,int dx,int dz){}
        Map<FaceCell,Candidate> cells=new HashMap<>();
        List<Candidate> options=new ArrayList<>();
        for(var p:reached){
            if(GrandCauseway.reservedApproach(base,p))continue;
            if(Math.floorMod(p.x()+p.z(),4)!=0)continue;
            for(var d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                for(int v=2;v<=26;v++){
                    var m=terrain.at(p.x()+d[0]*v,p.y()+2,p.z()+d[1]*v);
                    if(m==CaveSurvey.Material.BLOCKED)break;
                    if(m!=CaveSurvey.Material.ROCK)continue;
                    int height=0;
                    for(int h=5;h<=28;h+=3){
                        int depth=v+6;
                        if(terrain.at(p.x()+d[0]*depth,p.y()+h,p.z()+d[1]*depth)!=CaveSurvey.Material.ROCK)break;
                        height=h;
                    }
                    if(height<8)continue;
                    var candidate=new Candidate(p,d[0],d[1],v,height,hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L^d[0]*31L^d[1]*73L));
                    var key=new FaceCell(Math.floorDiv(p.x()+d[0]*v,12),Math.floorDiv(p.y(),8),
                        Math.floorDiv(p.z()+d[1]*v,12),d[0],d[1]);
                    cells.merge(key,candidate,(a,b)->b.height()>a.height()||
                        b.height()==a.height()&&(b.front()<a.front()||
                        b.front()==a.front()&&b.rank()<a.rank())?b:a);
                    break;
                }
            }
        }
        options.addAll(cells.values());
        options.sort(Comparator.<Candidate>comparingInt(c->flankPriority&&Math.abs(c.street.x()-palace.x())>=115?0:1)
            .thenComparing(Comparator.comparingInt(Candidate::height).reversed()).thenComparingLong(Candidate::rank)
            .thenComparingInt(c->c.street.x()).thenComparingInt(c->c.street.y()).thenComparingInt(c->c.street.z())
            .thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz));
        java.util.function.Predicate<Pos> occupied=q->blocks.containsKey(q)||clear.contains(q)||anchors.contains(q)||cuts.contains(q)||shell.contains(q);
        int added=0,attempted=0,flankAdded=0;
        outer:for(var c:options){
            if(added>=limit||attempted++>=(flankPriority?600:360))break;
            for(int setback:new int[]{2,6,12,16}){
                int front=c.front+setback;if(front>40)continue;
                for(var size:new int[][]{{14,28,4},{11,24,3},{9,20,2},{6,13,2}}){
                    if(c.height+8<size[2]*6+1)continue;
                    var result=CliffArcade.fit(terrain,c.street,c.dx,c.dz,front,size[0],size[1],size[2],occupied);
                    if(result.isEmpty())continue;
                    var m=result.get();var g=m.geometry();var r=m.rock();
                    if(intersects(r.excavations(),blocks.keySet())||intersects(r.excavations(),clear)||
                       intersects(r.excavations(),anchors)||intersects(r.excavations(),cuts)||intersects(r.excavations(),shell)||
                       intersects(g.blocks().keySet(),clear)||intersects(g.blocks().keySet(),cuts)||
                       intersects(g.blocks().keySet(),anchors)||intersects(g.blocks().keySet(),shell)||
                       intersects(g.clearance(),blocks.keySet())||intersects(r.retainedShell(),blocks.keySet())||
                       intersects(r.retainedShell(),cuts)||intersects(g.anchors(),cuts))continue;
                    var masonry=new HashMap<>(g.blocks());boolean conflict=false;
                    for(var q:g.blocks().keySet())if(blocks.containsKey(q)){
                        // Reuse the pre-existing walking floor and its support,
                        // but do not overlap an existing building or excavation.
                        if(r.replacements().contains(q)||q.y()>c.street.y()){conflict=true;break;}
                        masonry.put(q,blocks.get(q));
                    }
                    if(conflict)continue;
                    blocks.putAll(masonry);clear.addAll(g.clearance());anchors.addAll(g.anchors());
                    cuts.addAll(r.excavations());replaced.addAll(r.replacements());shell.addAll(r.retainedShell());
                    var nearest=districts.stream().min(Comparator.comparingDouble(d->{
                        var s=d.site();return Math.hypot(s.x()-c.street.x(),s.z()-c.street.z())+Math.abs(s.y()-c.street.y());
                    })).orElseThrow();
                    int id=districts.size();var p=m.landings().getFirst();
                    districts.add(new CityPlanner.District(new CityPlanner.Site(id,p.x(),p.y(),p.z(),size[0],size[2]*6+2,1,true),CityPlanner.Kind.CLIFF_HOMES));
                    routes.add(new CityPlanner.Route(nearest.site().id(),id,Math.max(1,front)));
                    added++;
                    if(Math.abs(c.street.x()-palace.x())>=115)flankAdded++;
                    continue outer;
                }
            }
        }
        var result=new CityBlueprint.SurveyedCity(districts,routes,new CityBlueprint.Piece(blocks,clear,anchors),
            new CityBlueprint.RockWorks(cuts,replaced,shell));
        if(!Walkability.audit(result,terrain).complete())return base;
        if(flankPriority)System.out.println("REFERENCE_FLANK_CLIFFS added="+flankAdded+" total="+added);
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            System.out.println("FROST_MONUMENTAL_CLIFFS added="+added+" attempts="+Math.min(360,attempted)+" excavations="+cuts.size());
        return result;
    }
}
