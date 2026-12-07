package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** The inhabited civic layer of the Silent Crown. Every parcel has an
 * open cross street and at least one explicitly checked destination.
 * Footprints fit surveyed terrain rather than a fixed city rectangle. */
final class CivicCore {
    enum Use { FOUNTAIN_SQUARE, ARENA, MARKET, COUNCIL, ARCHIVE, CISTERN, GUARD }
    record Design(Map<Pos,Stone> blocks,List<Pos> landings){}
    private CivicCore(){}
    // Distinct inlaid civic emblems also let the preview renderer identify
    // the actual placed building from immutable block geometry.
    private static final Stone[] EMBLEMS={CHISELED_TUFF_BRICKS,POLISHED_ANDESITE,
        POLISHED_BLACKSTONE_BRICKS,CHISELED_POLISHED_BLACKSTONE,POLISHED_TUFF,SMOOTH_STONE,TUFF_BRICKS};
    static Optional<Use> identify(Map<Pos,Stone> blocks,CityPlanner.Site site){
        var center=new Pos(site.x(),site.y(),site.z());
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            if(blocks.get(new Pos(center.x()+d[0],center.y(),center.z()+d[1]))!=CHISELED_STONE_BRICKS||
               blocks.get(new Pos(center.x()+2*d[0],center.y(),center.z()+2*d[1]))!=CHISELED_TUFF)
                return Optional.empty();
        }
        for(var use:Use.values())if(blocks.get(center)==EMBLEMS[use.ordinal()])return Optional.of(use);
        return Optional.empty();
    }
    static Design generate(CityPlanner.Site site,Use use,long seed){
        var b=new Builder(site,use,seed);b.build();
        return new Design(Map.copyOf(b.blocks),List.copyOf(b.landings));
    }
    /** Enrich the original acropolis forecourt itself, not just the
     * surrounding optional precincts. The main axial street remains open.
     * Try both sides of the actual square and protect every old landing. */
    static void referenceCourt(Map<Pos,Stone> blocks,Pos root,List<Pos> landings,long seed){
        CaveSurvey.Terrain air=(x,y,z)->CaveSurvey.Material.AIR;
        var before=Walkability.reachable(blocks,air,root);
        if(!before.containsAll(landings))return;
        int first=Math.floorMod(seed,2)==0?1:-1;
        for(int side:new int[]{first,-first})for(int cz:new int[]{-22,-12,-20,-14}){
            int cx=side*7;
            var edits=new HashMap<Pos,Stone>();var affected=new HashSet<Pos>();
            boolean valid=true;
            for(int x=-3;x<=3&&valid;x++)for(int z=-3;z<=3;z++){
                double d=Math.hypot(x,z);
                if(d>3.1)continue;
                var floor=new Pos(root.x()+cx+x,root.y(),root.z()+cz+z);
                if(!before.contains(floor)){valid=false;break;}
                var base=new Pos(floor.x(),floor.y()+1,floor.z());
                if(blocks.containsKey(base)){valid=false;break;}
                edits.put(base,d>=2.1?POLISHED_DEEPSLATE:SMOOTH_STONE);
                if(d>=2.1)edits.put(new Pos(base.x(),base.y()+1,base.z()),
                    Math.floorMod(x+z,3)==0?CHISELED_TUFF_BRICKS:POLISHED_BLACKSTONE_BRICKS);
                affected.add(floor);
            }
            if(!valid)continue;
            for(int y=2;y<=4;y++)edits.put(new Pos(root.x()+cx,root.y()+y,root.z()+cz),POLISHED_BASALT);
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
                edits.put(new Pos(root.x()+cx+x,root.y()+5,root.z()+cz+z),CHISELED_TUFF_BRICKS);
            edits.put(new Pos(root.x()+cx,root.y()+6,root.z()+cz),CHISELED_POLISHED_BLACKSTONE);
            if(edits.keySet().stream().anyMatch(blocks::containsKey))continue;
            if(landings.stream().anyMatch(affected::contains))continue;
            var candidate=new HashMap<>(blocks);candidate.putAll(edits);
            var expected=new HashSet<>(before);
            for(var q:edits.keySet())for(int dy=1;dy<=2;dy++)
                expected.remove(new Pos(q.x(),q.y()-dy,q.z()));
            var reached=Walkability.reachable(candidate,air,root);
            if(!reached.containsAll(expected)||!reached.containsAll(landings))continue;
            blocks.putAll(edits);
            // Patterned public court pavement, without replacing stairs
            // or carved stone details already present in the original.
            for(int x=-10;x<=10;x++)for(int z=-25;z<=-10;z++){
                var q=new Pos(root.x()+x,root.y(),root.z()+z);
                if(!before.contains(q)||affected.contains(q)||blocks.get(q)!=DEEPSLATE_TILES)continue;
                if(Math.abs(x)==10||z==-25||z==-10)blocks.put(q,POLISHED_DEEPSLATE);
                else if(Math.floorMod(x,5)==0&&Math.floorMod(z,5)==0)blocks.put(q,CHISELED_TUFF_BRICKS);
                else if(Math.floorMod(x,5)==0||Math.floorMod(z,5)==0)blocks.put(q,POLISHED_BLACKSTONE_BRICKS);
            }
            System.out.println("CIVIC_FORECOURT_PASS center="+new Pos(root.x()+cx,root.y(),root.z()+cz)+" fountainBlocks="+edits.size());
            return;
        }
        System.out.println("CIVIC_FORECOURT_UNPLACED");
    }
    private static final class Builder{
        final CityPlanner.Site s;final Use use;final int r,turn;
        int furnishedWings=0;
        final List<Pos> seatingTargets=new ArrayList<>();
        final Map<Pos,Stone> blocks=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(CityPlanner.Site s,Use use,long seed){
            this.s=s;this.use=use;r=s.radius();
            turn=Math.floorMod(seed^s.x()*29L^s.z()*43L,4);
        }
        Pos p(int x,int y,int z){return switch(turn){
            case 0->new Pos(s.x()+x,s.y()+y,s.z()+z);
            case 1->new Pos(s.x()-z,s.y()+y,s.z()+x);
            case 2->new Pos(s.x()-x,s.y()+y,s.z()-z);
            default->new Pos(s.x()+z,s.y()+y,s.z()-x);
        };}
        boolean inside(int x,int z){return (long)x*x+(long)z*z<=(long)r*r;}
        void put(int x,int y,int z,Stone m){
            if(inside(x,z)&&y>=0&&y<s.clearance())blocks.put(p(x,y,z),m);
        }
        void open(int x,int y,int z){blocks.remove(p(x,y,z));}
        void box(int a,int b,int c,int d,int e,int f,Stone m){
            for(int y=b;y<=e;y++)for(int x=a;x<=d;x++)for(int z=c;z<=f;z++)put(x,y,z,m);
        }
        void paving(int a,int c,int d,int f,int y){
            for(int x=a;x<=d;x++)for(int z=c;z<=f;z++){
                int dx=Math.floorMod(x,7),dz=Math.floorMod(z,7);
                put(x,y,z,x==a||x==d||z==c||z==f?POLISHED_DEEPSLATE:
                    dx==0&&dz==0?CHISELED_TUFF_BRICKS:dx==0||dz==0?POLISHED_BLACKSTONE_BRICKS:
                    Math.abs(dx-3)+Math.abs(dz-3)==2?POLISHED_ANDESITE:DEEPSLATE_TILES);
            }
        }
        void street(int width){
            // Preserve all four axial approaches through the parcel.
            for(int a=-r;a<=r;a++)for(int w=-width;w<=width;w++){
                for(int[] q:new int[][]{{a,w},{w,a}}){
                    put(q[0],0,q[1],w==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                    for(int h=1;h<=3;h++)open(q[0],h,q[1]);
                }
            }
        }
        void pedestal(int x,int z,int height,boolean ruined){
            box(x-2,1,z-2,x+2,1,z+2,POLISHED_BLACKSTONE_BRICKS);
            box(x-1,2,z-1,x+1,2,z+1,CHISELED_TUFF_BRICKS);
            // Faceted humanoid, split legs, mantle, broad shoulders,
            // bowed head and crown. Some ancient guardians lost an arm.
            for(int side:new int[]{-1,1})box(x+side,3,z-1,x+side,5,z,DEEPSLATE_BRICKS);
            box(x-1,6,z-1,x+1,9,z,POLISHED_DEEPSLATE);
            box(x-2,8,z-1,x+2,9,z,DEEPSLATE_BRICKS);
            box(x-2,6,z-1,x-2,8,z,POLISHED_DEEPSLATE);
            if(!ruined)box(x+2,6,z-1,x+2,8,z,POLISHED_DEEPSLATE);
            box(x-1,10,z-1,x+1,11,z+1,CHISELED_TUFF);
            box(x-1,12,z-1,x+1,12,z+1,POLISHED_BLACKSTONE_BRICKS);
            put(x,13,z,CHISELED_TUFF_BRICKS);
            if(!ruined){
                box(x+3,1,z+1,x+3,8,z+1,POLISHED_BASALT);
                put(x+3,9,z+1,CHISELED_TUFF);
            }
        }
        void fountain(int cx,int cz,int radius){
            // The Wells of Remembrance: two-tier stone basin, stepped
            // rim, cracked spillways and a carved central fountainhead.
            // Dry by design: no new fluid palette or ticking water.
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
                double d=Math.hypot(x,z);
                if(d>radius+.2)continue;
                put(cx+x,1,cz+z,d>=radius-1?POLISHED_DEEPSLATE:SMOOTH_STONE);
                if(d>=radius-1.1)put(cx+x,2,cz+z,
                    Math.floorMod(x+z,4)==0?CHISELED_POLISHED_BLACKSTONE:DEEPSLATE_BRICKS);
            }
            box(cx-1,2,cz-1,cx+1,5,cz+1,POLISHED_BLACKSTONE_BRICKS);
            for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(x*x+z*z<=6){
                put(cx+x,6,cz+z,CHISELED_TUFF_BRICKS);
                if(Math.abs(x)==2||Math.abs(z)==2)put(cx+x,7,cz+z,DEEPSLATE_BRICK_SLAB);
            }
            put(cx,7,cz,CHISELED_POLISHED_BLACKSTONE);
            put(cx,8,cz,CHISELED_TUFF);
            // Tiered spillways terminate in the dry basin; four
            // sculpted outlets are integrated with the central pedestal.
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                put(cx+d[0]*2,3,cz+d[1]*2,CHISELED_POLISHED_BLACKSTONE);
                put(cx+d[0]*2,4,cz+d[1]*2,DEEPSLATE_BRICK_SLAB);
                put(cx+d[0]*2,2,cz+d[1]*2,POLISHED_DEEPSLATE);
            }
        }
        void square(){
            int q=(int)(r*.68);
            paving(-q,-q,q,q,0);
            int rad=Math.max(3,Math.min(5,q/3)),c=q-rad-1;
            // Keep the avenue clear, with the monumental basin in
            // a deliberately expanded side court instead of blocking it.
            fountain(c,c,rad);
            pedestal(-c,-c,13,true);
            for(int x:new int[]{-q+2,q-2})for(int z:new int[]{-q+2,q-2}){
                if(x>0&&z>0||x<0&&z<0)continue;
                box(x,1,z,x,3,z,POLISHED_BASALT);
                put(x,4,z,SOUL_LANTERN);
            }
            for(int x=-q;x<=q;x++)for(int z:new int[]{-q,q})
                if(Math.abs(x)>3&&Math.abs(x)%5==0)put(x,1,z,CHISELED_TUFF);
            landings.add(p(-3,0,0));landings.add(p(3,0,0));
        }
        void arena(){
            int rx=r-2,rz=Math.max(8,(int)(rx*.76)),height=Math.min(13,s.clearance()-3);
            int inner=Math.max(5,rx-7);
            // Oval arena floor; ascending stone seating ring; gates on
            // both axes. Outer facade is independent of the seating.
            for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++){
                double d=Math.sqrt(x*x/(double)(rx*rx)+z*z/(double)(rz*rz));
                if(d>1.0)continue;
                // Concentric stone bands and four ceremonial approach
                // axes, keeping the open floor legible at player scale.
                boolean medallion=d<.20&&Math.floorMod(x+z,2)==0;
                put(x,0,z,medallion?CHISELED_TUFF_BRICKS:d<.22?POLISHED_BLACKSTONE_BRICKS:
                    d<.48?POLISHED_ANDESITE:d<.56?POLISHED_BLACKSTONE_BRICKS:DEEPSLATE_TILES);
                boolean gate=Math.abs(x)<=2||Math.abs(z)<=2;
                if(!gate&&d>.57&&d<.89){
                    int h=Math.max(1,Math.min(5,(int)Math.floor((d-.55)*15)));
                    for(int y=1;y<=h;y++)put(x,y,z,y==h?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
                if(d>=.88){
                    double angle=Math.atan2(z/(double)rz,x/(double)rx);
                    int phase=Math.floorMod((int)Math.floor((angle+Math.PI)*rx*1.1),8);
                    for(int y=1;y<=height;y++){
                        if(gate&&y<=5)continue;
                        if(y<=height-3&&phase>=2&&phase<=5&&y>=2&&
                            (y<=height-5||phase==3||phase==4))continue;
                        put(x,y,z,y==height||y==height-3?POLISHED_DEEPSLATE:
                            phase<2?DEEPSLATE_BRICKS:POLISHED_BLACKSTONE_BRICKS);
                    }
                    if(phase==0)put(x,height+1,z,DEEPSLATE_BRICK_WALL);
                    if(!gate&&(phase==0||phase==1)){
                        for(int y=1;y<=height;y++)put(x,y,z,y==1||y==height-3||y==height?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE);
                    }
                    // Warm fixtures on supported seating-side piers.
                    if(!gate&&phase==0&&height>=9&&d>=.96){
                        put(x,height-2,z,CHISELED_TUFF_BRICKS);
                    }
                }
            }
            // Access from the ring concourse, not a decorative sealed bowl.
            for(int sign:new int[]{-1,1})for(int t=0;t<=4;t++)for(int w=3;w<=4;w++){
                int x=sign*(inner+t),z=w;
                if(inside(x,z)){
                    // Continuous masonry riser below each tread, not
                    // a floating block stair. The bottom joins the ring.
                    for(int y=1;y<t;y++)put(x,y,z,DEEPSLATE_BRICKS);
                    put(x,t,z,POLISHED_DEEPSLATE);
                    for(int h=1;h<=3;h++)open(x,t+h,z);
                    if(t>=3)seatingTargets.add(p(x,t,z));
                }
            }
            // Add four low ceremonial plinths at the seating edge,
            // leaving the axial gates and central performance area open.
            for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
                int x=sx*Math.max(3,rx/3),z=sz*Math.max(3,rz/3);
                if(inside(x,z)){
                    put(x,1,z,POLISHED_BLACKSTONE_BRICKS);put(x,2,z,CHISELED_TUFF_BRICKS);put(x,3,z,LANTERN);
                }
            }
            landings.add(p(0,0,Math.max(3,rz-3)));
            landings.add(p(0,0,-Math.max(3,rz-3)));
        }
        void hall(int x0,int z0,int x1,int z1,int height,Use program){
            paving(x0,z0,x1,z1,0);
            for(int y=1;y<=height;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                boolean side=x==x0||x==x1,end=z==z0||z==z1;
                if(!side&&!end)continue;
                int along=side?z-z0:x-x0;
                int bay=Math.floorMod(along,6);
                boolean aperture=switch(program){
                    case MARKET -> bay>=1&&bay<=4&&y<=height-3&&(y<=height-5||bay==2||bay==3);
                    case GUARD -> bay==2&&y>=4&&y<=height-3;
                    case ARCHIVE -> (bay==2||bay==3)&&y>=3&&y<=height-3;
                    case CISTERN -> bay==2&&y>=height-5&&y<=height-3;
                    case COUNCIL -> bay>=1&&bay<=4&&y>=3&&y<=height-3&&(y<=height-5||bay==2||bay==3);
                    default -> false;
                };
                if(aperture)continue;
                if(end&&Math.abs(x-(x0+x1)/2)<=1&&y<=4)continue;
                put(x,y,z,y==1||y>=height-1?POLISHED_DEEPSLATE:
                    bay==0?CHISELED_TUFF:DEEPSLATE_BRICKS);
                // Recessed window surrounds and a continuous heavy cornice.
                if(y==height-2||y==height)put(x,y,z,POLISHED_DEEPSLATE);
                else if(bay==0&&y>=2&&y<=height-3)put(x,y,z,POLISHED_BASALT);
            }
            // The profile identifies the institution from outside:
            // low market ridges, deep archive gables, cistern barrel
            // vaults, a crenellated guard hall and tall council pediments.
            int mid=(x0+x1)/2;
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                int roof=roofHeight(x,x0,x1,height,program);
                put(x,roof,z,x==x0||x==x1||x==mid?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                if(x<x1){
                    int next=roofHeight(x+1,x0,x1,height,program);
                    for(int y=Math.min(roof,next);y<roof;y++)put(x,y,z,DEEPSLATE_BRICKS);
                }
                if(x>x0){
                    int previous=roofHeight(x-1,x0,x1,height,program);
                    for(int y=Math.min(roof,previous);y<roof;y++)put(x,y,z,DEEPSLATE_BRICKS);
                }
                if(z==z0||z==z1)for(int y=height+1;y<roof;y++)
                    put(x,y,z,x==mid&&program==Use.COUNCIL?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                if(program==Use.GUARD&&(x==x0||x==x1||z==z0||z==z1)&&Math.floorMod(x+z,3)!=1)
                    put(x,roof+1,z,POLISHED_BLACKSTONE_BRICK_WALL);
                if(program==Use.ARCHIVE&&x==mid&&Math.floorMod(z-z0,5)==0)
                    put(x,roof+1,z,CHISELED_TUFF_BRICKS);
                if(program==Use.COUNCIL&&x==mid&&(z==z0||z==z1))
                    put(x,roof+1,z,CHISELED_POLISHED_BLACKSTONE);
            }
            int cx=(x0+x1)/2;
            furnishWing(x0,z0,x1,z1,height,program);
            landings.add(p(cx,0,(z0+z1)/2));
        }
        int roofHeight(int x,int x0,int x1,int height,Use program){
            int d=Math.min(x-x0,x1-x),half=Math.max(1,(x1-x0)/2);
            return height+1+switch(program){
                case GUARD -> 0;
                case ARCHIVE -> d;
                case CISTERN -> (int)Math.round(half*.55*Math.sqrt(Math.max(0,1-Math.pow((half-d)/(double)half,2))));
                case COUNCIL -> d/2;
                default -> d/2;
            };
        }
        // Interior grammar expressed in local room coordinates, with
        // a real axial nave, carved piers, arch ribs, wall-aligned furniture
        // and a room-specific floor. All additions stay inside the shell.
        void furnishWing(int x0,int z0,int x1,int z1,int h,Use program){
            int cx=(x0+x1)/2,cz=(z0+z1)/2,half=Math.min(cx-x0,x1-cx);
            if(half<3)return;
            int edge=half-1,span=Math.max(2,edge);
            boolean major=h>=12;
            // Each room has a unique inlaid pavement rather than a global
            // repeating grid; the two-block nave is never furnished.
            for(int x=x0+1;x<x1;x++)for(int z=z0+1;z<z1;z++){
                int u=Math.abs(x-cx),v=Math.abs(z-cz);
                Stone m=switch(program){
                    case COUNCIL -> u==0||v==0?POLISHED_ANDESITE:u==1?POLISHED_BLACKSTONE_BRICKS:
                        u==edge||z==z0+1||z==z1-1?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES;
                    case MARKET -> u==1||u==edge?POLISHED_DEEPSLATE:
                        Math.floorMod(z-z0,4)==0?TUFF_BRICKS:DEEPSLATE_BRICKS;
                    case ARCHIVE -> u==1||u==edge?POLISHED_BLACKSTONE_BRICKS:
                        Math.floorMod(z-z0,5)==0?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE;
                    case CISTERN -> u<=1?SMOOTH_STONE:u==edge?POLISHED_BLACKSTONE_BRICKS:POLISHED_ANDESITE;
                    case GUARD -> u==1?POLISHED_DEEPSLATE:Math.floorMod(z-z0,4)==0?CRACKED_DEEPSLATE_BRICKS:DEEPSLATE_BRICKS;
                    default -> DEEPSLATE_TILES;
                };
                put(x,0,z,m);
            }
            // End doors stay open. The support line sits inside the
            // side walls, and arch ribs meet the existing roof.
            for(int z=z0+2;z<=z1-2;z+=5){
                for(int sign:new int[]{-1,1}){
                    int x=cx+sign*span;
                    for(int y=1;y<=h;y++)put(x,y,z,y==1?CHISELED_STONE_BRICKS:
                        y==2||y>=h-2?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    // Repeated illuminated springers, stepped as in the
                    // reference. Lamp rests on a full projecting shelf.
                    int spring=Math.max(4,h/2);
                    if(span>=3){
                        int ix=x-sign;
                        put(ix,spring,z,POLISHED_DEEPSLATE);
                        put(ix,spring+1,z,LANTERN);
                        put(ix,spring+2,z,CHISELED_TUFF_BRICKS);
                        put(ix,spring+3,z,DEEPSLATE_BRICKS);
                    }else{
                        // Narrow wings have a lantern at the pier foot,
                        // out of the doorway and central walking axis.
                        int zz=z+1;
                        put(x,1,zz,POLISHED_BLACKSTONE_BRICKS);put(x,2,zz,LANTERN);
                    }
                }
                for(int u=-span;u<=span;u++){
                    int start=Math.max(4,h-1-(int)Math.round(Math.abs(u)*Math.max(1,h/3)/(double)span));
                    // Fill to the stepped roof so the arch is structural,
                    // not decorative floating blocks.
                    int roof=roofHeight(cx+u,x0,x1,h,program);
                    for(int y=start;y<roof;y++)put(cx+u,y,z,y==start?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
            // Occupied bays between structural piers, designed for the
            // building's purpose; do not obstruct the central nave.
            for(int z=z0+4;z<=z1-2;z+=5)for(int sign:new int[]{-1,1}){
                int x=cx+sign*edge;
                switch(program){
                    case MARKET -> {
                        for(int dz=-1;dz<=1;dz++){put(x,1,z+dz,POLISHED_BLACKSTONE_BRICKS);put(x,2,z+dz,STONE_BRICK_SLAB);}
                        put(x,2,z,CHISELED_TUFF);put(x,3,z,SOUL_LANTERN);
                    }
                    case ARCHIVE -> {
                        for(int dz=-1;dz<=1;dz++)for(int y=1;y<=4;y++)
                            put(x,y,z+dz,y%2==0?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);
                        if(edge>=3){int ix=x-sign;put(ix,1,z,POLISHED_TUFF);put(ix,2,z,STONE_BRICK_SLAB);}
                    }
                    case COUNCIL -> {
                        for(int dz=-1;dz<=1;dz++)put(x,1,z+dz,DEEPSLATE_BRICK_SLAB);
                        put(x,1,z-1,CHISELED_TUFF_BRICKS);put(x,2,z-1,LANTERN);
                    }
                    case CISTERN -> {
                        // Dry masonry reservoir with a continuous rim and
                        // recessed interior, not a row of isolated cauldrons.
                        for(int dz=-1;dz<=1;dz++){
                            put(x,1,z+dz,dz==0?SMOOTH_STONE:POLISHED_BLACKSTONE_BRICKS);
                            if(edge>=3)put(x-sign,1,z+dz,POLISHED_DEEPSLATE);
                        }
                        if(edge>=3){put(x,2,z-1,DEEPSLATE_BRICK_SLAB);put(x,2,z+1,DEEPSLATE_BRICK_SLAB);}
                    }
                    case GUARD -> {
                        if(sign<0){put(x,1,z,POLISHED_BLACKSTONE_BRICKS);put(x,2,z,ANVIL);
                            put(x,1,z+1,STONE_BRICKS);put(x,2,z+1,STONE_BRICK_SLAB);}
                        else {put(x,1,z-1,POLISHED_DEEPSLATE);put(x,2,z-1,CAULDRON);
                            put(x,1,z+1,DEEPSLATE_BRICK_SLAB);}
                    }
                    default -> {}
                }
            }
            // A sculpted presiding seat and dais on one side of the
            // nave. Its audience can still walk through both end doors.
            if(program==Use.COUNCIL&&z1-z0>=8){
                int x=cx+edge,z=z1-2;
                put(x,1,z,POLISHED_BLACKSTONE_BRICKS);
                put(x,2,z,CHISELED_TUFF_BRICKS);put(x,3,z,CHISELED_POLISHED_BLACKSTONE);
                put(x,4,z,CHISELED_TUFF);
            }
            furnishedWings++;
        }
        void halls(){
            int q=(int)(r*.68),h=Math.min(s.clearance()-7,use==Use.COUNCIL?16:use==Use.ARCHIVE?13:use==Use.GUARD?12:9);
            // Parallel urban wings with a public lane down their middle,
            // distinct rooflines and an inner crossing.
            for(int side:new int[]{-1,1}){
                int a=side<0?-q:4,b=side<0?-4:q;
                hall(a,-q,b,-3,h,use);
                hall(a,3,b,q,Math.max(7,h-3),use);
                int cx=(a+b)/2;
                for(int z=-3;z<=3;z++){
                    put(cx,0,z,DEEPSLATE_TILES);
                    for(int y=1;y<=3;y++)open(cx,y,z);
                }
            }
            paving(-q,-2,q,2,0);
        }
        void build(){
            switch(use){
                case FOUNTAIN_SQUARE -> square();
                case ARENA -> arena();
                default -> halls();
            }
            street(use==Use.FOUNTAIN_SQUARE?2:1);
            // The civic emblem is an inlaid, full-cube stone intersection,
            // not a new block or an obstacle.
            put(0,0,0,EMBLEMS[use.ordinal()]);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                put(d[0],0,d[1],CHISELED_STONE_BRICKS);put(2*d[0],0,2*d[1],CHISELED_TUFF);
            }
            if(use==Use.ARENA){
                var reached=Walkability.reachable(blocks,(x,y,z)->CaveSurvey.Material.AIR,p(0,0,0));
                for(var q:seatingTargets)if(reached.contains(q))landings.add(q);
            }
            // Destination checks for every building wing and axial exit.
            for(int a:new int[]{-1,1}){
                landings.add(p(a*r,0,0));landings.add(p(0,0,a*r));
            }
        }
    }
}
