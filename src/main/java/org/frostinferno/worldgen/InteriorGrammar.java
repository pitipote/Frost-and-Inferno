package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** V25: a room-first architectural grammar. A plan fixes the axis, room
 * proportions, structural bays and usable side aisles before the shell is
 * authored. Its same bay profile drives exterior apertures and interior ribs.
 * All coordinates are actual Minecraft voxels, never an illustrative render. */
final class InteriorGrammar {
    private InteriorGrammar(){}
    enum Use { AUDIENCE, SANCTUARY, ARCHIVE, GUARD, WORKSHOP, RESIDENCE, CORRIDOR, MARKET, CISTERN }
    record Plan(int width,int length,int height,int pitch,Use use){
        Plan{
            if(width<2||length<2||height<5||pitch<5)throw new IllegalArgumentException("Invalid room proportions");
        }
        int bay(int axis){return Math.abs(Math.floorMod(axis+pitch/2,pitch)-pitch/2);}
        int aperture(int y){
            if(y<2||y>height-2)return -1;
            int span=use==Use.GUARD||use==Use.ARCHIVE?1:use==Use.CORRIDOR?1:Math.max(1,pitch/2-2);
            return y>=height-2?0:y>=height-3?Math.max(0,span-1):span;
        }
        int windowTier(){
            if(grand()&&height>=10)return 4;
            if(height>=9&&(use==Use.ARCHIVE||width>=7))return 3;
            return height>=7?2:1;
        }
        boolean window(int axis,int y){
            int bay=bay(axis),aperture=aperture(y);
            if(bay>aperture)return false;
            // Taller windows have actual stone mullions and crosspieces
            // in the exterior shell, not painted lines on a flat facade.
            int tier=windowTier();
            if(tier>=3&&y>=4&&y<=height-4&&bay==0&&aperture>=1)return false;
            if(tier==4&&y==height/2+1&&aperture>=1)return false;
            return true;
        }
        boolean grand(){return use==Use.AUDIENCE||use==Use.SANCTUARY;}
        boolean rib(int v){return Math.floorMod(v+pitch/2,pitch)==0;}
        boolean partition(int v){return length>=12&&Math.abs(v)>=7&&Math.abs(v)<=length-4&&rib(v)&&(use==Use.RESIDENCE||use==Use.ARCHIVE||use==Use.GUARD||use==Use.WORKSHOP);}
    }
    static Plan plan(int width,int length,int height,int pitch,Use use){return new Plan(width,length,height,pitch,use);}
    static boolean full(Map<Pos,Stone> b,Pos p){Stone m=b.get(p);return m!=null&&m.fullCube();}
    static Pos at(Pos c,int dx,int dz,int u,int y,int v){
        return new Pos(c.x()+dx*v-dz*u,c.y()+y,c.z()+dz*v+dx*u);
    }
    static int apply(Map<Pos,Stone> blocks,Pos c,int dx,int dz,Plan spec){return apply(blocks,c,dx,dz,spec,0);}
    static int apply(Map<Pos,Stone> blocks,Pos c,int dx,int dz,Plan spec,int roofExtra){
        int w=spec.width,l=spec.length,H=spec.height;
        var add=new LinkedHashMap<Pos,Stone>();var floor=new LinkedHashMap<Pos,Stone>();
        class Room{
            Pos p(int u,int y,int v){return at(c,dx,dz,u,y,v);}
            boolean support(int u,int y,int v){return full(blocks,p(u,y,v))||full(add,p(u,y,v));}
            int roof(int u,int v){
                for(int y=H;y<=H+roofExtra;y++)if(full(blocks,p(u,y,v)))return y;
                return -1;
            }
            void put(int u,int y,int v,Stone m){
                Pos q=p(u,y,v);
                if(Math.abs(u)>w||Math.abs(v)>l||y<=0||y>=H+roofExtra||blocks.containsKey(q))return;
                add.put(q,m);
            }
            void tile(int u,int v,Stone m){Pos q=p(u,0,v);if(full(blocks,q))floor.put(q,m);}
            void solid(int u,int y,int v,Stone m){if(support(u,y-1,v))put(u,y,v,m);}
            void table(int u,int v){solid(u,1,v,POLISHED_DEEPSLATE);solid(u,2,v,DEEPSLATE_TILE_SLAB);}
            void niche(int u,int v){
                solid(u,1,v,POLISHED_BLACKSTONE_BRICKS);
                solid(u,2,v,CHISELED_TUFF_BRICKS);
                // Empty socket, never an active lantern.
            }
        }
        var r=new Room();
        // Full-room floor composition: border, axial path, repeated
        // diamonds and a framed central medallion. Low contrast stone.
        for(int u=-w;u<=w;u++)for(int v=-l;v<=l;v++){
            int a=Math.abs(u),b=Math.abs(v),phase=Math.abs(Math.floorMod(v+spec.pitch/2,spec.pitch)-spec.pitch/2);
            // Institution-specific layouts in a coherent dark palette.
            // Avoid the same bright grid on every floor.
            Stone m;
            if(a==w||b==l)m=POLISHED_BLACKSTONE_BRICKS;
            else if(a==w-1||b==l-1)m=POLISHED_DEEPSLATE;
            else m=switch(spec.use){
                case AUDIENCE -> a+b==Math.min(w-2,5)||Math.max(a,b)==Math.min(w-2,7)?
                    POLISHED_ANDESITE:a==2?POLISHED_DEEPSLATE:
                    a<=1&&phase==0?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES;
                case SANCTUARY -> a==0||b==0?POLISHED_DEEPSLATE:
                    a+b==Math.min(w-2,5)?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS;
                case ARCHIVE -> a==2||a>=w-3&&phase==0?POLISHED_BLACKSTONE_BRICKS:DEEPSLATE_TILES;
                case MARKET -> phase==0&&a>=3?TUFF_BRICKS:a==2?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS;
                case GUARD,WORKSHOP -> a==2||phase==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS;
                case CISTERN -> a<=1?SMOOTH_STONE:a==2?POLISHED_BLACKSTONE_BRICKS:POLISHED_ANDESITE;
                case RESIDENCE -> a+b==Math.max(1,w-2)?POLISHED_DEEPSLATE:DEEPSLATE_TILES;
                case CORRIDOR -> a==Math.min(2,w-1)?POLISHED_DEEPSLATE:DEEPSLATE_TILES;
            };
            r.tile(u,v,m);
        }
        // Three-dimensional bay rhythm, coordinated with facade axis.
        // Leave the central 5-wide nave and both cross-axis doors clear.
        int pier=w>=9&&spec.grand()?w-3:w,bays=0;
        for(int v=-l+2;v<=l-2;v++){
            if(!spec.rib(v)||Math.abs(v)<3)continue;
            boolean fit=true;
            for(int u:new int[]{-pier,pier})if(!r.support(u,0,v)||r.roof(u,v)<0)fit=false;
            if(!fit)continue;
            // Pillars with broad feet, shaft, stepped capital, springer.
            for(int side:new int[]{-1,1}){
                int u=side*pier;
                for(int y=1;y<r.roof(u,v);y++){
                    r.put(u,y,v,y==1?CHISELED_TUFF_BRICKS:y==2||y>=H-2?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    if(y==1||y==H-2)for(int dz2:new int[]{-1,1})
                        r.put(u,y,v+dz2,y==1?DEEPSLATE_BRICK_SLAB:DEEPSLATE_TILES);
                    if(y==2||y==H-3)r.put(side*(pier-1),y,v,
                        y==2?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICK_SLAB);
                }
                // Continuous side aisle wall ribs, attached to wall at
                // the same bay station as its exterior pilaster.
                for(int u2=pier+1;u2<=w;u2++)for(int y=H-3;y<H;y++)
                    r.put(side*u2,y,v,y==H-3?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                if(H>=9){
                    int y=H-4;
                    r.put(side*(pier-1),y,v,DEEPSLATE_BRICKS);
                    r.put(side*(pier-1),y-1,v,DEEPSLATE_BRICK_SLAB);
                    if(w>=7)r.put(side*(pier-2),y+1,v,POLISHED_DEEPSLATE);
                }
            }
            // Stepped arch voussoirs, thickened in three planes. Fill
            // to roof so each block belongs to the structural rib.
            for(int u=-pier+1;u<pier;u++){
                if(r.roof(u,v)<0)continue;
                double t=Math.abs(u)/(double)pier;
                int start=Math.max(4,H-1-(int)Math.round(Math.pow(t,1.8)*Math.min(5,H*.32)));
                for(int y=start;y<r.roof(u,v);y++)r.put(u,y,v,y==start?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                // Only a shallow moulded edge, never three solid arch
                // planes merging into an enormous transverse barrier.
                if(r.roof(u,v-1)>0&&start+1<r.roof(u,v-1))
                    r.put(u,start+1,v-1,DEEPSLATE_BRICK_SLAB);
            }
            // Secondary rooms are separated by substantial transverse
            // screens. Three doorways connect the nave and both side aisles.
            if(spec.partition(v)&&Math.floorMod(v+spec.pitch/2,spec.pitch*2)==0){
                for(int u=-w;u<=w;u++){
                    int sideDoor=Math.abs(Math.abs(u)-Math.max(3,w-2));
                    for(int y=1;y<H;y++){
                        boolean portal=Math.abs(u)<=2&&y<=4||w>=7&&sideDoor<=1&&y<=3;
                        if(portal)continue;
                        if(!r.support(u,0,v)||!r.support(u,H,v))continue;
                        r.put(u,y,v,y==1||y==H-2?POLISHED_DEEPSLATE:
                            Math.abs(u)==3&&y==4?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                    }
                }
            }
            bays++;
        }
        // Framed blind/window bays. The actual opening remains untouched.
        // Deep sill, paired jambs and moulded crown on the inside face.
        for(int side:new int[]{-1,1})for(int v=-l+2;v<=l-2;v++){
            int u=side*w,edge=spec.bay(v);
            if(Math.abs(v)<=2)continue;
            if(!r.support(u,0,v)||!r.support(u,H,v))continue;
            boolean backed=full(blocks,r.p(u+side,2,v));
            if(edge>=spec.pitch/2-1&&backed){
                for(int y=1;y<H;y++)if(full(blocks,r.p(u+side,y,v)))
                    r.put(u,y,v,y==1||y==H-2?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE);
            }else if(edge<=1){
                if(backed){
                    r.solid(u,1,v,DEEPSLATE_BRICKS);
                    r.solid(u,2,v,DEEPSLATE_TILE_SLAB);
                }
                // A dark recessed window remains open behind its sill.
                if(r.support(u,H,v))r.put(u,H-1,v,DEEPSLATE_BRICK_SLAB);
            }
        }
        // Purpose is assigned per room, not random objects per cell.
        // A central aisle and the door cross remain empty at every scale.
        for(int side:new int[]{-1,1})for(int v=-l+3;v<=l-3;v+=spec.pitch){
            if(Math.abs(v)<=3)continue;
            int u=side*Math.max(2,w-1);
            switch(spec.use){
                case RESIDENCE -> {
                    for(int k=-1;k<=1;k++)r.solid(u,1,v+k,DEEPSLATE_TILE_SLAB);
                    r.table(u-side,v);r.niche(u,v+2);
                }
                case ARCHIVE -> {
                    for(int k=-1;k<=1;k++)for(int y=1;y<=Math.min(4,H-3);y++)
                        r.solid(u,y,v+k,y%2==0?CHISELED_STONE_BRICKS:DEEPSLATE_BRICKS);
                    if(w>=7)r.table(u-side,v);
                }
                case WORKSHOP,GUARD -> {
                    r.solid(u,1,v,POLISHED_BLACKSTONE_BRICKS);r.solid(u,2,v,ANVIL);
                    r.solid(u,1,v+1,CAULDRON);r.table(u-side,v-1);
                }
                case MARKET -> {for(int k=-1;k<=1;k++)r.table(u,v+k);}
                case CISTERN -> {for(int k=-1;k<=1;k++)r.solid(u,1,v+k,POLISHED_DEEPSLATE);}
                case AUDIENCE,SANCTUARY -> {r.niche(u,v);r.solid(u-side,1,v,DEEPSLATE_BRICK_SLAB);}
                case CORRIDOR -> {if(spec.bay(v)==0)r.niche(u,v);}
            }
        }
        // Larger institutions have a deliberate focal composition rather
        // than identical furniture on both sides of every bay. Keep the
        // axial doors and an uninterrupted central passage.
        if(w>=7&&l>=8){
            for(int side:new int[]{-1,1}){
                int u=side*(w-2),v=l-3;
                switch(spec.use){
                    case AUDIENCE -> {
                        for(int k=-1;k<=1;k++)for(int j=-1;j<=1;j++)
                            r.solid(u+k,1,v+j,POLISHED_BLACKSTONE_BRICKS);
                        r.solid(u,2,v,CHISELED_TUFF_BRICKS);
                        r.solid(u,3,v,CHISELED_POLISHED_BLACKSTONE);
                        r.solid(u,4,v,POLISHED_DEEPSLATE);
                    }
                    case SANCTUARY -> {
                        for(int j=-2;j<=2;j++)r.solid(u,1,v+j,DEEPSLATE_BRICK_SLAB);
                        r.solid(u,1,v,POLISHED_BLACKSTONE_BRICKS);
                        r.solid(u,2,v,CHISELED_STONE_BRICKS);
                        r.solid(u,3,v,CHISELED_TUFF);
                    }
                    case ARCHIVE -> {
                        // Stone shelves with open recesses and a continuous
                        // overhead lintel supported by full side jambs.
                        for(int j:new int[]{-2,2})for(int y=1;y<=4;y++)
                            r.solid(u,y,v+j,POLISHED_DEEPSLATE);
                        for(int j=-1;j<=1;j++){
                            r.solid(u,1,v+j,DEEPSLATE_BRICKS);
                            r.put(u,2,v+j,DEEPSLATE_TILE_SLAB);
                            r.put(u,4,v+j,DEEPSLATE_BRICKS);
                        }
                    }
                    case CISTERN -> {
                        // Dry basin, three-by-five with a recessed centre.
                        for(int j=-2;j<=2;j++)for(int k=-1;k<=1;k++)
                            if(Math.abs(j)==2||Math.abs(k)==1)
                                r.solid(u+k,1,v+j,POLISHED_BLACKSTONE_BRICKS);
                    }
                    default -> {}
                }
            }
        }
        // Continuous, shallow wall panels: corners of a recessed bay
        // are picked out in chiseled masonry, while the actual window
        // opening remains entirely intact.
        for(int side:new int[]{-1,1})for(int v=-l+1;v<l;v++){
            if(Math.abs(v)<=2)continue;
            int u=side*w,phase=spec.bay(v);
            if(!r.support(u,0,v))continue;
            for(int y:new int[]{1,H-2,H-1}){
                if(y<=0||!full(blocks,r.p(u+side,y,v)))continue;
                r.put(u,y,v,y==1?DEEPSLATE_BRICK_SLAB:
                    phase==0?CHISELED_POLISHED_BLACKSTONE:POLISHED_DEEPSLATE);
            }
            if(H>=8&&phase==0&&full(blocks,r.p(u+side,H/2,v)))
                r.put(u,H/2,v,CHISELED_TUFF_BRICKS);
        }
        // Small domestic rooms get wall-aligned recessed stone rests
        // and a table at separate corners, not a scaled-down palace.
        if(w<=4&&l<=6&&spec.use==Use.RESIDENCE){
            int u=w,v=Math.max(2,l-1);
            if(v<=l){
                r.solid(-u,1,-v,DEEPSLATE_TILE_SLAB);
                if(v>2)r.solid(-u,1,-v+1,DEEPSLATE_TILE_SLAB);
                r.solid(-u,1,v,CHISELED_TUFF_BRICKS);
                r.table(u,v);r.niche(u,-v);
            }
        }
        // End focal wall is architecturally framed, while the central
        // doorway is never blocked. Side alcoves can be entered.
        if(spec.grand()&&w>=7)for(int side:new int[]{-1,1}){
            int u=side*(w-3),v=l-2;
            if(!full(blocks,r.p(u,0,v)))continue;
            for(int k=-1;k<=1;k++)r.solid(u+k,1,v,POLISHED_BLACKSTONE_BRICKS);
            r.solid(u,2,v,CHISELED_TUFF_BRICKS);r.solid(u,3,v,CHISELED_POLISHED_BLACKSTONE);
        }
        // Remove unsupported decorative fragments before applying.
        var linked=new HashSet<Pos>();var todo=new ArrayDeque<Pos>();
        int[][] faces={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(var q:add.keySet())for(var d:faces){
            var n=new Pos(q.x()+d[0],q.y()+d[1],q.z()+d[2]);
            if(full(blocks,n)){if(linked.add(q))todo.add(q);break;}
        }
        while(!todo.isEmpty()){
            var q=todo.removeFirst();
            for(var d:faces){var n=new Pos(q.x()+d[0],q.y()+d[1],q.z()+d[2]);
                if(add.containsKey(n)&&linked.add(n))todo.add(n);}
        }
        add.keySet().retainAll(linked);
        // Keep pre-existing access lanes, including side doors and stairs.
        // Work in the room envelope, not the entire city map.
        var local=new HashMap<Pos,Stone>();
        for(int u=-w-2;u<=w+2;u++)for(int v=-l-2;v<=l+2;v++)
            for(int y=-2;y<=H+roofExtra+2;y++){
                var q=r.p(u,y,v);var m=blocks.get(q);if(m!=null)local.put(q,m);
            }
        var air=(CaveSurvey.Terrain)(x,y,z)->CaveSurvey.Material.AIR;
        var before=Walkability.reachable(local,air,c);
        if(!before.isEmpty()){
            var after=new HashMap<>(local);after.putAll(add);
            var reached=Walkability.reachable(after,air,c);
            // Existing walkable portals must remain reachable. Restore
            // only offending modules, not the deliberately patterned floor.
            var lost=new ArrayList<Pos>();
            for(var q:before){
                int du=-(q.x()-c.x())*dz+(q.z()-c.z())*dx;
                int dv=(q.x()-c.x())*dx+(q.z()-c.z())*dz;
                if(q.y()==c.y()&&(Math.abs(du)>=w||Math.abs(dv)>=l)&&!reached.contains(q))lost.add(q);
            }
            if(!lost.isEmpty()){
                // Clear a two-high, three-wide path to the threatened
                // boundary by removing additions only, never shell blocks.
                for(var q:lost){
                    int du=-(q.x()-c.x())*dz+(q.z()-c.z())*dx;
                    int dv=(q.x()-c.x())*dx+(q.z()-c.z())*dz;
                    for(int i=0;i<=Math.max(Math.abs(du),Math.abs(dv));i++){
                        int n=Math.max(1,Math.max(Math.abs(du),Math.abs(dv)));
                        int u=(int)Math.round(du*i/(double)n),v=(int)Math.round(dv*i/(double)n);
                        for(int a=-1;a<=1;a++)for(int b=-1;b<=1;b++)for(int y=1;y<=3;y++)
                            add.remove(r.p(u+a,y,v+b));
                    }
                }
                after.clear();after.putAll(local);after.putAll(add);
                if(!Walkability.reachable(after,air,c).containsAll(lost))add.clear();
            }
        }
        // Removing a pier may disconnect its ornament. Recheck attachment
        // using the surviving voxel set, not the earlier proposal.
        linked.clear();todo.clear();
        for(var q:add.keySet())for(var d:faces){
            if(full(blocks,new Pos(q.x()+d[0],q.y()+d[1],q.z()+d[2]))){
                if(linked.add(q))todo.add(q);break;
            }
        }
        while(!todo.isEmpty()){
            var q=todo.removeFirst();
            for(var d:faces){
                var n=new Pos(q.x()+d[0],q.y()+d[1],q.z()+d[2]);
                if(add.containsKey(n)&&linked.add(n))todo.add(n);
            }
        }
        add.keySet().retainAll(linked);
        blocks.putAll(floor);blocks.putAll(add);
        return add.size();
    }
    /** A two-storey ceremonial room planned before the ordinary room
     * modules. Preserve a four-block gallery strip and clear end routes.
     * Ribs span the full double-height volume, rather than a low ceiling
     * with accidental holes. */
    static int duplex(Map<Pos,Stone> b,Pos c,int half,int length,int pitch){
        if(half<9||length<4)return 0;
        int opening=half-4,depth=length-1,n=0;
        for(int u=-opening-1;u<=opening+1;u++)for(int v=-depth-1;v<=depth+1;v++)
            if(!full(b,at(c,0,1,u,10,v))||!full(b,at(c,0,1,u,0,v))||
               !full(b,at(c,0,1,u,20,v)))return 0;
        for(int u=-opening;u<=opening;u++)for(int v=-depth;v<=depth;v++){
            b.remove(at(c,0,1,u,10,v));n++;
        }
        for(int u=-opening-1;u<=opening+1;u++)for(int v=-depth-1;v<=depth+1;v++){
            if(Math.abs(u)!=opening+1&&Math.abs(v)!=depth+1)continue;
            b.putIfAbsent(at(c,0,1,u,11,v),DEEPSLATE_BRICK_WALL);
        }
        apply(b,c,0,1,plan(half,length,20,pitch,Use.AUDIENCE));
        return n;
    }
    /** Create a genuine upper gallery by opening a long central volume
     * in the intermediate floor. Only used in a freshly authored hall,
     * before its circulation and other wings are assembled. */
    static int galleryVoid(Map<Pos,Stone> b,Pos floor,int half,int length,int mid){
        if(half<10||length<12)return 0;
        int n=0;
        // A whole rectangular opening must be clear of columns, stairs,
        // upper furnishings and lower arch springers. No isolated holes.
        for(int side:new int[]{-1,1}){
            int bestV=0,bestU=0,bestW=0,bestL=0,bestArea=0;
            for(int u=5;u<=half-7;u++)for(int v=5;v<=length-8;v++)
                for(int ww=3;ww<=Math.min(7,half-4-u);ww++)for(int ll=4;ll<=Math.min(10,length-4-v);ll++){
                    if(ww*ll<=bestArea)continue;
                    boolean ok=true;
                    for(int i=-1;i<=ww&&ok;i++)for(int j=-1;j<=ll;j++){
                        Pos p=at(floor,0,1,side*(u+i),mid,v+j);
                        if(!full(b,p)){ok=false;break;}
                        if(i<0||i==ww||j<0||j==ll)continue;
                        for(int h=-3;h<=3;h++)if(h!=0&&b.containsKey(at(floor,0,1,side*(u+i),mid+h,v+j))){ok=false;break;}
                    }
                    if(ok){bestU=u;bestV=v;bestW=ww;bestL=ll;bestArea=ww*ll;}
                }
            if(bestArea<12)continue;
            for(int i=-1;i<=bestW;i++)for(int j=-1;j<=bestL;j++){
                int u=side*(bestU+i),v=bestV+j;
                if(i>=0&&i<bestW&&j>=0&&j<bestL){
                    b.remove(at(floor,0,1,u,mid,v));n++;
                }else if(i==-1||i==bestW||j==-1||j==bestL){
                    // Railing on the rim; retain a separate circulation
                    // strip on all four sides outside the opening.
                    b.putIfAbsent(at(floor,0,1,u,mid+1,v),DEEPSLATE_BRICK_WALL);
                }
            }
        }
        return n;
    }
}
