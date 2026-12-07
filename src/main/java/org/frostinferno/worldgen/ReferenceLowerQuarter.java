package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A compact stone neighborhood, drawing on the street frontage and
 * attached pitched-roof houses of EpicQuestz's Minecraft Osgiliath.
 * Original geometry; no imported schematic or copied map. */
final class ReferenceLowerQuarter {
    private ReferenceLowerQuarter(){}
    static StoneArchitecture.Blueprint generate(CityPlanner.Site s,long seed){
        var b=new Builder(s,seed);b.build();return new StoneArchitecture.Blueprint(b.blocks);
    }
    private static final class Builder{
        final CityPlanner.Site s;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final SplittableRandom rng;
        final int r;
        Builder(CityPlanner.Site s,long seed){
            this.s=s;r=s.radius();
            rng=new SplittableRandom(seed^s.x()*73428767L^s.z()*912931L);
        }
        Pos p(int x,int y,int z){return new Pos(s.x()+x,s.y()+y,s.z()+z);}
        boolean inside(int x,int z){return x*x+z*z<=r*r;}
        void put(int x,int y,int z,Stone m){
            if(inside(x,z)&&y>=0&&y<s.clearance())blocks.put(p(x,y,z),m);
        }
        void floor(int x0,int x1,int z0,int z1,int y){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)put(x,y,z,DEEPSLATE_TILES);
        }
        void house(int x0,int x1,int z0,int z1,int h,int style,int front){
            if(!inside(x0,z0)||!inside(x0,z1)||!inside(x1,z0)||!inside(x1,z1))return;
            int cx=(x0+x1)/2,cz=(z0+z1)/2;
            floor(x0,x1,z0,z1,0);floor(x0,x1,z0,z1,h);
            if(h>=12)floor(x0+1,x1-1,z0+1,z1-1,6);
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                boolean ex=x==x0||x==x1,ez=z==z0||z==z1;
                if(!ex&&!ez)continue;
                int axis=ex?z-cz:x-cx;
                boolean street=ez&&z==(front>0?z1:z0);
                for(int y=1;y<h;y++){
                    int local=(y-1)%6+1;
                    if(street&&Math.abs(x-cx)<=1&&y<=3)continue;
                    boolean corner=ex&&ez;
                    if(!corner&&InteriorGrammar.plan(Math.max(2,(x1-x0)/2-1),Math.max(2,(z1-z0)/2-1),6,5,InteriorGrammar.Use.RESIDENCE).window(axis,local))continue;
                    put(x,y,z,corner?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    if(street&&Math.abs(x-cx)>=2&&Math.floorMod(axis,5)==0){
                        put(x,y,z+front,local==1||local==5?CHISELED_TUFF:POLISHED_DEEPSLATE);
                    }
                }
            }
            // Deep but dark eaves and lower stone ledges. Different roof
            // types are associated with distinct house footprints.
            for(int x=x0-1;x<=x1+1;x++)for(int z:new int[]{z0-1,z1+1}){
                put(x,h,z,POLISHED_DEEPSLATE);put(x,h+1,z,DEEPSLATE_BRICK_SLAB);
            }
            if(style==2){
                for(int x=x0;x<=x1;x++)for(int z:new int[]{z0,z1})put(x,h+1,z,DEEPSLATE_BRICK_WALL);
            }else{
                int half=(x1-x0)/2;
                for(int step=0;step<=half;step++){
                    int a=x0+step,c=x1-step;
                    int y=h+1+step;
                    for(int z=z0-1;z<=z1+1;z++){
                        put(a,y,z,DEEPSLATE_TILES);put(c,y,z,DEEPSLATE_TILES);
                    }
                    if(step<half)for(int x=a;x<=c;x++)for(int z:new int[]{z0,z1})
                        put(x,y,z,DEEPSLATE_BRICKS);
                }
            }
            int half=(x1-x0)/2-1,length=(z1-z0)/2-1;
            if(half>=2&&length>=2){
                int first=h>=12?6:h;
                InteriorGrammar.apply(blocks,p(cx,0,cz),0,1,
                    InteriorGrammar.plan(half,length,first,5,style==2?InteriorGrammar.Use.WORKSHOP:InteriorGrammar.Use.RESIDENCE));
                if(h>=12)InteriorGrammar.apply(blocks,p(cx,6,cz),0,1,
                    InteriorGrammar.plan(half,length,h-6,5,InteriorGrammar.Use.RESIDENCE));
            }
            // An interior stair follows a side wall and opens to the floor.
            if(h>=12&&z1-z0>=6){
                int x=x0+1;
                for(int t=0;t<=6;t++){
                    int z=z0+t;
                    put(x,t,z,POLISHED_DEEPSLATE);
                    for(int dy=1;dy<=3;dy++)blocks.remove(p(x,t+dy,z));
                }
            }
        }
        void build(){
            // The public lane crosses the full survey radius in both
            // directions. Houses share walls where their parcels meet.
            for(int t=-r;t<=r;t++)for(int w=-2;w<=2;w++){
                put(t,0,w,DEEPSLATE_TILES);put(w,0,t,DEEPSLATE_TILES);
            }
            int q=(int)Math.floor(r/Math.sqrt(2))-1;
            if(q<6)return;
            for(int side:new int[]{-1,1}){
                int z0=side<0?-q:3,z1=side<0?-3:q;
                int edge=Math.min(q,10);
                for(int x0:new int[]{-edge,3}){
                    int x1=x0<0?-3:edge;
                    int h=Math.min(s.clearance()-7,8+rng.nextInt(0,6));
                    house(x0,x1,z0,z1,h,rng.nextInt(3),-side);
                    // Short stone side lane joins the entrance to the main
                    // road without paving the entire neighborhood footprint.
                    int cx=(x0+x1)/2;
                    for(int z=Math.min(side*2,side<0?z1:z0);z<=Math.max(side*2,side<0?z1:z0);z++)
                        for(int x=cx-1;x<=cx+1;x++)put(x,0,z,DEEPSLATE_TILES);
                }
            }
        }
    }
}
