package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Pure prototype for actual rock-cut chambers. It deliberately does not write
 * world blocks. A runtime adapter must revalidate every rock cut and retained
 * shell before allowing this geometry to be committed.
 */
public final class CliffChambers {
    private CliffChambers(){}
    public record Room(Map<Pos,StoneArchitecture.Stone> masonry,Set<Pos> excavations,
                       Set<Pos> replacedRock,Set<Pos> retainedShell,Set<Pos> approachClearance,Pos entrance,Pos center) {
        public Room {
            masonry=Map.copyOf(masonry);excavations=Set.copyOf(excavations);
            replacedRock=Set.copyOf(replacedRock);retainedShell=Set.copyOf(retainedShell);approachClearance=Set.copyOf(approachClearance);
        }
    }
    private static Pos at(Pos p,int dx,int dz,int u,int y,int v) {
        return new Pos(p.x()+dx*v-dz*u,p.y()+y,p.z()+dz*v+dx*u);
    }
    public static Optional<Room> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int depth) {
        if(Math.abs(dx)+Math.abs(dz)!=1||depth<3||depth>7)throw new IllegalArgumentException("Invalid cliff room");
        // Floor height coincides with the existing street; two columns of
        // natural rock must remain on every side, behind and above the room.
        int front=3,back=front+depth-1;
        Map<Pos,StoneArchitecture.Stone> masonry=new HashMap<>();
        Set<Pos> cut=new HashSet<>(),replaced=new HashSet<>(),shell=new HashSet<>(),approach=new HashSet<>();
        for(int v=front;v<=back+2;v++)for(int u=-4;u<=4;u++)for(int y=-2;y<=6;y++) {
            Pos p=at(street,dx,dz,u,y,v);
            if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.ROCK)return Optional.empty();
            if(Math.abs(u)<=2&&y>=0&&y<=4&&v<=back) {
                if(y==0) {masonry.put(p,DEEPSLATE_TILES);replaced.add(p);}
                else if(y==4||Math.abs(u)==2&&v%2==0||v==back) {
                    masonry.put(p,y==4?POLISHED_DEEPSLATE:STONE_BRICKS);replaced.add(p);
                } else cut.add(p);
            } else shell.add(p);
        }
        // Build an approach on the air side, with real solid floor support.
        for(int v=1;v<front;v++)for(int u=-1;u<=1;u++) {
            Pos p=at(street,dx,dz,u,0,v);
            if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)return Optional.empty();
            Pos support=at(street,dx,dz,u,-1,v);
            if(terrain.at(support.x(),support.y(),support.z())!=CaveSurvey.Material.ROCK)return Optional.empty();
            shell.add(support);masonry.put(p,STONE_BRICKS);
            for(int y=1;y<=3;y++) {
                Pos q=at(street,dx,dz,u,y,v);
                if(terrain.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.AIR)return Optional.empty();
                approach.add(q);
            }
        }
        // Raised arch at the face, entrance deliberately left open.
        for(int u:new int[]{-2,2})for(int y=1;y<=4;y++) {
            Pos p=at(street,dx,dz,u,y,front);
            cut.remove(p);masonry.put(p,CHISELED_STONE_BRICKS);replaced.add(p);
        }
        return Optional.of(new Room(masonry,cut,replaced,shell,approach,at(street,dx,dz,0,0,front),at(street,dx,dz,0,0,front+1)));
    }
}
