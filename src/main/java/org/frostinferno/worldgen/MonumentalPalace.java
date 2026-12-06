package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Monumental architectural module, independent of Minecraft chunk storage.
 * Dimensions are chosen by a future larger-scale terrain planner, not fixed
 * to one world position. All geometry is stone and all floors are physical.
 * Not yet selected by the normal native kingdom planner.
 */
public final class MonumentalPalace {
    public record Spec(int x,int y,int z,int halfWidth,int halfDepth,int height,long seed) {
        public Spec {
            if(halfWidth<42||halfWidth>112||halfDepth<30||halfDepth>82||height<64||height>208)
                throw new IllegalArgumentException("Invalid monumental palace dimensions");
        }
    }
    public record Design(Map<Pos,Stone> masonry,Pos entrance,List<Pos> landings) {
        public Design {masonry=Map.copyOf(masonry);landings=List.copyOf(landings);}
    }
    private final Spec s;
    private final Map<Pos,Stone> blocks=new HashMap<>();
    private final List<Pos> landings=new ArrayList<>();
    private MonumentalPalace(Spec spec){s=spec;}
    private Pos p(int x,int y,int z){return new Pos(s.x()+x,s.y()+y,s.z()+z);}
    private void set(int x,int y,int z,Stone material){
        if(Math.abs(x)>s.halfWidth()||Math.abs(z)>s.halfDepth()||y<0||y>=s.height())
            throw new IllegalArgumentException("Palace exceeds surveyed envelope");
        blocks.put(p(x,y,z),material);
    }
    private void erase(int x,int y,int z){blocks.remove(p(x,y,z));}
    private void box(int x0,int y0,int z0,int x1,int y1,int z1,Stone material){
        for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y,z,material);
    }
    private void floor(int x,int z,int rx,int rz,int y,Stone material){
        box(x-rx,y,z-rz,x+rx,y,z+rz,material);
    }
    private void hall(int cx,int cz,int rx,int rz,int base,int top,boolean doors){
        boolean grand=s.height()>=136&&rx>=18&&rz>=18;
        int bayWidth=grand?12:9,story=grand?16:8;
        for(int y=base;y<=top;y++){
            int dy=y-base,level=dy%story;
            if(y==base||y==top||level==0){
                floor(cx,cz,rx,rz,y,DEEPSLATE_TILES);continue;
            }
            // Recess alternate interior floors behind a double-height
            // open arcade. The central eight-block stair cadence is unchanged.
            if(grand&&level==8)floor(cx,cz,rx-4,rz-4,y,DEEPSLATE_TILES);
            for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++){
                if(Math.abs(x)!=rx&&Math.abs(z)!=rz)continue;
                boolean corner=Math.abs(x)==rx&&Math.abs(z)==rz;
                int axis=Math.abs(x)==rx?z:x;
                int local=Math.abs(Math.floorMod(axis+bayWidth/2,bayWidth)-bayWidth/2);
                boolean portal=doors&&Math.abs(axis)<=(dy<5?3:dy<7?2:1)&&dy<=7;
                if(portal&&!corner)continue;
                int aperture=grand?(level<=10?4:level<=12?3:level<=13?2:level<=14?1:0):
                    (level>=2&&level<=5?2:level==6?1:-1);
                boolean opening=grand?level>=1&&level<=14&&local<=aperture:aperture>=0&&local<=aperture;
                if(!corner&&opening)continue;
                set(cx+x,y,cz+z,corner||local>=bayWidth/2-1?POLISHED_DEEPSLATE:
                    level==1||level==story-1?STONE_BRICKS:DEEPSLATE_BRICKS);
            }
            // Recessed archways between pairs of projecting structural piers.
            for(int x=-rx;x<=rx;x++){
                int local=Math.abs(Math.floorMod(x+bayWidth/2,bayWidth)-bayWidth/2);
                if(local<bayWidth/2-1||doors&&Math.abs(x)<=4)continue;
                for(int sign:new int[]{-1,1})set(cx+x,y,cz+sign*(rz+1),level==1||level==story-1?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
            for(int z=-rz;z<=rz;z++){
                int local=Math.abs(Math.floorMod(z+bayWidth/2,bayWidth)-bayWidth/2);
                if(local<bayWidth/2-1||doors&&Math.abs(z)<=4)continue;
                for(int sign:new int[]{-1,1})set(cx+sign*(rx+1),y,cz+z,level==1||level==story-1?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
        }
        for(int y=base+story;y<=top;y+=story){
            for(int x=-rx-1;x<=rx+1;x++)for(int sign:new int[]{-1,1})set(cx+x,y,cz+sign*(rz+1),POLISHED_DEEPSLATE);
            for(int z=-rz-1;z<=rz+1;z++)for(int sign:new int[]{-1,1})set(cx+sign*(rx+1),y,cz+z,POLISHED_DEEPSLATE);
        }
    }
    private void roof(int cx,int cz,int rx,int rz,int base,int height,boolean ridgeX){
        for(int dy=0;dy<height;dy++){
            int wx=ridgeX?rx:Math.max(1,rx-dy*rx/height);
            int wz=ridgeX?Math.max(1,rz-dy*rz/height):rz;
            for(int x=-wx;x<=wx;x++)for(int z=-wz;z<=wz;z++)
                if(dy==0||Math.abs(x)==wx||Math.abs(z)==wz||dy==height-1)
                    set(cx+x,base+dy,cz+z,dy==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
        }
    }
    private void tower(int cx,int cz,int r,int top,boolean pointed){
        boolean open=s.height()>=136&&r>=7;
        int storey=open?16:8;
        for(int y=0;y<=top;y++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            int d=x*x+z*z;
            if(d>r*r)continue;
            if(y%storey==0||y==top){set(cx+x,y,cz+z,DEEPSLATE_TILES);continue;}
            if(d<(r-1)*(r-1))continue;
            int level=y%storey;
            if(open){
                double a=Math.atan2(z,x);
                double bay=Math.abs(Math.IEEEremainder(a,Math.PI/4))/(Math.PI/8);
                double aperture=level<=11?.70:level<=13?.43:.15;
                if(level<=14&&bay<aperture)continue;
                set(cx+x,y,cz+z,bay>.72?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }else{
                if((Math.abs(x)<=1||Math.abs(z)<=1)&&level>=2&&level<=5)continue;
                set(cx+x,y,cz+z,level==1||Math.abs(x)==Math.abs(z)?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }
        }
        if(open)for(int y=16;y<=top;y+=16)for(int x=-r-1;x<=r+1;x++)for(int z=-r-1;z<=r+1;z++)
            if(x*x+z*z<= (r+1)*(r+1)&&x*x+z*z>=r*r)set(cx+x,y,cz+z,STONE_BRICKS);
        int h=Math.min(pointed?r*2:r+4,s.height()-top-(open?8:1));
        for(int y=1;y<=h;y++){
            double t=(double)y/h;
            int rr=pointed?(int)Math.round(r*(1-t)):(int)Math.round(r*Math.sqrt(1-t*t));
            for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                int d=x*x+z*z;
                if(d<=rr*rr&&(rr<=2||d>=(rr-2)*(rr-2)||y==h))
                    set(cx+x,top+y,cz+z,x==0||z==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
            }
        }
        if(open&&h>=5&&top+h+6<s.height()){
            int cap=top+h;
            floor(cx,cz,2,2,cap,STONE_BRICKS);
            for(int y=1;y<=4;y++)for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                set(cx+x,cap+y,cz+z,POLISHED_DEEPSLATE);
            floor(cx,cz,2,2,cap+5,DEEPSLATE_TILES);
            set(cx,cap+6,cz,CHISELED_STONE_BRICKS);
        }
    }
    /** Octagonal sanctuary, with a different footprint and silhouette
     * from the rectangular lower halls. Floors stay on the eight-block
     * royal stair datum, but alternate floors recede from the tall arches. */
    private void sanctuary(int base,int top,int rx,int rz,int variant){
        for(int y=base;y<=top;y++){
            int dy=y-base,level=dy%16;
            // Each successive section recedes into a taller central volume.
            int step=(dy/32)*2;
            int a=rx-step,b=rz-step;
            if(y==top||level==0||level==8){
                int setback=level==8&&y!=top?4:0;
                for(int x=-a+setback;x<=a-setback;x++)for(int z=-b+setback;z<=b-setback;z++)
                    if(Math.abs(x)+Math.abs(z)<=a+b-9-setback*2)
                        set(x,y,z,DEEPSLATE_TILES);
                if(y==top)continue;
                if(level==0)continue;
            }
            int chamfer=a+b-9;
            for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++){
                if(Math.abs(x)+Math.abs(z)>chamfer)continue;
                boolean diagonal=Math.abs(x)+Math.abs(z)==chamfer;
                boolean edge=diagonal||Math.abs(x)==a||Math.abs(z)==b;
                if(!edge)continue;
                int axis=diagonal?Math.abs(x)-Math.abs(z):Math.abs(x)==a?z:x;
                int bay=Math.abs(Math.floorMod(axis+7,14)-7);
                int opening=level<=10?5:level<=12?4:level<=13?3:level<=14?1:0;
                if(level<=14&&bay<=opening)continue;
                set(x,y,z,bay>=6?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }
            if(level==15)for(int x=-a-1;x<=a+1;x++)for(int z=-b-1;z<=b+1;z++)
                if(Math.abs(x)+Math.abs(z)<=chamfer+1&&
                    (Math.abs(x)==a+1||Math.abs(z)==b+1||Math.abs(x)+Math.abs(z)==chamfer+1))
                    set(x,y,z,STONE_BRICKS);
        }
    }
    /** High curved masonry dome instead of a broad square roof slab.
     * Variant changes both dome proportions and the small crowning lantern. */
    private void sanctuaryDome(int base,int r,int variant){
        int height=s.height()-base-9;
        if(height<8)return;
        for(int y=1;y<=height;y++){
            double t=y/(double)height;
            int rad=(int)Math.round(r*(variant==1?Math.pow(1-t,.63):Math.sqrt(Math.max(0,1-t*t))));
            for(int x=-rad;x<=rad;x++)for(int z=-rad;z<=rad;z++){
                int dd=x*x+z*z;
                if(dd<=rad*rad&&(dd>=Math.max(0,rad-2)*Math.max(0,rad-2)||y==height))
                    set(x,base+y,z,x==0||z==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
            }
        }
        int cap=base+height;
        floor(0,0,2,2,cap,STONE_BRICKS);
        for(int y=1;y<=5;y++)for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})
            set(x,cap+y,z,POLISHED_DEEPSLATE);
        floor(0,0,2,2,cap+6,DEEPSLATE_TILES);
        set(0,cap+7,0,CHISELED_STONE_BRICKS);
    }
    // A ceremonial screen of paired domed towers and a two-storey
    // colonnade, in front of (rather than buried inside) the royal core.
    private void frontGallery(int left,int right,int z,int mainZ,int variant){
        int lo=left+5,hi=right-5,top=variant==1?30:28;
        for(int x=lo;x<=hi;x++){
            int bay=Math.abs(Math.floorMod(x+6,12)-6);
            for(int dz=-2;dz<=2;dz++){
                set(x,16,z+dz,DEEPSLATE_TILES);
                set(x,top,z+dz,DEEPSLATE_TILES);
            }
            for(int side:new int[]{-1,1})for(int y=1;y<top;y++){
                if(y==16)continue;
                int level=y<16?y:y-16,span=y<16?16:top-16;
                int opening=level<=span-5?4:level<=span-3?3:level<=span-2?2:0;
                if(bay<=opening&&level<span-1)continue;
                // Keep all low axial routes and both portico stairways clear.
                if(y<=12&&(Math.abs(x)<=3||Math.abs(Math.abs(x)-12)<=3))continue;
                set(x,y,z+side*2,bay>=5?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }
            if(bay>=5)set(x,top+1,z,CHISELED_STONE_BRICKS);
        }
        // Public elevated approach from the royal interior. Its floor is
        // the existing sixteen-block hall storey, not a floating walkway.
        for(int x=-2;x<=2;x++)for(int v=mainZ-2;v<=z;v++){
            set(x,16,v,DEEPSLATE_TILES);
            for(int y=17;y<=20;y++)erase(x,y,v);
        }
        landings.add(p(0,16,z));
    }
    private void arcade(int x0,int x1,int z,int height){
        for(int x=x0;x<=x1;x++){
            int bay=Math.floorMod(x-x0,9);
            for(int y=1;y<=height;y++){
                boolean opening=bay>=2&&bay<=7&&y<=height-3
                    &&(y<height-4||bay>=3&&bay<=6);
                if(!opening)set(x,y,z,bay==0||bay==1?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                if((bay==0||bay==1)&&y<=height-2)set(x,y,z+1,POLISHED_DEEPSLATE);
            }
            set(x,height+1,z,STONE_BRICKS);
            set(x,height+1,z+1,STONE_BRICKS);
        }
    }
    /** Interior switchback stairs with two clear blocks plus step headroom. */
    private void stairs(int top){
        for(int base=0;base<top;base+=8){
            int dir=(base/8)%2==0?1:-1;
            int z=dir>0?-6:-2;
            for(int k=0;k<=8;k++)for(int dz=0;dz<2;dz++){
                int x=dir*(k-4),y=base+k;
                set(x,y,z+dz,POLISHED_DEEPSLATE);
                for(int dy=1;dy<=3;dy++)erase(x,y+dy,z+dz);
            }
            int end=dir*4,y=base+8;
            for(int zz=-6;zz<=-1;zz++){
                set(end,y,zz,DEEPSLATE_TILES);
                for(int dy=1;dy<=3;dy++)erase(end,y+dy,zz);
            }
            landings.add(p(end,y,-4));
        }
    }
    /** Double royal staircases leading to a raised ceremonial portico;
     * keep the original central ground entrance entirely open. */
    private void royalPortico(int mainX,int mainZ,int d){
        int end=d-14;
        if(end<=mainZ+1)return;
        for(int side:new int[]{-1,1}){
            int center=side*Math.min(12,mainX-4);
            for(int t=0;t<=8;t++)for(int x=center-2;x<=center+2;x++){
                int z=d-6-t;
                box(x,0,z,x,t,z,POLISHED_DEEPSLATE);
                for(int h=1;h<=3;h++)erase(x,t+h,z);
            }
            for(int z=mainZ;z<=end;z++)for(int x=center-2;x<=center+2;x++){
                box(x,0,z,x,8,z,DEEPSLATE_BRICKS);
                for(int h=1;h<=3;h++)erase(x,8+h,z);
                set(x,8,z,DEEPSLATE_TILES);
            }
            // The double-height facade now has a recessed mezzanine.
            // Carry the portico floor through that setback with clear headroom.
            for(int z=mainZ-5;z<=mainZ;z++)for(int x=center-2;x<=center+2;x++){
                set(x,8,z,DEEPSLATE_TILES);
                for(int y=9;y<=12;y++)erase(x,y,z);
            }
            landings.add(p(center,8,mainZ-1));
        }
    }
    /** Sentinel sculpture on the royal forecourt. Two separated legs, a
     * stepped cloak, angular helmet, shield and tall staff are built as
     * actual stone geometry. The ceremonial street stays open between them. */
    private void guardian(int cx,int cz,int side){
        if(Math.abs(cx)+4>s.halfWidth()||Math.abs(cz)+3>s.halfDepth()||s.height()<22)return;
        for(int x=-4;x<=4;x++)for(int z=-3;z<=3;z++){
            if(!blocks.containsKey(p(cx+x,0,cz+z)))return;
            for(int y=1;y<=18;y++)if(blocks.containsKey(p(cx+x,y,cz+z)))return;
        }
        box(cx-3,1,cz-2,cx+3,1,cz+2,POLISHED_DEEPSLATE);
        box(cx-2,2,cz-2,cx+2,2,cz+2,CHISELED_STONE_BRICKS);
        for(int leg:new int[]{-1,1}){
            box(cx+leg*2-(leg==1?1:0),3,cz-1,cx+leg*2+(leg==-1?1:0),7,cz+1,DEEPSLATE_BRICKS);
            box(cx+leg*2-(leg==1?1:0),3,cz,cx+leg*2+(leg==-1?1:0),4,cz+2,POLISHED_DEEPSLATE);
        }
        box(cx-2,8,cz-1,cx+2,9,cz+1,DEEPSLATE_TILES);
        box(cx-2,10,cz-1,cx+2,13,cz+1,DEEPSLATE_BRICKS);
        box(cx-3,12,cz-1,cx+3,13,cz, POLISHED_DEEPSLATE);
        // Tapered stone cloak trails behind the shoulders.
        for(int y=6;y<=12;y++){
            int half=y<9?3:2;
            for(int x=-half;x<=half;x++)set(cx+x,y,cz-2,y==6?DEEPSLATE_TILES:DEEPSLATE_BRICKS);
        }
        box(cx-1,14,cz-1,cx+1,16,cz+1,POLISHED_DEEPSLATE);
        box(cx-1,17,cz-1,cx+1,17,cz+1,DEEPSLATE_TILES);
        set(cx,18,cz,CHISELED_STONE_BRICKS);
        set(cx,15,cz+2,CHISELED_STONE_BRICKS);
        // Asymmetrical shield and ceremonial staff.
        int shield=cx-side*3,staff=cx+side*4;
        for(int y=8;y<=12;y++)for(int z=0;z<=2;z++)
            if(y!=8||z==1)set(shield,y,cz+z,y==10&&z==1?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);
        box(cx+side*3,10,cz,cx+side*3,12,cz+1,DEEPSLATE_BRICKS);
        set(cx+side*3,11,cz+2,POLISHED_DEEPSLATE);
        for(int y=1;y<=17;y++)set(staff,y,cz+1,POLISHED_DEEPSLATE);
        set(staff,18,cz+1,CHISELED_STONE_BRICKS);
        set(staff-side,17,cz+1,CHISELED_STONE_BRICKS);
    }
    private Design build(){
        int w=s.halfWidth(),d=s.halfDepth(),h=s.height();
        int mainX=w*43/100,mainZ=d*59/100;
        boolean authentic=w>=80&&d>=54&&h>=136;
        int hall=(h*30/100)/8*8,mid=(h*52/100)/8*8,upper=authentic?(h-V6RoyalCrown.HEIGHT)/8*8:(h*75/100)/8*8;
        int coreX=authentic?Math.max(34,w*34/100):w*27/100;
        int coreZ=authentic?Math.max(29,d*43/100):d*35/100;
        // Chamfered royal terrace, broad enough for the processional forecourt.
        for(int x=-w;x<=w;x++)for(int z=-d;z<=d;z++){
            if(Math.abs(x)+Math.abs(z)>w+d-Math.min(w,d)/5)continue;
            set(x,0,z,Math.abs(x)%11==0||Math.abs(z)%11==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
        }
        hall(0,0,mainX,mainZ,0,hall,true);
        int wingX=w*65/100,wingR=w*23/100,wingD=d*48/100;
        int wingHeight=Math.max(16,hall-8);
        int variant=(int)Math.floorMod(s.seed(),3);
        int normalR=Math.max(5,Math.min(w/10,d/5));
        int foregroundR=authentic?Math.min(d/4,Math.max(normalR+3,w/7)):normalR;
        int frontZ=authentic?Math.min(mainZ+7,d-10-foregroundR):mainZ;
        int frontX=authentic?mainX+foregroundR/2+(variant-1)*3:mainX-3;
        for(int side:new int[]{-1,1}){
            int wz=authentic?(variant==1?side*d/9:variant==2?-d/6:-d/12):-d/12;
            int wh=wingHeight+(authentic&&variant==2&&side>0?8:0);
            hall(side*wingX,wz,wingR,wingD,0,wh,true);
            roof(side*wingX,wz,wingR+1,wingD+1,wh+1,Math.min(15,Math.max(6,h/9)),variant!=1||side<0);
            int towerR=Math.max(5,Math.min(w/10,d/5));
            int frontR=foregroundR;
            int towerH=Math.min(upper-8,mid+(side==1?(int)Math.floorMod(s.seed(),3)*2:4));
            tower(side*(mainX-3),-mainZ+3,towerR,towerH,true);
            int frontTop=authentic?Math.min(upper-12,hall+16+(variant==2&&side>0?16:0)):Math.max(16,hall-6);
            tower(side*frontX,authentic?frontZ:mainZ-2,frontR,frontTop,false);
            arcade(side<0?-w+6:mainX+2,side<0?-mainX-2:w-6,d*76/100,Math.max(8,hall/3));
        }
        // The tall authentic V6 columns replace the repetitive small-story
        // boxes near the crown. Large royal complexes use two colonnaded tiers.
        int tiers=authentic?(h>=184?2:1):0;
        int sourceBase=upper-tiers*V6UpperKeep.HEIGHT;
        if(authentic)mid=Math.min(mid,sourceBase);
        hall(0,0,coreX,coreZ,hall,mid,false);
        if(authentic){
            if(mid<sourceBase)hall(0,0,Math.max(32,coreX-3),Math.max(31,coreZ-3),mid,sourceBase,false);
            // Keep the authentic imported modules available for the wider
            // city, but no longer stack two identical square keeps on top
            // of every royal complex. The sanctuary footprint and dome
            // are generated together for each seed.
            int sx=Math.min(coreX,variant==1?27:33),sz=Math.min(coreZ,variant==2?25:30);
            sanctuary(sourceBase,upper,sx,sz,variant);
            int steps=((upper-sourceBase)/32)*2;
            int domeR=Math.max(12,Math.min(sx,sz)-steps-1);
            sanctuaryDome(upper,domeR,variant);
        }else{
            hall(0,0,Math.max(9,coreX-5),Math.max(9,coreZ-4),mid,upper,false);
            int crownRadius=Math.max(5,Math.min(coreX-7,coreZ-5));
            // Crown sits above the top terrace; construct a tapered hollow roof.
            int crownTop=Math.min(h-1,upper+Math.max(8,h/7));
            int roofHeight=crownTop-upper;
            for(int y=1;y<=roofHeight;y++){
                int radius=Math.max(1,crownRadius-y*crownRadius/roofHeight);
                for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
                    if(Math.max(Math.abs(x),Math.abs(z))==radius||y==roofHeight)
                        set(x,upper+y,z,DEEPSLATE_TILES);
            }
            for(int y=crownTop+1;y<h;y++)set(0,y,0,CHISELED_STONE_BRICKS);
        }
        // Keep the ground axial streets open through intersecting volumes.
        for(int x=-w+4;x<=w-4;x++)for(int z=-2;z<=2;z++)for(int y=1;y<=5;y++)erase(x,y,z);
        for(int z=-d+3;z<=d-3;z++)for(int x=-2;x<=2;x++)for(int y=1;y<=5;y++)erase(x,y,z);
        if(authentic)frontGallery(-frontX,frontX,frontZ,mainZ,variant);
        royalPortico(mainX,mainZ,d);
        if(w>=80&&d>=54&&h>=136){
            guardian(-w*38/100,d-6,-1);
            guardian(w*38/100,d-6,1);
        }
        stairs(upper);
        landings.add(p(wingX,0,0));landings.add(p(-wingX,0,0));landings.add(p(0,0,-d+3));
        // Explicit palace room plan: private ritual, royal audience,
        // archives and workshop chambers, never roof ornaments.
        if(authentic){
            var original=new HashMap<>(blocks);
            int roomX=mainX*55/100,roomZ=mainZ*57/100;
            int furnished=0;
            if(AncientInteriors.furnish(blocks,p(-roomX,0,-roomZ),9,AncientInteriors.Program.THRONE,true))furnished++;
            if(AncientInteriors.furnish(blocks,p(roomX,0,-roomZ),9,AncientInteriors.Program.SHRINE,true))furnished++;
            if(AncientInteriors.furnish(blocks,p(-roomX,0,roomZ),9,AncientInteriors.Program.ARCHIVE,false))furnished++;
            if(AncientInteriors.furnish(blocks,p(roomX,0,roomZ),9,AncientInteriors.Program.FORGE,true))furnished++;
            var empty=(CaveSurvey.Terrain)(x,y,z)->CaveSurvey.Material.AIR;
            var reached=Walkability.reachable(blocks,empty,p(0,0,d-3));
            if(!reached.containsAll(landings)){blocks.clear();blocks.putAll(original);}
            else if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                System.out.println("FROST_ROYAL_INTERIORS rooms="+furnished);
            // The entrance procession passes through a real ribbed stone
            // gallery with carved shafts and restrained warm light.
            var furnishedPlan=new HashMap<>(blocks);
            int bays=VaultedHall.furnish(blocks,p(0,0,mainZ/2),0,1,11,8,8,true);
            if(!Walkability.reachable(blocks,empty,p(0,0,d-3)).containsAll(landings)){
                blocks.clear();blocks.putAll(furnishedPlan);
            }else if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                System.out.println("FROST_ROYAL_VAULTS bays="+bays);
        }
        // Keep the architecture and processional streets, not a solid
        // rectangular platform beneath the entire mountain summit.
        // Preserve the courtyard axes, statue courts and a narrow apron
        // around every occupied building column.
        if(authentic){
            var original=new HashMap<>(blocks);
            boolean[][] occupied=new boolean[2*w+1][2*d+1];
            for(var q:blocks.keySet())if(q.y()>s.y())
                occupied[q.x()-s.x()+w][q.z()-s.z()+d]=true;
            int[][] integral=new int[2*w+2][2*d+2];
            for(int x=0;x<=2*w;x++)for(int z=0;z<=2*d;z++)
                integral[x+1][z+1]=(occupied[x][z]?1:0)+integral[x][z+1]+integral[x+1][z]-integral[x][z];
            for(int x=-w;x<=w;x++)for(int z=-d;z<=d;z++){
                if(Math.abs(x)<=5||Math.abs(z)<=5)continue;
                // Royal forecourt and paired guardian approaches.
                if(z>=d-14&&Math.abs(x)<=w*45/100)continue;
                int apron=3;
                int a=Math.max(0,x+w-apron),b=Math.min(2*w+1,x+w+apron+1);
                int c=Math.max(0,z+d-apron),e=Math.min(2*d+1,z+d+apron+1);
                if(integral[b][e]-integral[a][e]-integral[b][c]+integral[a][c]==0)
                    erase(x,0,z);
            }
            var empty=(CaveSurvey.Terrain)(x,y,z)->CaveSurvey.Material.AIR;
            var reached=Walkability.reachable(blocks,empty,p(0,0,d-3));
            if(!reached.containsAll(landings)||!reached.containsAll(List.of(p(-w+4,0,0),p(w-4,0,0)))){
                blocks.clear();blocks.putAll(original);
            }
        }
        return new Design(blocks,p(0,0,d-3),landings);
    }
    public static Design generate(Spec spec){return new MonumentalPalace(spec).build();}
    /** Exact terrain fit: never write into host rock or unknown terrain. Every
     * platform column is supported by natural rock or a stone foundation of
     * bounded depth. Preserve all audited walking space as reserved air. */
    public static Optional<CityBlueprint.Piece> fit(Spec spec,CaveSurvey.Terrain terrain,int maxFoundation) {
        if(maxFoundation<0||maxFoundation>32)throw new IllegalArgumentException("Foundation depth");
        var design=generate(spec);
        var masonry=new HashMap<>(design.masonry());
        var anchors=new HashSet<Pos>();
        for(var p:design.masonry().keySet()) {
            if(terrain.at(p.x(),p.y(),p.z())!=CaveSurvey.Material.AIR)return Optional.empty();
            if(p.y()!=spec.y())continue;
            boolean anchored=false;
            for(int d=1;d<=maxFoundation+1;d++) {
                var q=new Pos(p.x(),p.y()-d,p.z());
                var material=terrain.at(q.x(),q.y(),q.z());
                if(material==CaveSurvey.Material.ROCK){anchors.add(q);anchored=true;break;}
                if(material!=CaveSurvey.Material.AIR||d>maxFoundation)return Optional.empty();
                masonry.put(q,COBBLED_DEEPSLATE);
            }
            if(!anchored)return Optional.empty();
        }
        var reachable=Walkability.reachable(masonry,terrain,design.entrance());
        if(!reachable.containsAll(design.landings()))return Optional.empty();
        var clear=new HashSet<Pos>();
        for(var p:reachable)for(int dy=1;dy<=2;dy++)clear.add(new Pos(p.x(),p.y()+dy,p.z()));
        return Optional.of(new CityBlueprint.Piece(masonry,clear,anchors));
    }
}
