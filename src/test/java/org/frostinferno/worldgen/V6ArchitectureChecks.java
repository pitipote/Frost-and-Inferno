package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class V6ArchitectureChecks {
    public static void main(String[] args)throws Exception{
        var hashes=Map.ofEntries(
            Map.entry(0,"a7b94fd2eb7d59f45e251520d5dee7a267fc60d51681ca36963450839f5c8f8e"),
            Map.entry(1,"f386d80385c480b99dd8f21984291d475eb18931efb923c2ab20dd3ec8c594de"),
            Map.entry(2,"b5568a838a4f53afbef68c223cdc6d8b0312e7a5cfc9ee38d9dc341cddc0a197"),
            Map.entry(3,"b1cfdb731ea6278b90c436ff1897292c82504dc07293e38169bad6cc5d9e5471"),
            Map.entry(4,"be51ba2541cd5c645f38df18f64270d38cbfe13df141ba4fbc8c136d68f1e131"),
            Map.entry(5,"8d2eab9096960e80aa3e53dec8d00a20cada40324d1006f2bb8858c9b4b7a5c6"),
            Map.entry(7,"2c14502f836be3dfb40fe49040a188ff4fcdaec7131674213fbba235db44ef2a"),
            Map.entry(8,"09fb58175111e38f7bc05ed9ccb2e6bed23522499a8de83110bc163b39577758"),
            Map.entry(9,"6c2b886f7cf34064a010b1ee95f5acd73d21790ebea91248caf65992815833a1"),
            Map.entry(10,"709519a06acfb6744c18cfc9365cc8162457afa93572bd306d2f55218759be33"),
            Map.entry(14,"607bf2862298c5c7fb09994f5730daa1f2fac50ca488ebd68b94dccb1913d719"),
            Map.entry(23,"c968b17076bf07dbc95626a2d3ce446b9debe1641345759259dddc3376656e55"),
            Map.entry(26,"20f1b52df35e1c7dcfb6cde08dc10dd346ac3d400ac5e942a8348eb21ccff9b3"),
            Map.entry(27,"db75d469d479909412e85073e30d6384d12d453ba3bb78eeb9beccb6cc43a80e"),
            Map.entry(28,"4cf3a4486cc6a67ad9a3df289a4e079977f39d087ec0ad750e5542a97c2605b8"),
            Map.entry(29,"04031669bf2f177985ee729daa490ce1246794529245855b1f74358366ef0b94"),
            Map.entry(32,"d55f19215e57c0d43308bfd48da08d4927190f339d9e095449a76434503034c9"),
            Map.entry(34,"cc902c8b8963668510e005dcc32156fd3d4472104721cdac9021fb1dd7384a2a"),
            Map.entry(35,"4c9fbc4a69da1af4ccb90d5c9f3261a5735d4a2571d2d7537b3c532af60765ad"));
        var sha=MessageDigest.getInstance("SHA-256");
        var out=Path.of("build/seeded-results/v6-overhaul");Files.createDirectories(out);
        CaveSurvey.Terrain empty=(x,y,z)->y<-500?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        int n=0,allLandings=0;
        var collection=new HashMap<Pos,StoneArchitecture.Stone>();
        for(var b:V6Modules.all()){
            String digest=HexFormat.of().formatHex(sha.digest(b.cells()));
            if(!digest.equals(hashes.get(b.id())))throw new AssertionError("V6 source mismatch "+b.name());
            for(int rot=0;rot<4;rot++){
                var d=V6Modules.generate(b,-137,-500,223,rot);
                if(!Walkability.reachable(d.blocks(),empty,d.entrance()).containsAll(d.landings()))
                    throw new AssertionError("Inaccessible adapted V6 module "+b.name()+" rotation "+rot);
                allLandings+=d.landings().size();n++;
            }
            collection.putAll(V6Modules.generate(b,(b.id()%6)*30,-500,(b.id()/6)*30,0).blocks());
        }
        PreviewExport.render(collection,out.resolve("v6-original-modules.png"),"Original V6 building modules - stone palette, adapted entrances");
        System.out.println("V6_MODULES_PASS sourceModules="+V6Modules.all().size()+" rotatedDesigns="+n+" checkedLandings="+allLandings);
        for(int i=0;i<4;i++){
            int radius=i%2==0?38:48;
            var site=new CityPlanner.Site(0,-120+i*200,-500,220,radius,54,1,false);
            var d=V6Quarter.generate(site,42+i).orElseThrow(()->new AssertionError("V6 quarter not assembled"));
            if(d.sourceIds().size()<4)throw new AssertionError("Sparse V6 quarter");
            if(!d.equals(V6Quarter.generate(site,42+i).orElseThrow()))throw new AssertionError("Non-deterministic V6 quarter");
            if(!Walkability.reachable(d.blocks(),empty,new Pos(site.x(),site.y(),site.z())).containsAll(d.landings()))
                throw new AssertionError("Disconnected source module");
            if(i<2)PreviewExport.render(d.blocks(),out.resolve("v6-quarter-"+i+".png"),"Adaptive original V6 urban quarter");
            System.out.println("V6_QUARTER_PASS radius="+radius+" modules="+d.sourceIds()+" masonry="+d.blocks().size()+" landings="+d.landings().size());
        }
        var keep=V6UpperKeep.geometry(0,-500,0);
        if(keep.size()!=26602)throw new AssertionError("Wrong original V6 keep");
        PreviewExport.render(keep,out.resolve("v6-upper-keep.png"),"Original V6 tall colonnaded keep");
        var crown=V6RoyalCrown.geometry(0,-500,0);
        if(crown.size()!=8831)throw new AssertionError("Wrong imported royal crown");
        PreviewExport.render(crown,out.resolve("v6-royal-crown.png"),"Actual original V6 central palace crown");
        var spec=new MonumentalPalace.Spec(0,-500,0,108,74,200,42);
        var palace=MonumentalPalace.generate(spec);
        var reached=Walkability.reachable(palace.masonry(),empty,palace.entrance());
        if(!reached.containsAll(palace.landings()))throw new AssertionError("New monumental palace circulation");
        if(MonumentalPalace.fit(spec,empty,0).isEmpty())throw new AssertionError("New monumental palace did not fit");
        PreviewExport.render(palace.masonry(),out.resolve("v6-palace-200.png"),"New 200-block-tall palace with original V6 crown");
        System.out.println("V6_PALACE_PASS dimensions=217x200x149 masonry="+palace.masonry().size()+" landings="+palace.landings().size());
    }
}
