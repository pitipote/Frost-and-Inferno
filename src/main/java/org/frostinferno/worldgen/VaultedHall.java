package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A complete architectural bay, not a random detail pass. The original
 * floor and ceiling support a series of transverse stepped masonry ribs.
 * A local frame lets the same stone vocabulary follow either cliff axis. */
final class VaultedHall {
    private VaultedHall(){}
    private static Pos at(Pos p,int dx,int dz,int u,int y,int v){
        return new Pos(p.x()+dx*v-dz*u,p.y()+y,p.z()+dz*v+dx*u);
    }
    private static boolean full(Map<Pos,Stone> blocks,Pos q){
        var m=blocks.get(q);return m!=null&&m.fullCube();
    }
    static int furnish(Map<Pos,Stone> blocks,Pos center,int dx,int dz,int half,int length,int height,boolean light){
        if(Math.abs(dx)+Math.abs(dz)!=1||half<4||height<6||length<3)return 0;
        int span=Math.min(half-1,10);
        int bays=0;
        for(int v=-length;v<=length;v+=5){
            Map<Pos,Stone> add=new HashMap<>();
            Map<Pos,Stone> floor=new HashMap<>();
            boolean valid=true;
            // Each rib has a clear central arch, narrowing towards its crown.
            // Capitals project in two steps, and the rib meets the actual roof.
            for(int u=-span;u<=span;u++){
                if(!full(blocks,at(center,dx,dz,u,0,v))||
                    !full(blocks,at(center,dx,dz,u,height,v))){valid=false;break;}
                int dist=span-Math.abs(u);
                // A tall pointed vault, not a shallow horizontal lintel.
                // Its springing line descends towards the column capitals.
                int spring=Math.max(4,height/2);
                double t=Math.abs(u)/(double)span;
                int start=dist==0?1:Math.max(spring,height-1-(int)Math.round((height-1-spring)*Math.pow(t,.85)));
                for(int y=start;y<height;y++){
                    var q=at(center,dx,dz,u,y,v);
                    if(blocks.containsKey(q)){valid=false;break;}
                    add.put(q,dist==0?(y==1?CHISELED_STONE_BRICKS:y>=height-3?STONE_BRICKS:POLISHED_DEEPSLATE):
                        y==start?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
                if(!valid)break;
                if(dist==0||dist==1)floor.put(at(center,dx,dz,u,0,v),CHISELED_TUFF);
            }
            if(!valid)continue;
            // A second relief plane around each arch. The narrower outer
            // profile gives the vault a physically layered, carved section.
            for(int u=-span+1;u<span&&valid;u++){
                double t=Math.abs(u)/(double)span;
                int spring=Math.max(4,height/2);
                int crown=Math.max(spring,height-1-(int)Math.round((height-1-spring)*Math.pow(t,.85)));
                for(int side:new int[]{-1,1}){
                    var q=at(center,dx,dz,u,Math.min(height-1,crown+1),v+side);
                    if(blocks.containsKey(q)){valid=false;break;}
                    add.put(q,DEEPSLATE_BRICKS);
                }
            }
            if(!valid)continue;
            for(int side:new int[]{-1,1}){
                // Base and upper moulding on both sides of the rib.
                for(int t:new int[]{-1,1})for(int y:new int[]{1,height-2}){
                    var q=at(center,dx,dz,side*span,y,v+t);
                    if(blocks.containsKey(q)||!full(blocks,at(center,dx,dz,side*span,0,v+t))){valid=false;break;}
                    add.put(q,y==1?STONE_BRICKS:DEEPSLATE_BRICKS);
                }
                // Sculpted inner shoulder above a three-block clear aisle.
                // Short stepped corbels connect to the main column rather
                // than appearing as isolated ornaments.
                if(height>=9)for(int inset=1;inset<=2;inset++){
                    int y=Math.max(5,height/2+inset);
                    var q=at(center,dx,dz,side*(span-inset),y,v);
                    if(blocks.containsKey(q)){valid=false;break;}
                    add.put(q,inset==1?CHISELED_TUFF:POLISHED_DEEPSLATE);
                    for(int t:new int[]{-1,1}){
                        var cap=at(center,dx,dz,side*(span-inset),y+1,v+t);
                        if(blocks.containsKey(cap)){valid=false;break;}
                        add.put(cap,DEEPSLATE_BRICKS);
                    }
                }
                // A paired lantern composition attached to the shaft,
                // outside the central walking aisle. One lit bay per hall.
                if(light&&bays==0&&span>=5){
                    var shelf=at(center,dx,dz,side*(span-1),2,v);
                    var lamp=at(center,dx,dz,side*(span-1),3,v);
                    if(blocks.containsKey(shelf)||blocks.containsKey(lamp)||add.containsKey(lamp)){valid=false;break;}
                    add.put(shelf,CHISELED_STONE_BRICKS);
                    add.put(lamp,LANTERN);
                }
            }
            if(!valid)continue;
            blocks.putAll(floor);blocks.putAll(add);bays++;
        }
        return bays;
    }
}
