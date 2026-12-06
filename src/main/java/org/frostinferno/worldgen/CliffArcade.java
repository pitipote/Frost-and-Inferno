package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A large two-level excavated cliff gallery. The retained two-block host
 * rock shell and every excavated or lined position are explicit. The
 * approach is anchored to the geological field and all landings are audited. */
public final class CliffArcade {
    private CliffArcade(){}
    public record Complex(CityBlueprint.Piece geometry,CityBlueprint.RockWorks rock,Pos root,List<Pos> landings){
        public Complex{landings=List.copyOf(landings);}
    }
    private static final class Builder {
        final CaveSurvey.Terrain terrain;
        final Pos origin;
        final int dx,dz,front,half,depth,height=13;
        final Map<Pos,Stone> masonry=new HashMap<>();
        final Set<Pos> cut=new HashSet<>(),replace=new HashSet<>(),shell=new HashSet<>(),clear=new HashSet<>(),anchors=new HashSet<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int half,int depth){
            this.terrain=terrain;origin=street;this.dx=dx;this.dz=dz;this.front=front;this.half=half;this.depth=depth;
        }
        Pos p(int u,int y,int v){return new Pos(origin.x()+dx*v-dz*u,origin.y()+y,origin.z()+dz*v+dx*u);}
        CaveSurvey.Material at(Pos p){return terrain.at(p.x(),p.y(),p.z());}
        void set(int u,int y,int v,Stone s){masonry.put(p(u,y,v),s);}
        void erase(int u,int y,int v){masonry.remove(p(u,y,v));}
        boolean support(Pos p){
            for(int d=1;d<=24;d++){
                var q=new Pos(p.x(),p.y()-d,p.z());
                var m=at(q);
                if(m==CaveSurvey.Material.ROCK){anchors.add(q);return true;}
                if(m!=CaveSurvey.Material.AIR)return false;
                masonry.putIfAbsent(q,COBBLED_DEEPSLATE);
            }
            return false;
        }
        Optional<Complex> build(){
            int back=front+depth-1;
            // Do not assume a planar cliff surface: choose a room behind
            // the irregular face, and reserve two blocks of host rock.
            for(int v=front-2;v<=back+2;v++)for(int u=-half-2;u<=half+2;u++)for(int y=-2;y<=height+2;y++){
                boolean interior=v>=front&&v<=back&&Math.abs(u)<=half&&y>=0&&y<=height;
                var q=p(u,y,v);
                if(interior){
                    if(at(q)!=CaveSurvey.Material.ROCK)return Optional.empty();
                }else if(v<front&&Math.abs(u)<=1&&y>=0&&y<=4){
                    // The access tunnel passes through the front shell.
                    if(at(q)==CaveSurvey.Material.BLOCKED)return Optional.empty();
                }else {
                    if(at(q)!=CaveSurvey.Material.ROCK)return Optional.empty();
                    shell.add(q);
                }
            }
            for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++)for(int y=0;y<=height;y++){
                boolean entrance=v==front&&Math.abs(u)<=1&&y>=1&&y<=4;
                boolean boundary=y==0||y==height||v==front||v==back||Math.abs(u)==half;
                if(boundary&&!entrance)set(u,y,v,y==0?DEEPSLATE_TILES:
                    y==height?POLISHED_DEEPSLATE:Math.abs(u)%5==0||y%6==0?STONE_BRICKS:DEEPSLATE_BRICKS);
                else if(y==6)set(u,y,v,DEEPSLATE_TILES);
                else if(Math.abs(u)==half-2&&(v-front)%5==2&&y%6!=0)
                    set(u,y,v,y%6==1||y%6==5?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
            // Internal stair along one side of the gallery, with uninterrupted
            // ground-floor central processional aisle and a usable upper landing.
            int su=-half+3;
            for(int k=0;k<=6;k++){
                int v=front+2+k;
                for(int u=su;u<=su+1;u++){
                    set(u,k,v,POLISHED_DEEPSLATE);
                    for(int h=1;h<=3;h++)erase(u,k+h,v);
                }
            }
            landings.add(p(0,0,front+3));landings.add(p(0,0,back-2));
            landings.add(p(su,6,front+8));landings.add(p(0,6,back-2));
            // Entrance path uses the same floor datum as the street. Rock
            // replacements and natural-air foundations remain distinct.
            for(int v=0;v<front;v++)for(int u=-1;u<=1;u++){
                var floor=p(u,0,v);
                if(at(floor)==CaveSurvey.Material.ROCK){
                    masonry.put(floor,STONE_BRICKS);replace.add(floor);
                    var anchor=p(u,-1,v);if(at(anchor)!=CaveSurvey.Material.ROCK)return Optional.empty();anchors.add(anchor);
                }else if(at(floor)==CaveSurvey.Material.AIR){
                    masonry.put(floor,STONE_BRICKS);if(!support(floor))return Optional.empty();
                }else return Optional.empty();
                for(int y=1;y<=4;y++){
                    var q=p(u,y,v);
                    if(at(q)==CaveSurvey.Material.ROCK)cut.add(q);
                    else if(at(q)==CaveSurvey.Material.AIR)clear.add(q);
                    else return Optional.empty();
                }
            }
            // Exact interior classification after stair/headroom edits.
            for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++)for(int y=0;y<=height;y++){
                var q=p(u,y,v);
                if(masonry.containsKey(q))replace.add(q);else cut.add(q);
            }
            // Every rock tunnel cut has a checked neighborhood. Reserve
            // unchanged rock and air but never excavate a protected voxel.
            for(var q:List.copyOf(cut)){
                int v=(q.x()-origin.x())*dx+(q.z()-origin.z())*dz;
                if(v>=front)continue;
                for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)for(int k=-2;k<=2;k++){
                    var n=new Pos(q.x()+i,q.y()+j,q.z()+k);
                    if(cut.contains(n)||masonry.containsKey(n))continue;
                    var m=at(n);
                    if(m==CaveSurvey.Material.ROCK)shell.add(n);
                    else if(m==CaveSurvey.Material.AIR)clear.add(n);
                    else return Optional.empty();
                }
            }
            shell.removeAll(cut);shell.removeAll(masonry.keySet());
            anchors.removeAll(masonry.keySet());anchors.removeAll(cut);
            clear.removeAll(cut);clear.removeAll(masonry.keySet());
            CaveSurvey.Terrain finished=(x,y,z)->cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
            var reached=Walkability.reachable(masonry,finished,origin);
            if(!reached.containsAll(landings))return Optional.empty();
            return Optional.of(new Complex(new CityBlueprint.Piece(masonry,clear,anchors),
                new CityBlueprint.RockWorks(cut,replace,shell),origin,landings));
        }
    }
    public static Optional<Complex> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int halfWidth,int depth){
        if(Math.abs(dx)+Math.abs(dz)!=1||front<4||front>24||halfWidth<6||halfWidth>12||depth<13||depth>24)
            throw new IllegalArgumentException("Invalid cliff arcade dimensions");
        return new Builder(terrain,street,dx,dz,front,halfWidth,depth).build();
    }
}
