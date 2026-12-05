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
        if(site.radius()<7||site.radius()>32||site.clearance()<12||site.clearance()>60)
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
                boolean door=entrances&&Math.abs(axis)<=1&&y<=4;
                boolean slit=!corner&&Math.abs(axis)%5==2&&y%7>=2&&y%7<=5;
                if(door||slit) continue;
                Stone m=corner||Math.abs(axis)%5==0?Stone.POLISHED_DEEPSLATE:
                    y%7==0||y%7==6?Stone.STONE_BRICKS:y%7==1?Stone.DEEPSLATE_TILES:Stone.DEEPSLATE_BRICKS;
                set(cx+x,base+y,cz+z,m);
            }
        }
        box(cx-rx,base+height,cz-rz,cx+rx,base+height,cz+rz,Stone.DEEPSLATE_TILES);
        for(int x=-rx;x<=rx;x++) for(int z=-rz;z<=rz;z++) {
            if(Math.abs(x)!=rx&&Math.abs(z)!=rz) continue;
            if((x+z)%2==0) set(cx+x,base+height+1,cz+z,Stone.CHISELED_STONE_BRICKS);
        }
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
    private void palace(long seed) {
        if(site.radius()<24||budget<41) throw new IllegalArgumentException("Palace requires large site");
        int r=Math.min(14,site.radius()/2);
        int h=Math.min(24,budget-16);
        shell(0,0,r,r,0,h,true);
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
            shell(sx*offset,sz*offset,3,3,h+1,th-h-1,false);
            spire(sx*offset,sz*offset,th+2,3,Math.min(5,budget-th-2));
        }
    }
    private void tower() {
        int r=Math.min(5,site.radius()/2);
        int h=Math.min(26,budget-6);
        shell(0,0,r,r,0,h,true);
        spire(0,0,h+2,r-1,Math.min(4,budget-h-2));
    }
    private void hall(boolean gate) {
        int rx=Math.min(8,site.radius()/2),rz=Math.min(5,site.radius()/2);
        int h=Math.min(gate?13:16,budget-4);
        shell(0,0,rx,rz,0,h,true);
        if(h+2<budget) roof(0,0,h+2,rx-1,rz-1,Math.min(5,budget-h-2),true);
    }
    private void residences(boolean cliff) {
        int r=Math.min(4,Math.max(3,site.radius()/4)),h=Math.min(8,budget-3);
        shell(0,0,r,r,0,h,true);
        if(h+2<budget) roof(0,0,h+2,r-1,r-1,Math.min(4,budget-h-2),true);
        int offset=2*r+2;
        if((offset+r)*(offset+r)+r*r<=site.radius()*site.radius()) {
            int k=0;
            for(int[] direction:new int[][]{{1,0},{0,1},{-1,0},{0,-1}}) {
                int x=direction[0]*offset,z=direction[1]*offset;
                int height=Math.max(5,Math.min(h+(k++%3)-1,budget-3));
                shell(x,z,r,r,0,height,true);
                if(height+2<budget)roof(x,z,height+2,r-1,r-1,Math.min(4,budget-height-2),direction[0]!=0);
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
            case TOWER -> g.tower();
            case HALL -> g.hall(false);
            case GATE -> g.hall(true);
            case RESIDENCES -> g.residences(false);
            case CLIFF_HOMES -> g.residences(true);
        }
        return new Blueprint(g.blocks);
    }
}
