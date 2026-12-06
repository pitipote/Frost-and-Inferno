package org.frostinferno.worldgen;

import java.util.*;
import java.nio.file.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

public final class StreetFrontageChecks {
    public static void main(String[] args)throws Exception{
        var masonry=new HashMap<Pos,Stone>();
        var clear=new HashSet<Pos>();var anchors=new HashSet<Pos>();
        for(int x=0;x<=180;x++){
            var p=new Pos(x,-500,0);
            masonry.put(p,Stone.DEEPSLATE_TILES);anchors.add(new Pos(x,-501,0));
            for(int y=1;y<=3;y++)clear.add(new Pos(x,-500+y,0));
        }
        var districts=List.of(new CityPlanner.District(new CityPlanner.Site(0,0,-500,0,7,12,1,false),CityPlanner.Kind.PALACE));
        var base=new CityBlueprint.SurveyedCity(districts,List.of(),new CityBlueprint.Piece(masonry,clear,anchors));
        CaveSurvey.Terrain terrain=(x,y,z)->y<-500?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        var city=StreetFrontage.enrich(base,terrain,42L,24);
        if(city.districts().size()<9)throw new AssertionError("Insufficient supported street frontage");
        if(!city.equals(StreetFrontage.enrich(base,terrain,42L,24)))throw new AssertionError("Non-deterministic frontage");
        if(!Walkability.audit(city,terrain).complete())throw new AssertionError("Disconnected frontage");
        for(var e:masonry.entrySet())if(city.geometry().blocks().get(e.getKey())!=e.getValue())throw new AssertionError("Changed original street");
        for(var p:city.geometry().blocks().keySet())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)throw new AssertionError("Invalid masonry");
        for(var p:city.geometry().anchors())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Invalid anchor");
        var reached=Walkability.reachable(city.geometry().blocks(),terrain,new Pos(0,-500,0));
        long upstairs=reached.stream().filter(p->p.y()==-493).count();
        if(upstairs<500)throw new AssertionError("Too little accessible upper-floor space");
        var out=Path.of("build/seeded-results/frontage");Files.createDirectories(out);
        PreviewExport.render(city.geometry().blocks(),out.resolve("street.png"),"Procedural street frontage - actual block geometry");
        System.out.println("FRONTAGE_PASS buildings="+(city.districts().size()-1)+" masonry="+city.geometry().blocks().size()+" upperFloors="+upstairs);
    }
}
