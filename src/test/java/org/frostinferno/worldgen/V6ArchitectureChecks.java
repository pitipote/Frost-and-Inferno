package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class V6ArchitectureChecks {
    private static void geologyChecks(){
        String old=System.getProperty("frostinferno.kingdomRarity");
        try{
            System.setProperty("frostinferno.kingdomRarity","3");
            int caves=0,kingdoms=0;
            for(int gx=-16;gx<16;gx++)for(int gz=-16;gz<16;gz++){
                var result=MonumentalCavern.candidate(42,gx*2048,gz*2048,-1024,2048);
                if(result.isEmpty())continue;
                var p=result.get();caves++;
                if(p.rx()<280||p.rx()>600||p.ry()<115||p.ry()>250||p.rz()<260||p.rz()>500)
                    throw new AssertionError("Final cavern radius range");
                if(MonumentalCavern.hasKingdom(p))kingdoms++;
                if(!result.equals(MonumentalCavern.candidate(42,p.x(),p.z(),-1024,2048)))
                    throw new AssertionError("Cavern selection differs by chunk");
            }
            if(caves<60||caves>190||kingdoms<caves/5||kingdoms>caves/2)
                throw new AssertionError("Unexpected kingdom frequency: "+kingdoms+"/"+caves);
            var fixture=MonumentalCavern.candidate(42,-3023,1089,-1024,2048).orElseThrow();
            if(!MonumentalCavern.hasKingdom(fixture))throw new AssertionError("Native test fixture lost kingdom");
            var a=new MonumentalCavern.Field(fixture,-1024,1023,(x,z)->300,(x,y,z)->false);
            var b=new MonumentalCavern.Field(fixture,-1024,1023,(x,z)->300,(x,y,z)->false);
            for(int dx=-320;dx<=320;dx+=8)for(int dz=-280;dz<=280;dz+=8){
                int x=fixture.x()+dx,z=fixture.z()+dz;
                var c=a.column(x,z);
                if(!c.equals(b.column(x,z)))throw new AssertionError("Non-deterministic geological column");
                if(c.open()&&(c.floor()<-1015||c.roof()>300))throw new AssertionError("Cavern outside safe vertical envelope");
            }
            // Compare both exact voxel paths on adjacent columns across chunk seams.
            for(int[] offset:new int[][]{{0,0},{16,0},{fixture.rx()-16,0},{0,fixture.rz()-16}}){
                int x0=fixture.x()+offset[0],z0=fixture.z()+offset[1];
                int low=fixture.y()-fixture.ry()-64,high=fixture.y()+fixture.ry()+64;
                var fast=new CaveEnvelope(x0,z0,low,high,a);
                var slow=new CaveEnvelope(x0,z0,low,high,a::inside);
                for(int y=low;y<=high;y++)for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
                    if(fast.zone(x,y,z)!=slow.zone(x,y,z)||fast.outerSkin(x,y,z)!=slow.outerSkin(x,y,z))
                        throw new AssertionError("Column carving differs from voxel reference");
                }
            }
            System.setProperty("frostinferno.kingdomRarity","1");
            if(!MonumentalCavern.hasKingdom(fixture))throw new AssertionError("Explicit all-kingdom test mode");
            System.out.println("MONUMENTAL_GEOLOGY_PASS caves="+caves+" kingdoms="+kingdoms+" deterministic columns");
        }finally{
            if(old==null)System.clearProperty("frostinferno.kingdomRarity");else System.setProperty("frostinferno.kingdomRarity",old);
        }
    }
    private static void routeChecks(){
        var rng=new SplittableRandom(9813);
        for(int t=0;t<400;t++){
            int[] input=new int[rng.nextInt(1,191)];
            for(int i=0;i<input.length;i++)input[i]=rng.nextInt(-800,-300);
            var fast=MonumentalKingdom.terrainGrades(input);
            for(int i=0;i<input.length;i++){
                int exact=Integer.MIN_VALUE;
                for(int j=0;j<input.length;j++)exact=Math.max(exact,input[j]-Math.abs(i-j)/3);
                if(fast[i]!=exact)throw new AssertionError("Road grade optimization changed geometry");
            }
        }
        int count=0;
        for(var p:List.of(new MonumentalCavern.Profile(0,-470,0,400,170,325,42),
                new MonumentalCavern.Profile(-1024,-470,2048,560,240,470,77))){
            var field=new MonumentalCavern.Field(p,-1024,1023,(x,z)->300,(x,y,z)->false);
            if(field.galleries().size()!=3)throw new AssertionError("Missing peripheral branches");
            for(var g:field.galleries()){
                int oldY=Integer.MIN_VALUE;
                for(int i=(int)Math.ceil(g.reach()*0.74);i<=g.reach()*1.07;i++){
                    double across=g.center(i);
                    int x=p.x()+(int)Math.round(i*g.ca()-across*g.sa());
                    int z=p.z()+(int)Math.round(i*g.sa()+across*g.ca());
                    int y=(int)Math.floor(p.y()-p.ry()*0.43+(i-0.68*g.reach())*0.24)+5;
                    if(oldY!=Integer.MIN_VALUE&&Math.abs(oldY-y)>1)
                        throw new AssertionError("Gallery gradient discontinuity");
                    for(int h=0;h<3;h++)if(field.at(x,y+h,z)!=CaveSurvey.Material.AIR)
                        throw new AssertionError("Blocked peripheral gallery at "+x+","+y+","+z);
                    oldY=y;count++;
                }
            }
        }
        System.out.println("MONUMENTAL_ROUTES_PASS exactGradients=400 galleryCenterSamples="+count);
    }
    private static void seedChecks()throws Exception{
        var output=new ArrayList<String>();
        var centers=new HashSet<String>();
        var families=new HashSet<Integer>();
        int minWidth=Integer.MAX_VALUE,maxWidth=0,minHeight=Integer.MAX_VALUE,maxHeight=0;
        for(long seed:new long[]{42L,0L,-123456789L,987654321L,Long.MIN_VALUE,Long.MAX_VALUE}){
            int caves=0,kingdoms=0;
            MonumentalCavern.Profile nearest=null;double best=Double.POSITIVE_INFINITY;
            for(int gx=-12;gx<=12;gx++)for(int gz=-12;gz<=12;gz++){
                var candidate=MonumentalCavern.candidate(seed,gx*2048,gz*2048,-1024,2048);
                if(candidate.isEmpty())continue;
                var p=candidate.get();caves++;
                families.add(p.shapeFamily());minWidth=Math.min(minWidth,p.rx()*2);maxWidth=Math.max(maxWidth,p.rx()*2);
                minHeight=Math.min(minHeight,p.ry()*2);maxHeight=Math.max(maxHeight,p.ry()*2);
                for(int[] offset:new int[][]{{0,0},{16,16},{-16,-16}}){
                    if(!candidate.equals(MonumentalCavern.candidate(seed,p.x()+offset[0],p.z()+offset[1],-1024,2048)))
                        throw new AssertionError("Candidate is not independent of chunk visitation");
                }
                if(!MonumentalCavern.hasKingdom(p))continue;
                kingdoms++;
                double distance=Math.hypot(p.x(),p.z());
                if(distance<best){best=distance;nearest=p;}
            }
            if(nearest==null||kingdoms>=caves||caves<30)throw new AssertionError("Unexpected seed distribution "+seed);
            String center=nearest.x()+","+nearest.z();
            if(!centers.add(center))throw new AssertionError("Independent seeds selected the same nearest fixture");
            output.add(seed+"\t"+center);
            System.out.println("MONUMENTAL_SEED_PASS seed="+seed+" caves="+caves+" kingdoms="+kingdoms+" nearest="+center);
        }
        if(families.size()!=4||maxWidth-minWidth<500||maxHeight-minHeight<200)
            throw new AssertionError("Insufficient cavern size and shape diversity");
        System.out.println("MONUMENTAL_DIVERSITY_PASS families="+families.size()+" width="+minWidth+".."+maxWidth+" height="+minHeight+".."+maxHeight);
        var path=Path.of("build/seeded-results/multiseed-fixtures.tsv");
        Files.createDirectories(path.getParent());Files.write(path,output);
    }
    public static void main(String[] args)throws Exception{
        seedChecks();
        routeChecks();
        geologyChecks();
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
        for(int radius:new int[]{28,38,48}){
            int height=radius==28?36:54;
            for(int seed=42;seed<=43;seed++){
                var site=new CityPlanner.Site(0,0,-500,0,radius,height,1,false);
                var complex=AbyssalComplex.generate(site,seed).orElseThrow(()->new AssertionError("Disconnected abyssal complex"));
                if(!complex.equals(AbyssalComplex.generate(site,seed).orElseThrow()))
                    throw new AssertionError("Non-deterministic abyssal complex");
                var reached=Walkability.reachable(complex.blocks(),empty,new Pos(0,-500,0));
                if(!reached.containsAll(complex.landings()))throw new AssertionError("Inaccessible complex floor");
                if(complex.blocks().size()<(radius==28?6000:9000)||complex.landings().size()<12)
                    throw new AssertionError("Insufficient monumental ensemble: radius="+radius+" masonry="+complex.blocks().size()+" landings="+complex.landings().size());
                for(var q:complex.blocks().keySet())if(q.x()*q.x()+q.z()*q.z()>radius*radius||q.y()<-500||q.y()>=-500+height)
                    throw new AssertionError("Complex outside fitted volume");
                if(seed==42)PreviewExport.render(complex.blocks(),out.resolve("abyssal-complex-"+radius+".png"),"Connected stone citadel with upper bridges");
                System.out.println("ABYSSAL_COMPLEX_PASS radius="+radius+" masonry="+complex.blocks().size()+" accessibleLandings="+complex.landings().size());
            }
        }
        // Test the actual tall urban ensemble used by the revised planner,
        // not only the older 54-block variant.
        for(int seed=42;seed<=43;seed++){
            var site=new CityPlanner.Site(0,0,-500,0,48,64,1,false);
            var ensemble=AbyssalComplex.generate(site,seed).orElseThrow(()->new AssertionError("Tall urban ensemble disconnected"));
            var reached=Walkability.reachable(ensemble.blocks(),empty,new Pos(0,-500,0));
            if(!reached.containsAll(ensemble.landings()))throw new AssertionError("New inhabited galleries disconnected");
            int edge=(int)Math.floor(48/Math.sqrt(2))-6;
            long joined=ensemble.landings().stream().filter(q->q.y()>-500&&
                (q.x()==0&&Math.abs(q.z())==edge||q.z()==0&&Math.abs(q.x())==edge)).count();
            if(joined<3)throw new AssertionError("No complete multi-storey frontage: "+joined);
            PreviewExport.render(ensemble.blocks(),out.resolve("continuous-ensemble-"+seed+".png"),
                "Tall interconnected inhabited stone ensemble");
            System.out.println("CONTINUOUS_ENSEMBLE_PASS seed="+seed+" upperGalleryLandings="+joined+" masonry="+ensemble.blocks().size());
        }
        for(int radius:new int[]{24,32,48})for(long seed:new long[]{42L,77L}){
            int height=radius==24?44:radius==32?54:64;
            var site=new CityPlanner.Site(1,0,-500,0,radius,height,1,false);
            var citadel=CrownedCitadel.generate(site,seed).orElseThrow(()->new AssertionError("Paired citadel stairs or elevated gallery disconnected"));
            if(!citadel.equals(CrownedCitadel.generate(site,seed).orElseThrow()))
                throw new AssertionError("Non-deterministic paired citadel");
            var reached=Walkability.reachable(citadel.blocks(),empty,new Pos(0,-500,0));
            if(citadel.landings().size()!=7||!reached.containsAll(citadel.landings()))
                throw new AssertionError("Missing citadel landing");
            if(citadel.blocks().size()<3000)throw new AssertionError("Insufficient citadel masonry");
            if(seed==42)PreviewExport.render(citadel.blocks(),out.resolve("crowned-citadel-"+radius+".png"),"Paired domed towers and elevated arcaded gallery");
            System.out.println("CROWNED_CITADEL_PASS radius="+radius+" masonry="+citadel.blocks().size()+" landings="+citadel.landings().size());
        }
        for(var program:AncientInteriors.Program.values()){
            var room=new HashMap<Pos,StoneArchitecture.Stone>();
            for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){
                room.put(new Pos(x,0,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
                room.put(new Pos(x,8,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
            }
            if(!AncientInteriors.furnish(room,new Pos(0,0,0),9,program,true))
                throw new AssertionError("Authored room composition failed "+program);
            long furniture=room.keySet().stream().filter(q->q.y()>0&&q.y()<8).count();
            if(furniture<6)throw new AssertionError("Empty room "+program);
            for(var e:room.entrySet())if(!e.getValue().fullCube()){
                var q=e.getKey();var support=room.get(new Pos(q.x(),q.y()-1,q.z()));
                if(support==null||!support.fullCube())throw new AssertionError("Unsupported furniture");
            }
            System.out.println("ANCIENT_INTERIOR_PASS "+program+" furniture="+furniture);
        }
        // A real vaulted room: verify both orientation families, physical
        // supports and clear central procession, not just decoration counts.
        for(int[] direction:new int[][]{{0,1},{1,0}}){
            var room=new HashMap<Pos,StoneArchitecture.Stone>();
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
                room.put(new Pos(x,0,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
                room.put(new Pos(x,12,z),StoneArchitecture.Stone.DEEPSLATE_TILES);
            }
            int bays=VaultedHall.furnish(room,new Pos(0,0,0),direction[0],direction[1],8,10,12,true);
            if(bays!=5)throw new AssertionError("Incomplete vaulted hall: "+bays);
            long lamps=room.values().stream().filter(m->m==StoneArchitecture.Stone.LANTERN).count();
            if(lamps!=2)throw new AssertionError("Unpaired architectural lights");
            for(var e:room.entrySet())if(e.getValue()==StoneArchitecture.Stone.LANTERN){
                var q=e.getKey();var support=room.get(new Pos(q.x(),q.y()-1,q.z()));
                if(support==null||!support.fullCube())throw new AssertionError("Unsupported architectural light");
            }
            for(int v=-11;v<=11;v++)for(int y=1;y<=4;y++)
                if(room.containsKey(new Pos(v*direction[0],y,v*direction[1])))throw new AssertionError("Vault blocks aisle");
            var cutaway=new HashMap<>(room);
            cutaway.keySet().removeIf(q->q.y()==12||q.z()>6);
            PreviewExport.render(cutaway,out.resolve("vaulted-hall-"+direction[0]+".png"),"Actual carved rib vaults and recessed lights - cutaway");
            System.out.println("VAULTED_HALL_PASS bays="+bays+" lamps="+lamps);
        }
        var capitalProfiles=new HashSet<String>();
        for(int size=0;size<4;size++){
            var capitalSpec=size==1?new MonumentalPalace.Spec(0,-500,0,68,44,112,77):
                new MonumentalPalace.Spec(0,-500,0,108,74,200,42+size);

            var capital=FusedCapital.generate(capitalSpec);
            var reachableCapital=Walkability.reachable(capital.blocks(),empty,capital.root());
            var missing=capital.landings().stream().filter(q->!reachableCapital.contains(q)).toList();
            if(capital.wings()<6||capital.wings()>8||capital.galleries()<2||!missing.isEmpty())
                throw new AssertionError("Fused capital missing public levels: "+missing);
            if(!capital.equals(FusedCapital.generate(capitalSpec)))throw new AssertionError("Non-deterministic capital");
            // Compare exterior volume profiles at multiple heights, not
            // merely differences in stone texture or random props.
            var profile=new StringBuilder();
            for(int y=16;y<capitalSpec.height();y+=16)
                for(int z=-capitalSpec.halfDepth();z<=capitalSpec.halfDepth();z+=8){
                    int left=0,right=0;
                    for(int x=8;x<=capitalSpec.halfWidth();x++){
                        if(capital.blocks().containsKey(new Pos(-x,capitalSpec.y()+y,z)))left=x;
                        if(capital.blocks().containsKey(new Pos(x,capitalSpec.y()+y,z)))right=x;
                    }
                    profile.append(left).append('/').append(right).append(';');
                }
            if(!capitalProfiles.add(profile.toString()))throw new AssertionError("Repeated capital massing");
            PreviewExport.render(capital.blocks(),out.resolve("fused-capital-"+size+".png"),
                "Continuous monumental inhabited capital - actual block geometry");
            System.out.println("FUSED_CAPITAL_PASS wings="+capital.wings()+" galleries="+capital.galleries()+
                " landings="+capital.landings().size()+" masonry="+capital.blocks().size());
        }
        var keep=V6UpperKeep.geometry(0,-500,0);
        if(keep.size()!=26602)throw new AssertionError("Wrong original V6 keep");
        PreviewExport.render(keep,out.resolve("v6-upper-keep.png"),"Original V6 tall colonnaded keep");
        var crown=V6RoyalCrown.geometry(0,-500,0);
        if(crown.size()!=8831)throw new AssertionError("Wrong imported royal crown");
        PreviewExport.render(crown,out.resolve("v6-royal-crown.png"),"Actual original V6 central palace crown");
        var spec=new MonumentalPalace.Spec(0,-500,0,108,74,200,42);
        var palace=MonumentalPalace.generate(spec);
        for(var design:List.of(palace)){
            long paved=design.masonry().keySet().stream().filter(q->q.y()==spec.y()).count();
            long full=0;int w=spec.halfWidth(),d=spec.halfDepth();
            for(int x=-w;x<=w;x++)for(int z=-d;z<=d;z++)
                if(Math.abs(x)+Math.abs(z)<=w+d-Math.min(w,d)/5)full++;
            if(paved>=full*0.96)throw new AssertionError("Royal terrace remains a nearly solid platform "+paved+"/"+full);
            System.out.println("ROYAL_TERRACE_PASS paved="+paved+" original="+full);
        }
        long royalProps=palace.masonry().values().stream().filter(m->m==StoneArchitecture.Stone.ANVIL||m==StoneArchitecture.Stone.CAULDRON||m==StoneArchitecture.Stone.SOUL_LANTERN).count();
        if(royalProps<4)throw new AssertionError("Royal interior compositions missing");
        var alternate=MonumentalPalace.generate(new MonumentalPalace.Spec(0,-500,0,108,74,200,43));
        if(alternate.masonry().equals(palace.masonry())||!Walkability.reachable(alternate.masonry(),empty,alternate.entrance()).containsAll(alternate.landings()))
            throw new AssertionError("Royal variant is identical or disconnected");
        PreviewExport.render(alternate.masonry(),out.resolve("v6-palace-variant.png"),"Seed-varied ceremonial palace composition");
        var third=MonumentalPalace.generate(new MonumentalPalace.Spec(0,-500,0,108,74,200,44));
        if(!Walkability.reachable(third.masonry(),empty,third.entrance()).containsAll(third.landings()))
            throw new AssertionError("Third royal variant has disconnected floors");
        if(third.masonry().equals(alternate.masonry())||third.masonry().equals(palace.masonry()))
            throw new AssertionError("Royal family lacks actual geometric variation");
        // Compare upper silhouettes, not just small details on the ground.
        var upperA=new HashSet<Pos>();var upperB=new HashSet<Pos>();var upperC=new HashSet<Pos>();
        for(var q:palace.masonry().keySet())if(q.y()>=spec.y()+120)upperA.add(q);
        for(var q:alternate.masonry().keySet())if(q.y()>=spec.y()+120)upperB.add(q);
        for(var q:third.masonry().keySet())if(q.y()>=spec.y()+120)upperC.add(q);
        if(upperA.equals(upperB)||upperB.equals(upperC)||upperA.equals(upperC))
            throw new AssertionError("Upper royal volumes still identical");
        PreviewExport.render(third.masonry(),out.resolve("v6-palace-variant-3.png"),"Third royal sanctuary and foreground pavilion arrangement");
        System.out.println("ROYAL_SILHOUETTES_PASS upperVolumes="+upperA.size()+","+upperB.size()+","+upperC.size());
        System.out.println("ROYAL_INTERIOR_VARIATION_PASS props="+royalProps);
        int facade=spec.halfDepth()*59/100;
        for(int y=1;y<=14;y++){
            if(palace.masonry().containsKey(new Pos(24,spec.y()+y,facade)))
                throw new AssertionError("Double-height royal arcade obstructed at "+y);
        }
        if(!palace.masonry().containsKey(new Pos(24,spec.y()+8,0)))
            throw new AssertionError("Recessed interior mezzanine missing");
        System.out.println("ROYAL_ARCADE_PASS clearHeight=14 recessedMezzanine=true");
        for(int side:new int[]{-1,1}){
            int x=side*spec.halfWidth()*38/100,z=spec.halfDepth()-6;
            if(palace.masonry().get(new Pos(x,spec.y()+18,z))!=StoneArchitecture.Stone.CHISELED_STONE_BRICKS)
                throw new AssertionError("Missing paired royal guardian sculpture");
        }
        var airOnly=new SeededKingdom.Fragment(new CityBlueprint.Piece(Map.of(),Set.of(new Pos(-1,-500,0)),Set.of()),
            new CityBlueprint.RockWorks(Set.of(),Set.of(),Set.of()));
        if(!KingdomSectors.positions(airOnly).toList().equals(List.of(new Pos(-1,-500,0))))
            throw new AssertionError("Clearance-only native sector lost its pivot");
        var reached=Walkability.reachable(palace.masonry(),empty,palace.entrance());
        if(!reached.containsAll(palace.landings()))throw new AssertionError("New monumental palace circulation");
        if(MonumentalPalace.fit(spec,empty,0).isEmpty())throw new AssertionError("New monumental palace did not fit");
        PreviewExport.render(palace.masonry(),out.resolve("v6-palace-200.png"),"200-block royal sanctuary with domed pavilions");
        System.out.println("V6_PALACE_PASS dimensions=217x200x149 masonry="+palace.masonry().size()+" landings="+palace.landings().size());
    }
}
