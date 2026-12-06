package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class ReferenceAcropolisPreview {
    public static void main(String[] args)throws Exception{
        var field=ArchitectureLab.field();
        if(args.length>0&&args[0].equals("geology")){
            Path out=Path.of("build/geology-preview");Files.createDirectories(out);
            AbyssalView.exportGeology(field,out);
            return;
        }
        var plan=ArchitectureLab.city(field);
        var city=plan.city();
        var blocks=city.geometry().blocks();
        Path out=Path.of("build/reference-acropolis");Files.createDirectories(out);
        PreviewExport.render(blocks,out.resolve("acropolis-overview.png"),"Reference acropolis - lab geometry");
        var reverse=new HashMap<Pos,StoneArchitecture.Stone>();
        blocks.forEach((p,m)->reverse.put(new Pos(-p.x(),p.y(),-p.z()),m));
        PreviewExport.render(reverse,out.resolve("acropolis-rear.png"),"Reverse view - same generated blocks");
        for(int seed=42;seed<=43;seed++){
            var site=new CityPlanner.Site(0,0,-500,0,18,26,1,false);
            var quarter=ReferenceLowerQuarter.generate(site,seed);
            var empty=(CaveSurvey.Terrain)(x,y,z)->CaveSurvey.Material.AIR;
            var reached=Walkability.reachable(quarter.blocks(),empty,new Pos(0,-500,0));
            for(int[] edge:new int[][]{{18,0},{-18,0},{0,18},{0,-18}})
                if(!reached.contains(new Pos(edge[0],-500,edge[1])))throw new AssertionError("Quarter street disconnected");
            PreviewExport.render(quarter.blocks(),out.resolve("lower-quarter-"+seed+".png"),"Actual lower-city stone townhouse quarter");
            System.out.println("REFERENCE_QUARTER_PASS seed="+seed+" masonry="+quarter.blocks().size());
        }
        AbyssalView.export(field,city,out);
        if(!Walkability.audit(city,field).complete())throw new AssertionError("Acropolis inaccessible");
        System.out.println("REFERENCE_ACROPOLIS_PREVIEW_PASS");
    }
}
