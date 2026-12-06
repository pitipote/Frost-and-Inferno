package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Reference Lab interior architecture. Rooms are measured in the FINAL
 * assembled city, never guessed from an exterior bounding box. Inspired by
 * the pillar halls of ArdaCraft Moria and ancient stone ceremonial spaces.
 * Furniture and masonry are authored original voxel patterns. */
final class RoyalInteriors {
    private RoyalInteriors(){}
    enum Use { AUDIENCE, SANCTUARY, FORGE, ARCHIVE, BANQUET, GUARD, RESIDENCE }
    private record Bay(Pos floor,int half,int length,int height,int turn,Use use){}
    private record Room(Map<Pos,Stone> blocks,Map<Pos,Stone> mosaic){}
    private static Pos at(Bay b,int x,int y,int z){
        int dx=b.turn==0?x:b.turn==1?z:b.turn==2?-x:-z;
        int dz=b.turn==0?z:b.turn==1?-x:b.turn==2?-z:x;
        return new Pos(b.floor.x()+dx,b.floor.y()+y,b.floor.z()+dz);
    }
    private static boolean full(Map<Pos,Stone> blocks,Pos q){
        var m=blocks.get(q);return m!=null&&m.fullCube();
    }
    private static Room design(Bay b){
        var add=new LinkedHashMap<Pos,Stone>();var floor=new LinkedHashMap<Pos,Stone>();
        int h=b.half,l=b.length,H=b.height;
        class R{
            void put(int x,int y,int z,Stone m){add.put(at(b,x,y,z),m);}
            void tile(int x,int z,Stone m){floor.put(at(b,x,0,z),m);}
            void lamp(int x,int z,boolean soul){
                put(x,1,z,CHISELED_TUFF);put(x,2,z,soul?SOUL_LANTERN:LANTERN);
            }
            void table(int x,int z){
                put(x,1,z,POLISHED_DEEPSLATE);put(x,2,z,DEEPSLATE_BRICK_SLAB);
            }
            void bench(int x,int z){put(x,1,z,DEEPSLATE_BRICK_SLAB);}
        }
        var r=new R();
        // Patterned stone pavement, carved pilasters, capitals and
        // stepped ribs. All ribs connect to the existing ceiling.
        for(int x=-h;x<=h;x++)for(int z=-l;z<=l;z++){
            if(Math.abs(x)==h||Math.abs(z)==l)r.tile(x,z,POLISHED_DEEPSLATE);
            else if(Math.abs(x)==h-1||Math.abs(z)==l-1)r.tile(x,z,CHISELED_TUFF);
            else if(Math.abs(x)==Math.abs(z)&&Math.abs(x)>1)r.tile(x,z,TUFF_BRICKS);
            else if(Math.abs(x)<=1&&Math.floorMod(z,4)==0)r.tile(x,z,CHISELED_STONE_BRICKS);
        }
        for(int z:new int[]{-l+1,l-1}){
            for(int side:new int[]{-1,1}){
                for(int y=1;y<H;y++)r.put(side*h,y,z,y==1?CHISELED_STONE_BRICKS:y>=H-2?CHISELED_TUFF:POLISHED_DEEPSLATE);
                for(int k=1;k<=Math.min(3,h-2);k++){
                    int x=side*(h-k),bottom=H-4+k;
                    for(int y=bottom;y<H;y++)r.put(x,y,z,y==bottom?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
            for(int x=-h+3;x<=h-3;x++)r.put(x,H-1,z,DEEPSLATE_BRICKS);
        }
        switch(b.use){
            case AUDIENCE -> {
                // A monumental dais, paired thrones and processional aisle.
                for(int x=-2;x<=2;x++)for(int z=l-3;z<=l-1;z++)r.put(x,1,z,STONE_BRICKS);
                for(int x:new int[]{-1,1}){
                    r.put(x,2,l-1,POLISHED_TUFF);r.put(x,3,l-1,CHISELED_TUFF);
                    r.put(x,4,l-1,CHISELED_STONE_BRICKS);r.put(x,2,l-2,DEEPSLATE_BRICK_SLAB);
                }
                for(int side:new int[]{-1,1})for(int z=-l+2;z<=l-4;z+=3)r.lamp(side*(h-2),z,true);
            }
            case SANCTUARY -> {
                for(int x=-2;x<=2;x++)r.put(x,1,l-1,CHISELED_STONE_BRICKS);
                for(int x=-1;x<=1;x++)r.put(x,2,l-1,POLISHED_TUFF);
                r.put(0,3,l-1,CHISELED_TUFF);r.put(0,4,l-1,POLISHED_BASALT);
                for(int side:new int[]{-1,1}){
                    r.lamp(side*3,l-1,true);
                    for(int z=-l+2;z<=l-4;z+=3){r.bench(side*2,z);r.bench(side*3,z);}
                }
            }
            case FORGE -> {
                for(int side:new int[]{-1,1}){
                    int x=side*(h-2);
                    for(int z=-l+2;z<=l-2;z+=4){
                        r.put(x,1,z,POLISHED_DEEPSLATE);r.put(x,2,z,ANVIL);
                        r.put(x,1,z+1,CAULDRON);r.table(x-side,z);
                        r.put(x+side,1,z,DEEPSLATE_BRICKS);
                        r.put(x+side,2,z,CRACKED_DEEPSLATE_BRICKS);
                        r.put(x+side,3,z,CHISELED_TUFF);
                    }
                    r.lamp(side*(h-2),l-1,false);
                }
            }
            case ARCHIVE -> {
                for(int side:new int[]{-1,1}){
                    int x=side*(h-2);
                    for(int z=-l+1;z<=l-1;z++){
                        r.put(x,1,z,DEEPSLATE_BRICKS);r.put(x,2,z,CHISELED_STONE_BRICKS);
                        r.put(x,3,z,DEEPSLATE_BRICK_SLAB);
                    }
                    for(int z=-l+3;z<=l-3;z+=4){r.table(side*(h-4),z);r.bench(side*(h-3),z);}
                    r.lamp(side*(h-3),l-1,false);
                }
            }
            case BANQUET -> {
                // Two long stone tables, with a clear central avenue.
                for(int side:new int[]{-1,1}){
                    for(int z=-l+2;z<=l-2;z++){
                        r.table(side*2,z);r.bench(side*3,z);
                    }
                    r.lamp(side*(h-2),l-1,false);
                }
            }
            case GUARD -> {
                for(int side:new int[]{-1,1}){
                    for(int z=-l+2;z<=l-2;z+=3){r.table(side*(h-2),z);r.bench(side*(h-3),z);}
                    r.lamp(side*(h-2),l-1,false);
                }
            }
            case RESIDENCE -> {
                // Built-in stone bed recesses, work surfaces and seats.
                for(int side:new int[]{-1,1}){
                    for(int z=-l+2;z<=l-2;z+=4){
                        int x=side*(h-2);
                        r.put(x,1,z,DEEPSLATE_BRICK_SLAB);r.put(x,1,z+1,DEEPSLATE_BRICK_SLAB);
                        r.put(x,1,z+2,CHISELED_TUFF);r.put(x,2,z+2,DEEPSLATE_BRICK_SLAB);
                        r.table(x-side,z);r.bench(x-side,z+1);
                    }
                    r.lamp(side*(h-2),l-1,false);
                }
            }
        }
        return new Room(add,floor);
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity city,MonumentalCavern.Field terrain){
        var root=city.districts().getFirst().site();
        var blocks=new HashMap<>(city.geometry().blocks());
        var cuts=new HashSet<>(city.rockWorks().excavations());
        var clear=new HashSet<>(city.geometry().clearance());
        var anchors=city.geometry().anchors();var retained=city.rockWorks().retainedShell();
        var replace=new HashSet<>(city.rockWorks().replacements());
        var reached=Walkability.reachableCity(city,terrain);
        var required=new HashSet<Pos>();
        for(var d:city.districts()){var s=d.site();required.add(new Pos(s.x(),s.y(),s.z()));}
        // Recover the exact authored landing coordinates from the reference
        // design; no decoration may interrupt the 85 existing connections.
        required.addAll(ReferenceAcropolis.generate(root.x(),root.y(),root.z()-30,terrain.profile().seed()).landings());
        CaveSurvey.Terrain finished=(x,y,z)->cuts.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
        var candidates=reached.stream().filter(q->Math.abs(q.x()-root.x())<=80&&Math.abs(q.z()-root.z()+30)<=63&&
            Math.floorMod(q.y()-root.y(),10)==0&&Math.floorMod(q.x(),4)==0&&Math.floorMod(q.z(),4)==0)
            .sorted(Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z)).toList();
        var accepted=new ArrayList<Bay>();var kinds=new EnumMap<Use,Integer>(Use.class);
        int added=0,attempt=0;
        for(var q:candidates){
            if(accepted.size()>=36||attempt++>=2400)break;
            if(accepted.stream().anyMatch(b->b.floor.y()==q.y()&&Math.hypot(b.floor.x()-q.x(),b.floor.z()-q.z())<17))continue;
            int turn=(int)(OrganicCaveDensity.hash(terrain.profile().seed()^q.x()*73428767L^q.y()*131071L^q.z()*912931L)&3);
            Use use=Use.values()[accepted.size()%Use.values().length];
            for(int[] size:new int[][]{{6,7,10},{5,6,10},{4,5,10}}){
                var bay=new Bay(q,size[0],size[1],size[2],turn,use);
                boolean fit=true;
                for(int x=-bay.half;x<=bay.half&&fit;x++)for(int z=-bay.length;z<=bay.length&&fit;z++){
                    if(!full(blocks,at(bay,x,0,z))||!full(blocks,at(bay,x,bay.height,z))){fit=false;break;}
                    // A true room floor and roof at the same elevation.
                    if(!reached.contains(at(bay,x,0,z))){fit=false;break;}
                }
                if(!fit)continue;
                var room=design(bay);
                for(var p:room.blocks.keySet()){
                    if(blocks.containsKey(p)||anchors.contains(p)||retained.contains(p)||required.contains(p)||
                       finished.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR){fit=false;break;}
                    for(int dy=1;dy<=3;dy++)if(required.contains(new Pos(p.x(),p.y()-dy,p.z()))){fit=false;break;}
                    if(!fit)break;
                }
                if(!fit)continue;
                var originalFloor=new HashMap<Pos,Stone>();
                room.mosaic.forEach((p,m)->{originalFloor.put(p,blocks.put(p,m));});
                blocks.putAll(room.blocks);
                var removedCuts=new HashSet<Pos>();var removedClear=new HashSet<Pos>();
                for(var p:room.blocks.keySet()){
                    if(cuts.remove(p))removedCuts.add(p);
                    if(clear.remove(p))removedClear.add(p);
                }
                var after=Walkability.reachable(blocks,finished,new Pos(root.x(),root.y(),root.z()));
                // No existing reachable exterior street or unrelated room
                // can be sacrificed in exchange for richer interiors.
                boolean routes=after.containsAll(required)&&after.size()>=reached.size()-room.blocks.size()*2;
                if(routes)for(var p:reached){
                    if(after.contains(p))continue;
                    if(p.y()<q.y()||p.y()>=q.y()+bay.height||
                        Math.abs(p.x()-q.x())>bay.length+2||Math.abs(p.z()-q.z())>bay.length+2){routes=false;break;}
                }
                if(!routes){
                    room.blocks.keySet().forEach(blocks::remove);blocks.putAll(originalFloor);
                    cuts.addAll(removedCuts);clear.addAll(removedClear);continue;
                }
                replace.addAll(removedCuts);
                reached=after;accepted.add(bay);kinds.merge(use,1,Integer::sum);
                added+=room.blocks.size();
                System.out.println("ROYAL_ROOM_PASS "+use+" floor="+q+" masonry="+room.blocks.size());
                break;
            }
        }
        clear.removeAll(blocks.keySet());
        var result=new CityBlueprint.SurveyedCity(city.districts(),city.routes(),
            new CityBlueprint.Piece(blocks,clear,anchors),new CityBlueprint.RockWorks(cuts,replace,retained));
        if(!Walkability.audit(result,terrain).complete())throw new IllegalStateException("Interior routes lost");
        System.out.println("ROYAL_INTERIORS rooms="+accepted.size()+" materials="+added+" uses="+kinds);
        return result;
    }
}
