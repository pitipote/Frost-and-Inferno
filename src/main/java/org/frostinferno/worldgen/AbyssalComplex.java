package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A substantial inhabited rock-top ensemble, not four disconnected houses.
 * Four tall wings share public ground streets and elevated cross-bridges.
 * Every storey and gallery is audited from the central ground-level entrance. */
public final class AbyssalComplex {
    private AbyssalComplex(){}
    public record Design(Map<Pos,Stone> blocks,List<Pos> landings){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);}
    }
    public static Optional<Design> generate(CityPlanner.Site site,long seed){
        if(site.radius()<28||site.radius()>48||site.clearance()<36||site.clearance()>64)return Optional.empty();
        return new Builder(site,seed).build();
    }
    private static final class Builder{
        final CityPlanner.Site s;
        final int r,mid,levels,roof,roofHeight;
        final SplittableRandom rng;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(CityPlanner.Site s,long seed){
            this.s=s;r=(int)Math.floor(s.radius()/Math.sqrt(2));mid=(5+r-1)/2;
            levels=s.radius()>=38&&s.clearance()>=58?4:s.clearance()>=44?3:2;roof=levels*10;
            roofHeight=Math.min(13,s.clearance()-roof-2);
            rng=new SplittableRandom(seed^s.x()*73428767L^s.z()*912931L^s.y()*131071L);
        }
        Pos p(int x,int y,int z){return new Pos(s.x()+x,s.y()+y,s.z()+z);}
        void set(int x,int y,int z,Stone material){
            if(x*x+z*z>s.radius()*s.radius()||y<0||y>=s.clearance())throw new IllegalStateException("Complex outside envelope");
            blocks.put(p(x,y,z),material);
        }
        void air(int x,int y,int z){blocks.remove(p(x,y,z));}
        void wing(int sx,int sz){
            int end=r-1;
            // Some monumental wings rise above the shared gallery datum.
            int levels=this.levels+(s.radius()>=38&&s.clearance()>=64&&rng.nextBoolean()?1:0);
            int roof=levels*10;
            int roofHeight=Math.min(13,s.clearance()-roof-2);
            for(int y=1;y<=roof;y++)for(int x=5;x<=end;x++)for(int z=5;z<=end;z++){
                if(y%10==0){set(sx*x,y,sz*z,DEEPSLATE_TILES);continue;}
                boolean wall=x==5||x==end||z==5||z==end;
                if(!wall)continue;
                int axis=(x==5||x==end)?z:x,story=y%10;
                boolean corner=(x==5||x==end)&&(z==5||z==end);
                boolean door=(x==5||z==5)&&Math.abs(axis-mid)<=1&&story<=5;
                int bay=Math.abs(Math.floorMod(axis-mid+3,7)-3);
                boolean arch=!corner&&story>=2&&story<=8&&bay<=(story>=7?0:story>=6?1:2);
                if(door||arch)continue;
                set(sx*x,y,sz*z,corner||bay==3?POLISHED_DEEPSLATE:
                    story==1||story==9?STONE_BRICKS:DEEPSLATE_BRICKS);
            }
            // Projecting cornices, vertical stone pilasters and deep window
            // reveals produce a carved silhouette without filling the open bays.
            for(int y=1;y<=roof;y++)for(int x=5;x<=end;x++)for(int z=5;z<=end;z++){
                if(x!=5&&x!=end&&z!=5&&z!=end)continue;
                int axis=(x==5||x==end)?z:x;
                int bay=Math.abs(Math.floorMod(axis-mid+3,7)-3);
                if(y%10==0||y%10==9){
                    int xx=x==5?4:x==end?end+1:x,zz=z==5?4:z==end?end+1:z;
                    if(y%10==0||blocks.containsKey(p(sx*x,y,sz*z)))
                        set(sx*xx,y,sz*zz,y%10==0?STONE_BRICKS:POLISHED_DEEPSLATE);
                }
                if(bay==3&&Math.abs(axis-mid)>2&&y%10!=0&&blocks.containsKey(p(sx*x,y,sz*z))){
                    int xx=x==5?4:x==end?end+1:x,zz=z==5?4:z==end?end+1:z;
                    set(sx*xx,y,sz*zz,POLISHED_DEEPSLATE);
                }
            }
            // A second relief plane: dressed capitals and layered overhanging
            // mouldings at the outer facade, not scattered rooftop ornaments.
            for(int y=1;y<=roof;y++)for(int x=5;x<=end;x++)for(int z=5;z<=end;z++){
                if(x!=end&&z!=end)continue;
                int axis=x==end?z:x,bay=Math.abs(Math.floorMod(axis-mid+3,7)-3);
                int xx=x==end?x+2:x,zz=z==end?z+2:z;
                if(xx*xx+zz*zz>s.radius()*s.radius())continue;
                if(y%10==0)set(sx*xx,y,sz*zz,DEEPSLATE_BRICK_SLAB);
                else if(bay==3&&(y%10==8||y%10==9))set(sx*xx,y,sz*zz,CHISELED_TUFF);
            }
            // Stone cornices and recessed upper roof profiles, varying by wing.
            int style=rng.nextInt(3);
            int half=(end-5)/2;
            int height=Math.max(6,roofHeight-rng.nextInt(0,4));
            if(style==0){
                // Round masonry cupola above a square open-columned wing.
                // A short octagonal drum mediates the two geometries.
                for(int y=1;y<=height;y++){
                    double t=Math.max(0,(y-2)/(double)Math.max(1,height-2));
                    int rr=Math.max(0,(int)Math.round(half*Math.sqrt(Math.max(0,1-t*t))));
                    for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                        int d=x*x+z*z;
                        if(d<=rr*rr&&(d>=Math.max(0,rr-2)*Math.max(0,rr-2)||y==height))
                            set(sx*(mid+x),roof+y,sz*(mid+z),
                                x==0||z==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                    }
                }
            }else{
                for(int y=1;y<=height;y++){
                    int shrink=style==1?(y*half/height):Math.min(half,y/2);
                    int lo=5+shrink,hi=end-shrink;
                    if(lo>hi)break;
                    for(int x=lo;x<=hi;x++)for(int z=lo;z<=hi;z++){
                        if(x==lo||x==hi||z==lo||z==hi||y==height)
                            set(sx*x,roof+y,sz*z,(x==mid||z==mid)?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                    }
                }
            }
            // Small lantern towers crown selected roofs; never consume the
            // cavern clearance needed by the complete ensemble.
            int cap=roof+height;
            if(style!=2&&cap+5<s.clearance()){
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                    set(sx*(mid+x),cap,sz*(mid+z),POLISHED_DEEPSLATE);
                for(int y=1;y<=3;y++)for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                    set(sx*(mid+x),cap+y,sz*(mid+z),DEEPSLATE_BRICKS);
                for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                    set(sx*(mid+x),cap+4,sz*(mid+z),DEEPSLATE_TILES);
                set(sx*mid,cap+5,sz*mid,CHISELED_STONE_BRICKS);
            }
            // Two-block wide stairs on alternating sides of each interior.
            // Their headroom cuts through the next floor only where needed.
            for(int story=0;story<levels-1;story++){
                int z=mid-3+story*3;
                for(int k=0;k<=10;k++){
                    int x=story%2==0?7+k:17-k;
                    for(int w=0;w<2;w++){
                        set(sx*x,story*10+k,sz*(z+w),POLISHED_DEEPSLATE);
                        for(int h=1;h<=3;h++)air(sx*x,story*10+k+h,sz*(z+w));
                    }
                }
            }
            for(int story=0;story<levels;story++)landings.add(p(sx*mid,story*10,sz*(mid+4)));
        }
        /** Join adjacent wings with a full-width inhabited facade, not
         * a narrow skybridge. The inner courtyard stays open and the
         * central approach remains a tall processional arch. */
        int continuousFrontage(){
            int completed=0;
            int edge=r-3;
            // Each seed selects three sides; keep one open courtyard vista.
            int omitted=rng.nextInt(4);
            for(int side=0;side<4;side++){
                if(side==omitted)continue;
                boolean alongX=side<2;
                int sign=(side%2==0?1:-1);
                var additions=new HashMap<Pos,Stone>();
                var openings=new HashSet<Pos>();
                for(int y=1;y<=roof;y++)for(int t=-5;t<=5;t++)for(int v=edge-5;v<=edge;v++){
                    int x=alongX?t:sign*v,z=alongX?sign*v:t;
                    if(x*x+z*z>s.radius()*s.radius())continue;
                    var q=p(x,y,z);
                    int level=y%10;
                    boolean face=v==edge||v==edge-5;
                    boolean floor=level==0;
                    // Large pointed entrance, with usable upper galleries.
                    int aperture=y<=5?3:y<=7?2:y<=8?1:0;
                    boolean portal=y<10&&Math.abs(t)<=aperture;
                    int bay=Math.abs(t);
                    boolean arch=level>=1&&level<=8&&bay<=(level<=6?2:level==7?1:0);
                    if(portal&&!floor)continue;
                    if(floor||(face&&!arch))
                        additions.put(q,floor?DEEPSLATE_TILES:bay>=4?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    // Join to both existing wings through three-wide doors.
                    if(Math.abs(t)==5&&v>=edge-4&&v<=edge-2&&level>=1&&level<=3)
                        openings.add(q);
                }
                // Large stone projecting cornices at every floor.
                for(int y=10;y<=roof;y+=10)for(int t=-5;t<=5;t++){
                    int x=alongX?t:sign*(edge+1),z=alongX?sign*(edge+1):t;
                    if(x*x+z*z<=s.radius()*s.radius())
                        additions.put(p(x,y,z),STONE_BRICKS);
                }
                var previous=new HashMap<>(blocks);
                additions.forEach(blocks::putIfAbsent);
                openings.forEach(blocks::remove);
                // The four original entrances and every occupied level must
                // remain accessible, including the new upper loggias.
                var targets=new ArrayList<>(landings);
                for(int y=10;y<roof;y+=10)
                    targets.add(alongX?p(0,y,sign*(edge-3)):p(sign*(edge-3),y,0));
                var empty=(CaveSurvey.Terrain)(x,y,z)->y<s.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
                var reached=Walkability.reachable(blocks,empty,p(0,0,0));
                boolean connected=reached.containsAll(targets);
                for(int d:new int[]{-1,1})
                    connected&=reached.contains(p(d*r,0,0))&&reached.contains(p(0,0,d*r));
                if(!connected){blocks.clear();blocks.putAll(previous);continue;}
                landings.clear();landings.addAll(targets);completed++;
            }
            return completed;
        }
        Optional<Design> build(){
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                set(x,0,z,Math.abs(x)<=3||Math.abs(z)<=3?DEEPSLATE_TILES:STONE_BRICKS);
            for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})wing(sx,sz);
            // Upper bridges join every wing to the adjacent wing, leaving
            // the central courtyard open vertically and ground axes clear.
            for(int y=10;y<roof;y+=10)for(int sign:new int[]{-1,1}){
                for(int t=-5;t<=5;t++)for(int w=-1;w<=1;w++){
                    set(t,y,sign*mid+w,DEEPSLATE_TILES);
                    set(sign*mid+w,y,t,DEEPSLATE_TILES);
                    for(int h=1;h<=4;h++){
                        air(t,y+h,sign*mid+w);air(sign*mid+w,y+h,t);
                    }
                }
                // Continuous open colonnaded galleries above the shared
                // street, in the same architectural language as the wings.
                if(levels>=4)for(int t=-4;t<=4;t++){
                    for(int side:new int[]{-1,1})for(int h=1;h<=7;h++){
                        if(Math.abs(t)>=3||h>=6||Math.abs(t)==2&&h>=4){
                            set(t,y+h,sign*mid+side*2,h==7?DEEPSLATE_TILES:POLISHED_DEEPSLATE);
                            set(sign*mid+side*2,y+h,t,h==7?DEEPSLATE_TILES:POLISHED_DEEPSLATE);
                        }
                    }
                    for(int w=-1;w<=1;w++){
                        set(t,y+7,sign*mid+w,DEEPSLATE_TILES);
                        set(sign*mid+w,y+7,t,DEEPSLATE_TILES);
                    }
                }
                for(int t=-4;t<=4;t++){
                    // Three-wide deck remains clear; stone arch underneath.
                    int drop=1+Math.abs(t)/2;
                    set(t,y-drop,sign*mid,POLISHED_DEEPSLATE);
                    set(sign*mid,y-drop,t,POLISHED_DEEPSLATE);
                }
                landings.add(p(0,y,sign*mid));landings.add(p(sign*mid,y,0));
            }
            var empty=(CaveSurvey.Terrain)(x,y,z)->y<s.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
            var reached=Walkability.reachable(blocks,empty,p(0,0,0));
            if(!reached.containsAll(landings))return Optional.empty();
            for(int sign:new int[]{-1,1})if(!reached.contains(p(sign*r,0,0))||!reached.contains(p(0,0,sign*r)))return Optional.empty();
            int fronts=continuousFrontage();
            if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                System.out.println("FROST_CONTINUOUS_FRONTAGE radius="+s.radius()+" joined="+fronts);
            // Furnish the actual wings, not random city floor positions.
            // Try complete stone residential and archive compositions on
            // each storey; a constrained room is simply left untouched.
            var original=new HashMap<>(blocks);
            int half=(r-7)/2;
            if(half>=5)for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1})
                for(int y=0;y<roof;y+=10)
                    InteriorGrammar.apply(blocks,p(sx*mid,y,sz*mid),0,1,
                        InteriorGrammar.plan(half-1,half-1,10,7,y==0?InteriorGrammar.Use.RESIDENCE:InteriorGrammar.Use.ARCHIVE));
            var finished=Walkability.reachable(blocks,empty,p(0,0,0));
            if(!finished.containsAll(landings)) {blocks.clear();blocks.putAll(original);}
            return Optional.of(new Design(blocks,landings));
        }
    }
}
