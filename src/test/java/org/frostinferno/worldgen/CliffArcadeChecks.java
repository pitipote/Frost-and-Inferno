package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class CliffArcadeChecks {
    public static void main(String[] args)throws Exception{
        var terrain=(CaveSurvey.Terrain)(x,y,z)->y<0||x>=8?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        var result=CliffArcade.fit(terrain,new Pos(0,0,0),1,0,10,9,20).orElseThrow(()->new AssertionError("Gallery did not fit a thick cliff"));
        var exact=CliffArcade.fit(terrain,new Pos(0,0,0),1,0,10,9,20,2,q->false).orElseThrow();
        if(!exact.equals(result))throw new AssertionError("Preflight changed accepted gallery");
        for(var occupied:List.of(new Pos(10,0,0),new Pos(14,3,1),new Pos(29,13,-9))){
            if(CliffArcade.fit(terrain,new Pos(0,0,0),1,0,10,9,20,2,occupied::equals).isPresent())
                throw new AssertionError("Conflicting gallery accepted");
        }
        var g=result.geometry();var r=result.rock();
        long visiblePortal=g.blocks().keySet().stream().filter(p->p.x()<8&&p.y()>=5).count();
        if(visiblePortal<40)throw new AssertionError("Missing visible ceremonial cliff facade");
        System.out.println("CLIFF_PORTAL_PASS exposedMasonry="+visiblePortal);
        long cliffWindows=r.excavations().stream().filter(p->p.x()==8&&p.y()>=2&&Math.abs(p.z())>=3).count();
        if(cliffWindows<12)throw new AssertionError("No visible carved cliff windows");
        System.out.println("CLIFF_WINDOWS_PASS exposedCutCells="+cliffWindows);
        long warm=g.blocks().values().stream().filter(m->m==StoneArchitecture.Stone.LANTERN).count();
        System.out.println("CLIFF_ARCHITECTURAL_LIGHTS count="+warm);
        for(var p:r.excavations())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Excavation outside host rock");
        for(var p:r.retainedShell())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Missing shell");
        for(var p:g.blocks().keySet())if(terrain.at(p.x(),p.y(),p.z())!=(r.replacements().contains(p)?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR))
            throw new AssertionError("Incorrect lining classification");
        if(r.excavations().size()<1500||g.blocks().size()<1000)throw new AssertionError("Cliff gallery too small");
        var finished=(CaveSurvey.Terrain)(x,y,z)->r.excavations().contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
        var reached=Walkability.reachable(g.blocks(),finished,result.root());
        if(!reached.containsAll(result.landings()))throw new AssertionError("Unreachable gallery landings");
        var protectedTerrain=(CaveSurvey.Terrain)(x,y,z)->x==14&&y==3&&z==0?CaveSurvey.Material.BLOCKED:terrain.at(x,y,z);
        if(CliffArcade.fit(protectedTerrain,new Pos(0,0,0),1,0,10,9,20).isPresent())throw new AssertionError("Excavated protected volume");
        Path out=Path.of("build/seeded-results/cliff-arcade");Files.createDirectories(out);
        PreviewExport.render(g.blocks(),out.resolve("arcade.png"),"Two-storey cliff gallery - actual masonry lining");
        System.out.println("CLIFF_ARCADE_PASS masonry="+g.blocks().size()+" excavations="+r.excavations().size()+" shell="+r.retainedShell().size()+" landings="+result.landings().size());
        // Verify a real uneven rock face, not only the planar test cliff.
        var irregular=(CaveSurvey.Terrain)(x,y,z)->y<0||
            x>=8+Math.floorMod(Math.floorDiv(z,3)+Math.floorDiv(y,4),3)
            ?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        var carvedFace=CliffArcade.fit(irregular,new Pos(0,0,0),1,0,14,14,28,3)
            .orElseThrow(()->new AssertionError("Irregular rock gallery failed"));
        var cg=carvedFace.geometry();var cr=carvedFace.rock();
        var depths=new HashSet<Integer>();
        for(var q:cr.replacements()){
            if(q.y()>0&&q.x()<14&&Math.abs(q.z())>=3&&
                irregular.at(q.x()-1,q.y(),q.z())==CaveSurvey.Material.AIR)
                depths.add(q.x());
        }
        if(depths.size()<2)throw new AssertionError("Cliff relief ignores natural face contour");
        for(var q:cr.replacements())if(irregular.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.ROCK)
            throw new AssertionError("Incorrect irregular cliff rock replacement");
        var carvedTerrain=(CaveSurvey.Terrain)(x,y,z)->cr.excavations().contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:irregular.at(x,y,z);
        if(!Walkability.reachable(cg.blocks(),carvedTerrain,carvedFace.root()).containsAll(carvedFace.landings()))
            throw new AssertionError("Irregular cliff circulation disconnected");
        PreviewExport.render(cg.blocks(),out.resolve("irregular-cliff-relief.png"),"Architecture following an uneven rock face");
        // The default isometric view faces the back of this eastward
        // excavation. Rotate for the visible face and expose the interior
        // in a separate diagnostic cutaway, without changing block geometry.
        var frontView=new HashMap<Pos,StoneArchitecture.Stone>();
        var sectionView=new HashMap<Pos,StoneArchitecture.Stone>();
        for(var e:cg.blocks().entrySet()){
            var q=e.getKey();var rotated=new Pos(-q.x(),q.y(),-q.z());
            frontView.put(rotated,e.getValue());
            if(q.y()<18&&q.z()>=0)sectionView.put(rotated,e.getValue());
        }
        PreviewExport.render(frontView,out.resolve("irregular-cliff-front.png"),"Exterior-facing view of actual carved facade");
        PreviewExport.render(sectionView,out.resolve("irregular-cliff-cutaway.png"),"Cutaway of actual three-level cliff interior");
        System.out.println("CLIFF_RELIEF_PASS distinctFaceDepths="+depths.size());
        for(int levels=3;levels<=4;levels++){
            var tall=CliffArcade.fit(terrain,new Pos(0,0,0),1,0,10,14,28,levels)
                .orElseThrow(()->new AssertionError("Multi-level gallery failed"));
            var tg=tall.geometry();var tr=tall.rock();
            var carved=(CaveSurvey.Terrain)(x,y,z)->tr.excavations().contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
            var floors=Walkability.reachable(tg.blocks(),carved,tall.root());
            if(!floors.containsAll(tall.landings()))throw new AssertionError("Multi-level stair disconnected");
            if(tall.landings().size()<levels*2)throw new AssertionError("Missing floor audit");
            long balconies=tall.landings().stream().filter(q->q.x()<8&&q.y()>0).count();
            if(balconies==0)throw new AssertionError("Missing connected cliff overlook");
            for(var q:tall.landings())if(q.x()<8&&q.y()>0){
                if(!tg.blocks().containsKey(q)||!floors.contains(q))
                    throw new AssertionError("Disconnected balcony floor");
            }
            System.out.println("CLIFF_BALCONY_PASS levels="+levels+" balconies="+balconies);
            for(var p:tr.excavations())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Invalid cut");
            for(var p:tr.retainedShell())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Invalid shell");
            PreviewExport.render(tg.blocks(),out.resolve("arcade-"+levels+"-levels.png"),levels+"-storey excavated gallery");
            System.out.println("CLIFF_STACK_PASS levels="+levels+" masonry="+tg.blocks().size()+" cuts="+tr.excavations().size()+" landings="+tall.landings().size());
        }

    }
}
