package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;

public final class SurveyReplay {
    public static void main(String[] args) throws Exception {
        System.setProperty("frostinferno.cliffAnnexes","true");
        Path input=Path.of(args.length>0?args[0]:"build/replay-input");
        Path out=Path.of("build","replay-previews");Files.createDirectories(out);
        int tested=0,passed=0;
        try(var stream=Files.list(input)) {
            for(var file:stream.filter(p->p.getFileName().toString().endsWith(".bin.gz")).sorted().toList()) {
                var name=file.getFileName().toString();
                var coords=name.substring(5,name.length()-7).split("_");
                int x=Integer.parseInt(coords[0]),z=Integer.parseInt(coords[1]);
                var cave=MegacaveField.candidateAt(42,x,z).orElseThrow();
                if(cave.x()!=x||cave.z()!=z)throw new IllegalStateException("Mismatched captured cave");
                var snapshot=TerrainSnapshot.read(file);
                tested++;
                long start=System.nanoTime();
                var city=CityBlueprint.planSurveyed(snapshot,snapshot.bounds(),cave.seed(),10,x,z,45);
                if(city.isEmpty())city=CityBlueprint.planFlexible(snapshot,snapshot.bounds(),cave.seed(),10,x,z,45);
                if(city.isEmpty()) {
                    System.out.println("REPLAY "+name+" no city; ms="+(System.nanoTime()-start)/1_000_000);
                    continue;
                }
                var core=city.get();
                var royal=RoyalPrecinct.enrich(core,snapshot,cave.seed(),3);
                System.out.println("REPLAY ROYAL "+name+" wings="+(royal.districts().size()-core.districts().size())
                    +" extraBlocks="+(royal.geometry().blocks().size()-core.geometry().blocks().size()));
                var housing=UrbanInfill.enrich(royal,snapshot,cave.seed(),8);
                var dense=CityBlueprint.addStreetLinks(housing,snapshot,cave.seed(),4);
                System.out.println("REPLAY STREETS "+name+" extraBlocks="+(dense.geometry().blocks().size()-housing.geometry().blocks().size()));
                var result=CliffInfill.enrich(dense,snapshot,cave.seed(),6);var g=result.geometry();
                System.out.println("REPLAY CLIFF "+name+" rooms="+(result.districts().size()-dense.districts().size())
                    +" excavations="+result.rockWorks().excavations().size());
                System.out.println("REPLAY INFILL "+name+" added="+(result.districts().size()-core.districts().size())
                    +" extraBlocks="+(g.blocks().size()-core.geometry().blocks().size()));
                if(result.routes().size()!=result.districts().size()-1)throw new AssertionError("Disconnected city");
                for(var p:g.blocks().keySet())if(result.rockWorks().replacements().contains(p)
                    ?!snapshot.excavatable(p.x(),p.y(),p.z()):snapshot.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)
                    throw new AssertionError("Masonry intersects measured obstacle");
                for(var p:g.clearance())if(snapshot.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)
                    throw new AssertionError("Clearance intersects measured obstacle");
                for(var p:g.anchors())if(snapshot.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)
                    throw new AssertionError("Unsupported masonry");
                for(var p:result.rockWorks().excavations())if(!snapshot.excavatable(p.x(),p.y(),p.z()))
                    throw new AssertionError("Cliff excavation intersects protected rock");
                for(var p:result.rockWorks().retainedShell())if(snapshot.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)
                    throw new AssertionError("Cliff shell is not intact rock");
                var walking=Walkability.audit(result,snapshot);
                System.out.println("REPLAY WALKABILITY "+name+" reachable="+walking.reachableDistricts()+"/"+walking.totalDistricts()+" missing="+walking.unreachableIds());
                if(!walking.complete())throw new AssertionError("Inaccessible districts: "+walking.unreachableIds());
                passed++;
                System.out.println("REPLAY "+name+" districts="+result.districts().size()+" blocks="+g.blocks().size()
                    +" palaceRadius="+result.districts().getFirst().site().radius()
                    +" ms="+(System.nanoTime()-start)/1_000_000);
                PreviewExport.render(g.blocks(),out.resolve(name.replace(".bin.gz",".png")),"Measured cave "+x+", "+z);
            }
        }
        System.out.println("REPLAY SUMMARY "+passed+"/"+tested+" snapshots yielded exact geometry");
        if(tested!=3||passed<2)throw new AssertionError("Expected connected plans in at least two of three original measured caves");
    }
}
