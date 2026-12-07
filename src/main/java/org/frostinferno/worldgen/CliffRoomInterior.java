package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Purposeful stone furniture for rooms carved into rock. Coordinates
 * are local to the rear wall, so the furniture follows the actual building
 * orientation. Keep all stairs and the central aisle free. */
final class CliffRoomInterior {
    enum Use { GUARDROOM, SHRINE, ARCHIVE, WORKSHOP, RESIDENCE, COUNCIL, OVERLOOK }
    private CliffRoomInterior(){}
    static Map<Pos,Stone> design(Pos center,int dx,int dz,int half,int depth,Use use){
        var m=new LinkedHashMap<Pos,Stone>();
        int edge=Math.max(2,half-2),back=depth-1;
        class R{
            Pos p(int u,int y,int v){return new Pos(center.x()-dz*u+dx*v,center.y()+y,center.z()+dx*u+dz*v);}
            void put(int u,int y,int v,Stone s){m.put(p(u,y,v),s);}
            void table(int u,int v){put(u,1,v,POLISHED_DEEPSLATE);put(u,2,v,DEEPSLATE_BRICK_SLAB);}
            void stand(int u,int v,Stone s){put(u,1,v,CHISELED_TUFF);put(u,2,v,s);}
            void bench(int u,int v){put(u,1,v,DEEPSLATE_BRICK_SLAB);}
            void pier(int u,int v){for(int y=1;y<=5;y++)put(u,y,v,y==1||y==5?CHISELED_TUFF_BRICKS:y==2?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);}
            void lamp(int u,int v){put(u,1,v,POLISHED_BLACKSTONE_BRICKS);put(u,2,v,CHISELED_TUFF_BRICKS);put(u,3,v,LANTERN);}
        }
        var r=new R();
        // Keep the entire front and middle of the hall clear. The rear
        // bays remain separate from alternating transverse stair runs.
        // Rear wall piers, springers and a carved central lintel. This
        // is a room-scale composition, with a five-block clear centre.
        for(int side:new int[]{-1,1}){
            r.pier(side*edge,back);
            r.put(side*(edge-1),5,back,POLISHED_DEEPSLATE);
        }
        for(int u=-edge+2;u<=edge-2;u++)r.put(u,5,back,DEEPSLATE_BRICKS);
        switch(use){
            case GUARDROOM -> {
                for(int s:new int[]{-1,1}){
                    r.table(s*edge,back-1);
                    r.lamp(s*(edge-1),back);
                    if(s<0){r.put(-edge+1,1,back-2,POLISHED_BLACKSTONE_BRICKS);r.put(-edge+1,2,back-2,ANVIL);}
                    r.bench(s*edge,back-2);
                }
            }
            case SHRINE -> {
                for(int u=-1;u<=1;u++){
                    r.put(u,1,back,CHISELED_STONE_BRICKS);
                    r.put(u,2,back,POLISHED_TUFF);
                }
                r.put(0,3,back,CHISELED_TUFF);
                for(int s:new int[]{-1,1}){
                    r.stand(s*(edge-1),back,SOUL_LANTERN);
                    r.bench(s*edge,back-2);
                }
            }
            case ARCHIVE -> {
                for(int s:new int[]{-1,1}){
                    for(int u=2;u<=edge;u++){
                        r.put(s*u,1,back,DEEPSLATE_BRICKS);
                        r.put(s*u,2,back,CHISELED_STONE_BRICKS);
                        r.put(s*u,3,back,DEEPSLATE_BRICK_SLAB);
                    }
                    r.table(s*edge,back-2);
                }
            }
            case WORKSHOP -> {
                r.put(-edge,1,back,POLISHED_DEEPSLATE);
                r.put(-edge,2,back,ANVIL);
                r.put(-edge+1,1,back,CAULDRON);
                r.table(edge,back);r.stand(edge,back-2,LANTERN);
            }
            case RESIDENCE -> {
                // A stone resting alcove, dining table and a warm
                // lamp, rather than a symmetrical pair of pedestals.
                for(int u=-edge+1;u<=-1;u++)r.put(u,1,back-1,POLISHED_DEEPSLATE);
                r.put(-edge+1,2,back-1,DEEPSLATE_TILE_SLAB);
                r.table(edge-1,back-2);r.bench(edge,back-2);
                r.lamp(edge-1,back);
            }
            case OVERLOOK -> {
                // A resting gallery for watching the abyss, with the
                // middle and front of the room kept completely open.
                for(int side:new int[]{-1,1}){
                    for(int u=2;u<edge;u++)r.bench(side*u,back-2);
                    r.lamp(side*(edge-1),back);
                }
                r.stand(0,back,CHISELED_POLISHED_BLACKSTONE);
            }
            case COUNCIL -> {
                for(int u=-2;u<=2;u++){
                    r.put(u,1,back,POLISHED_DEEPSLATE);
                    r.put(u,2,back,DEEPSLATE_BRICK_SLAB);
                }
                for(int s:new int[]{-1,1}){
                    r.bench(s*edge,back-2);
                    r.stand(s*edge,back,LANTERN);
                }
            }
        }
        // Every voxel must have a vertical support for the existing
        // transactional installer; arch ornaments sit on a masonry backing.
        for(var q:List.copyOf(m.keySet()))if(q.y()-center.y()>=4){
            // Horizontal lintel is attached to the wall in the geometry,
            // but this conservative furniture API requires direct support.
            // Use an open alcove rather than blocking its centre with fill.
            var below=new Pos(q.x(),q.y()-1,q.z());
            if(!m.containsKey(below))m.remove(q);
        }
        return m;
    }
}
