package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Monumental civic landmarks: distinct temple, basilica, fortified gateway
 * and octagonal crown tower. All designs retain four axial public approaches. */
public final class CivicArchitecture {
    private CivicArchitecture(){}
    private static final class Builder {
        final CityPlanner.Site s;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final int r,h;
        Builder(CityPlanner.Site s){
            this.s=s;r=s.radius();h=s.clearance()-1;
            if(r<15||r>32||h<24||h>59)throw new IllegalArgumentException("Invalid civic site");
        }
        void set(int x,int y,int z,Stone m){
            if((long)x*x+(long)z*z>(long)r*r||y<0||y>=h)throw new IllegalArgumentException("Civic geometry outside envelope");
            blocks.put(new Pos(s.x()+x,s.y()+y,s.z()+z),m);
        }
        void erase(int x,int y,int z){blocks.remove(new Pos(s.x()+x,s.y()+y,s.z()+z));}
        void box(int x0,int y0,int z0,int x1,int y1,int z1,Stone m){
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y,z,m);
        }
        void platform(){
            for(int x=-r+2;x<=r-2;x++)for(int z=-r+2;z<=r-2;z++)
                if(x*x+z*z<=(r-2)*(r-2))
                    set(x,0,z,Math.abs(x)<=2||Math.abs(z)<=2?DEEPSLATE_TILES:
                        (x%5==0||z%5==0?POLISHED_DEEPSLATE:STONE_BRICKS));
        }
        void pier(int x,int z,int height){
            for(int y=1;y<=height;y++){
                int w=y<=2||y>=height-1?1:0;
                for(int dx=-w;dx<=w;dx++)for(int dz=-w;dz<=w;dz++)
                    set(x+dx,y,z+dz,y%5==0?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
        }
        void archWall(int rx,int rz,int top,int bay){
            for(int y=1;y<=top;y++)for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++){
                if(Math.abs(x)!=rx&&Math.abs(z)!=rz)continue;
                int axis=Math.abs(x)==rx?z:x;
                boolean corner=Math.abs(x)==rx&&Math.abs(z)==rz;
                int t=Math.abs(Math.floorMod(axis+bay/2,bay)-bay/2);
                // Tall, pointed traceried bays and tall central portals.
                int w=y<top-4?2:y<top-2?1:0;
                boolean opening=!corner&&y>=3&&y<=top-2&&t<=w;
                boolean portal=Math.abs(axis)<= (y<=5?2:1)&&y<=8;
                if(opening||portal)continue;
                set(x,y,z,corner||t==bay/2?POLISHED_DEEPSLATE:
                    y==1||y==top||y==top-1?STONE_BRICKS:DEEPSLATE_BRICKS);
            }
        }
        void gable(int rx,int rz,int base,int height){
            for(int y=0;y<height;y++){
                int w=Math.max(0,rx-y*rx/Math.max(1,height-1));
                for(int x=-w;x<=w;x++)for(int z=-rz;z<=rz;z++)
                    if(y==0||Math.abs(x)==w||Math.abs(z)==rz||y==height-1)
                        set(x,base+y,z,Math.abs(z)==rz||z%7==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
            }
        }
        void basilica(){
            int rx=r*43/100,rz=r*76/100,top=Math.min(19,h-13),roof=Math.min(12,h-top-2);
            archWall(rx,rz,top,7);
            for(int x=-rx;x<=rx;x++)for(int z=-rz;z<=rz;z++)set(x,top+1,z,DEEPSLATE_TILES);
            gable(rx+1,rz+1,top+2,roof);
            for(int sign:new int[]{-1,1})for(int z=-rz+3;z<=rz-3;z+=7){
                int x=sign*(rx+2);
                if(z==0||Math.abs(z)<3)continue;
                pier(x,z,top-3);
                for(int y=3;y<=top-3;y++)set(sign*(rx+1),y,z,DEEPSLATE_BRICKS);
            }
            // Two transept arms with their own lower roofs.
            int arm=r*70/100,az=Math.max(3,r/5);
            for(int sign:new int[]{-1,1}){
                for(int y=1;y<=top-6;y++)for(int x=rx+1;x<=arm;x++)for(int z=-az;z<=az;z++){
                    if(x!=arm&&Math.abs(z)!=az&&y!=top-6)continue;
                    if(Math.abs(z)<=1&&x==arm&&y<=4)continue;
                    set(sign*x,y,z,y==top-6?DEEPSLATE_TILES:DEEPSLATE_BRICKS);
                }
            }
        }
        void temple(){
            int rx=r*52/100,rz=r*52/100,top=Math.min(16,h-13);
            archWall(rx-2,rz-2,top,5);
            for(int x=-rx;x<=rx;x+=Math.max(4,rx/2))if(Math.abs(x)>2)
                for(int z:new int[]{-rz,rz})pier(x,z,top);
            for(int z=-rz;z<=rz;z+=Math.max(4,rz/2))if(Math.abs(z)>2)
                for(int x:new int[]{-rx,rx})pier(x,z,top);
            box(-rx,top+1,-rz,rx,top+1,rz,STONE_BRICKS);
            int dr=rx,dh=Math.min(h-top-3,rx+4);
            for(int y=0;y<dh;y++){
                int rr=(int)Math.round(dr*Math.sqrt(1-Math.pow((double)y/(dh-1),2)));
                for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                    int d=x*x+z*z;
                    if(d<=rr*rr&&(d>=Math.max(0,rr-2)*Math.max(0,rr-2)||y==dh-1))
                        set(x,top+2+y,z,x==0||z==0||Math.abs(x)==Math.abs(z)?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                }
            }
        }
        void tower(int cx,int cz,int rr,int top,boolean pointed){
            for(int y=1;y<=top;y++)for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                int d=Math.max(Math.abs(x),Math.abs(z))+Math.min(Math.abs(x),Math.abs(z))/2;
                if(d>rr)continue;
                boolean edge=d>=rr-1;
                if(y%8==0||y==top){set(cx+x,y,cz+z,DEEPSLATE_TILES);continue;}
                if(!edge)continue;
                if((Math.abs(x)<=1||Math.abs(z)<=1)&&(y<=4||y%8>=2&&y%8<=5))continue;
                set(cx+x,y,cz+z,y%8==1||x==0||z==0?STONE_BRICKS:DEEPSLATE_BRICKS);
            }
            int dh=Math.min(h-top-1,pointed?rr*2:rr);
            for(int y=1;y<=dh;y++){
                int t=pointed?(int)Math.round(rr*(1-y/(double)dh)):
                    (int)Math.round(rr*Math.sqrt(1-Math.pow(y/(double)dh,2)));
                for(int x=-t;x<=t;x++)for(int z=-t;z<=t;z++){
                    int d=Math.max(Math.abs(x),Math.abs(z))+Math.min(Math.abs(x),Math.abs(z))/2;
                    if(d<=t&&(d>=t-1||y==dh))set(cx+x,top+y,cz+z,DEEPSLATE_TILES);
                }
            }
        }
        void gateway(){
            int cx=r*48/100,rr=Math.max(4,r/5),top=Math.min(h-rr-2,25);
            tower(-cx,0,rr,top,true);tower(cx,0,rr,top,true);
            for(int y=1;y<=top-3;y++)for(int x=-cx;x<=cx;x++)for(int z=-3;z<=3;z++){
                boolean opening=Math.abs(x)<= (y<8?4:y<11?3:y<13?2:1)&&y<14;
                if(opening)continue;
                if(Math.abs(z)==3||y==top-3||Math.abs(x)>=cx-2)
                    set(x,y,z,y==top-3||y==14?STONE_BRICKS:DEEPSLATE_BRICKS);
            }
        }
        void crown(){
            int rr=r*52/100,top=Math.min(h-rr-2,29);
            tower(0,0,rr,top,true);
            for(int i=0;i<4;i++){
                int x=i==0?rr+2:i==1?-rr-2:0,z=i==2?rr+2:i==3?-rr-2:0;
                // Low buttress with an opening through the axial street.
                for(int y=6;y<top-6;y++){
                    int k=Math.max(0,2-y/9);
                    for(int t=-k;t<=k;t++){
                        int xx=x+(x==0?t:0),zz=z+(z==0?t:0);
                        if(xx*xx+zz*zz<=r*r)set(xx,y,zz,POLISHED_DEEPSLATE);
                    }
                }
            }
        }
        StoneArchitecture.Blueprint run(CityPlanner.Kind kind,long seed){
            platform();
            switch(kind){
                case HALL->{if(Math.floorMod(seed^s.x()*17L^s.z()*31L,2)==0)basilica();else temple();}
                case GATE->gateway();
                case TOWER->crown();
                default->throw new IllegalArgumentException("Not a civic landmark");
            }
            // Axial approach from any street; deliberately keep the original
            // floor and uninterrupted public access to the central landmark.
            for(int i=-r+2;i<=r-2;i++)for(int w=-1;w<=1;w++)for(int y=1;y<=3;y++){
                erase(i,y,w);erase(w,y,i);
            }
            if(kind==CityPlanner.Kind.HALL){
                var center=new Pos(s.x(),s.y(),s.z());
                int ceiling=0;
                for(int y=8;y<h;y++)if(blocks.containsKey(new Pos(s.x(),s.y()+y,s.z()))){ceiling=y;break;}
                VaultedHall.furnish(blocks,center,0,1,Math.max(4,r*32/100),Math.max(3,r*23/100),ceiling,false);
                AncientInteriors.furnish(blocks,center,Math.min(7,r*34/100),
                    AncientInteriors.Program.SHRINE,false);
            }
            return new StoneArchitecture.Blueprint(blocks);
        }
    }
    public static StoneArchitecture.Blueprint generate(CityPlanner.District d,long seed){return new Builder(d.site()).run(d.kind(),seed);}
}
