package org.frostinferno.worldgen;

import static org.frostinferno.worldgen.CaveSurvey.Material.*;

/** Dependency-free regression executable, invoked by Gradle check. */
public final class SurveyChecks {
    private static void require(boolean ok,String message) {
        if(!ok) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        abyssalChecks();
        var b=new CaveSurvey.Bounds(0,0,0,176,112,176);
        CaveSurvey.Terrain open=(x,y,z)->y<12||y>=85?ROCK:AIR;
        var survey=CaveSurvey.scan(open,b);
        var plan=survey.plan(19L,8).orElseThrow();
        require(plan.districts().size()>=2,"Flat cavern must permit connected districts");
        require(plan.districts().getFirst().kind()==CityPlanner.Kind.PALACE,"Palace first");
        require(plan.connections().size()==plan.districts().size()-1,"Connected tree");
        require(plan.equals(CaveSurvey.scan(open,b).plan(19L,8).orElseThrow()),"Deterministic");
        require(CaveSurvey.scan((x,y,z)->ROCK,b).plan(19L,8).isEmpty(),"Solid rock is not a city");
        require(CaveSurvey.scan((x,y,z)->y<12||y>=30?ROCK:AIR,b).plan(19L,8).isEmpty(),"Low ceiling rejects palace");
        var divided=CaveSurvey.scan((x,y,z)->x>=85&&x<=91?BLOCKED:open.at(x,y,z),b);
        var sites=divided.sites().stream().collect(java.util.stream.Collectors.toMap(CityPlanner.Site::id,s->s));
        require(divided.routes().stream().noneMatch(r->(sites.get(r.from()).x()<85&&sites.get(r.to()).x()>91)
                ||(sites.get(r.to()).x()<85&&sites.get(r.from()).x()>91)),"Blocked wall cannot be bridged through");
        var cavern = new MegacaveField.Cavern(0,0,0,160,45,150,99L);
        require(!MegacaveField.shouldCarve(cavern,0,-20,0,100,-64,319),"Central rock retained");
        require(MegacaveField.shouldCarve(cavern,0,8,0,100,-64,319),"Central chamber above rock");
        require(!MegacaveField.shouldCarve(cavern,0,8,0,20,-64,319),"Surface buffer");
        require(!MegacaveField.shouldCarve(cavern,0,-60,0,100,-64,319),"Bottom buffer");
        require(!MegacaveField.shouldCarve(cavern,500,0,0,100,-64,319),"Finite cavern");
        int found=0;
        for(int x=-16;x<16;x++) for(int z=-16;z<16;z++) {
            var a=MegacaveField.candidate(42,x,z);
            require(a.equals(MegacaveField.candidate(42,x,z)),"Seed determinism");
            if(a.isPresent()) {
                found++;
                var v=a.orElseThrow();
                require(a.equals(MegacaveField.candidateAt(42,v.x(),v.z())),"Cell lookup");
            }
        }
        require(found>60&&found<190,"Rare occurrence");
        for(var kind:CityPlanner.Kind.values()) {
            int radius=kind==CityPlanner.Kind.PALACE?24:8;
            int clearance=kind==CityPlanner.Kind.PALACE?42:12;
            var site=new CityPlanner.Site(1,100,-10,-100,radius,clearance,1.0,false);
            var district=new CityPlanner.District(site,kind);
            var blueprint=StoneArchitecture.generate(district,42L);
            require(!blueprint.blocks().isEmpty(),"Nonempty building "+kind);
            require(blueprint.equals(StoneArchitecture.generate(district,42L)),"Deterministic building "+kind);
            for(var p:blueprint.blocks().keySet()) {
                long dx=p.x()-site.x(), dz=p.z()-site.z();
                require(dx*dx+dz*dz<=radius*radius,"Footprint "+kind);
                require(p.y()>=site.y()&&p.y()<site.y()+clearance-1,"Height "+kind);
            }
            int top=blueprint.blocks().keySet().stream().mapToInt(StoneArchitecture.Pos::y).max().orElseThrow();
            require(top>site.y()+5,"Meaningful height "+kind);
        }
        for(var district:plan.districts()) require(!StoneArchitecture.generate(district,19L).blocks().isEmpty(),"Planned building");
        var low=new StoneArchitecture.Pos(0,0,0);
        var high=new StoneArchitecture.Pos(1,0,0);
        var stone=StoneArchitecture.Stone.STONE_BRICKS;
        var stepped=java.util.Map.of(low,stone,new StoneArchitecture.Pos(0,5,0),stone,
            high,stone,new StoneArchitecture.Pos(1,20,0),stone);
        var interior=CityBlueprint.buildingClearance(stepped,0);
        require(interior.contains(new StoneArchitecture.Pos(0,4,0)),"Low room interior protected");
        require(!interior.contains(new StoneArchitecture.Pos(0,6,0)),"Sky above low roof is not interior");
        require(interior.contains(new StoneArchitecture.Pos(1,19,0)),"Tall room interior protected");
        require(!interior.contains(new StoneArchitecture.Pos(1,20,0)),"Masonry is not clearance");
        // Full surveyed-city preflight: an obstruction in the measured cave is not rock support.
        CaveSurvey.Terrain irregular=(x,y,z)->{
            if(x>=80&&x<=87&&z>=0&&z<=110&&y>=12&&y<85)return BLOCKED;
            return open.at(x,y,z);
        };
        var snapshot=TerrainSnapshot.capture(b,irregular);
        require(snapshot.at(82,20,50)==BLOCKED,"Snapshot retains protected obstacle");
        require(snapshot.at(-1,20,50)==BLOCKED,"Outside snapshot remains unknown");
        require(snapshot.at(30,8,50)==ROCK,"Snapshot retains foundation");
        require(snapshot.at(30,20,50)==AIR,"Snapshot retains air");
        var surveyed=CityBlueprint.planSurveyed(snapshot,b,19L,4).orElseThrow();
        require(surveyed.districts().size()>=2,"Measured city has connected districts");
        require(surveyed.routes().size()==surveyed.districts().size()-1,"Measured city is connected");
        for(var p:surveyed.geometry().blocks().keySet())
            require(irregular.at(p.x(),p.y(),p.z())==AIR,"Measured masonry avoids obstacles");
        for(var p:surveyed.geometry().clearance())
            require(irregular.at(p.x(),p.y(),p.z())==AIR,"Measured clearance avoids obstacles");
        for(var p:surveyed.geometry().anchors())
            require(irregular.at(p.x(),p.y(),p.z())==ROCK,"Measured foundations use actual rock");
        require(CityBlueprint.planSurveyed((x,y,z)->BLOCKED,b,19L,4).isEmpty(),"Unknown terrain never becomes construction");
        System.out.println("Surveyed terrain city: "+surveyed.districts().size()+" connected districts, "+surveyed.geometry().blocks().size()+" blocks");
        for(int radius:new int[]{7,8,12,16,24,28,32})for(int clearance:new int[]{12,22,28,42,60})
            for(var kind:CityPlanner.Kind.values()) {
                if(kind==CityPlanner.Kind.PALACE&&(radius<12||clearance<22))continue;
                var s=new CityPlanner.Site(13,0,0,0,radius,clearance,1.0,false);
                var bp=StoneArchitecture.generate(new CityPlanner.District(s,kind),133L);
                require(!bp.blocks().isEmpty(),"Architectural variant is nonempty");
                for(var p:bp.blocks().keySet())require((long)p.x()*p.x()+(long)p.z()*p.z()<=radius*radius
                    &&p.y()>=0&&p.y()<clearance-1,"Variant envelope: "+kind+"/"+radius+"/"+clearance);
            }
        try {
            var temp=java.nio.file.Files.createTempFile("frost-snapshot",".bin.gz");
            try {
                snapshot.write(temp);
                var restored=TerrainSnapshot.read(temp);
                require(restored.bounds().equals(snapshot.bounds()),"Snapshot bounds round trip");
                require(restored.counts().equals(snapshot.counts()),"Snapshot cell counts round trip");
                require(restored.at(82,20,50)==BLOCKED&&restored.at(30,8,50)==ROCK
                    &&restored.at(30,20,50)==AIR,"Snapshot categories round trip");
            }finally{java.nio.file.Files.deleteIfExists(temp);}
        }catch(java.io.IOException e){throw new AssertionError("Snapshot replay",e);}
        var compactSite=new CityPlanner.Site(123,0,0,0,12,22,1.0,false);
        var compact=StoneArchitecture.generate(new CityPlanner.District(compactSite,CityPlanner.Kind.PALACE),19L);
        for(var p:compact.blocks().keySet())require(Math.abs(p.x())<=6&&Math.abs(p.z())<=6
            &&p.y()>=0&&p.y()<22,"Exact compact palace search envelope");
        CaveSurvey.Terrain smallPlatform=(x,y,z)->y<12?ROCK:
            y<34&&Math.abs(x-90)<=6&&Math.abs(z-90)<=6?AIR:BLOCKED;
        var smallSurvey=CaveSurvey.flexibleSites(smallPlatform,b,90,90,40);
        require(smallSurvey.palaces().stream().anyMatch(a->a.site().x()==90&&a.site().z()==90&&a.site().y()==12
            &&a.site().radius()==12),"Dense exact search recovers one-block-aligned compact platform");
        var flexible=CityBlueprint.planFlexible(snapshot,b,19L,4,88,88,55).orElseThrow();
        require(flexible.districts().size()>=2,"Exact flexible plan finds connected measured sites");
        require(flexible.routes().size()==flexible.districts().size()-1,"Flexible route tree");
        for(var p:flexible.geometry().blocks().keySet())
            require(snapshot.at(p.x(),p.y(),p.z())==AIR,"Flexible masonry never overwrites obstacles");
        for(var p:flexible.geometry().anchors())
            require(snapshot.at(p.x(),p.y(),p.z())==ROCK,"Flexible anchors have actual rock");
        System.out.println("Flexible measured city: "+flexible.districts().size()+" connected districts");
        // Walking audit distinguishes a graph edge from a physically usable walkway.
        var walkA=new CityPlanner.Site(1,0,12,0,12,22,1.0,false);
        var walkB=new CityPlanner.Site(2,8,13,0,7,12,1.0,false);
        var walkDistricts=java.util.List.of(new CityPlanner.District(walkA,CityPlanner.Kind.PALACE),
            new CityPlanner.District(walkB,CityPlanner.Kind.RESIDENCES));
        var walkRoutes=java.util.List.of(new CityPlanner.Route(1,2,9));
        var walkBlocks=new java.util.HashMap<StoneArchitecture.Pos,StoneArchitecture.Stone>();
        for(int x=0;x<=8;x++)walkBlocks.put(new StoneArchitecture.Pos(x,x<4?12:13,0),
            StoneArchitecture.Stone.STONE_BRICKS);
        var walkCity=new CityBlueprint.SurveyedCity(walkDistricts,walkRoutes,
            new CityBlueprint.Piece(walkBlocks,java.util.Set.of(),java.util.Set.of()));
        require(Walkability.audit(walkCity,open).complete(),"Continuous stepped walkway connects districts");
        walkBlocks.remove(new StoneArchitecture.Pos(4,13,0));
        var brokenCity=new CityBlueprint.SurveyedCity(walkDistricts,walkRoutes,
            new CityBlueprint.Piece(walkBlocks,java.util.Set.of(),java.util.Set.of()));
        require(!Walkability.audit(brokenCity,open).complete(),"Graph edge cannot hide a missing bridge block");
        // Dry skin is a geological surface, never an artificial wall between chunks.
        CaveEnvelope.Field chamber=(x,y,z)->x>=-5&&x<=35&&z>=0&&z<=15&&y>=0&&y<=20;
        var leftEnvelope=new CaveEnvelope(0,0,0,20,chamber);
        var rightEnvelope=new CaveEnvelope(16,0,0,20,chamber);
        require(leftEnvelope.zone(15,10,7)==CaveEnvelope.Zone.INTERIOR
            &&rightEnvelope.zone(16,10,7)==CaveEnvelope.Zone.INTERIOR,"No seam wall between chunks");
        require(leftEnvelope.zone(7,0,7)==CaveEnvelope.Zone.SKIN
            &&leftEnvelope.zone(7,20,7)==CaveEnvelope.Zone.SKIN,"Rock floor and ceiling skin");
        require(leftEnvelope.zone(7,10,0)==CaveEnvelope.Zone.SKIN
            &&leftEnvelope.zone(7,10,15)==CaveEnvelope.Zone.SKIN,"Lateral rock skin");
        require(leftEnvelope.zone(7,21,7)==CaveEnvelope.Zone.OUTSIDE,"No changes beyond chamber");
        require(Walkability.audit(flexible,snapshot).complete(),"Every measured district physically accessible");
        try {
            var root=java.nio.file.Files.createTempDirectory("frost-city-ledger");
            try {
                var ledger=new CityBuildLedger(root);
                require(ledger.status(16,-32)==CityBuildLedger.Status.UNCLAIMED,"Fresh save is unclaimed");
                require(ledger.claim(16,-32),"First claim succeeds");
                require(!new CityBuildLedger(root).claim(16,-32),"Restart refuses duplicate claim");
                require(new CityBuildLedger(root).status(16,-32)==CityBuildLedger.Status.CLAIMED,"Unfinished build stays locked");
                ledger.complete(16,-32,true);
                require(new CityBuildLedger(root).status(16,-32)==CityBuildLedger.Status.BUILT,"Completed city survives restart");
                require(!ledger.claim(16,-32),"Completed city cannot be rebuilt");
                require(ledger.claim(-16,32),"Independent cave claim");
                ledger.complete(-16,32,false);
                require(ledger.status(-16,32)==CityBuildLedger.Status.SKIPPED,"Skipped cave status persists");
            }finally {
                try(var paths=java.nio.file.Files.walk(root)) {
                    for(var file:paths.sorted(java.util.Comparator.reverseOrder()).toList())
                        java.nio.file.Files.deleteIfExists(file);
                }
            }
        }catch(java.io.IOException e){throw new AssertionError("City ledger persistence",e);}
        require(ConstructionGuard.near(0,239,-50,45,0,239,100,10,100),"Underground player excludes construction");
        require(ConstructionGuard.near(0,239,-50,45,0,239,-32,45,100),"Inclusive horizontal margin");
        require(!ConstructionGuard.near(0,239,-50,45,0,239,-33,45,100),"Distant player does not exclude construction");
        require(!ConstructionGuard.near(0,239,-50,45,0,239,100,66,100),"Player above vertical exclusion region");
        require(ConstructionGuard.near(0,239,-50,45,0,239,Double.NaN,100,100),"Invalid player position fails closed");
        require(!ConstructionGuard.underground(64,64),"Surface exploration is allowed");
        require(ConstructionGuard.underground(55,64),"Underground exploration excludes new city");
        require(ConstructionGuard.underground(64,null),"Unknown terrain does not grant exemption");
        var occupied=new StoneArchitecture.Pos(0,0,0);
        require(ConstructionGuard.nearMasonry(0.5,15,0.5,occupied),"Nearby masonry blocked");
        require(!ConstructionGuard.nearMasonry(0.5,25,0.5,occupied),"Distant masonry allowed");
        var infill=UrbanInfill.enrich(flexible,snapshot,19L,8);
        require(infill.districts().size()>=flexible.districts().size(),"Infill keeps existing districts");
        require(infill.geometry().blocks().entrySet().containsAll(flexible.geometry().blocks().entrySet()),"Infill never removes existing masonry");
        require(Walkability.audit(infill,snapshot).complete(),"Every infill module and district accessible");
        require(infill.equals(UrbanInfill.enrich(flexible,snapshot,19L,8)),"Infill deterministic");
        for(var p:infill.geometry().blocks().keySet())require(snapshot.at(p.x(),p.y(),p.z())==AIR,"Infill avoids obstacles");
        for(var p:infill.geometry().anchors())require(snapshot.at(p.x(),p.y(),p.z())==ROCK,"Infill anchors have rock");
        System.out.println("Urban infill test: "+(infill.districts().size()-flexible.districts().size())+" extra modules");
        CaveSurvey.Terrain cliffFace=(x,y,z)->x>=3||y<0?ROCK:AIR;
        var cliffRoom=CliffChambers.fit(cliffFace,new StoneArchitecture.Pos(0,0,0),1,0,5).orElseThrow();
        require(!cliffRoom.excavations().isEmpty(),"Cliff residence genuinely cuts rock");
        require(!cliffRoom.replacedRock().isEmpty(),"Cliff floor and facade replace measured rock");
        require(java.util.Collections.disjoint(cliffRoom.excavations(),cliffRoom.retainedShell()),"Retain insulating rock shell");
        require(java.util.Collections.disjoint(cliffRoom.excavations(),cliffRoom.masonry().keySet()),"Excavations cannot overlap masonry");
        for(var p:cliffRoom.excavations())require(cliffFace.at(p.x(),p.y(),p.z())==ROCK,"Excavation only in measured rock");
        var cliffOverlay=(CaveSurvey.Terrain)(x,y,z)->cliffRoom.excavations().contains(new StoneArchitecture.Pos(x,y,z))?AIR:cliffFace.at(x,y,z);
        var cliffWalk=new java.util.HashMap<>(cliffRoom.masonry());
        cliffWalk.put(new StoneArchitecture.Pos(0,0,0),StoneArchitecture.Stone.STONE_BRICKS);
        require(Walkability.connects(cliffWalk,cliffOverlay,new StoneArchitecture.Pos(0,0,0),cliffRoom.center()),"Rock-cut room is walkable");
        for(int[] direction:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            CaveSurvey.Terrain rotated=(x,y,z)->x*direction[0]+z*direction[1]>=3||y<0?ROCK:AIR;
            require(CliffChambers.fit(rotated,new StoneArchitecture.Pos(0,0,0),direction[0],direction[1],5).isPresent(),"Cliff orientation fits measured wall");
        }
        CaveSurvey.Terrain wetShell=(x,y,z)->x==6&&y==5&&z==0?BLOCKED:cliffFace.at(x,y,z);
        require(CliffChambers.fit(wetShell,new StoneArchitecture.Pos(0,0,0),1,0,5).isEmpty(),"Unknown or wet shell refuses excavation");
        System.out.println("Rock-cut residence: "+cliffRoom.excavations().size()+" interior air blocks, "+cliffRoom.retainedShell().size()+" protected shell blocks");
        var cliffStreet=new java.util.HashMap<StoneArchitecture.Pos,StoneArchitecture.Stone>();
        for(int x=-24;x<=0;x++)cliffStreet.put(new StoneArchitecture.Pos(x,0,0),StoneArchitecture.Stone.STONE_BRICKS);
        var cliffRoyal=new CityPlanner.District(new CityPlanner.Site(1,-24,0,0,12,22,1,false),CityPlanner.Kind.PALACE);
        var cliffBase=new CityBlueprint.SurveyedCity(java.util.List.of(cliffRoyal),java.util.List.of(),
            new CityBlueprint.Piece(cliffStreet,java.util.Set.of(),java.util.Set.of()));
        var cliffCity=CliffInfill.enrich(cliffBase,cliffFace,19L,2);
        require(cliffCity.districts().size()>1,"Measured cliff street receives rock-cut residences");
        require(!cliffCity.rockWorks().excavations().isEmpty(),"City includes real excavations");
        require(cliffCity.geometry().blocks().entrySet().containsAll(cliffStreet.entrySet()),"Cliff additions preserve street");
        require(Walkability.audit(cliffCity,cliffFace).complete(),"Cliff city walking audit includes excavations");
        require(cliffCity.equals(CliffInfill.enrich(cliffBase,cliffFace,19L,2)),"Cliff enrichment deterministic");
        var oreBounds=new CaveSurvey.Bounds(-40,-16,-32,32,40,32);
        var oreSnapshot=TerrainSnapshot.captureCells(oreBounds,(x,y,z)->{
            if(x>=3&&y>=0)return TerrainSnapshot.NON_EXCAVATABLE_ROCK;
            return y<0?TerrainSnapshot.PLAIN_ROCK:TerrainSnapshot.AIR;
        });
        require(oreSnapshot.at(3,2,0)==ROCK&&!oreSnapshot.excavatable(3,2,0),"Ore supports but cannot be excavated");
        require(CliffInfill.enrich(cliffBase,oreSnapshot,19L,2).rockWorks().excavations().isEmpty(),"No cliff chambers through ore");
        System.out.println("Integrated rock-cut city: "+cliffCity.rockWorks().excavations().size()+" excavations");
        CaveSurvey.Terrain distantWall=(x,y,z)->x>=8||y<-3?ROCK:AIR;
        var distantRoom=CliffChambers.fit(distantWall,new StoneArchitecture.Pos(0,0,0),1,0,8,1,5).orElseThrow();
        require(!distantRoom.excavations().isEmpty(),"Narrow chamber at more distant wall");
        require(distantRoom.masonry().containsKey(new StoneArchitecture.Pos(4,-2,0)),"Approach extends foundations across a void");
        require(distantRoom.retainedShell().contains(new StoneArchitecture.Pos(4,-4,0)),"Approach anchored on real rock");
        CaveSurvey.Terrain blockedApproach=(x,y,z)->x==4&&y==2&&z==0?BLOCKED:distantWall.at(x,y,z);
        require(CliffChambers.fit(blockedApproach,new StoneArchitecture.Pos(0,0,0),1,0,8,1,5).isEmpty(),
            "Unsafe approach rejects distant wall");
        CaveSurvey.Terrain irregularEntrance=(x,y,z)->x==3&&y>=1&&y<=4&&Math.abs(z)>=2?AIR:cliffFace.at(x,y,z);
        var irregularRoom=CliffChambers.fit(irregularEntrance,new StoneArchitecture.Pos(0,0,0),1,0,3,2,5).orElseThrow();
        require(!irregularRoom.excavations().isEmpty(),"Irregular front face does not prevent an enclosed room");
        require(irregularRoom.approachClearance().contains(new StoneArchitecture.Pos(3,2,3)),"Natural opening outside facade remains reserved");
        CaveSurvey.Terrain piercedShell=(x,y,z)->x==4&&y==2&&z==3?BLOCKED:irregularEntrance.at(x,y,z);
        require(CliffChambers.fit(piercedShell,new StoneArchitecture.Pos(0,0,0),1,0,3,2,5).isEmpty(),
            "Unsafe deeper shell still blocks cliff residence");
        var recessed=CliffChambers.fit(cliffFace,new StoneArchitecture.Pos(0,0,0),1,0,6,1,5).orElseThrow();
        require(recessed.excavations().contains(new StoneArchitecture.Pos(4,2,0)),"Recessed room excavates a genuine entry tunnel");
        require(recessed.retainedShell().contains(new StoneArchitecture.Pos(4,2,2)),"Tunnel retains neighboring stone");
        CaveSurvey.Terrain tunnelFluid=(x,y,z)->x==4&&y==2&&z==2?BLOCKED:cliffFace.at(x,y,z);
        require(CliffChambers.fit(tunnelFluid,new StoneArchitecture.Pos(0,0,0),1,0,6,1,5).isEmpty(),
            "Unsafe neighboring tunnel volume refuses room");
        var royalExpansion=RoyalPrecinct.enrich(flexible,snapshot,19L,3);
        require(royalExpansion.geometry().blocks().entrySet().containsAll(flexible.geometry().blocks().entrySet()),"Royal extensions preserve core");
        require(Walkability.audit(royalExpansion,snapshot).complete(),"Royal precinct fully accessible");
        require(royalExpansion.equals(RoyalPrecinct.enrich(flexible,snapshot,19L,3)),"Royal expansion deterministic");
        for(var p:royalExpansion.geometry().blocks().keySet())require(snapshot.at(p.x(),p.y(),p.z())==AIR,"Royal wings avoid obstacles");
        for(var p:royalExpansion.geometry().anchors())require(snapshot.at(p.x(),p.y(),p.z())==ROCK,"Royal wings anchored");
        System.out.println("Royal precinct: "+(royalExpansion.districts().size()-flexible.districts().size())+" extra wings");
        var annex=CliffChambers.annex(cliffFace,cliffRoom,1,0,4).orElseThrow();
        require(annex.excavations().size()>cliffRoom.excavations().size(),"Deep annex increases excavated volume");
        require(java.util.Collections.disjoint(annex.retainedShell(),annex.excavations()),"Annex shell preserved");
        require(java.util.Collections.disjoint(annex.retainedShell(),annex.masonry().keySet()),"Annex shell separate from lining");
        var annexOverlay=(CaveSurvey.Terrain)(x,y,z)->annex.excavations().contains(new StoneArchitecture.Pos(x,y,z))?AIR:cliffFace.at(x,y,z);
        var annexWalk=new java.util.HashMap<>(annex.masonry());
        annexWalk.put(new StoneArchitecture.Pos(0,0,0),StoneArchitecture.Stone.STONE_BRICKS);
        require(Walkability.connects(annexWalk,annexOverlay,new StoneArchitecture.Pos(0,0,0),annex.center()),"Annex connected through actual doorway");
        CaveSurvey.Terrain wetAnnex=(x,y,z)->x==11&&y==2&&z==2?BLOCKED:cliffFace.at(x,y,z);
        require(CliffChambers.annex(wetAnnex,cliffRoom,1,0,4).isEmpty(),"Unsafe deep rock pocket rejects annex");
        System.out.println("Rock-cut annex: "+(annex.excavations().size()-cliffRoom.excavations().size())+" additional excavations");
        var sliced=new TerrainSnapshot.Builder(b);
        boolean premature=false;
        try{sliced.finish();}catch(IllegalStateException expected){premature=true;}
        require(premature,"Incomplete snapshot cannot be published");
        while(!sliced.complete()) {
            int read=sliced.step((x,y,z)->snapshot.at(x,y,z)==AIR?TerrainSnapshot.AIR:
                snapshot.excavatable(x,y,z)?TerrainSnapshot.PLAIN_ROCK:
                snapshot.at(x,y,z)==ROCK?TerrainSnapshot.NON_EXCAVATABLE_ROCK:TerrainSnapshot.BLOCKED,8192);
            require(read>0&&read<=8192,"Incremental capture cell budget");
        }
        var rebuilt=sliced.finish();
        require(rebuilt.counts().equals(snapshot.counts()),"Incremental snapshot preserves material counts");
        for(int y=b.minY();y<=b.maxY();y+=3)for(int z=b.minZ();z<=b.maxZ();z+=3)
            for(int x=b.minX();x<=b.maxX();x+=3) {
                require(rebuilt.at(x,y,z)==snapshot.at(x,y,z),"Incremental snapshot coordinate indexing");
                require(rebuilt.excavatable(x,y,z)==snapshot.excavatable(x,y,z),"Incremental snapshot ore identity");
            }
        System.out.println("Incremental snapshot: "+sliced.captured()+" cells validated");
        var linked=CityBlueprint.addStreetLinks(flexible,snapshot,19L,4);
        require(linked.geometry().blocks().entrySet().containsAll(flexible.geometry().blocks().entrySet()),"Street links preserve existing geometry");
        require(Walkability.audit(linked,snapshot).complete(),"Secondary street network remains accessible");
        require(linked.equals(CityBlueprint.addStreetLinks(flexible,snapshot,19L,4)),"Street links deterministic");
        for(var p:linked.geometry().blocks().keySet())require(snapshot.at(p.x(),p.y(),p.z())==AIR,"Street links fit dry space");
        for(var p:linked.geometry().anchors())require(snapshot.at(p.x(),p.y(),p.z())==ROCK,"Street links supported");
        System.out.println("Secondary street network: "+(linked.geometry().blocks().size()-flexible.geometry().blocks().size())+" extra blocks");
        try {
            var root=java.nio.file.Files.createTempDirectory("frost-pending-journal");
            try {
                var j=new SurveyJournal(root);
                var cave=new MegacaveField.Cavern(512,0,569,170,45,165,99L);
                var bits=new java.util.BitSet();bits.set(17);bits.set(10000);
                var entry=new SurveyJournal.Entry(32,35,-64,384,bits);
                var cp=new SurveyJournal.Checkpoint(cave,java.util.List.of(entry));
                j.write(cp);bits.clear();
                var loaded=new SurveyJournal(root).read(j.files().getFirst());
                require(loaded.equals(cp),"Pending chunk masks survive journal reopen");
                require(loaded.entries().getFirst().protection().get(10000),"Mask bits preserved");
                var copy=loaded.entries().getFirst().protection();copy.clear();
                require(loaded.entries().getFirst().protection().get(17),"Journal masks immutable");
                var second=new SurveyJournal.Entry(33,35,-64,384,new java.util.BitSet());
                j.write(new SurveyJournal.Checkpoint(cave,java.util.List.of(entry,second)));
                require(j.read(j.files().getFirst()).entries().size()==2,"Checkpoint atomic replacement");
                boolean duplicate=false;
                try{new SurveyJournal.Checkpoint(cave,java.util.List.of(entry,entry));}
                catch(IllegalArgumentException expected){duplicate=true;}
                require(duplicate,"Duplicate mask coordinates refused");
                j.remove(cave.x(),cave.z());
                require(j.files().isEmpty(),"Completed candidate checkpoint removed");
            }finally {
                try(var paths=java.nio.file.Files.walk(root)) {
                    for(var file:paths.sorted(java.util.Comparator.reverseOrder()).toList())
                        java.nio.file.Files.deleteIfExists(file);
                }
            }
        }catch(java.io.IOException e){throw new AssertionError("Pending survey journal",e);}
        System.out.println("Pending survey journal round-trip and immutable masks validated");
        int cities=0;
        for(int i=0;i<12;i++) {
            var cave=new MegacaveField.Cavern(0,0,0,170,47,165,99L+i*31L);
            var piece=CityBlueprint.piece(cave,0,0);
            if(piece.isEmpty())continue;
            cities++;
            require(!piece.get().blocks().isEmpty(),"Central piece has palace blocks");
            require(piece.equals(CityBlueprint.piece(cave,0,0)),"Cached plan deterministic");
            int count=0;
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++) {
                var chunk=CityBlueprint.piece(cave,x,z);
                if(chunk.isEmpty())continue;
                count++;
                for(var p:chunk.get().blocks().keySet()) {
                    require(Math.floorDiv(p.x(),16)==x&&Math.floorDiv(p.z(),16)==z,"Chunk isolation");
                    require(MegacaveField.shouldCarve(cave,p.x(),p.y(),p.z(),320,-64,319),"Blueprint fits predicted air");
                }
            }
            require(count>8,"City spans multiple chunks");
        }
        require(cities>0,"At least one complete model city must be possible");
        System.out.println("Generated "+cities+" model cities from 12 geological samples");
        System.out.println("Survey, megacave, architecture and city checks passed");
    }
    private static void abyssalChecks() {
        String previous=System.getProperty("frostinferno.abyssalCaverns");
        try {
            System.setProperty("frostinferno.abyssalCaverns","true");
            int caves=0,kingdoms=0;
            for(int x=-16;x<16;x++)for(int z=-16;z<16;z++) {
                var candidate=MegacaveField.candidate(42,x,z);
                if(candidate.isEmpty())continue;
                var c=candidate.get();caves++;
                require(c.rx()>=400&&c.rx()<=600&&c.rz()>=325&&c.rz()<=500
                    &&c.ry()>=170&&c.ry()<=250,"Abyssal dimensions");
                require(c.y()>=-480&&c.y()<=-430,"Deep world elevation");
                require(candidate.equals(MegacaveField.candidateAt(42,c.x(),c.z())),"Deep cell lookup");
                require(candidate.equals(MegacaveField.candidate(42,x,z)),"Deep seed determinism");
                if(MegacaveField.hasKingdom(c))kingdoms++;
            }
            require(caves>60&&caves<190,"Rare giant caverns");
            require(kingdoms>0&&kingdoms<caves,"Some giant caves remain natural");
            var c=new MegacaveField.Cavern(0,-450,0,500,200,420,99L);
            int floor=MegacaveField.royalFloor(c);
            CaveEnvelope.Field field=(x,y,z)->MegacaveField.shouldCarve(c,x,y,z,100,-1024,319);
            require(!field.inside(0,floor-1,0),"Deep royal rock support");
            require(field.inside(0,floor+1,0),"Open royal plateau");
            for(int y=floor+1;y<=floor+150;y++)require(field.inside(0,y,0),"Royal skyline clearance");
            require(!field.inside(900,-450,0),"Finite giant cavern envelope");
            var left=new CaveEnvelope(0,0,-682,-218,field);
            var right=new CaveEnvelope(16,0,-682,-218,field);
            require(left.zone(15,-450,7)==CaveEnvelope.Zone.INTERIOR
                &&right.zone(16,-450,7)==CaveEnvelope.Zone.INTERIOR,"Tall dry envelope seam");
            var bits=new java.util.BitSet();bits.set(1300*256);
            var deepMask=new SurveyJournal.Entry(0,0,-1024,1408,bits);
            require(deepMask.protection().get(1300*256),"Deep chunk provenance");
            for(int radius:new int[]{40,48}) {
                int clearance=radius==40?76:96;
                var site=new CityPlanner.Site(0,0,-500,0,radius,clearance,1,false);
                var district=new CityPlanner.District(site,CityPlanner.Kind.PALACE);
                var palace=StoneArchitecture.generate(district,99L);
                require(palace.blocks().size()>15000,"Monumental palace masonry volume");
                require(palace.equals(StoneArchitecture.generate(district,99L)),"Deterministic monumental palace");
                int height=0;
                for(var pos:palace.blocks().keySet()) {
                    require((long)pos.x()*pos.x()+(long)pos.z()*pos.z()<=radius*radius
                        &&pos.y()>=site.y()&&pos.y()<site.y()+clearance-1,"Monumental palace envelope");
                    height=Math.max(height,pos.y()-site.y());
                }
                require(height>=65,"Monumental royal skyline");
                System.out.println("Monumental palace: radius="+radius+" height="+height+" blocks="+palace.blocks().size());
            }
            require(CitySurveyCoordinator.surveyRadius(c)==9,"Expanded deep survey radius");
            var extended=new CaveSurvey.Bounds(-144,floor-32,-144,159,floor+136,159);
            long cells=(long)(extended.maxX()-extended.minX()+1)*(extended.maxY()-extended.minY()+1)*(extended.maxZ()-extended.minZ()+1);
            require(cells<=16_000_000L,"Expanded survey bounded memory");
            System.out.println("Abyssal profile: "+caves+" rare caves, "+kingdoms+" kingdom sites; tall envelope and deep mask checks passed");
        } finally {
            if(previous==null)System.clearProperty("frostinferno.abyssalCaverns");
            else System.setProperty("frostinferno.abyssalCaverns",previous);
        }
    }
}
