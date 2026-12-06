package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Standalone architectural validation; no claim of real-cave integration. */
public final class MonumentalPreview {
    public static void main(String[] args)throws Exception {
        Path out=Path.of("build/seeded-results/monumental");
        Files.createDirectories(out);
        var specs=List.of(new MonumentalPalace.Spec(0,0,0,68,44,112,42L),
            new MonumentalPalace.Spec(-220,8,-160,80,54,136,77L));
        boolean passed=true;
        for(int i=0;i<specs.size();i++){
            var spec=specs.get(i);
            var design=MonumentalPalace.generate(spec);
            PreviewExport.render(design.masonry(),out.resolve("royal-palace-"+(i+1)+".png"),
                "Monumental palace prototype "+(i+1)+" ("+(2*spec.halfWidth()+1)+" x "+spec.height()+" x "+(2*spec.halfDepth()+1)+")");
            if(!design.equals(MonumentalPalace.generate(spec)))throw new AssertionError("Non-deterministic palace");
            CaveSurvey.Terrain terrace=(x,y,z)->y<=spec.y()-1-Math.floorMod(Math.floorDiv(x,11)+Math.floorDiv(z,13),5)
                ?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
            var fit=MonumentalPalace.fit(spec,terrace,6);
            var reached=Walkability.reachable(design.masonry(),terrace,design.entrance());
            var missing=design.landings().stream().filter(p->!reached.contains(p)).toList();
            var dimensions=(2*spec.halfWidth()+1)+"x"+spec.height()+"x"+(2*spec.halfDepth()+1);
            String report="MONUMENTAL "+(i+1)+" dimensions="+dimensions+" masonry="+design.masonry().size()
                +" landings="+(design.landings().size()-missing.size())+"/"+design.landings().size()
                +" reachableFloors="+reached.size()+" fit="+fit.isPresent()+" missing="+missing;
            System.out.println(report);Files.writeString(out.resolve("royal-palace-"+(i+1)+".txt"),report);
            if(fit.isEmpty()||!missing.isEmpty())passed=false;
            else {
                var g=fit.get();
                if(g.blocks().size()<=design.masonry().size()||g.anchors().isEmpty())throw new AssertionError("No terrain-adaptive foundations");
            }
            if(MonumentalPalace.fit(spec,(x,y,z)->CaveSurvey.Material.BLOCKED,6).isPresent())
                throw new AssertionError("Palace accepted blocked terrain");
        }
        if(!passed)throw new AssertionError("Monumental palace has inaccessible interior or failed exact terrain fit");
    }
}
