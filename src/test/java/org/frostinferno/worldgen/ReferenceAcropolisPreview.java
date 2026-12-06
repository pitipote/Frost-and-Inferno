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
        // Audit small formations independently of the large-scale cave.
        int hanging=0,rising=0,large=0;
        for(int x=-210;x<=210;x++)for(int z=-210;z<=210;z++){
            if(OrganicCaveDensity.protection(x,z)>.1)continue;
            int a=CaveTeeth.height(field.profile().seed(),x,z,-340,true);
            int b=CaveTeeth.height(field.profile().seed(),x,z,-650,false);
            if(a>0)hanging++;
            if(b>0)rising++;
            if(a>=12||b>=12)large++;
            if(a>24||b>24)throw new AssertionError("Oversized cave tooth");
        }
        if(hanging<500||rising<500)throw new AssertionError("Insufficient small formations");
        System.out.println("CAVE_TEETH_PASS hangingSamples="+hanging+" risingSamples="+rising+" largerSamples="+large);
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
        var cliffSites=city.districts().stream().filter(d->d.kind()==CityPlanner.Kind.CLIFF_HOMES).toList();
        System.out.println("LAB_SIDE_DISTRICTS count="+cliffSites.size()+" elevations="+cliffSites.stream()
            .map(d->d.site().y()).distinct().sorted().toList());
        System.out.println("REFERENCE_ACROPOLIS_PREVIEW_PASS");
    }
}
