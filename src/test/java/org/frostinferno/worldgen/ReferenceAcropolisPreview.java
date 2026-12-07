package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class ReferenceAcropolisPreview {
    private static void auditInteriorGrammar(){
        var air=(CaveSurvey.Terrain)(x,y,z)->y<0?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        for(var use:InteriorGrammar.Use.values()){
            int w=use==InteriorGrammar.Use.CORRIDOR||use==InteriorGrammar.Use.RESIDENCE?3:9;
            int l=use==InteriorGrammar.Use.RESIDENCE?4:14;
            int h=use==InteriorGrammar.Use.RESIDENCE?7:use==InteriorGrammar.Use.AUDIENCE?20:10;
            var spec=InteriorGrammar.plan(w,l,h,7,use);
            var b=new HashMap<Pos,StoneArchitecture.Stone>();
            for(int x=-w-1;x<=w+1;x++)for(int z=-l-1;z<=l+1;z++){
                b.put(new Pos(x,0,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
                b.put(new Pos(x,h,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
                if(Math.abs(x)!=w+1&&Math.abs(z)!=l+1)continue;
                for(int y=1;y<h;y++){
                    if(Math.abs(z)==l+1&&Math.abs(x)<=1&&y<=4)continue;
                    int axis=Math.abs(x)==w+1?z:x;
                    if(!spec.window(axis,y))b.put(new Pos(x,y,z),StoneArchitecture.Stone.DEEPSLATE_BRICKS);
                }
            }
            var before=Walkability.reachable(b,air,new Pos(0,0,0));
            int added=InteriorGrammar.apply(b,new Pos(0,0,0),0,1,spec);
            var reached=Walkability.reachable(b,air,new Pos(0,0,0));
            for(int z=-l;z<=l;z++)if(!reached.contains(new Pos(0,0,z)))
                throw new AssertionError("V25 room axis disconnected "+use+" z="+z);
            for(var q:before)if(q.y()==0&&(Math.abs(q.x())>=w||Math.abs(q.z())>=l)&&!reached.contains(q))
                throw new AssertionError("V26 blocked pre-existing boundary access "+use+" "+q);
            int centralRoof=0;
            for(int z=-l;z<=l;z++)for(int y=4;y<h-2;y++)
                if(b.containsKey(new Pos(0,y,z)))centralRoof++;
            if(use==InteriorGrammar.Use.AUDIENCE&&centralRoof>0)
                throw new AssertionError("V26 audience nave obstructed");
            System.out.println("V26_ROOM_ACCESS_PASS type="+use+" boundaryPreserved=true naveObstructions="+centralRoof+" added="+added);
            long lamps=b.values().stream().filter(m->m==StoneArchitecture.Stone.LANTERN||m==StoneArchitecture.Stone.SOUL_LANTERN).count();
            if(lamps!=0||added==0)throw new AssertionError("V25 room not authored "+use);
            System.out.println("V25_GRAMMAR_PASS type="+use+" height="+h+" windowTier="+spec.windowTier()+" authored="+added+" reachable="+reached.size());
        }
        var tall=new HashMap<Pos,StoneArchitecture.Stone>();
        for(int x=-12;x<=12;x++)for(int z=-8;z<=8;z++)for(int y:new int[]{0,10,20})
            tall.put(new Pos(x,y,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
        int opening=InteriorGrammar.duplex(tall,new Pos(0,0,0),12,8,7);
        if(opening<100||tall.containsKey(new Pos(0,10,0))||
            !tall.containsKey(new Pos(12,10,0)))throw new AssertionError("V25 duplex geometry missing");
        System.out.println("V25_DUPLEX_PASS openFloorCells="+opening+" height=20");
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0&&args[0].equals("catalog")){
            Path out=Path.of("build/catalog");Files.createDirectories(out);
            var field=ArchitectureLab.field();
            var city=ArchitectureLab.city(field).city();
            try(var f=Files.newBufferedWriter(out.resolve("city.tsv"))){
                f.write("x\ty\tz\tstone\n");
                for(var e:city.geometry().blocks().entrySet())f.write(e.getKey().x()+"\t"+e.getKey().y()+"\t"+e.getKey().z()+"\t"+e.getValue()+"\n");
            }
            try(var f=Files.newBufferedWriter(out.resolve("districts.tsv"))){
                f.write("id\tkind\tx\ty\tz\tradius\tclearance\n");
                for(var d:city.districts()){
                    var q=d.site();
                    f.write(q.id()+"\t"+d.kind()+"\t"+q.x()+"\t"+q.y()+"\t"+q.z()+"\t"+q.radius()+"\t"+q.clearance()+"\n");
                }
            }
            System.out.println("CATALOG_EXPORT_PASS blocks="+city.geometry().blocks().size()+" districts="+city.districts().size());
            return;
        }
        if(args.length>0&&args[0].equals("templates")){
            for(long seed:new long[]{42,57,93}){
                var d=TemplateCapital.generate(0,0,0,seed);
                Path out=Path.of("build/template-study",Long.toString(seed));Files.createDirectories(out);
                PreviewExport.render(d.blocks(),out.resolve("overview.png"),"V29 template capital "+seed);
                if(seed==42)AbyssalView.exportTemplateStudy(d,out);
                try(var f=Files.newBufferedWriter(out.resolve("blocks.tsv"))){
                    f.write("x\ty\tz\tstone\n");
                    for(var e:d.blocks().entrySet())f.write(e.getKey().x()+"\t"+e.getKey().y()+"\t"+e.getKey().z()+"\t"+e.getValue()+"\n");
                }
            }
            System.out.println("V29_TEMPLATE_STUDY_COMPLETE");
            return;
        }
        if(args.length>0&&args[0].equals("causeway")){
            var field=ArchitectureLab.field();
            var core=ReferenceAcropolis.plan(field);
            var bridge=GrandCauseway.build(core.city(),field).orElseThrow();
            GrandCauseway.audit(bridge,bridge.city(),field);
            Path out=Path.of("build/causeway-study");Files.createDirectories(out);
            PreviewExport.render(bridge.city().geometry().blocks(),out.resolve("causeway-overview.png"),"V28 Grand Causeway");
            System.out.println("V28_CAUSEWAY_STUDY_COMPLETE");
            return;
        }
        if(args.length>0&&args[0].equals("street")){
            for(long seed:new long[]{42,57,93}){
                var design=StreetFirstCapital.generate(seed);
                Path out=Path.of("build/street-study",Long.toString(seed));Files.createDirectories(out);
                PreviewExport.render(design.blocks(),out.resolve("overview.png"),"Street-first architecture study "+seed);
                AbyssalView.exportStreetStudy(design,out);
                try(var f=Files.newBufferedWriter(out.resolve("blocks.tsv"))){
                    f.write("x\ty\tz\tstone\n");
                    for(var e:design.blocks().entrySet())f.write(e.getKey().x()+"\t"+e.getKey().y()+"\t"+e.getKey().z()+"\t"+e.getValue()+"\n");
                }
            }
            System.out.println("V27_STREET_STUDY_COMPLETE");
            return;
        }
        var field=ArchitectureLab.field();
        if(args.length>0&&args[0].equals("geology")){
            Path out=Path.of("build/geology-preview");Files.createDirectories(out);
            AbyssalView.exportGeology(field,out);
            return;
        }
        auditInteriorGrammar();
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
