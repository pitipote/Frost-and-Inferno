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
        return fit(terrain,street,dx,dz,3,2,depth);
    }
    private static boolean plain(CaveSurvey.Terrain t,Pos p) {
        return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.ROCK
            &&(!(t instanceof TerrainSnapshot s)||s.excavatable(p.x(),p.y(),p.z()));
    }
    private static boolean rock(CaveSurvey.Terrain t,Pos p) {
        return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.ROCK;
    }
    private static boolean air(CaveSurvey.Terrain t,Pos p) {
        return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.AIR;
    }
    /** Narrow or broad chambers, with a variable-length, supported stone approach.
     * Retain a two-block shell on each side, above, behind and beneath the room.
     * The front face is permitted to be irregular only at the entrance.
     */
    public static Optional<Room> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,
                                     int front,int width,int depth) {
        if(Math.abs(dx)+Math.abs(dz)!=1||depth<3||depth>7||front<2||front>12||width<1||width>2)
            throw new IllegalArgumentException("Invalid cliff room");
        int back=front+depth-1;
        Map<Pos,StoneArchitecture.Stone> masonry=new HashMap<>();
        Set<Pos> cut=new HashSet<>(),replaced=new HashSet<>(),shell=new HashSet<>(),approach=new HashSet<>();
        for(int v=front;v<=back+2;v++)for(int u=-width-2;u<=width+2;u++)for(int y=-2;y<=6;y++) {
            Pos p=at(street,dx,dz,u,y,v);
            boolean interior=Math.abs(u)<=width&&y>=0&&y<=4&&v<=back;
            if(!interior) {
                if(!rock(terrain,p))return Optional.empty();
                shell.add(p);continue;
            }
            boolean door=v==front&&Math.abs(u)<width&&y>=1&&y<=3;
            boolean lining=y==0||y==4||v==back||Math.abs(u)==width;
            if(door&&air(terrain,p)) {approach.add(p);continue;}
            if(!plain(terrain,p))return Optional.empty();
            if(lining) {
                masonry.put(p,y==0?DEEPSLATE_TILES:y==4?POLISHED_DEEPSLATE:
                    v==front?CHISELED_STONE_BRICKS:STONE_BRICKS);
                replaced.add(p);
            } else cut.add(p);
        }
        // The narrowest passage is one block wide, others are three.
        // Floors may be laid over short voids, or face a plain natural ledge.
        int lane=width-1;
        for(int v=1;v<front;v++)for(int u=-lane;u<=lane;u++) {
            Pos p=at(street,dx,dz,u,0,v);
            if(plain(terrain,p)) {
                replaced.add(p);masonry.put(p,STONE_BRICKS);
                Pos support=at(street,dx,dz,u,-1,v);
                if(!rock(terrain,support))return Optional.empty();
                shell.add(support);
            } else if(air(terrain,p)) {
                masonry.put(p,STONE_BRICKS);
                boolean supported=false;
                for(int d=1;d<=8;d++) {
                    Pos support=at(street,dx,dz,u,-d,v);
                    if(rock(terrain,support)){shell.add(support);supported=true;break;}
                    if(!air(terrain,support))return Optional.empty();
                    masonry.put(support,POLISHED_DEEPSLATE);
                }
                if(!supported)return Optional.empty();
            } else return Optional.empty();
            for(int y=1;y<=3;y++) {
                Pos q=at(street,dx,dz,u,y,v);
                if(!air(terrain,q))return Optional.empty();
                approach.add(q);
            }
        }
        return Optional.of(new Room(masonry,cut,replaced,shell,approach,
            at(street,dx,dz,0,0,front),at(street,dx,dz,0,0,front+1)));
    }
}
