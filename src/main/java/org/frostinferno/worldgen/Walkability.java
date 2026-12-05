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
    public static Report audit(CityBlueprint.SurveyedCity city,CaveSurvey.Terrain terrain) {
        var blocks=city.geometry().blocks();
        Set<Pos> floors=new HashSet<>();
        for(var p:blocks.keySet()) {
            var a=offset(p,0,1,0);var b=offset(p,0,2,0);
            if(!blocks.containsKey(a)&&!blocks.containsKey(b)
                &&terrain.at(a.x(),a.y(),a.z())==CaveSurvey.Material.AIR
                &&terrain.at(b.x(),b.y(),b.z())==CaveSurvey.Material.AIR)floors.add(p);
        }
        var districts=city.districts();
        if(districts.isEmpty())return new Report(0,0,0,List.of());
        // The central ground-floor path, rather than a roof or inaccessible balcony.
        var royal=districts.getFirst().site();
        var root=new Pos(royal.x(),royal.y(),royal.z());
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
        List<Integer> missing=new ArrayList<>();
        for(var d:districts) {
            var s=d.site();
            if(!visited.contains(new Pos(s.x(),s.y(),s.z())))missing.add(s.id());
        }
        return new Report(districts.size()-missing.size(),districts.size(),visited.size(),missing);
    }
}
