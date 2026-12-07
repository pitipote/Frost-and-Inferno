package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A walkable stone neighborhood rather than a single isolated house.
 * Its axial streets are open to every adjoining quarter. The footprint is
 * fitted by the monumental planner, with no terrain assumptions in this class. */
public final class UrbanQuarter {
    private UrbanQuarter(){}
    private static final class Builder {
        final CityPlanner.Site s;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final SplittableRandom random;
        final int r;
        Builder(CityPlanner.Site site,long seed){
            s=site;r=Math.min(23,(int)Math.floor(site.radius()/Math.sqrt(2)));
            if(r<13||s.clearance()<20)throw new IllegalArgumentException("Quarter requires space");
            random=new SplittableRandom(seed^((long)s.x()*0x9E3779B97F4A7C15L)^((long)s.z()*0xD1B54A32D192ED03L));
        }
        Pos pos(int x,int y,int z){return new Pos(s.x()+x,s.y()+y,s.z()+z);}
        void set(int x,int y,int z,Stone material){
            if(Math.abs(x)>r||Math.abs(z)>r||y<0||y>=s.clearance())throw new IllegalArgumentException("Quarter exceeded site");
            blocks.put(pos(x,y,z),material);
        }
        void remove(int x,int y,int z){blocks.remove(pos(x,y,z));}
        void rectangle(int x0,int z0,int x1,int z1,int y,Stone material){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y,z,material);
        }
        // Three roof profiles, recessed stone windows, paired pilasters and
        // setbacks produce different silhouettes without wood or copper.
        void house(int x0,int z0,int x1,int z1,int h,int style,boolean doorX,int side){
            int cx=(x0+x1)/2,cz=(z0+z1)/2;
            for(int y=1;y<=h;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                boolean wall=x==x0||x==x1||z==z0||z==z1;
                if(!wall){if(y==h||(y==7&&h>=13))set(x,y,z,DEEPSLATE_TILES);continue;}
                boolean corner=(x==x0||x==x1)&&(z==z0||z==z1);
                boolean front=doorX?x==(side>0?x1:x0):z==(side>0?z1:z0);
                int axis=(x==x0||x==x1)?z-cz:x-cx;
                if(front&&Math.abs(axis)<=1&&y<=4)continue;
                int story=(y-1)%7;
                int bay=Math.abs(Math.floorMod(axis+3,6)-3);
                // Repeated narrow pointed arch rather than isolated square holes.
                if(!corner&&story>=1&&story<=5&&bay<=(story==5?0:1))continue;
                Stone material=corner||Math.floorMod(axis,5)==0?POLISHED_DEEPSLATE:
                    y%7==0||y%7==1?STONE_BRICKS:DEEPSLATE_BRICKS;
                if(style==2&&y%7==5)material=CHISELED_STONE_BRICKS;
                set(x,y,z,material);
            }
            // Distinct crown, steep gabled roof or low stepped hip roof.
            int rh=Math.min(s.clearance()-h-1,style==0?6:style==1?4:3);
            for(int t=1;t<=rh;t++){
                int shrink=style==2?0:t/2;
                int xa=x0+(style==0?0:shrink),xb=x1-(style==0?0:shrink);
                int za=z0+shrink,zb=z1-shrink;
                if(xa>xb||za>zb)break;
                for(int x=xa;x<=xb;x++)for(int z=za;z<=zb;z++){
                    if(style==2){if(t==1&&((x==xa||x==xb||z==za||z==zb)&&(x+z)%2==0))set(x,h+t,z,CHISELED_STONE_BRICKS);}
                    else if(t==rh||x==xa||x==xb||z==za||z==zb)set(x,h+t,z,DEEPSLATE_TILES);
                }
            }
            // Sculpt the actual street-facing plane in three depths. Keep
            // the central doorway and the three-wide public street clear.
            if(doorX){
                int face=side>0?x1:x0;
                int front=face+side;
                int lip=face+2*side;
                for(int z=z0;z<=z1;z++){
                    int axis=z-cz,bay=Math.abs(Math.floorMod(axis+3,6)-3);
                    boolean pier=z==z0||z==z1||bay>=3;
                    for(int y=1;y<=h;y++){
                        if(y<=4&&Math.abs(axis)<=2)continue;
                        boolean band=y==h||y%7==0;
                        if(pier&&blocks.containsKey(pos(face,y,z))){
                            set(front,y,z,y%7==1?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);
                            if(y>=5&&(y%7==5||y%7==6)&&Math.abs(lip)>=2)
                                set(lip,y,z,DEEPSLATE_BRICKS);
                        }
                        if(band&&y>=6){
                            set(front,y,z,STONE_BRICKS);
                            if(Math.abs(lip)>=2)set(lip,y,z,DEEPSLATE_BRICK_SLAB);
                        }
                    }
                }
            }
            int half=Math.min((x1-x0)/2,(z1-z0)/2);
            int hw=(x1-x0)/2-1,hl=(z1-z0)/2-1;
            if(hw>=2&&hl>=2){
                InteriorGrammar.apply(blocks,pos(cx,0,cz),0,1,InteriorGrammar.plan(hw,hl,h>=13?7:h,5,InteriorGrammar.Use.RESIDENCE));
                if(h>=13)InteriorGrammar.apply(blocks,pos(cx,7,cz),0,1,InteriorGrammar.plan(hw,hl,h-7,5,InteriorGrammar.Use.ARCHIVE));
            }
            // Interior stair to the second floor. A full block staircase,
            // not a decorative inaccessible balcony; headroom is reserved.
            if(h>=13&&x1-x0>=8){
                int z=z0+2;
                for(int t=0;t<=7;t++){
                    int x=x0+1+t;
                    set(x,t,z,POLISHED_DEEPSLATE);
                    for(int dy=1;dy<=3;dy++)remove(x,t+dy,z);
                }
            }
        }
        void run(){
            // Connected courtyard and street grid with inset paving bands.
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                set(x,0,z,Math.abs(x)<=2||Math.abs(z)<=2?
                    ((x+z)%5==0?CHISELED_STONE_BRICKS:DEEPSLATE_TILES):STONE_BRICKS);
            int[][] ranges={{-r+1,-4},{4,r-1}};
            for(int ix=0;ix<2;ix++)for(int iz=0;iz<2;iz++){
                int x0=ranges[ix][0],x1=ranges[ix][1],z0=ranges[iz][0],z1=ranges[iz][1];
                int mid=(z0+z1)/2;
                // Two narrower attached streetfront houses on each block
                // where the surveyed quarter is large enough; otherwise a
                // single substantial townhouse with an open side court.
                boolean split=z1-z0>=12;
                int side=ix==0?1:-1;
                int h=Math.min(s.clearance()-7,random.nextInt(10,17));
                if(split){
                    house(x0,z0,x1,mid-1,h,random.nextInt(3),true,side);
                    house(x0,mid+1,x1,z1,Math.min(s.clearance()-7,random.nextInt(9,18)),random.nextInt(3),true,side);
                }else house(x0,z0,x1,z1,h,random.nextInt(3),true,side);
                // Low carved stone corner markers frame the courtyard, never
                // obstructing the central cross streets or a doorway.
                set(ix==0?-3:3,1,iz==0?-3:3,POLISHED_DEEPSLATE);
                set(ix==0?-3:3,2,iz==0?-3:3,CHISELED_STONE_BRICKS);
            }
        }
    }
    public static StoneArchitecture.Blueprint generate(CityPlanner.Site site,long seed){
        var b=new Builder(site,seed);b.run();return new StoneArchitecture.Blueprint(Map.copyOf(b.blocks));
    }
}
