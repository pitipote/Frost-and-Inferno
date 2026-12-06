package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A civic terrace above a lower street, with a broad stone staircase,
 * vaulted supporting arcades, upper plaza and paired residential wings.
 * Local coordinates rotate to the adjoining street. Every masonry cell,
 * clearance and foundation is checked before accepting a proposal. */
public final class VerticalTerrace {
    private VerticalTerrace(){}
    public record Spec(Pos street,int dx,int dz,int rise,int halfWidth,int depth,long seed){
        public Spec {
            if(Math.abs(dx)+Math.abs(dz)!=1||rise<8||rise>20||halfWidth<11||halfWidth>18||depth<22||depth>36)
                throw new IllegalArgumentException("Invalid terrace envelope");
        }
    }
    public record Design(Map<Pos,Stone> blocks,Pos root, List<Pos> landings){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);}
    }
    public record Fitted(CityBlueprint.Piece geometry,Pos plaza){}
    private static final class Builder{
        final Spec s;
        final Map<Pos,Stone> b=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(Spec spec){s=spec;}
        Pos p(int u,int y,int v){return new Pos(s.street.x()+s.dx*v-s.dz*u,s.street.y()+y,s.street.z()+s.dz*v+s.dx*u);}
        void set(int u,int y,int v,Stone m){b.put(p(u,y,v),m);}
        void erase(int u,int y,int v){b.remove(p(u,y,v));}
        void box(int u0,int y0,int v0,int u1,int y1,int v1,Stone m){
            for(int u=u0;u<=u1;u++)for(int y=y0;y<=y1;y++)for(int v=v0;v<=v1;v++)set(u,y,v,m);
        }
        void house(int lo,int hi,int front,int back,int top,int side,int style){
            int base=s.rise;
            for(int u=lo;u<=hi;u++)for(int v=front;v<=back;v++)for(int y=1;y<=top;y++){
                boolean edge=u==lo||u==hi||v==front||v==back;
                int mid=(front+back)/2;
                boolean entry=u==(side<0?hi:lo)&&Math.abs(v-mid)<=1&&y<=4;
                boolean window=edge&&Math.floorMod(u==lo||u==hi?v:u,6)==2&&y%7>=2&&y%7<=4;
                if(y==7||y==top)set(u,base+y,v,DEEPSLATE_TILES);
                else if(edge&&!entry&&!window)set(u,base+y,v,y%7==1||y%7==6?STONE_BRICKS:
                    Math.floorMod(v,6)==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }
            int center=(lo+hi)/2;
            for(int u=lo;u<=hi;u++)for(int v=front;v<=back;v++){
                int roof=style==0?Math.max(0,Math.min(u-lo,hi-u)):Math.max(0,Math.min(3,Math.min(v-front,back-v)));
                set(u,base+top+roof,v,DEEPSLATE_TILES);
            }
            int left=lo+1,right=hi-1;
            // Compact switchback keeps even the shortest house's stairs
            // inside its actual walls, rather than crossing into the plaza.
            for(int k=0;k<=4;k++){
                set(left,base+k,front+1+k,POLISHED_DEEPSLATE);
                for(int h=1;h<=3;h++)erase(left,base+k+h,front+1+k);
            }
            for(int x=left;x<=right;x++){
                set(x,base+4,front+5,POLISHED_DEEPSLATE);
                for(int h=1;h<=3;h++)erase(x,base+4+h,front+5);
            }
            for(int k=0;k<=3;k++){
                set(right,base+4+k,front+5-k,POLISHED_DEEPSLATE);
                for(int h=1;h<=3;h++)erase(right,base+4+k+h,front+5-k);
            }
            landings.add(p(right,base+7,front+2));
            landings.add(p(center,base,(front+back)/2));
        }
        Design build(){
            int r=s.rise,w=s.halfWidth,front=r+4,back=front+s.depth;
            // Five-wide ceremonial stair with side retaining masonry and
            // open walking headroom. It joins the upper public plaza.
            for(int k=0;k<=r;k++)for(int u=-2;u<=2;u++){
                box(u,0,k+2,u,k,k+2,k%4==0?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
            for(int v=0;v<=1;v++)for(int u=-2;u<=2;u++)set(u,0,v,DEEPSLATE_TILES);
            for(int v=r+3;v<=back;v++)for(int u=-w;u<=w;u++){
                if(v<front&&Math.abs(u)>3)continue;
                set(u,r,v,Math.abs(u)<=3?DEEPSLATE_TILES:(u+v)%5==0?POLISHED_DEEPSLATE:STONE_BRICKS);
            }
            // Arcaded retaining structure below the terrace. The openings
            // preserve lower spaces instead of filling the terrace solid.
            for(int v=front;v<=back;v++)for(int u=-w;u<=w;u++){
                boolean boundary=Math.abs(u)==w||v==front||v==back;
                boolean pier=Math.floorMod(u+w,8)==0&&Math.floorMod(v-front,8)==0;
                if(pier)box(u,0,v,u,r-1,v,COBBLED_DEEPSLATE);
                if(boundary){
                    int bay=Math.floorMod(Math.abs(u)==w?v-front:u+w,8);
                    for(int y=0;y<r;y++){
                        boolean opening=bay>=2&&bay<=6&&y<r-2&&(y<r-4||bay>=3&&bay<=5);
                        if(!opening)set(u,y,v,y==r-1?STONE_BRICKS:DEEPSLATE_BRICKS);
                    }
                }
            }
            // Paired upper buildings and a continuous open axial plaza.
            for(int side:new int[]{-1,1}){
                int lo=side<0?-w+2:5,hi=side<0?-5:w-2;
                int middle=front+s.depth/2;
                house(lo,hi,front+3,middle-1,13,side,(int)Math.floorMod(s.seed+side,2));
                house(lo,hi,middle+2,back-2,14,side,(int)Math.floorMod(s.seed-side,2));
            }
            landings.add(p(0,r,front+2));landings.add(p(0,r,back-2));
            return new Design(b,s.street,landings);
        }
    }
    public static Design generate(Spec s){return new Builder(s).build();}
    public static Optional<Fitted> fit(Spec s,CaveSurvey.Terrain terrain,Map<Pos,Stone> existing,Set<Pos> reserved,Set<Pos> walking){
        var design=generate(s);var b=new HashMap<>(design.blocks());
        var anchors=new HashSet<Pos>();var clear=new HashSet<Pos>();
        // Allow reuse of the exact lower street floor only. No replacement
        // of a previously built facade, street or clearance mask.
        for(var p:List.copyOf(b.keySet())){
            if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR||reserved.contains(p)||walking.contains(p))return Optional.empty();
            var old=existing.get(p);
            if(old!=null){
                int v=(p.x()-s.street.x())*s.dx+(p.z()-s.street.z())*s.dz;
                if(p.y()!=s.street.y()||v<0||v>1)return Optional.empty();
                b.put(p,old);continue;
            }
            if(p.y()!=s.street.y())continue;
            boolean found=false;
            for(int d=1;d<=36;d++){
                var q=new Pos(p.x(),p.y()-d,p.z());
                var m=terrain.at(q.x(),q.y(),q.z());
                if(m==CaveSurvey.Material.ROCK){anchors.add(q);found=true;break;}
                if(m!=CaveSurvey.Material.AIR||existing.containsKey(q)||reserved.contains(q)||walking.contains(q))return Optional.empty();
                b.putIfAbsent(q,COBBLED_DEEPSLATE);
            }
            if(!found)return Optional.empty();
        }
        var reachable=Walkability.reachable(b,terrain,design.root());
        if(!reachable.containsAll(design.landings()))return Optional.empty();
        for(var p:reachable)for(int y=1;y<=2;y++){
            var q=new Pos(p.x(),p.y()+y,p.z());
            if(existing.containsKey(q)||terrain.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.AIR)return Optional.empty();
            clear.add(q);
        }
        var plaza=design.landings().get(design.landings().size()-2);
        return Optional.of(new Fitted(new CityBlueprint.Piece(b,clear,anchors),plaza));
    }
}
