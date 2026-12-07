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
        final List<String> authoredPrograms=new ArrayList<>();
        int interiorRoomLimit=Integer.MAX_VALUE;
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
                int use=roomUse.getOrDefault(region(b.floor),0);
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
        enum Program { RESIDENCE, ARCHIVE, WORKSHOP, SHRINE, CEREMONIAL, GUARD }
        Program program(Pos q,int height,int width,int depth){
            var royal=old.districts().getFirst().site();
            var district=old.districts().stream().min(Comparator.comparingDouble(d->{
                var a=d.site();return Math.hypot(q.x()-a.x(),q.z()-a.z())+
                    Math.abs(q.y()-a.y())*.45;
            })).orElseThrow();
            if(district.kind()==CityPlanner.Kind.GATE)return Program.GUARD;
            if(district.kind()==CityPlanner.Kind.CLIFF_HOMES||district.kind()==CityPlanner.Kind.RESIDENCES)
                return Program.RESIDENCE;
            double near=Math.hypot(q.x()-royal.x(),q.z()-royal.z());
            // Use room dimensions and urban function rather than a
            // coordinate lottery which mixes workshops with shrines.
            if(near<42&&height>=8&&width>=7)return Program.CEREMONIAL;
            if(height>=9&&width>=7)return Program.SHRINE;
            if(height>=7&&depth>=4)return Program.ARCHIVE;
            if(q.y()<royal.y()-12&&height>=6)return Program.WORKSHOP;
            return Program.RESIDENCE;
        }
        void roomSets(){
            var claimed=new HashSet<Region>();
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                if(roomSets>=interiorRoomLimit)break;
                var region=region(q);
                if(claimed.contains(region)||roof(q)<5||protectedFloor(q))continue;
                boolean done=false;
                for(var d:D){
                    if(done||!enclosed(q,d[0],d[1]))continue;
                    int dx=d[0],dz=d[1],tx=-dz,tz=dx;
                    for(int half:new int[]{3,2}){
                        int depth=half==3?4:3;
                        int ceiling=12;boolean fits=true;
                        for(int u=-half;u<=half&&fits;u++)for(int v=0;v<=depth;v++){
                            var a=p(q,tx*u-dx*v,0,tz*u-dz*v);
                            int h=roof(a);
                            if(!oldWalk.contains(a)||h<5||
                                v==0&&(protectedFloor(a)||!enclosed(a,dx,dz))){fits=false;break;}
                            ceiling=Math.min(ceiling,h);
                        }
                        if(!fits)continue;
                        Program use=program(q,ceiling,half*2+1,depth);
                        var group=new LinkedHashMap<Pos,Stone>();
                        var pattern=new LinkedHashMap<Pos,Stone>();
                        class BayRoom{
                            Pos at(int u,int h,int v){return p(q,tx*u-dx*v,h,tz*u-dz*v);}
                            void put(int u,int h,int v,Stone m){group.put(at(u,h,v),m);}
                            void floor(int u,int v,Stone m){pattern.put(at(u,0,v),m);}
                            void lamp(int u,int v){put(u,1,v,POLISHED_BLACKSTONE_BRICKS);
                                put(u,2,v,CHISELED_TUFF_BRICKS);put(u,3,v,LANTERN);}
                            void bench(int u,int v){put(u,1,v,DEEPSLATE_TILE_SLAB);}
                            void counter(int u,int v){put(u,1,v,POLISHED_DEEPSLATE);
                                put(u,2,v,STONE_BRICK_SLAB);}
                        }
                        var room=new BayRoom();
                        // Entire recessed wall composition: projecting
                        // piers with plinths, capitals, layered arch and
                        // a lit alcove. Leave a continuous clear aisle.
                        for(int side:new int[]{-1,1}){
                            int u=side*half;
                            for(int y=1;y<=ceiling-1;y++)
                                room.put(u,y,0,y==1||y==ceiling-2?CHISELED_STONE_BRICKS:
                                    y==2||y==ceiling-1?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                            if(ceiling>=7){
                                room.put(u,ceiling-2,1,POLISHED_DEEPSLATE);
                                room.put(u,ceiling-1,1,DEEPSLATE_BRICKS);
                            }
                        }
                        for(int u=-half+1;u<half;u++){
                            int spring=Math.max(4,ceiling-1-(Math.abs(u)==half-1?2:0));
                            for(int y=spring;y<ceiling;y++)
                                room.put(u,y,0,y==spring?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                        }
                        // Function-specific furnishings all share a single
                        // composition, with their backs to the real wall.
                        switch(use){
                            case CEREMONIAL -> {
                                for(int u=-1;u<=1;u++)room.put(u,1,0,POLISHED_BLACKSTONE_BRICKS);
                                room.put(0,2,0,CHISELED_TUFF_BRICKS);
                                room.put(0,3,0,CHISELED_POLISHED_BLACKSTONE);
                                room.lamp(-half+1,1);room.lamp(half-1,1);
                                if(half==3){room.bench(-2,3);room.bench(2,3);}
                            }
                            case SHRINE -> {
                                for(int u=-1;u<=1;u++)room.put(u,1,0,CHISELED_STONE_BRICKS);
                                room.put(0,2,0,CHISELED_TUFF);room.put(0,3,0,SOUL_LANTERN);
                                room.bench(-half+1,2);room.bench(half-1,2);
                            }
                            case ARCHIVE -> {
                                for(int u=-half+1;u<half;u++)for(int y=1;y<=Math.min(3,ceiling-3);y++)
                                    room.put(u,y,0,y%2==0?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);
                                room.counter(-half+1,2);
                                if(half==3)room.counter(half-1,2);
                            }
                            case WORKSHOP,GUARD -> {
                                room.put(-1,1,0,POLISHED_BLACKSTONE_BRICKS);room.put(-1,2,0,ANVIL);
                                room.put(1,1,0,STONE_BRICKS);room.put(1,2,0,CAULDRON);
                                room.counter(0,0);
                                if(half==3){room.bench(-2,2);room.bench(2,2);}
                            }
                            case RESIDENCE -> {
                                // Built-in stone couch with backing, a
                                // table and a matching lit wall niche.
                                for(int u=-1;u<=1;u++){room.put(u,1,0,DEEPSLATE_BRICKS);
                                    room.put(u,2,0,DEEPSLATE_TILE_SLAB);}
                                room.counter(0,2);
                                if(half==3)room.lamp(2,1);
                            }
                        }
                        for(int u=-half;u<=half;u++)for(int v=0;v<=depth;v++){
                            Stone m=Math.abs(u)==half||v==depth?POLISHED_BLACKSTONE_BRICKS:
                                use==Program.CEREMONIAL&&Math.abs(u)<=1?POLISHED_ANDESITE:
                                use==Program.ARCHIVE&&v==1?CHISELED_TUFF_BRICKS:
                                Math.abs(u)+v==half?POLISHED_DEEPSLATE:DEEPSLATE_TILES;
                            room.floor(u,v,m);
                        }
                        boolean valid=true;
                        for(var e:group.entrySet()){
                            var a=e.getKey();
                            if(!free(a)){valid=false;break;}
                            for(int h=1;h<=3;h++)if(required.contains(p(a,0,-h,0))){valid=false;break;}
                            if(!valid)break;
                            if(a.y()<=q.y()+3&&protectedFloor(new Pos(a.x(),q.y(),a.z()))){valid=false;break;}
                            // High arch courses must meet the existing
                            // backing wall or a neighboring masonry cell.
                            if(a.y()>q.y()+3&&!solid(p(a,dx,0,dz))&&
                                !group.containsKey(p(a,0,1,0))&&!group.containsKey(p(a,0,-1,0))&&
                                !group.containsKey(p(a,tx,0,tz))&&!group.containsKey(p(a,-tx,0,-tz))){
                                valid=false;break;
                            }
                        }
                        if(!valid)continue;
                        var name="room:"+authoredSets.size();
                        group.keySet().forEach(a->fixtureGroup.put(a,name));
                        authoredSets.add(Map.copyOf(group));authoredPrograms.add(use.name());
                        fixtures.putAll(group);
                        // Preserve the program-specific material layout
                        // against the later generic pavement pass.
                        pattern.forEach((a,m)->{if(plain(blocks.get(a)))paint.put(a,m);});
                        claimed.add(region);roomSets++;done=true;
                        roomUse.put(region,switch(use){case RESIDENCE,GUARD->0;case ARCHIVE->1;case WORKSHOP->2;case SHRINE->3;case CEREMONIAL->4;});
                        break;
                    }
                }
            }
        }
        int installGroups(List<Map<Pos,Stone>> groups,int lo,int hi){
            if(lo>=hi)return 0;
            var joined=new LinkedHashMap<Pos,Stone>();
            for(int i=lo;i<hi;i++)joined.putAll(groups.get(i));
            int installed=install(joined);
            if(installed!=0||hi-lo==1)return installed;
            int mid=(lo+hi)/2;
            return installGroups(groups,lo,mid)+installGroups(groups,mid,hi);
        }
        int installLocal(Map<Pos,Stone> proposal){
            if(proposal.isEmpty())return 0;
            var groups=new TreeMap<String,Map<Pos,Stone>>();
            proposal.forEach((q,m)->{
                String key=fixtureGroup.getOrDefault(q,"zone:"+Math.floorDiv(q.x(),32)+":"+Math.floorDiv(q.z(),32)+":"+Math.floorDiv(q.y(),24));
                groups.computeIfAbsent(key,k->new LinkedHashMap<>()).put(q,m);
            });
            var ordered=new ArrayList<>(groups.values());
            return installGroups(ordered,0,ordered.size());
        }
        Map<String,Integer> programCounts(){
            var counts=new TreeMap<String,Integer>();
            for(int i=0;i<authoredSets.size();i++)if(acceptedDetails.containsAll(authoredSets.get(i).keySet()))
                counts.merge(authoredPrograms.get(i),1,Integer::sum);
            return counts;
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
            // V25 rooms are authored in the building generators. Do not overwrite their stone patterns.
            for(var q:oldWalk.stream().sorted(ORDER).toList()){
                int h=roof(q),edges=0,axis=0;
                for(var d:D)if(enclosed(q,d[0],d[1])||!solid(p(q,d[0],0,d[1]))){edges++;axis=d[0]==0?0:1;}
                if(h==0){
                    pavement(q,h,edges,axis);
                    for(var d:D)streetEdge(q,d[0],d[1]);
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
            System.out.println("INTERIOR_COMPOSITION_PASS programs="+programCounts()+" completeBays="+installedRoomSets);
            return result;
        }
        CityBlueprint.SurveyedCity roomsOnly(){
            // The survival pass is bounded; do not repeat the expensive
            // whole-city exterior detailing pass in live worldgen.
            interiorRoomLimit=80;
            roomSets();blocks.putAll(paint);int installed=installLocal(fixtures);
            if(!connected(Set.of()))return old;
            var result=new CityBlueprint.SurveyedCity(old.districts(),old.routes(),
                new CityBlueprint.Piece(blocks,clear,old.geometry().anchors()),
                new CityBlueprint.RockWorks(cuts,replaced,old.rockWorks().retainedShell()));
            if(!Walkability.audit(result,field).complete())return old;
            System.out.println("NATIVE_INTERIOR_COMPOSITION_PASS programs="+programCounts()+" installed="+installed);
            return result;
        }
    }
    static CityBlueprint.SurveyedCity enrichNative(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain){
        var required=new HashSet<Pos>();
        for(var d:old.districts()){var s=d.site();required.add(new Pos(s.x(),s.y(),s.z()));}
        return new Finish(old,terrain,required).roomsOnly();
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain){
        var required=new HashSet<Pos>();
        for(var d:old.districts()){var s=d.site();required.add(new Pos(s.x(),s.y(),s.z()));}
        var root=old.districts().getFirst().site();
        required.addAll(ReferenceAcropolis.generate(root.x(),root.y(),root.z()-30,terrain.profile().seed()).landings());
        // Preserve the grand causeway's complete walking width.
        for(var q:Walkability.reachableCity(old,terrain))
            if(Math.abs(q.x()-root.x())<=7&&q.z()>root.z()+4)required.add(q);
        return new Finish(old,terrain,required).run();
    }
}
