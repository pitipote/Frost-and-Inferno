package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Select optional cliff residences only where a reachable street actually
 * approaches a thick, dry natural wall. Never remove previously planned masonry. */
public final class CliffInfill {
    private CliffInfill(){}
    private record Candidate(Pos street,int dx,int dz,int depth,long rank){}
    private static long hash(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private static boolean intersects(Set<Pos> a,Set<Pos> b){return !Collections.disjoint(a,b);}
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,
                                                    long seed,int limit) {
        if(limit<0||limit>8)throw new IllegalArgumentException("Invalid cliff limit");
        if(limit==0)return base;
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var cuts=new HashSet<>(base.rockWorks().excavations());
        var replace=new HashSet<>(base.rockWorks().replacements());
        var retained=new HashSet<>(base.rockWorks().retainedShell());
        var districts=new ArrayList<>(base.districts());
        var routes=new ArrayList<>(base.routes());
        var royal=districts.getFirst().site();
        var root=new Pos(royal.x(),royal.y(),royal.z());
        var accessible=Walkability.reachable(blocks,terrain,root);
        List<Candidate> options=new ArrayList<>();
        for(var p:accessible) {
            if(Math.hypot((double)p.x()-royal.x(),(double)p.z()-royal.z())<royal.radius()+3)continue;
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                if(terrain.at(p.x()+d[0]*3,p.y()+2,p.z()+d[1]*3)!=CaveSurvey.Material.ROCK)continue;
                long h=hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L^d[0]*31L^d[1]*73L);
                options.add(new Candidate(p,d[0],d[1],3+(int)Math.floorMod(h,5),h));
            }
        }
        options.sort(Comparator.comparingLong(Candidate::rank).thenComparingInt(c->c.street.x())
            .thenComparingInt(c->c.street.y()).thenComparingInt(c->c.street.z())
            .thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz));
        int nextId=districts.stream().mapToInt(d->d.site().id()).max().orElse(0)+1;
        int added=0,attempted=0;
        for(var c:options) {
            if(added>=limit||attempted++>=2000)break;
            Optional<CliffChambers.Room> fitted=Optional.empty();
            for(int depth=c.depth;depth>=3&&fitted.isEmpty();depth--)
                fitted=CliffChambers.fit(terrain,c.street,c.dx,c.dz,depth);
            if(fitted.isEmpty())continue;
            var r=fitted.get();var masonry=r.masonry().keySet();
            if(terrain instanceof TerrainSnapshot snapshot && (r.excavations().stream().anyMatch(p->!snapshot.excavatable(p.x(),p.y(),p.z()))
                ||r.replacedRock().stream().anyMatch(p->!snapshot.excavatable(p.x(),p.y(),p.z()))))continue;
            if(intersects(masonry,blocks.keySet())||intersects(masonry,clear)||intersects(masonry,anchors)
                ||intersects(masonry,cuts)||intersects(masonry,retained)
                ||intersects(r.excavations(),blocks.keySet())||intersects(r.excavations(),clear)
                ||intersects(r.excavations(),anchors)||intersects(r.excavations(),cuts)||intersects(r.excavations(),retained)
                ||intersects(r.retainedShell(),blocks.keySet())||intersects(r.retainedShell(),cuts)
                ||intersects(r.approachClearance(),blocks.keySet()))continue;
            var nextBlocks=new HashMap<>(blocks);nextBlocks.putAll(r.masonry());
            var nextClear=new HashSet<>(clear);nextClear.addAll(r.approachClearance());
            var nextCuts=new HashSet<>(cuts);nextCuts.addAll(r.excavations());
            var nextReplace=new HashSet<>(replace);nextReplace.addAll(r.replacedRock());
            var nextShell=new HashSet<>(retained);nextShell.addAll(r.retainedShell());
            var nearest=districts.stream().min(Comparator.comparingDouble(d->{
                var s=d.site();return Math.hypot(s.x()-c.street.x(),s.z()-c.street.z())+Math.abs(s.y()-c.street.y());
            })).orElseThrow();
            var center=r.center();
            var site=new CityPlanner.Site(nextId,center.x(),center.y(),center.z(),7,12,1,true);
            var ds=new ArrayList<>(districts);ds.add(new CityPlanner.District(site,CityPlanner.Kind.CLIFF_HOMES));
            var rs=new ArrayList<>(routes);rs.add(new CityPlanner.Route(nearest.site().id(),site.id(),4));
            var city=new CityBlueprint.SurveyedCity(ds,rs,new CityBlueprint.Piece(nextBlocks,nextClear,anchors),
                new CityBlueprint.RockWorks(nextCuts,nextReplace,nextShell));
            if(!Walkability.audit(city,terrain).complete())continue;
            blocks=nextBlocks;clear=nextClear;cuts=nextCuts;replace=nextReplace;retained=nextShell;
            districts=ds;routes=rs;added++;nextId++;
        }
        return new CityBlueprint.SurveyedCity(districts,routes,new CityBlueprint.Piece(blocks,clear,anchors),
            new CityBlueprint.RockWorks(cuts,replace,retained));
    }
}
