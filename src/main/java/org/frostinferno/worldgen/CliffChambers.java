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
        int back=front+depth-1,ceiling=width==1?3:4;
        Map<Pos,StoneArchitecture.Stone> masonry=new HashMap<>();
        Set<Pos> cut=new HashSet<>(),replaced=new HashSet<>(),shell=new HashSet<>(),approach=new HashSet<>();
        for(int v=front;v<=back+2;v++)for(int u=-width-2;u<=width+2;u++)for(int y=-2;y<=ceiling+2;y++) {
            Pos p=at(street,dx,dz,u,y,v);
            boolean interior=Math.abs(u)<=width&&y>=0&&y<=ceiling&&v<=back;
            if(!interior) {
                if(rock(terrain,p)){shell.add(p);continue;}
                // A natural opening can have an irregular exterior face.
                // Behind that plane the two-block rock envelope remains mandatory.
                if(v==front&&air(terrain,p)){approach.add(p);continue;}
                return Optional.empty();
            }
            boolean lining=y==0||y==ceiling||v==back||Math.abs(u)==width;
            if(lining) {
                if(plain(terrain,p))replaced.add(p);
                else if(rock(terrain,p)&&y!=0){shell.add(p);continue;}
                else if(air(terrain,p)&&v==front) {
                    if(y==0) {
                        boolean supported=false;
                        for(int d=1;d<=8;d++) {
                            Pos support=at(street,dx,dz,u,-d,v);
                            if(rock(terrain,support)){shell.add(support);supported=true;break;}
                            if(!air(terrain,support))return Optional.empty();
                            masonry.put(support,POLISHED_DEEPSLATE);
                        }
                        if(!supported)return Optional.empty();
                    }
                } else return Optional.empty();
                masonry.put(p,y==0?DEEPSLATE_TILES:y==ceiling?POLISHED_DEEPSLATE:
                    v==front?CHISELED_STONE_BRICKS:STONE_BRICKS);
            } else if(plain(terrain,p))cut.add(p);
            else if(v==front&&air(terrain,p))approach.add(p);
            else return Optional.empty();
        }
        // A room must actually be cut into the wall, not just face it.
        if(cut.size()<4)return Optional.empty();
        // The narrowest passage is one block wide, others are three.
        // Floors may be laid over short voids, or face a plain natural ledge.
        int lane=width-1;
        Set<Pos> tunnelCuts=new HashSet<>();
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
                if(air(terrain,q))approach.add(q);
                else if(plain(terrain,q)){cut.add(q);tunnelCuts.add(q);}
                else return Optional.empty();
            }
        }
        // A short recessed entry tunnel may pass through plain natural rock.
        // Its entire two-block neighborhood must be known, dry and unprotected;
        // every unchanged rock and air position is reserved for final preflight.
        for(var p:tunnelCuts)for(int dz0=-2;dz0<=2;dz0++)for(int dx0=-2;dx0<=2;dx0++)
            for(int dy=-2;dy<=2;dy++) {
                Pos q=new Pos(p.x()+dx0,p.y()+dy,p.z()+dz0);
                if(cut.contains(q)||masonry.containsKey(q))continue;
                if(rock(terrain,q))shell.add(q);
                else if(air(terrain,q))approach.add(q);
                else return Optional.empty();
            }
        if(!Collections.disjoint(shell,cut)||!Collections.disjoint(shell,masonry.keySet()))return Optional.empty();
        approach.removeAll(masonry.keySet());
        approach.removeAll(cut);
        return Optional.of(new Room(masonry,cut,replaced,shell,approach,
            at(street,dx,dz,0,0,front),at(street,dx,dz,0,0,front+1)));
    }
    /** Extend an already accepted chamber into a deeper or lateral rock pocket.
     * The new excavation has its own two-block buffer, with the old room's
     * known excavation and lining as the only exceptions. */
    public static Optional<Room> annex(CaveSurvey.Terrain terrain,Room base,int dx,int dz,int depth) {
        if(Math.abs(dx)+Math.abs(dz)!=1||depth<3||depth>5)throw new IllegalArgumentException("Invalid annex");
        Pos origin=base.center();
        Map<Pos,StoneArchitecture.Stone> masonry=new HashMap<>(base.masonry());
        Set<Pos> cut=new HashSet<>(base.excavations()),replaced=new HashSet<>(base.replacedRock()),
            shell=new HashSet<>(base.retainedShell()),clear=new HashSet<>(base.approachClearance());
        int front=0;
        for(int v=1;v<=6;v++) {
            Pos floor=at(origin,dx,dz,0,0,v);
            Pos head=at(origin,dx,dz,0,1,v);
            if(!base.masonry().containsKey(floor))return Optional.empty();
            if(base.replacedRock().contains(head)&&base.replacedRock().contains(at(origin,dx,dz,0,2,v))) {front=v;break;}
            if(!base.excavations().contains(head)||!base.excavations().contains(at(origin,dx,dz,0,2,v)))return Optional.empty();
        }
        if(front==0)return Optional.empty();
        int back=front+depth;
        Set<Pos> modified=new HashSet<>();
        for(int v=front;v<=back;v++)for(int u=-1;u<=1;u++)for(int y=0;y<=3;y++) {
            if(v==front&&u!=0)continue;
            Pos p=at(origin,dx,dz,u,y,v);
            boolean opening=u==0&&y>=1&&y<=2&&v<back;
            if(v==front&&!opening)continue;
            if(!plain(terrain,p))return Optional.empty();
            if(base.excavations().contains(p)||base.masonry().containsKey(p)&&v!=front)return Optional.empty();
            if(opening){masonry.remove(p);replaced.remove(p);cut.add(p);}
            else {masonry.put(p,y==0?DEEPSLATE_TILES:y==3?POLISHED_DEEPSLATE:STONE_BRICKS);replaced.add(p);}
            modified.add(p);
        }
        for(var p:modified)for(int x=-2;x<=2;x++)for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++) {
            Pos q=new Pos(p.x()+x,p.y()+y,p.z()+z);
            if(cut.contains(q)||masonry.containsKey(q))continue;
            if(!rock(terrain,q))return Optional.empty();
            shell.add(q);
        }
        shell.removeAll(modified);
        shell.removeAll(cut);
        shell.removeAll(masonry.keySet());
        clear.removeAll(cut);
        clear.removeAll(masonry.keySet());
        return Optional.of(new Room(masonry,cut,replaced,shell,clear,base.entrance(),at(origin,dx,dz,0,0,front+1)));
    }

}
