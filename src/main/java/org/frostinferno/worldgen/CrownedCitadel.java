package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A stone summit landmark: paired hollow domed towers, tall open arcades,
 * a lower processional court and a continuous elevated gallery. Every
 * occupied voxel is bounded by the surveyed site; all public levels connect. */
public final class CrownedCitadel {
    private CrownedCitadel(){}
    public record Design(Map<Pos,Stone> blocks,List<Pos> landings){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);}
    }
    public static Optional<Design> generate(CityPlanner.Site s,long seed){
        if(s.radius()<24||s.radius()>48||s.clearance()<44||s.clearance()>64)return Optional.empty();
        return new Builder(s,seed).build();
    }
    private static final class Builder{
        final CityPlanner.Site s;
        final int r,c,rr,turn;
        final SplittableRandom rng;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(CityPlanner.Site s,long seed){
            this.s=s;r=s.radius();c=r*45/100;rr=Math.max(6,r*24/100);
            rng=new SplittableRandom(seed^s.x()*73428767L^s.z()*912931L);
            turn=rng.nextInt(4);
        }
        Pos p(int x,int y,int z){
            return switch(turn){
                case 0->new Pos(s.x()+x,s.y()+y,s.z()+z);
                case 1->new Pos(s.x()-z,s.y()+y,s.z()+x);
                case 2->new Pos(s.x()-x,s.y()+y,s.z()-z);
                default->new Pos(s.x()+z,s.y()+y,s.z()-x);
            };
        }
        void set(int x,int y,int z,Stone m){
            if(x*x+z*z>r*r||y<0||y>=s.clearance())throw new IllegalStateException("Citadel outside envelope");
            blocks.put(p(x,y,z),m);
        }
        void erase(int x,int y,int z){blocks.remove(p(x,y,z));}
        void disk(int cx,int y,int radius,Stone m){
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
                if(x*x+z*z<=radius*radius)set(cx+x,y,z,m);
        }
        void tower(int cx,int top,boolean pointed){
            for(int y=1;y<=top;y++){
                if(y==12||y==24||y==top){disk(cx,y,rr,DEEPSLATE_TILES);continue;}
                int story=y<=24?(y-1)%12+1:y-24;
                int storyHeight=y<=24?12:top-24;
                for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                    int d=x*x+z*z;
                    if(d>rr*rr||d<(rr-1)*(rr-1))continue;
                    double angle=Math.atan2(z,x);
                    double bay=Math.abs(Math.IEEEremainder(angle,Math.PI/4))/(Math.PI/8);
                    // Eight tall open bays, with stepped Gothic shoulders.
                    double aperture=story<=storyHeight-4?.72:story<=storyHeight-2?.46:.18;
                    boolean door=(Math.abs(x)<=1||Math.abs(z)<=1)&&story<=5;
                    if(door||story<storyHeight-1&&bay<aperture)continue;
                    set(cx+x,y,z,story==1||story==storyHeight-1?STONE_BRICKS:
                        bay>.78?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
            // Contrasting projecting cornices; do not obstruct the doorways.
            for(int y:new int[]{11,23,top}){
                int outer=rr+1;
                for(int x=-outer;x<=outer;x++)for(int z=-outer;z<=outer;z++){
                    int d=x*x+z*z;
                    if(d<=outer*outer&&d>=rr*rr)set(cx+x,y,z,POLISHED_DEEPSLATE);
                }
            }
            // Hollow dome, with enough height for a small stone lantern crown.
            int height=Math.min(rr+3,s.clearance()-top-2);
            if(height>=9&&s.clearance()-top>=height+6)height-=2;
            for(int dy=1;dy<=height;dy++){
                double t=dy/(double)height;
                int rad=Math.max(0,(int)Math.round(rr*(pointed?Math.pow(1-t,.72):Math.sqrt(1-t*t))));
                for(int x=-rad;x<=rad;x++)for(int z=-rad;z<=rad;z++){
                    int d=x*x+z*z;
                    if(d<=rad*rad&&(d>=Math.max(0,rad-2)*Math.max(0,rad-2)||dy==height))
                        set(cx+x,top+dy,z,x==0||z==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                }
            }
            int cap=top+height;
            if(cap+5<s.clearance()){
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)set(cx+x,cap,z,STONE_BRICKS);
                for(int y=1;y<=3;y++)for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                    set(cx+x,cap+y,z,POLISHED_DEEPSLATE);
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)set(cx+x,cap+4,z,DEEPSLATE_TILES);
                set(cx,cap+5,0,CHISELED_STONE_BRICKS);
            }
            // Two switchback stairs, retaining the original tower floor.
            for(int base:new int[]{0,12}){
                // Use the same switchback orientation on every storey.
                // Alternating would cross the lower flight's three-block
                // headroom near its landing.
                int z=-2,other=2;
                for(int k=0;k<=6;k++){
                    tread(cx-3+k,base+k,z);
                    tread(cx+3-k,base+6+k,other);
                }
                for(int t=-2;t<=2;t++)tread(cx+3,base+6,t);
                for(int t=-2;t<=2;t++)tread(cx-3,base+12,t);
            }
            for(int y:new int[]{0,12,24})landings.add(p(cx,y,0));
        }
        void tread(int x,int y,int z){
            set(x,y,z,POLISHED_DEEPSLATE);
            for(int h=1;h<=3;h++)erase(x,y+h,z);
        }
        void gallery(){
            int lo=-c+rr-2,hi=c-rr+2;
            for(int x=lo;x<=hi;x++){
                int bay=Math.floorMod(x-lo,7);
                for(int z=-3;z<=3;z++){
                    set(x,12,z,DEEPSLATE_TILES);
                    if(Math.abs(x)<c-rr)set(x,22,z,DEEPSLATE_TILES);
                }
                // The bridge is carried by an open lower colonnade.
                if(Math.abs(x)<c-rr)for(int z:new int[]{-3,3}){
                    for(int y=1;y<12;y++){
                        boolean solid=bay==0||bay==1||y>=10||y>=8&&(bay==2||bay==6);
                        if(solid)set(x,y,z,bay<=1?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    }
                    // Tall open upper gallery with a recessed roof band.
                    for(int y=13;y<=21;y++){
                        int level=y-12;
                        boolean solid=bay==0||bay==1||level>=8||level>=6&&(bay==2||bay==6);
                        if(solid)set(x,y,z,bay<=1?POLISHED_DEEPSLATE:STONE_BRICKS);
                    }
                }
            }
            // Cut only the intentional doorways through the tower rings.
            for(int sign:new int[]{-1,1})for(int x=c-rr-1;x<=c-rr+2;x++)
                for(int z=-1;z<=1;z++)for(int y=13;y<=17;y++)erase(sign*x,y,z);
            landings.add(p(0,12,0));
        }
        Optional<Design> build(){
            disk(0,0,r-2,STONE_BRICKS);
            for(int t=-r;t<=r;t++){
                for(int w=-1;w<=1;w++){
                    if(t*t+w*w<=r*r){
                        set(t,0,w,DEEPSLATE_TILES);set(w,0,t,DEEPSLATE_TILES);
                    }
                }
            }
            int top=Math.min(s.clearance()-10,32+rng.nextInt(0,4));
            tower(-c,top,false);tower(c,Math.min(s.clearance()-10,top+rng.nextInt(0,3)),rng.nextBoolean());
            gallery();
            // The whole ground processional axis remains uninterrupted.
            for(int t=-r;t<=r;t++)for(int w=-1;w<=1;w++)for(int y=1;y<=3;y++){
                erase(t,y,w);erase(w,y,t);
            }
            var empty=(CaveSurvey.Terrain)(x,y,z)->y<s.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
            var reached=Walkability.reachable(blocks,empty,p(0,0,0));
            if(!reached.containsAll(landings))return Optional.empty();
            for(var q:List.of(p(r,0,0),p(-r,0,0),p(0,0,r),p(0,0,-r)))
                if(!reached.contains(q))return Optional.empty();
            var original=new HashMap<>(blocks);
            for(int side:new int[]{-1,1})for(int y:new int[]{0,12,24})
                InteriorGrammar.apply(blocks,p(side*c,y,0),0,1,
                    InteriorGrammar.plan(Math.max(2,rr*2/3-1),Math.max(2,rr*2/3-1),12,7,
                        y==0?InteriorGrammar.Use.GUARD:InteriorGrammar.Use.SANCTUARY));
            if(!Walkability.reachable(blocks,empty,p(0,0,0)).containsAll(landings)){
                blocks.clear();blocks.putAll(original);
            }
            return Optional.of(new Design(blocks,landings));
        }
    }
}
