package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Finish the complete city AFTER all construction and geological blending.
 * Details follow measured wall, floor, ceiling and bridge edges. A bay is
 * an architectural unit, not scattered furniture. No new rooms are guessed.
 * The final walking graph protects every previously reachable public route. */
final class UrbanDetail {
    private UrbanDetail(){}
    private static final int[][] D={{1,0},{-1,0},{0,1},{0,-1}};
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z);
    private record Region(int x,int y,int z){}
    private record Bay(Pos floor,int dx,int dz,int height,int phase){}
    private static Pos p(Pos a,int x,int y,int z){return new Pos(a.x()+x,a.y()+y,a.z()+z);}
    private static Pos at(Bay b,int u,int y,int v){return p(b.floor,-b.dz*u+b.dx*v,y,b.dx*u+b.dz*v);}
    private static boolean full(Map<Pos,Stone> b,Pos q){var m=b.get(q);return m!=null&&m.fullCube();}
    private static boolean plain(Stone s){return s==DEEPSLATE_TILES||s==DEEPSLATE_BRICKS||s==POLISHED_DEEPSLATE||s==COBBLED_DEEPSLATE;}
    private static Region region(Pos q){return new Region(Math.floorDiv(q.x(),12),Math.floorDiv(q.y(),7),Math.floorDiv(q.z(),12));}
    private static final class Finish{
        final CityBlueprint.SurveyedCity old;final CaveSurvey.Terrain field;
        final Map<Pos,Stone> blocks,paint=new HashMap<>(),upper=new LinkedHashMap<>(),fixtures=new LinkedHashMap<>();
        final Set<Pos> cuts,clear,replaced,required,oldWalk;
        final Set<Region> rooms=new HashSet<>(),roomFinish=new HashSet<>(),streets=new HashSet<>(),streetFinish=new HashSet<>();
        final Map<Region,Integer> roomUse=new HashMap<>();
        final Set<Pos> lampBases=new HashSet<>(),acceptedAffected=new HashSet<>();
        final Set<Pos> acceptedDetails=new HashSet<>();
        int wallBays,rails,lamps,benches;
        Finish(CityBlueprint.SurveyedCity old,CaveSurvey.Terrain t,Set<Pos> required){
            this.old=old;field=t;this.required=required;
            blocks=new HashMap<>(old.geometry().blocks());cuts=new HashSet<>(old.rockWorks().excavations());
            clear=new HashSet<>(old.geometry().clearance());replaced=new HashSet<>(old.rockWorks().replacements());
            oldWalk=Walkability.reachableCity(old,t);
        }
        CaveSurvey.Material rockAt(Pos q){
            if(old.rockWorks().retainedShell().contains(q)||old.geometry().anchors().contains(q))return CaveSurvey.Material.ROCK;
            return cuts.contains(q)?CaveSurvey.Material.AIR:field.at(q.x(),q.y(),q.z());
        }
        boolean solid(Pos q){return full(blocks,q)||rockAt(q)==CaveSurvey.Material.ROCK;}
        boolean free(Pos q){return !blocks.containsKey(q)&&!upper.containsKey(q)&&!fixtures.containsKey(q)&&rockAt(q)==CaveSurvey.Material.AIR;}
        boolean protectedFloor(Pos q){
            if(required.contains(q))return true;
            for(var d:D)for(int dy:new int[]{-1,1})if(oldWalk.contains(p(q,d[0],dy,d[1])))return true;
            return false;
        }
        int roof(Pos q){for(int y=3;y<=12;y++)if(solid(p(q,0,y,0)))return y;return 0;}
        void recolor(Pos q,Stone material){
            if(plain(blocks.get(q))&&!old.geometry().anchors().contains(q)&&!old.rockWorks().retainedShell().contains(q))
                paint.putIfAbsent(q,material);
        }
        boolean put(Map<Pos,Stone> into,Pos q,Stone material){
            if(!free(q))return false;
            for(int y=1;y<=3;y++)if(required.contains(p(q,0,-y,0)))return false;
            into.put(q,material);return true;
        }
        boolean enclosed(Pos q,int dx,int dz){
            return solid(p(q,dx,1,dz))&&solid(p(q,dx,2,dz));
        }
        void pavement(Pos q,int roof,int edge,int axis){
            var r=region(q);boolean indoors=roof>=4;
            if(indoors)rooms.add(r);else streets.add(r);
            if(!plain(blocks.get(q)))return;
            int a=axis==0?q.x():q.z(),b=axis==0?q.z():q.x();
            // The border follows real wall/edge positions; the inner
            // pavement uses continuous courses rather than isolated speckles.
            Stone tile;
            if(edge>0)tile=POLISHED_BLACKSTONE_BRICKS;
            else if(Math.floorMod(a,7)==0&&Math.floorMod(b,7)==0)tile=indoors?CHISELED_TUFF_BRICKS:CHISELED_POLISHED_BLACKSTONE;
            else if(Math.floorMod(a,7)==0||Math.floorMod(b,7)==0)tile=indoors?POLISHED_DEEPSLATE:POLISHED_BLACKSTONE_BRICKS;
            else tile=DEEPSLATE_TILES;
            recolor(q,tile);
            if(indoors)roomFinish.add(r);else streetFinish.add(r);
        }
        void wall(Bay b){
            int h=b.height;
            if(h<4)return;
            // Each pilaster has a full wall behind it, a stone plinth,
            // shaft, corbelled capital and a recessed panel between shafts.
            int along=b.dx==0?b.floor.x():b.floor.z();
            int phase=Math.floorMod(along,6);
            int top=Math.min(h-1,9);
            boolean supported=true;
            for(int y=1;y<=top;y++)if(!solid(at(b,0,y,1))){supported=false;break;}
            if(!supported)return;
            boolean pier=phase==0||phase==5;
            for(int y=1;y<=top;y++){
                var backing=at(b,0,y,1);
                Stone trim=y==1?POLISHED_BLACKSTONE_BRICKS:y==top?CHISELED_TUFF_BRICKS:
                    pier?POLISHED_DEEPSLATE:y==2?POLISHED_ANDESITE:POLISHED_BLACKSTONE_BRICKS;
                recolor(backing,trim);
                if(y==top||pier&&y>=Math.max(3,top-2)){
                    // Upper projections are keyed to the existing wall.
                    // They leave normal 3-block walking headroom intact.
                    if(y>=4)put(upper,at(b,0,y,0),y==top?DEEPSLATE_TILE_SLAB:CHISELED_POLISHED_BLACKSTONE);
                }
            }
            if(pier&&!protectedFloor(b.floor)){
                // A low projection is the foot of the shaft, not an
                // isolated piece of furniture in the middle of a room.
                if(put(fixtures,at(b,0,1,0),POLISHED_BLACKSTONE_BRICKS)){
                    if(phase==0&&h>=6&&Math.floorMod(along,12)==0){
                        if(put(fixtures,at(b,0,2,0),SOUL_LANTERN)){lamps++;lampBases.add(b.floor);}
                    }else if(h>=6){
                        for(int y=2;y<top-1;y++)
                            if(!put(fixtures,at(b,0,y,0),y==2?CHISELED_POLISHED_BLACKSTONE:POLISHED_DEEPSLATE))break;
                    }
                }
            }
            if(phase==2||phase==3){
                int use=roomUse.computeIfAbsent(region(b.floor),k->Math.floorMod(k.x*31+k.y*17+k.z*13,5));
                // Built-in furnishing sits against a measured solid wall
                // and is restricted to rooms with ample adjacent aisle.
                boolean aisle=true;
                for(int v=-1;v>=-3;v--)if(!oldWalk.contains(at(b,0,0,v))||protectedFloor(at(b,0,0,v)))aisle=false;
                if(aisle&&!protectedFloor(b.floor)){
                    if(use==0||use==1){
                        if(put(fixtures,at(b,0,1,0),DEEPSLATE_TILE_SLAB))benches++;
                    }else if(use==2){
                        if(put(fixtures,at(b,0,1,0),POLISHED_BLACKSTONE_BRICKS))
                            put(fixtures,at(b,0,2,0),STONE_BRICK_SLAB);
                    }else if(use==3){
                        if(put(fixtures,at(b,0,1,0),CHISELED_TUFF_BRICKS)){
                            if(put(fixtures,at(b,0,2,0),LANTERN))lamps++;
                        }
                    }else{
                        if(put(fixtures,at(b,0,1,0),POLISHED_DEEPSLATE))
                            put(fixtures,at(b,0,2,0),CHISELED_POLISHED_BLACKSTONE);
                    }
                }
            }
            wallBays++;roomFinish.add(region(b.floor));
        }
        void streetEdge(Pos q,int dx,int dz){
            if(protectedFloor(q))return;
            // Test for a genuine exposed drop, rather than installing
            // parapets across a staircase, doorway or neighboring road.
            var side=p(q,dx,0,dz);
            for(int dy=-3;dy<=3;dy++)if(solid(p(side,0,dy,0))||oldWalk.contains(p(side,0,dy,0)))return;
            if(!oldWalk.contains(p(q,-dx,0,-dz))||!oldWalk.contains(p(q,-2*dx,0,-2*dz)))return;
            // Keep the bridge's outer fascia continuous beneath the
            // walking deck. The trim is physically attached to that deck.
            if(Math.floorMod(dx==0?q.x():q.z(),7)==0){
                var underside=p(q,0,-1,0);
                if(free(underside))put(upper,underside,CHISELED_POLISHED_BLACKSTONE);
            }
            int axis=dx==0?q.x():q.z();
            // If another road lies immediately above, leave the lower
            // crossing clear. Parapets must rest on the actual deck.
            if(!free(p(q,0,1,0)))return;
            boolean pier=Math.floorMod(axis,7)==0;
            if(put(fixtures,p(q,0,1,0),pier?POLISHED_BLACKSTONE_BRICKS:POLISHED_BLACKSTONE_BRICK_WALL)){
                rails++;
                if(pier){
                    if(Math.floorMod(axis,14)==0&&put(fixtures,p(q,0,2,0),LANTERN)){lamps++;lampBases.add(q);}
                    else put(fixtures,p(q,0,2,0),DEEPSLATE_TILE_SLAB);
                }
                streetFinish.add(region(q));
            }
        }
        boolean connected(Set<Pos> affected){
            var root=old.districts().getFirst().site();
            CaveSurvey.Terrain finalTerrain=(x,y,z)->rockAt(new Pos(x,y,z));
            var reached=Walkability.reachable(blocks,finalTerrain,new Pos(root.x(),root.y(),root.z()));
            if(!reached.containsAll(required))return false;
            // All prior floor cells remain connected except those directly
            // occupied by trim/furniture or their immediate headroom.
            for(var q:oldWalk)if(!reached.contains(q)&&!affected.contains(q)&&!acceptedAffected.contains(q))return false;
            return true;
        }
        int install(Map<Pos,Stone> proposal){
            if(proposal.isEmpty())return 0;
            var removedCuts=new HashSet<Pos>();var removedClear=new HashSet<Pos>();var affected=new HashSet<Pos>();
            for(var e:proposal.entrySet()){
                var q=e.getKey();blocks.put(q,e.getValue());
                if(cuts.remove(q))removedCuts.add(q);
                if(clear.remove(q))removedClear.add(q);
                for(int y=1;y<=3;y++)affected.add(p(q,0,-y,0));
            }
            if(connected(affected)){
                replaced.addAll(removedCuts);acceptedAffected.addAll(affected);acceptedDetails.addAll(proposal.keySet());
                return proposal.size();
            }
            proposal.keySet().forEach(blocks::remove);cuts.addAll(removedCuts);clear.addAll(removedClear);
            return 0;
        }
        CityBlueprint.SurveyedCity run(){
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                int h=roof(q),edges=0,axis=0;
                for(var d:D)if(enclosed(q,d[0],d[1])||!solid(p(q,d[0],0,d[1]))){edges++;axis=d[0]==0?0:1;}
                pavement(q,h,edges,axis);
                for(var d:D){
                    if(h>=4&&enclosed(q,d[0],d[1]))wall(new Bay(q,d[0],d[1],h,0));
                    else if(h==0)streetEdge(q,d[0],d[1]);
                }
            }
            blocks.putAll(paint);
            int high=install(upper);
            int low=install(fixtures);
            // Dense older city routes can be fragile. Keep smaller complete
            // spatial groups when a global ornament batch is too ambitious.
            if(low==0&&!fixtures.isEmpty()){
                var groups=new TreeMap<String,Map<Pos,Stone>>();
                // Split only horizontally, keeping lamp bases and
                // stacked furnishings together. Bounded regional checks.
                fixtures.forEach((q,m)->{
                    String key=Math.floorDiv(q.x(),48)+":"+Math.floorDiv(q.z(),48);
                    groups.computeIfAbsent(key,k->new LinkedHashMap<>()).put(q,m);
                });
                for(var group:groups.values())low+=install(group);
            }
            if(!connected(Set.of()))throw new IllegalStateException("Detail pass altered connectivity");
            int installedLights=0,installedRails=0;
            for(var q:acceptedDetails){
                var m=blocks.get(q);
                if(m==LANTERN||m==SOUL_LANTERN)installedLights++;
                if(m==POLISHED_BLACKSTONE_BRICK_WALL)installedRails++;
            }
            var result=new CityBlueprint.SurveyedCity(old.districts(),old.routes(),new CityBlueprint.Piece(blocks,clear,old.geometry().anchors()),
                new CityBlueprint.RockWorks(cuts,replaced,old.rockWorks().retainedShell()));
            if(!Walkability.audit(result,field).complete())throw new IllegalStateException("City detailing disconnected district");
            System.out.println("URBAN_DETAIL_PASS floorRegions="+rooms.size()+" detailedFloorRegions="+roomFinish.size()+
                " streetRegions="+streets.size()+" detailedStreetRegions="+streetFinish.size()+" wallColumns="+wallBays+
                " painted="+paint.size()+" upperInstalled="+high+" lowerInstalled="+low+
                " installedRails="+installedRails+" installedLights="+installedLights+" proposedBenches="+benches);
            return result;
        }
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain){
        var required=new HashSet<Pos>();
        for(var d:old.districts()){var s=d.site();required.add(new Pos(s.x(),s.y(),s.z()));}
        var root=old.districts().getFirst().site();
        required.addAll(ReferenceAcropolis.generate(root.x(),root.y(),root.z()-30,terrain.profile().seed()).landings());
        return new Finish(old,terrain,required).run();
    }
}
