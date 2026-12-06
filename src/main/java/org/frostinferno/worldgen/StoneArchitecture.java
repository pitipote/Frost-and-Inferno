package org.frostinferno.worldgen;

import java.util.*;

/** Experimental stone-only architectural geometry, in world coordinates.
 * Generates a blueprint without mutating Minecraft. No terrain clearance is implied.
 */
public final class StoneArchitecture {
    public enum Stone { DEEPSLATE_BRICKS, DEEPSLATE_TILES, POLISHED_DEEPSLATE, STONE_BRICKS, CHISELED_STONE_BRICKS, COBBLED_DEEPSLATE }
    public record Pos(int x,int y,int z) {}
    public record Blueprint(Map<Pos,Stone> blocks) {
        public Blueprint { blocks=Map.copyOf(blocks); }
    }
    private final Map<Pos,Stone> blocks=new HashMap<>();
    private final CityPlanner.Site site;
    private final int budget;
    private StoneArchitecture(CityPlanner.Site site) {
        this.site=site;
        if(site.radius()<7||site.radius()>48||site.clearance()<12||site.clearance()>100)
            throw new IllegalArgumentException("Unsupported site dimensions");
        budget=site.clearance()-1;
    }
    private void set(int x,int y,int z,Stone material) {
        if((long)x*x+(long)z*z>(long)site.radius()*site.radius()||y<0||y>=budget)
            throw new IllegalArgumentException("Architecture exceeds survey envelope");
        blocks.put(new Pos(site.x()+x,site.y()+y,site.z()+z),material);
    }
    private void box(int x0,int y0,int z0,int x1,int y1,int z1,Stone material) {
        for(int y=y0;y<=y1;y++) for(int x=x0;x<=x1;x++) for(int z=z0;z<=z1;z++)
            set(x,y,z,material);
    }
    private void shell(int cx,int cz,int rx,int rz,int base,int height,boolean entrances) {
        box(cx-rx,base,cz-rz,cx+rx,base,cz+rz,Stone.DEEPSLATE_TILES);
        for(int y=1;y<height;y++) {
            for(int x=-rx;x<=rx;x++) for(int z=-rz;z<=rz;z++) {
                boolean edge=Math.abs(x)==rx||Math.abs(z)==rz;
                if(!edge) continue;
                boolean corner=Math.abs(x)==rx&&Math.abs(z)==rz;
                int axis=Math.abs(x)==rx?z:x;
                boolean door=entrances&&Math.abs(axis)<=(y==4?0:1)&&y<=4;
                int bay=Math.floorMod(axis,6);
                int story=y%7;
                boolean slit=!corner&&(bay==2||bay==3)&&story>=2&&story<=5
                    &&(story!=5||bay==2);
                if(door||slit) continue;
                Stone m=corner||Math.abs(axis)%5==0?Stone.POLISHED_DEEPSLATE:
                    y%7==0||y%7==6?Stone.STONE_BRICKS:y%7==1?Stone.DEEPSLATE_TILES:Stone.DEEPSLATE_BRICKS;
                set(cx+x,base+y,cz+z,m);
            }
        }
        box(cx-rx,base+height,cz-rz,cx+rx,base+height,cz+rz,Stone.DEEPSLATE_TILES);
        facadeTrim(cx,cz,rx,rz,base,height);
        for(int x=-rx;x<=rx;x++) for(int z=-rz;z<=rz;z++) {
            if(Math.abs(x)!=rx&&Math.abs(z)!=rz) continue;
            if((x+z)%2==0) set(cx+x,base+height+1,cz+z,Stone.CHISELED_STONE_BRICKS);
        }
    }
    private boolean fitsBox(int cx,int cz,int rx,int rz) {
        long x=Math.abs((long)cx)+rx,z=Math.abs((long)cz)+rz;
        return x*x+z*z<=(long)site.radius()*site.radius();
    }
    private void facadeTrim(int cx,int cz,int rx,int rz,int base,int height) {
        if(!fitsBox(cx,cz,rx+1,rz+1))return;
        for(int y=0;y<height;y++) {
            for(int x=-rx;x<=rx;x++) {
                if(Math.abs(x)>2&&(Math.abs(x)==rx||Math.floorMod(x,6)==0)) {
                    set(cx+x,base+y,cz-rz-1,y%7==0?Stone.STONE_BRICKS:Stone.POLISHED_DEEPSLATE);
                    set(cx+x,base+y,cz+rz+1,y%7==0?Stone.STONE_BRICKS:Stone.POLISHED_DEEPSLATE);
                }
            }
            for(int z=-rz;z<=rz;z++) {
                if(Math.abs(z)>2&&(Math.abs(z)==rz||Math.floorMod(z,6)==0)) {
                    set(cx-rx-1,base+y,cz+z,y%7==0?Stone.STONE_BRICKS:Stone.POLISHED_DEEPSLATE);
                    set(cx+rx+1,base+y,cz+z,y%7==0?Stone.STONE_BRICKS:Stone.POLISHED_DEEPSLATE);
                }
            }
            if(y%7==0||y==height-1) {
                for(int x=-rx-1;x<=rx+1;x++) {
                    set(cx+x,base+y,cz-rz-1,Stone.STONE_BRICKS);
                    set(cx+x,base+y,cz+rz+1,Stone.STONE_BRICKS);
                }
                for(int z=-rz;z<=rz;z++) {
                    set(cx-rx-1,base+y,cz+z,Stone.STONE_BRICKS);
                    set(cx+rx+1,base+y,cz+z,Stone.STONE_BRICKS);
                }
            }
        }
    }
    private void disk(int cx,int cz,int y,int radius,Stone stone) {
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
            if(x*x+z*z<=radius*radius)set(cx+x,y,cz+z,stone);
    }
    private void dome(int cx,int cz,int base,int radius,int height) {
        for(int y=0;y<height;y++) {
            double t=(double)y/Math.max(1,height);
            int r=Math.max(0,(int)Math.round(radius*Math.sqrt(Math.max(0,1-t*t))));
            if(y==height-1)r=0;
            // Roof ribs in contrasting polished stone, with a solid weatherproof cap.
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
                if(x*x+z*z<=r*r)set(cx+x,base+y,cz+z,
                    x==0||z==0?Stone.POLISHED_DEEPSLATE:Stone.DEEPSLATE_TILES);
        }
    }
    private void roundTower(int cx,int cz,int base,int radius,int height,boolean open) {
        disk(cx,cz,base,radius,Stone.DEEPSLATE_TILES);
        for(int y=1;y<height;y++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++) {
            int d=x*x+z*z;
            if(d>radius*radius||d<(radius-1)*(radius-1))continue;
            boolean axial=Math.abs(x)<=1||Math.abs(z)<=1;
            if(open&&axial&&y<=height-3)continue;
            if(!open&&axial&&(y<=3||y%7>=2&&y%7<=5))continue;
            set(cx+x,base+y,cz+z,(x==0||z==0||y%7==0)?Stone.POLISHED_DEEPSLATE:Stone.DEEPSLATE_BRICKS);
        }
        disk(cx,cz,base+height,radius,Stone.STONE_BRICKS);
    }
    private void spire(int cx,int cz,int base,int r,int height) {
        for(int y=0;y<height;y++) {
            int w=Math.max(0,r-(int)((long)y*(r+1)/height));
            box(cx-w,base+y,cz-w,cx+w,base+y,cz+w,
                y%3==0?Stone.POLISHED_DEEPSLATE:Stone.DEEPSLATE_TILES);
        }
    }
    private void roof(int cx,int cz,int base,int rx,int rz,int height,boolean alongX) {
        for(int y=0;y<height;y++) {
            int wx=alongX?rx:Math.max(0,rx-(int)((long)y*(rx+1)/height));
            int wz=alongX?Math.max(0,rz-(int)((long)y*(rz+1)/height)):rz;
            box(cx-wx,base+y,cz-wz,cx+wx,base+y,cz+wz,
                y==0?Stone.STONE_BRICKS:Stone.DEEPSLATE_TILES);
        }
    }
    private void hipRoof(int cx,int cz,int base,int rx,int rz,int height) {
        for(int y=0;y<height;y++) {
            int wx=Math.max(0,rx-(int)((long)y*(rx+1)/height));
            int wz=Math.max(0,rz-(int)((long)y*(rz+1)/height));
            box(cx-wx,base+y,cz-wz,cx+wx,base+y,cz+wz,
                y==0?Stone.STONE_BRICKS:Stone.DEEPSLATE_TILES);
        }
    }
    private void residentialRoof(int cx,int cz,int base,int radius,int height,int variant) {
        int h=Math.min(height,budget-base);
        if(h<=0)return;
        switch(Math.floorMod(variant,3)) {
            case 0->roof(cx,cz,base,radius,radius,h,true);
            case 1->hipRoof(cx,cz,base,radius,radius,h);
            default->{
                box(cx-radius,base,cz-radius,cx+radius,base,cz+radius,Stone.STONE_BRICKS);
                if(h>=2)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
                    if((Math.abs(x)==radius||Math.abs(z)==radius)&&((x+z)&1)==0)
                        set(cx+x,base+1,cz+z,Stone.CHISELED_STONE_BRICKS);
            }
        }
    }
    private void palaceInterior(int r,int height) {
        // Central aisle remains unobstructed; paired piers and side galleries frame it.
        for(int side:new int[]{-1,1}) {
            for(int z=-r+3;z<=r-3;z+=5) {
                if(Math.abs(z)<=2)continue;
                int x=side*5;
                box(x,1,z,x,height-1,z,Stone.POLISHED_DEEPSLATE);
                box(x-1,1,z-1,x+1,1,z+1,Stone.STONE_BRICKS);
                box(x-1,height-1,z-1,x+1,height-1,z+1,Stone.STONE_BRICKS);
            }
            int x0=side<0?-r+1:r-4,x1=side<0?-r+4:r-1;
            for(int y:new int[]{8,16})if(y+4<height) {
                box(x0,y,-r+1,x1,y,r-1,Stone.DEEPSLATE_TILES);
                int edge=side<0?x1:x0;
                for(int z=-r+1;z<=r-1;z++)if(z%2==0)set(edge,y+1,z,Stone.CHISELED_STONE_BRICKS);
                // One-block full masonry stair; leave a three-block stairwell overhead.
                int stairX=side<0?x0:x1-1;
                int from=y-8,z0=y==8?-r+2:r-2,dir=y==8?1:-1;
                for(int k=0;k<8;k++)for(int x=stairX;x<=stairX+1;x++) {
                    int z=z0+dir*k;
                    set(x,from+k+1,z,Stone.POLISHED_DEEPSLATE);
                    for(int dy=1;dy<=3;dy++)blocks.remove(new Pos(site.x()+x,site.y()+from+k+1+dy,site.z()+z));
                }
            }
        }
        // Inlaid axial floor pattern, with no non-stone material.
        for(int t=-r+1;t<r;t++)if(t%3==0) {
            set(0,0,t,Stone.CHISELED_STONE_BRICKS);set(t,0,0,Stone.CHISELED_STONE_BRICKS);
        }
    }
    private void gallery(int cx,int cz,int rx,int rz,int base,int height) {
        box(cx-rx,base,cz-rz,cx+rx,base,cz+rz,Stone.STONE_BRICKS);
        for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++) {
            if(Math.abs(x)!=rx&&Math.abs(z)!=rz)continue;
            int k=Math.abs(x)==rx?z:x;
            if(k%4==0||Math.abs(x)==rx&&Math.abs(z)==rz) {
                for(int y=1;y<height;y++)set(cx+x,base+y,cz+z,Stone.POLISHED_DEEPSLATE);
            } else if(k%2==0) {
                set(cx+x,base+height-1,cz+z,Stone.DEEPSLATE_BRICKS);
            }
            set(cx+x,base+height,cz+z,Stone.STONE_BRICKS);
        }
        box(cx-rx,base+height+1,cz-rz,cx+rx,base+height+1,cz+rz,Stone.DEEPSLATE_TILES);
    }
    /** Reduced royal keep for constrained natural platforms, never a fixed city copy. */
    private void compactPalace(long seed) {
        if(site.radius()<12||budget<21)throw new IllegalArgumentException("Compact palace needs radius 12 and clearance 22");
        int r=Math.min(9,Math.max(5,site.radius()/2-1));
        int h=Math.min(17,budget-12);
        shell(0,0,r,r,0,h,true);
        for(int side:new int[]{-1,1}) {
            if(site.radius()>=18&&site.clearance()>=32&&fitsBox(side*(r+2),0,2,4)) {
                shell(side*(r+2),0,2,4,0,Math.min(8,h-3),true);
                hipRoof(side*(r+2),0,Math.min(8,h-3)+2,2,3,3);
            }
            if(site.radius()>=16&&site.clearance()>=30&&fitsBox(0,side*(r+3),5,2))gallery(0,side*(r+3),5,2,0,5);
            for(int z:new int[]{-4,4})box(side*4,1,z,side*4,h-1,z,Stone.POLISHED_DEEPSLATE);
        }
        int keep=Math.min(7,budget-h-6);
        int keepRadius=site.radius()<16?3:4;
        shell(0,0,keepRadius,keepRadius,h+1,keep,false);
        int top=h+keep+3;
        spire(0,0,top,3,Math.min(5,budget-top));
        int offset=r-1;
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}) {
            int height=3+(int)((seed>>>((sx+1)*8+(sz+1)*2))&1);
            roundTower(sx*offset,sz*offset,h+1,2,height,true);
            int base=h+height+2;
            dome(sx*offset,sz*offset,base,2,Math.min(4,budget-base));
        }
    }
    /** Monumental royal tier for the measured deep cavern profile.
     * Each block is still checked against real dry air and rock foundations by CityBlueprint. */
    private void monumentalPalace(long seed) {
        int r=site.radius(), h=Math.min(36,budget-35);
        int rx=r>=46?18:15,rz=r>=46?23:19;
        int offset=rx+7,tz=rz-3;
        // Great hall, patterned floor, side galleries and axial entrances.
        shell(0,0,rx,rz,0,h,true);
        palaceInterior(rx,h);
        for(int side:new int[]{-1,1}) {
            int wx=side*(rx+9);
            shell(wx,0,6,9,0,h-12,true);
            hipRoof(wx,0,h-10,6,9,8);
            gallery(side*(rx+3),0,3,4,0,8);
            gallery(0,side*(rz+4),10,3,0,7);
            // Stone-paved processional forecourt, supported by the host plateau.
            for(int x=-9;x<=9;x++)for(int z=rz+1;z<=rz+7;z++)
                if(fitsBox(0,side*z,9,0))set(x,0,side*z,
                    Math.abs(x)==8||x==0?Stone.CHISELED_STONE_BRICKS:Stone.DEEPSLATE_TILES);
        }
        // Tall corner towers create a silhouette that varies with the cavern seed.
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}) {
            int th=Math.min(budget-13,h+12+(int)((seed>>>((sx+1)*8+(sz+1)*2))&7));
            int tx=sx*offset,z=sz*tz;
            roundTower(tx,z,0,5,th,false);
            if(((seed>>>((sx+1)*4+(sz+1)*2))&1)==0)
                dome(tx,z,th+1,5,Math.min(11,budget-th-1));
            else spire(tx,z,th+1,4,Math.min(12,budget-th-1));
            // Join corner towers to the royal hall with covered stone walks.
            int gx=sx*(rx+3);
            gallery(gx,z,4,2,0,6);
        }
        // Layered central keep and tapering crown, not a rescaled small castle.
        int keepH=Math.min(20,budget-h-17);
        shell(0,0,11,13,h+1,keepH,false);
        int upper=h+keepH+3;
        int upperH=Math.min(12,budget-upper-9);
        shell(0,0,7,8,upper,upperH,false);
        int top=upper+upperH+2;
        spire(0,0,top,6,Math.min(16,budget-top));
        for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}) {
            int y=h+2;
            roundTower(sx*11,sz*13,y,3,9,true);
            dome(sx*11,sz*13,y+10,3,6);
        }
    }
    private void palace(long seed) {
        if(site.radius()>=40&&budget>=73){monumentalPalace(seed);return;}
        if(site.radius()<24||budget<41){compactPalace(seed);return;}
        int r=Math.min(14,site.radius()/2);
        int h=Math.min(24,budget-16);
        shell(0,0,r,r,0,h,true);
        palaceInterior(r,h);
        // Lower arcade and projecting side wings: articulated massing rather than a single box.
        int wing=Math.min(4,(site.radius()-r-2)/2);
        if(wing>=3) for(int side:new int[]{-1,1}) {
            int wx=side*(r+wing);
            shell(wx,0,wing,6,0,10,true);
            roof(wx,0,12,wing,6,5,false);
        }
        if(site.radius()>=24) {
            gallery(0, r+4, 9,3,0,6);
            gallery(0,-r-4,9,3,0,6);
        }
        // Keep the ground-floor axial approaches open. Upper central keep dominates the skyline.
        shell(0,0,6,6,h+1,Math.min(11,budget-h-10),false);
        int top=h+1+Math.min(11,budget-h-10)+2;
        spire(0,0,top,5,Math.min(8,budget-top));
        int offset=r-2;
        for(int sx:new int[]{-1,1}) for(int sz:new int[]{-1,1}) {
            int th=Math.min(h+5+(int)((seed>>>((sx+1)*8+(sz+1)*2))&3),budget-7);
            // Corner turrets start above the main roof rather than obstructing approaches.
            roundTower(sx*offset,sz*offset,h+1,3,th-h-1,true);
            dome(sx*offset,sz*offset,th+1,3,Math.min(6,budget-th-1));
        }
    }
    private void tower(long seed) {
        int r=Math.min(5,site.radius()/2);
        int h=Math.min(26,budget-6);
        if(((seed^site.id())&1)==0) {
            roundTower(0,0,0,r,h,false);
            dome(0,0,h+1,r,Math.min(5,budget-h-1));
        } else {
            shell(0,0,r,r,0,h,true);
            spire(0,0,h+2,r-1,Math.min(4,budget-h-2));
        }
    }
    private void hall(boolean gate) {
        int rx=Math.min(8,site.radius()/2),rz=Math.min(5,site.radius()/2);
        int h=Math.min(gate?13:16,budget-4);
        shell(0,0,rx,rz,0,h,true);
        if(h+2<budget) roof(0,0,h+2,rx-1,rz-1,Math.min(5,budget-h-2),true);
    }
    private void residences(boolean cliff,long seed) {
        int r=Math.min(4,Math.max(3,site.radius()/4)),h=Math.min(8,budget-3);
        shell(0,0,r,r,0,h,true);
        if(h+2<budget)residentialRoof(0,0,h+2,r-1,4,(int)(seed^site.id()));
        int offset=2*r+2;
        if((offset+r)*(offset+r)+r*r<=site.radius()*site.radius()) {
            int k=0;
            for(int[] direction:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}) {
                int x=direction[0]*offset,z=direction[1]*offset;
                int height=Math.max(5,Math.min(h+(k++%3)-1,budget-3));
                shell(x,z,r,r,0,height,true);
                if(height+2<budget)residentialRoof(x,z,height+2,r-1,4,(int)(seed+site.id()+k));
                for(int t=r+1;t<offset-r;t++)set(direction[0]*t,0,direction[1]*t,Stone.STONE_BRICKS);
            }
        }
        if(cliff) {
            for(int x=-r;x<=r;x+=2) set(x,h+2,-r,Stone.CHISELED_STONE_BRICKS);
        }
    }
    public static Blueprint generate(CityPlanner.District district,long seed) {
        var g=new StoneArchitecture(district.site());
        switch(district.kind()) {
            case PALACE -> g.palace(seed);
            case TOWER -> g.tower(seed);
            case HALL -> g.hall(false);
            case GATE -> g.hall(true);
            case RESIDENCES -> g.residences(false,seed);
            case CLIFF_HOMES -> g.residences(true,seed);
        }
        return new Blueprint(g.blocks);
    }
}
