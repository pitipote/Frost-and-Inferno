package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class CivicArchitectureChecks {
    public static void main(String[] args)throws Exception{
        Path out=Path.of("build/seeded-results/civic");Files.createDirectories(out);
        int n=0;
        for(var kind:new CityPlanner.Kind[]{CityPlanner.Kind.HALL,CityPlanner.Kind.GATE,CityPlanner.Kind.TOWER}){
            for(int i=0;i<4;i++){
                int radius=kind==CityPlanner.Kind.HALL?24:kind==CityPlanner.Kind.GATE?20:15;
                int height=kind==CityPlanner.Kind.TOWER?44:kind==CityPlanner.Kind.HALL?36:28;
                var site=new CityPlanner.Site(n,0,-500,0,radius,height,1,false);
                var district=new CityPlanner.District(site,kind);
                var design=CivicArchitecture.generate(district,42L+i);
                if(!design.equals(CivicArchitecture.generate(district,42L+i)))throw new AssertionError("Non-deterministic landmark");
                var terrain=(CaveSurvey.Terrain)(x,y,z)->y<site.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
                var reached=Walkability.reachable(design.blocks(),terrain,new Pos(site.x(),site.y(),site.z()));
                for(int sign:new int[]{-1,1}){
                    if(!reached.contains(new Pos(sign*(radius-2),site.y(),0))||
                       !reached.contains(new Pos(0,site.y(),sign*(radius-2))))throw new AssertionError("Blocked public approach");
                }
                if(reached.size()<100)throw new AssertionError("Unusable civic building");
                if(i==0||(kind==CityPlanner.Kind.HALL&&i==1))
                    PreviewExport.render(design.blocks(),out.resolve(kind.name().toLowerCase()+"-"+i+".png"),kind+" civic prototype "+i);
                System.out.println("CIVIC_PASS "+kind+" variant="+i+" masonry="+design.blocks().size()+" accessible="+reached.size());
                n++;
            }
        }
        // Verify the minimum declared envelope, rather than only the current
        // planner's selected dimensions.
        for(int radius:new int[]{15,20,24,32})for(int height:new int[]{25,36,60})
            for(var k:new CityPlanner.Kind[]{CityPlanner.Kind.HALL,CityPlanner.Kind.GATE,CityPlanner.Kind.TOWER})
                CivicArchitecture.generate(new CityPlanner.District(new CityPlanner.Site(0,0,0,0,radius,height,1,false),k),42);
    }
}
