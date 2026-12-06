package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class UrbanQuarterChecks {
    public static void main(String[] args)throws Exception{
        Path out=Path.of("build/seeded-results/urban-quarter");Files.createDirectories(out);
        for(int i=0;i<8;i++){
            int radius=i%2==0?20:28;
            var site=new CityPlanner.Site(i,-240+i*100,-520,135,radius,28,1,false);
            var design=UrbanQuarter.generate(site,42L+i);
            if(!design.equals(UrbanQuarter.generate(site,42L+i)))throw new AssertionError("Quarter is non-deterministic");
            var terrain=(CaveSurvey.Terrain)(x,y,z)->y<site.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
            var root=new Pos(site.x(),site.y(),site.z());
            var reached=Walkability.reachable(design.blocks(),terrain,root);
            int r=(int)Math.floor(radius/Math.sqrt(2));
            for(int offset:new int[]{-r,r}){
                if(!reached.contains(new Pos(site.x()+offset,site.y(),site.z()))||
                   !reached.contains(new Pos(site.x(),site.y(),site.z()+offset)))
                    throw new AssertionError("Blocked public street");
            }
            int interior=0,upper=0;
            for(var p:reached){
                if(Math.abs(p.x()-site.x())>4&&Math.abs(p.z()-site.z())>4&&p.y()==site.y())interior++;
                if(p.y()>site.y()+5)upper++;
            }
            if(interior<100)throw new AssertionError("Quarter has too little accessible interior");
            System.out.println("URBAN_QUARTER_PASS "+i+" masonry="+design.blocks().size()+" floor="+reached.size()+" interior="+interior+" upper="+upper);
            if(i<2)PreviewExport.render(design.blocks(),out.resolve("quarter-"+i+".png"),"Walkable stone quarter "+i);
        }
    }
}
