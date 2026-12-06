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
        final List<Map<Pos,Stone>> authoredSets=new ArrayList<>();
        final Map<Pos,String> fixtureGroup=new HashMap<>();
        final Set<Pos> acceptedDetails=new HashSet<>();
        int wallBays,rails,lamps,benches,repairedGaps,roomSets;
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
            else {
                int u=Math.floorMod(q.x(),9),v=Math.floorMod(q.z(),9);
                int du=Math.min(u,9-u),dv=Math.min(v,9-v);
                if(indoors){
                    if(du==0&&dv==0)tile=CHISELED_TUFF_BRICKS;
                    else if(du+dv==3)tile=POLISHED_ANDESITE;
                    else if(du==0||dv==0)tile=POLISHED_BLACKSTONE_BRICKS;
                    else if(du==dv&&du>=2)tile=POLISHED_DEEPSLATE;
                    else tile=((q.x()+q.z())&1)==0?DEEPSLATE_TILES:DEEPSLATE_BRICKS;
                }else {
                    if(Math.floorMod(a,5)==0&&Math.floorMod(b,5)==0)tile=CHISELED_POLISHED_BLACKSTONE;
                    else if(Math.floorMod(b,5)==0)tile=POLISHED_ANDESITE;
                    else tile=Math.floorMod(a+2*b,4)==0?DEEPSLATE_BRICKS:DEEPSLATE_TILES;
                }
            }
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
            // Recessed arch: thick springers, stepped voussoirs, a carved
            // key and a continuous projecting cornice above the opening.
            int spring=Math.max(3,top-3);
            int arch=phase==0||phase==5?spring:phase==1||phase==4?spring+1:spring+2;
            for(int y=1;y<=top;y++){
                var backing=at(b,0,y,1);
                Stone trim=y==1?POLISHED_BLACKSTONE_BRICKS:y==top?CHISELED_TUFF_BRICKS:
                    pier?POLISHED_DEEPSLATE:y==2?POLISHED_ANDESITE:POLISHED_BLACKSTONE_BRICKS;
                recolor(backing,trim);
                if(y==top||y==arch||pier&&y>=Math.max(4,spring)){
                    if(y>=4)put(upper,at(b,0,y,0),y==top?DEEPSLATE_BRICK_SLAB:
                        y==arch&&phase==2?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                    if(y>=5&&y==top&&oldWalk.contains(at(b,0,0,-1)))
                        put(upper,at(b,0,y,-1),DEEPSLATE_TILE_SLAB);
                }
            }
            if(pier&&!protectedFloor(b.floor)&&oldWalk.contains(at(b,0,0,-1))&&oldWalk.contains(at(b,0,0,-2))){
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
        // Repair only a narrow slot between two accessible, same-height
        // masonry surfaces. Require a continuous run and a genuine drop.
        // Never bridge intentional stairwells, lower rooms or registered air.
        void repairSlots(){
            var candidates=new LinkedHashMap<Pos,Stone>();
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                for(var d:new int[][]{{1,0},{0,1}})for(int width=1;width<=2;width++){
                    if(!oldWalk.contains(p(q,d[0]*(width+1),0,d[1]*(width+1))))continue;
                    boolean valid=true;var strip=new ArrayList<Pos>();
                    for(int i=1;i<=width&&valid;i++){
                        var gap=p(q,d[0]*i,0,d[1]*i);
                        for(int y=0;y>=-4;y--){
                            var t=p(gap,0,y,0);
                            if(!free(t)||clear.contains(t)||cuts.contains(t)){valid=false;break;}
                        }
                        for(int y=1;y<=3&&valid;y++)
                            if(!free(p(gap,0,y,0)))valid=false;
                        if(!valid)break;
                        for(int side:new int[]{-1,1})if(!oldWalk.contains(p(q,-d[1]*side,0,d[0]*side))||
                            !oldWalk.contains(p(q,d[0]*(width+1)-d[1]*side,0,d[1]*(width+1)+d[0]*side)))valid=false;
                        if(!valid)break;
                        // No floor immediately below the slot, including
                        // stairs and bridges at different elevations.
                        for(int y=-1;y>=-20;y--)if(oldWalk.contains(p(gap,0,y,0)))valid=false;
                        strip.add(gap);
                    }
                    if(valid)for(var gap:strip){
                        candidates.put(gap,DEEPSLATE_TILES);
                        for(int y=-1;y>=-3;y--)candidates.put(p(gap,0,y,0),DEEPSLATE_BRICKS);
                    }
                }
            }
            if(candidates.isEmpty())return;
            // A proposed floor can only add walkability, but its support
            // can affect a lower passage. Keep the whole repair transactional.
            repairedGaps=install(candidates);
        }
        // Full furniture arrangements use measured wall runs, not an
        // arbitrary grid of furniture in the middle of circulation.
        void roomSets(){
            var claimed=new HashSet<Region>();
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                var region=region(q);
                if(claimed.contains(region)||roof(q)<5||protectedFloor(q))continue;
                for(var d:D){
                    if(!enclosed(q,d[0],d[1]))continue;
                    int dx=d[0],dz=d[1],tx=-dz,tz=dx;
                    boolean fits=true;
                    for(int u=-2;u<=2&&fits;u++)for(int v=0;v<=3;v++){
                        var a=p(q,tx*u-dx*v,0,tz*u-dz*v);
                        if(!oldWalk.contains(a)||roof(a)<5||protectedFloor(a)||
                            (v==0&&!enclosed(a,dx,dz))){fits=false;break;}
                    }
                    if(!fits)continue;
                    var group=new LinkedHashMap<Pos,Stone>();
                    int use=Math.floorMod(region.x*13+region.y*23+region.z*37,5);
                    for(int u=-2;u<=2;u++){
                        var a=p(q,tx*u,0,tz*u);
                        // Built-in stone bench, archival niches, forge,
                        // sanctuary, or a long ceremonial stone counter.
                        group.put(p(a,0,1,0),use==0?DEEPSLATE_TILE_SLAB:
                            use==1?POLISHED_DEEPSLATE:use==2?POLISHED_BLACKSTONE_BRICKS:
                            use==3?CHISELED_TUFF_BRICKS:STONE_BRICKS);
                        if(use==1)group.put(p(a,0,2,0),u%2==0?CHISELED_STONE_BRICKS:DEEPSLATE_BRICKS);
                        if(use==2&&Math.abs(u)==1)group.put(p(a,0,2,0),ANVIL);
                        if(use==3&&u==0)group.put(p(a,0,2,0),CHISELED_POLISHED_BLACKSTONE);
                        if(use==4)group.put(p(a,0,2,0),STONE_BRICK_SLAB);
                    }
                    if(use==0||use==3)for(int u:new int[]{-2,2}){
                        var a=p(q,tx*u,0,tz*u);
                        group.put(p(a,0,1,0),CHISELED_TUFF);
                        group.put(p(a,0,2,0),SOUL_LANTERN);
                    }
                    if(use==2){
                        var a=p(q,0,1,0);group.put(a,CAULDRON);
                    }
                    if(use==4||use==1)for(int u:new int[]{-2,2}){
                        var seat=p(q,tx*u-dx*2,0,tz*u-dz*2);
                        group.put(p(seat,0,1,0),DEEPSLATE_TILE_SLAB);
                    }
                    if(group.keySet().stream().anyMatch(a->!free(a)))continue;
                    var name="room:"+authoredSets.size();
                    group.keySet().forEach(a->fixtureGroup.put(a,name));
                    authoredSets.add(Map.copyOf(group));
                    // Keep the entire arrangement together in a regional
                    // transaction; never leave partial furniture behind.
                    fixtures.putAll(group);claimed.add(region);roomSets++;break;
                }
            }
        }
        int installLocal(Map<Pos,Stone> proposal){
            int total=install(proposal);
            if(total!=0||proposal.isEmpty())return total;
            var groups=new TreeMap<String,Map<Pos,Stone>>();
            proposal.forEach((q,m)->{
                String key=fixtureGroup.getOrDefault(q,"zone:"+Math.floorDiv(q.x(),32)+":"+Math.floorDiv(q.z(),32)+":"+Math.floorDiv(q.y(),24));
                groups.computeIfAbsent(key,k->new LinkedHashMap<>()).put(q,m);
            });
            for(var group:groups.values())total+=install(group);
            return total;
        }
        // Coffered ceiling courses attach directly to measured roof masonry.
        void ceiling(Pos q,int h){
            if(h<6)return;
            int x=Math.floorMod(q.x(),7),z=Math.floorMod(q.z(),7);
            if(x!=0&&z!=0)return;
            int neighbors=0;
            for(var d:D){var a=p(q,d[0],0,d[1]);if(oldWalk.contains(a)&&roof(a)==h)neighbors++;}
            if(neighbors<3)return;
            if(x==0&&z==0){
                if(put(upper,p(q,0,h-1,0),CHISELED_TUFF_BRICKS)&&h>=8)
                    put(upper,p(q,0,h-2,0),POLISHED_DEEPSLATE);
            }else put(upper,p(q,0,h-1,0),DEEPSLATE_BRICK_SLAB);
        }
        CityBlueprint.SurveyedCity run(){
            repairSlots();
            roomSets();
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                int h=roof(q),edges=0,axis=0;
                for(var d:D)if(enclosed(q,d[0],d[1])||!solid(p(q,d[0],0,d[1]))){edges++;axis=d[0]==0?0:1;}
                pavement(q,h,edges,axis);
                ceiling(q,h);
                for(var d:D){
                    if(h>=4&&enclosed(q,d[0],d[1]))wall(new Bay(q,d[0],d[1],h,0));
                    else if(h==0)streetEdge(q,d[0],d[1]);
                }
            }
            blocks.putAll(paint);
            int high=installLocal(upper);
            int low=installLocal(fixtures);
            if(!connected(Set.of()))throw new IllegalStateException("Detail pass altered connectivity");
            long installedRoomSets=authoredSets.stream().filter(group->acceptedDetails.containsAll(group.keySet())).count();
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
                " installedRails="+installedRails+" installedLights="+installedLights+" proposedBenches="+benches+
                " repairedSlotBlocks="+repairedGaps+" proposedRoomSets="+roomSets+" installedRoomSets="+installedRoomSets);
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
