package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Audits player-scale walking connectivity over the proposed masonry.
 * No flying, jumping gaps, ladders, excavation or movement through rock.
 * This intentionally checks the architecture itself, not shortcuts across natural terrain.
 */
public final class Walkability {
    private Walkability(){}
    public record Report(int reachableDistricts,int totalDistricts,int reachableFloors,List<Integer> unreachableIds) {
        public Report {unreachableIds=List.copyOf(unreachableIds);}
        public boolean complete(){return totalDistricts>0&&reachableDistricts==totalDistricts;}
    }
    private static Pos offset(Pos p,int dx,int dy,int dz) {return new Pos(p.x()+dx,p.y()+dy,p.z()+dz);}
    static Set<Pos> reachable(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos root) {
        Set<Pos> floors=new HashSet<>();
        for(var p:blocks.keySet()) {
            var a=offset(p,0,1,0);var b=offset(p,0,2,0);
            if(!blocks.containsKey(a)&&!blocks.containsKey(b)
                &&terrain.at(a.x(),a.y(),a.z())==CaveSurvey.Material.AIR
                &&terrain.at(b.x(),b.y(),b.z())==CaveSurvey.Material.AIR)floors.add(p);
        }
        Set<Pos> visited=new HashSet<>();
        ArrayDeque<Pos> queue=new ArrayDeque<>();
        if(floors.contains(root)){visited.add(root);queue.add(root);}
        int[][] directions={{1,0},{-1,0},{0,1},{0,-1}};
        while(!queue.isEmpty()) {
            var p=queue.removeFirst();
            for(var d:directions)for(int dy=-1;dy<=1;dy++) {
                var q=offset(p,d[0],dy,d[1]);
                if(!floors.contains(q)||visited.contains(q))continue;
                // The higher stair requires head clearance over the lower step.
                if(dy!=0) {
                    var lower=dy>0?p:q;
                    var head=offset(lower,0,3,0);
                    if(blocks.containsKey(head)||terrain.at(head.x(),head.y(),head.z())!=CaveSurvey.Material.AIR)continue;
                }
                visited.add(q);queue.addLast(q);
            }
        }
        return visited;
    }
    public static boolean connects(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos from,Pos to) {
        return reachable(blocks,terrain,from).contains(to);
    }
    /** Scoped one-entry memo of the last audited immutable city. A new
     * geometry or terrain always invalidates it. Never cached across plans. */
    static final class Session implements AutoCloseable {
        private CityBlueprint.SurveyedCity city;
        private CaveSurvey.Terrain terrain;
        private Set<Pos> visited;
        private final Session previous;
        private Session(){previous=ACTIVE.get();ACTIVE.set(this);}
        @Override public void close(){city=null;terrain=null;visited=null;if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);}
    }
    private static final ThreadLocal<Session> ACTIVE=new ThreadLocal<>();
    static Session session(){return new Session();}
    static Set<Pos> reachableCity(CityBlueprint.SurveyedCity city,CaveSurvey.Terrain terrain){
        var cache=ACTIVE.get();
        if(cache!=null&&cache.city==city&&cache.terrain==terrain)return cache.visited;
        if(city.districts().isEmpty())return Set.of();
        var royal=city.districts().getFirst().site();
        var cuts=city.rockWorks().excavations();
        CaveSurvey.Terrain finished=cuts.isEmpty()?terrain:
            (x,y,z)->cuts.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
        var visited=Collections.unmodifiableSet(reachable(city.geometry().blocks(),finished,new Pos(royal.x(),royal.y(),royal.z())));
        if(cache!=null){cache.city=city;cache.terrain=terrain;cache.visited=visited;}
        return visited;
    }
    public static Report audit(CityBlueprint.SurveyedCity city,CaveSurvey.Terrain terrain) {
        var districts=city.districts();
        if(districts.isEmpty())return new Report(0,0,0,List.of());
        var visited=reachableCity(city,terrain);
        List<Integer> missing=new ArrayList<>();
        for(var d:districts) {
            var s=d.site();
            if(!visited.contains(new Pos(s.x(),s.y(),s.z())))missing.add(s.id());
        }
        return new Report(districts.size()-missing.size(),districts.size(),visited.size(),missing);
    }
}
