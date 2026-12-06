package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Purpose-built furnishings, installed inside explicitly authored rooms.
 * No global decoration noise. Entire sets are accepted or rejected together.
 * All functional objects have full masonry supports, and the central aisle
 * remains free. Only the royal complex receives salvageable metal objects. */
final class AncientInteriors {
    enum Program { THRONE, SHRINE, FORGE, RESIDENCE, GUARD, ARCHIVE }
    private AncientInteriors(){}
    private static Pos at(Pos p,int x,int y,int z){return new Pos(p.x()+x,p.y()+y,p.z()+z);}
    private static boolean full(Map<Pos,Stone> b,Pos p){var m=b.get(p);return m!=null&&m.fullCube();}
    /** Smaller inhabited rooms with corner furniture and clear cross aisles.
     * Author only complete sets on existing floors under an actual roof. */
    static boolean compact(Map<Pos,Stone> blocks,Pos center,int half,Program program){
        if(half<3)return false;
        int e=Math.min(half-1,4);
        var additions=new HashMap<Pos,Stone>();
        boolean covered=false;
        for(int y=4;y<=17;y++)if(full(blocks,at(center,0,y,0))){covered=true;break;}
        if(!covered)return false;
        for(int side:new int[]{-1,1}){
            additions.put(at(center,side*e,1,-e),POLISHED_DEEPSLATE);
            additions.put(at(center,side*e,2,-e),DEEPSLATE_BRICK_SLAB);
            additions.put(at(center,side*e,1,e),program==Program.SHRINE?CHISELED_TUFF:DEEPSLATE_BRICK_SLAB);
        }
        for(var q:additions.keySet()){
            if(blocks.containsKey(q))return false;
            var below=at(q,0,-1,0);var m=additions.get(below);
            if(!full(blocks,below)&&(m==null||!m.fullCube()))return false;
        }
        blocks.putAll(additions);return true;
    }
    static boolean furnish(Map<Pos,Stone> blocks,Pos center,int half,Program program,boolean metal){
        if(half<5)return compact(blocks,center,half,program);
        int edge=Math.min(half-2,7);
        // Verify that this really is an interior, with a solid floor
        // and a roof above the intended composition.
        if(!full(blocks,center))return false;
        boolean roof=false;
        for(int y=4;y<=17;y++)if(full(blocks,at(center,0,y,0))){roof=true;break;}
        if(!roof)return false;
        var proposed=new HashMap<Pos,Stone>();
        var pattern=new HashMap<Pos,Stone>();
        class Room {
            void put(int x,int y,int z,Stone material){proposed.put(at(center,x,y,z),material);}
            void floor(int x,int z,Stone material){pattern.put(at(center,x,0,z),material);}
            void pedestal(int x,int z,Stone cap){
                put(x,1,z,CHISELED_STONE_BRICKS);put(x,2,z,cap);
            }
            void table(int x,int z){
                put(x,1,z,POLISHED_DEEPSLATE);put(x,2,z,DEEPSLATE_BRICK_SLAB);
            }
            void bench(int x,int z){
                for(int t=-1;t<=1;t++)put(x+t,1,z,DEEPSLATE_BRICK_SLAB);
            }
        }
        var room=new Room();
        // Recessed stone mosaic, leaving the central travel axes unchanged.
        for(int x=-edge;x<=edge;x++)for(int z=-edge;z<=edge;z++)
            if(Math.abs(x)==edge||Math.abs(z)==edge||Math.abs(x)==Math.abs(z)&&Math.abs(x)>2)
                room.floor(x,z,CHISELED_TUFF);
        switch(program){
            case THRONE->{
                // Two sculpted seats and matching ceremonial vessels,
                // offset from the axial doorway and the main stair.
                for(int side:new int[]{-1,1}){
                    int x=side*3,z=-edge+1;
                    room.put(x,1,z-1,POLISHED_DEEPSLATE);
                    for(int t=-1;t<=1;t++)room.put(x+t,1,z,POLISHED_DEEPSLATE);
                    for(int y=2;y<=4;y++)room.put(x,y,z-1,CHISELED_STONE_BRICKS);
                    room.put(x-1,2,z,DEEPSLATE_BRICKS);room.put(x+1,2,z,DEEPSLATE_BRICKS);
                    room.pedestal(side*edge,edge-1,metal?CAULDRON:CHISELED_TUFF);
                }
            }
            case SHRINE->{
                for(int x=-1;x<=1;x++){room.put(x,1,-edge+1,CHISELED_STONE_BRICKS);room.put(x,2,-edge+1,POLISHED_TUFF);}
                for(int side:new int[]{-1,1}){
                    room.pedestal(side*3,-edge+1,metal?SOUL_LANTERN:CHISELED_TUFF);
                    room.bench(side*3,edge-1);
                }
            }
            case FORGE->{
                // Quenching vessel beside the anvil, with a stone workbench
                // and backing wall. All are one coherent workshop bay.
                for(int side:new int[]{-1,1}){
                    room.pedestal(side*3,-edge+1,metal?ANVIL:CHISELED_STONE_BRICKS);
                    room.pedestal(side*edge,-edge+1,metal?CAULDRON:POLISHED_TUFF);
                    room.table(side*3,edge-1);
                }
            }
            case RESIDENCE->{
                for(int side:new int[]{-1,1}){
                    room.table(side*3,-edge+1);room.bench(side*3,edge-1);
                    room.put(side*edge,1,-edge+1,CHISELED_STONE_BRICKS);
                    room.put(side*edge,2,-edge+1,DEEPSLATE_BRICK_SLAB);
                }
            }
            case GUARD->{
                for(int side:new int[]{-1,1}){
                    room.bench(side*3,-edge+1);
                    room.pedestal(side*3,edge-1,CHISELED_TUFF);
                }
            }
            case ARCHIVE->{
                for(int side:new int[]{-1,1}){
                    for(int z=-edge+1;z<=edge-1;z+=2){
                        room.put(side*edge,1,z,CHISELED_STONE_BRICKS);
                        room.put(side*edge,2,z,DEEPSLATE_BRICK_SLAB);
                    }
                    room.table(side*3,-edge+1);
                }
            }
        }
        for(var e:proposed.entrySet()){
            var q=e.getKey();
            if(blocks.containsKey(q))return false;
            var below=at(q,0,-1,0);
            var support=proposed.get(below);
            if(!full(blocks,below)&&(support==null||!support.fullCube()))return false;
        }
        for(var q:pattern.keySet())if(!full(blocks,q))return false;
        blocks.putAll(pattern);blocks.putAll(proposed);
        return true;
    }
}
