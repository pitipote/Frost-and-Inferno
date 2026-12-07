package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** V27 isolated urban prototype. Street and room ownership are established
 * before masonry. No destructive merging of overlapping building shells.
 * Not promoted to the survival planner until the geometry is reviewed. */
final class StreetFirstCapital {
    private StreetFirstCapital(){}
    record Lot(int x0,int x1,int z0,int z1,int height,int floors,int doorSide,
               InteriorGrammar.Use use,int roof){}
    record Design(Map<Pos,Stone> blocks,Set<Pos> street,Set<Pos> doors,
                  Set<Pos> rooms,List<Lot> lots,Pos root,int wallChecks,int wallHoles){}
    static Design generate(long seed){return new Build(seed).generate();}
    static final class Build{
        final SplittableRandom rng;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final Set<Pos> street=new HashSet<>(),doors=new HashSet<>(),rooms=new HashSet<>();
        final Set<Pos> requiredWall=new HashSet<>(),allowed=new HashSet<>(),occupied=new HashSet<>();
        final List<Lot> lots=new ArrayList<>();
        Build(long seed){rng=new SplittableRandom(seed);}
        Pos p(int x,int y,int z){return new Pos(x,y,z);}
        void put(int x,int y,int z,Stone m){blocks.put(p(x,y,z),m);}
        void road(int x0,int x1,int z0,int z1,boolean vertical){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                var q=p(x,0,z);street.add(q);
                int a=vertical?x:z,b=vertical?z:x;
                boolean rim=vertical?(x==x0||x==x1):(z==z0||z==z1);
                put(x,0,z,rim?POLISHED_DEEPSLATE:
                    Math.floorMod(b,8)==0&&Math.abs(a)<=2?CHISELED_TUFF_BRICKS:
                    Math.abs(a)==2?POLISHED_BLACKSTONE_BRICKS:DEEPSLATE_TILES);
            }
        }
        void reserve(Lot l){
            for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++){
                if(street.contains(p(x,0,z))||!occupied.add(p(x,0,z)))
                    throw new AssertionError("V27 plot overlap "+l+" "+p(x,0,z));
            }
            lots.add(l);
        }
        void floor(Lot l,int y){
            for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++)
                put(x,y,z,DEEPSLATE_TILES);
        }
        // Keep a deliberate three-block opening with a stepped crown.
        boolean door(Lot l,int x,int y,int z){
            int cx=(l.x0+l.x1)/2,cz=(l.z0+l.z1)/2;
            if(l.doorSide==0)return z>=l.z1-1&&Math.abs(x-cx)<=(y<=4?1:0)&&y<=5;
            return (l.doorSide>0?x<=l.x0+1:x>=l.x1-1)&&
                Math.abs(z-cz)<=(y<=4?1:0)&&y<=5;
        }
        boolean window(Lot l,int x,int y,int z,int base,int height){
            int cx=(l.x0+l.x1)/2,cz=(l.z0+l.z1)/2;
            boolean corner=(x<=l.x0+1||x>=l.x1-1)&&(z<=l.z0+1||z>=l.z1-1);
            if(corner)return false;
            int axis=x<=l.x0+1||x>=l.x1-1?z-cz:x-cx;
            int bay=Math.abs(Math.floorMod(axis+3,7)-3),h=y-base;
            if(h<3||h>height-2||base==0&&h<4)return false;
            if(l.use==InteriorGrammar.Use.GUARD)return bay==0&&h<=height-3;
            if(l.use==InteriorGrammar.Use.AUDIENCE)
                return h<height-3?bay==1:h==height-3?bay<=1:bay==0;
            return bay==0||bay==1&&h<height-3;
        }
        void building(Lot l){
            int cx=(l.x0+l.x1)/2,cz=(l.z0+l.z1)/2,ground=l.height;
            int top=ground+8*(l.floors-1);
            int[] levels=new int[l.floors+1];
            levels[0]=0;for(int f=1;f<=l.floors;f++)levels[f]=ground+8*(f-1);
            for(int y:levels)floor(l,y);
            for(int f=0;f<l.floors;f++){
                int base=levels[f],H=levels[f+1]-base;
                for(int y=base+1;y<base+H;y++)for(int x=l.x0;x<=l.x1;x++)
                    for(int z=l.z0;z<=l.z1;z++){
                        int depth=Math.min(Math.min(x-l.x0,l.x1-x),Math.min(z-l.z0,l.z1-z));
                        if(depth>1)continue;
                        Pos q=p(x,y,z);
                        boolean aperture=base==0&&door(l,x,y,z)||window(l,x,y,z,base,H);
                        if(aperture){allowed.add(q);continue;}
                        int axis=(x<=l.x0+1||x>=l.x1-1)?z-cz:x-cx;
                        int bay=Math.abs(Math.floorMod(axis+3,7)-3);
                        // The inner masonry plane is continuous except
                        // declared apertures. The outer plane has real
                        // one-block recesses framed by deep shafts, sills
                        // and capitals, not random missing wall blocks.
                        if(depth==0&&bay<2&&y>base+2&&y<base+H-2){
                            allowed.add(q);continue;
                        }
                        requiredWall.add(q);
                        Stone m=y==base+1||y==base+H-1?POLISHED_DEEPSLATE:
                            bay==3&&depth==0?POLISHED_BASALT:DEEPSLATE_BRICKS;
                        if(depth==1&&bay==3&&y==base+2)m=CHISELED_TUFF_BRICKS;
                        put(x,y,z,m);
                    }
                // Interior piers, arches and relief are built INSIDE the
                // two-block shell; its authorised apertures cannot be erased.
                var use=f==0?l.use:f%2==0?InteriorGrammar.Use.RESIDENCE:InteriorGrammar.Use.ARCHIVE;
                int w=(l.x1-l.x0)/2-2,d=(l.z1-l.z0)/2-2;
                InteriorGrammar.apply(blocks,p(cx,base,cz),0,1,InteriorGrammar.plan(w,d,H,7,use));
                rooms.add(p(cx,base,cz));
                // Outer cornice contained within each parcel, giving
                // thick frames without encroaching on the public street.
                for(int z=l.z0;z<=l.z1;z++)for(int x=l.x0;x<=l.x1;x++){
                    if(x!=l.x0&&x!=l.x1&&z!=l.z0&&z!=l.z1)continue;
                    put(x,base+H,z,POLISHED_DEEPSLATE);
                }
            }
            // Stair core at the rear of the room: full supported treads,
            // not floating steps. All cuts stay two blocks inside the walls.
            // Alternate flights and use the same local stair dimensions.
            int sx=cx-7;
            for(int f=0;f<l.floors-1;f++){
                int base=levels[f],rise=levels[f+1]-base;
                // Alternate independent stairwells so the next flight's
                // stringers cannot bury the previous upper landing.
                int sz=l.z0+3+(f%2)*8;
                // Two supported flights: dedicated stringers underneath
                // the step sequence, within the stair core only.
                // Two flights, the first half-rise, second remaining.
                int first=rise/2,second=rise-first;
                int dir=1,start=sx;
                int turn=start+dir*first;
                int end=turn-dir*second;
                for(int k=0;k<=first;k++){
                    for(int h=base;h<base+k;h++)put(start+dir*k,h,sz,DEEPSLATE_BRICKS);
                    tread(l,start+dir*k,base+k,sz);
                }
                for(int k=0;k<=second;k++){
                    for(int h=base;h<base+first+k;h++)put(turn-dir*k,h,sz+4,DEEPSLATE_BRICKS);
                    tread(l,turn-dir*k,base+first+k,sz+4);
                }
                for(int zz=sz;zz<=sz+4;zz++){
                    for(int h=base;h<base+first;h++)put(turn,h,zz,DEEPSLATE_BRICKS);
                    tread(l,turn,base+first,zz);
                }
                // Reach the full upper floor outside the stairwell;
                // never clear a long slot through an occupied room.
                for(int zz=sz+4;zz<=sz+5;zz++)tread(l,end,base+rise,zz);
            }
            // Explicit doorway connects to the actual street; approach
            // crosses only the door's reserved wall opening.
            if(l.doorSide==0){
                for(int z=l.z1-2;z<=l.z1;z++)for(int x=cx-1;x<=cx+1;x++)
                    for(int h=1;h<=3;h++)blocks.remove(p(x,h,z));
                doors.add(p(cx,0,l.z1));
                for(int z=l.z1+1;z<=-40;z++)road(cx-1,cx+1,z,z,true);
                // Keep the entire longitudinal ground aisle in the hall.
                for(int z=cz;z<=l.z1-2;z++)for(int x=cx-1;x<=cx+1;x++)
                    for(int h=1;h<=3;h++)blocks.remove(p(x,h,z));
            }else{
                int edge=l.doorSide>0?l.x0:l.x1;
                for(int x=Math.min(cx,edge);x<=Math.max(cx,edge);x++)
                    for(int z=cz-1;z<=cz+1;z++)for(int h=1;h<=3;h++)blocks.remove(p(x,h,z));
                doors.add(p(edge,0,cz));
                for(int x=Math.min(edge-l.doorSide,4*l.doorSide);x<=Math.max(edge-l.doorSide,4*l.doorSide);x++)
                    road(x,x,cz-1,cz+1,false);
            }
            // Distinct crown, all within owned parcel.
            if(l.roof==0){
                for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++)
                    if((x==l.x0||x==l.x1||z==l.z0||z==l.z1)&&Math.floorMod(x+z,3)!=1)
                        put(x,top+1,z,DEEPSLATE_BRICK_WALL);
            }else{
                int max=Math.min(8,(l.x1-l.x0)/2-2);
                for(int h=1;h<=max;h++){
                    int a=l.x0+h,b=l.x1-h,c=l.z0+(l.roof==2?h:h/2),d=l.z1-(l.roof==2?h:h/2);
                    if(a>b||c>d)break;
                    for(int x=a;x<=b;x++)for(int z=c;z<=d;z++)
                        if(x==a||x==b||z==c||z==d||h==max)
                            put(x,top+h,z,DEEPSLATE_TILES);
                }
            }
        }
        void tread(Lot l,int x,int y,int z){
            if(x<l.x0+2||x>l.x1-2||z<l.z0+2||z>l.z1-2)
                throw new AssertionError("Stair intersects wall");
            put(x,y,z,POLISHED_DEEPSLATE);
            for(int h=1;h<=3;h++)blocks.remove(p(x,y+h,z));
        }
        Design generate(){
            // The complete street graph exists BEFORE allocating lots.
            road(-4,4,-43,43,true);
            road(-35,35,-18,-14,false);
            road(-35,35,10,14,false);
            for(int side:new int[]{-1,1})for(int i=0;i<3;i++){
                int inner=5+(i==1?1:0),outer=28+rng.nextInt(0,5);
                int z0=new int[]{-39,-13,15}[i],z1=new int[]{-19,9,39}[i];
                int x0=side>0?inner:-outer,x1=side>0?outer:-inner;
                var use=i==0?InteriorGrammar.Use.ARCHIVE:i==1?InteriorGrammar.Use.RESIDENCE:
                    side>0?InteriorGrammar.Use.GUARD:InteriorGrammar.Use.SANCTUARY;
                int height=i==0?12:i==1?9:13;
                reserve(new Lot(x0,x1,z0,z1,height,i==1?3:2+rng.nextInt(0,3),side,use,i%3));
                // Continuous pavement outside both faces of each plot.
                // No unowned single-block trenches between street and wall.
                if(side>0){
                    if(inner>5)road(5,inner-1,z0,z1,true);
                    road(outer+1,35,z0,z1,true);
                }else{
                    if(inner>5)road(-inner+1,-5,z0,z1,true);
                    road(-35,-outer-1,z0,z1,true);
                }
            }
            reserve(new Lot(-17,17,-64,-44,14,6,0,InteriorGrammar.Use.AUDIENCE,2));
            for(var l:lots)building(l);
            // Retain every original street cell with clear headroom.
            for(var q:street)for(int h=1;h<=3;h++)
                if(blocks.containsKey(p(q.x(),h,q.z())))throw new AssertionError("Street obstruction "+q);
            int holes=0;
            for(var q:requiredWall)if(!blocks.containsKey(q)&&!allowed.contains(q))holes++;
            if(holes!=0)throw new AssertionError("Unplanned exterior wall openings "+holes);
            Pos root=p(0,0,43);
            var reached=Walkability.reachable(blocks,(x,y,z)->CaveSurvey.Material.AIR,root);
            if(!reached.containsAll(street)||!reached.containsAll(doors))
                throw new AssertionError("Street or doorway disconnected");
            // No room centre can silently fail while the district root
            // passes. Require all authored occupied storeys.
            for(var q:rooms)if(!reached.contains(q))throw new AssertionError("Occupied room disconnected "+q);
            System.out.println("V27_STREET_FIRST_PASS lots="+lots.size()+" street="+street.size()+
                " doors="+doors.size()+" walls="+requiredWall.size()+" unplannedHoles="+holes+
                " reachableRooms="+rooms.stream().filter(reached::contains).count()+"/"+rooms.size());
            return new Design(Map.copyOf(blocks),Set.copyOf(street),Set.copyOf(doors),
                Set.copyOf(rooms),List.copyOf(lots),root,requiredWall.size(),holes);
        }
    }
}
