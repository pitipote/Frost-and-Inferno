package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

public final class VerticalTerraceChecks {
    public static void main(String[] args)throws Exception{
        Path out=Path.of("build/seeded-results/vertical-terrace");Files.createDirectories(out);
        int i=0;
        for(var direction:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}){
            int dx=direction[0],dz=direction[1],rise=i%2==0?18:10;
            var root=new Pos(-173,-520,213);
            var spec=new VerticalTerrace.Spec(root,dx,dz,rise,i%2==0?16:11,i%2==0?30:22,42+i);
            CaveSurvey.Terrain terrain=(x,y,z)->{
                int v=(x-root.x())*dx+(z-root.z())*dz;
                int ground=root.y()-1-Math.max(0,Math.min(16,v/4));
                return y<=ground?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
            };
            var design=VerticalTerrace.generate(spec);
            if(!design.equals(VerticalTerrace.generate(spec)))throw new AssertionError("Non-deterministic terrace");
            var fit=VerticalTerrace.fit(spec,terrain,Map.of(root,Stone.DEEPSLATE_TILES),Set.of(),Set.of())
                .orElseThrow(()->new AssertionError("Elevated district failed terrain fit or access audit"));
            var g=fit.geometry();
            var reached=Walkability.reachable(g.blocks(),terrain,root);
            if(!reached.containsAll(design.landings()))throw new AssertionError("Unreachable terrace landing");
            if(g.anchors().isEmpty()||g.blocks().size()<=design.blocks().size())throw new AssertionError("Adaptive foundations absent");
            for(var p:g.blocks().keySet())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)throw new AssertionError("Invalid masonry");
            for(var p:g.anchors())if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)throw new AssertionError("Invalid anchor");
            if(VerticalTerrace.fit(spec,terrain,Map.of(),Set.of(fit.plaza()),Set.of()).isPresent())
                throw new AssertionError("Reserved plaza overwritten");
            if(i<2)PreviewExport.render(g.blocks(),out.resolve("terrace-"+i+".png"),"Elevated urban terrace - actual blocks");
            System.out.println("VERTICAL_TERRACE_PASS orientation="+dx+","+dz+" rise="+rise+" masonry="+g.blocks().size()+" landings="+design.landings().size());
            i++;
        }
    }
}
