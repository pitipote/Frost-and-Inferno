package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A large two-level excavated cliff gallery. The retained two-block host
 * rock shell and every excavated or lined position are explicit. The
 * approach is anchored to the geological field and all landings are audited. */
public final class CliffArcade {
    private CliffArcade(){}
    public record Complex(CityBlueprint.Piece geometry,CityBlueprint.RockWorks rock,Pos root,List<Pos> landings){
        public Complex{landings=List.copyOf(landings);}
    }
    private static final class Builder {
        final CaveSurvey.Terrain terrain;
        final java.util.function.Predicate<Pos> occupied;
        final Pos origin;
        final int dx,dz,front,half,depth,height,levels;
        final Map<Pos,Stone> masonry=new HashMap<>();
        final Set<Pos> cut=new HashSet<>(),replace=new HashSet<>(),shell=new HashSet<>(),clear=new HashSet<>(),anchors=new HashSet<>();
        final List<Pos> landings=new ArrayList<>();
        Builder(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int half,int depth,int levels,java.util.function.Predicate<Pos> occupied){
            this.terrain=terrain;this.occupied=occupied;origin=street;this.dx=dx;this.dz=dz;this.front=front;this.half=half;this.depth=depth;this.levels=levels;height=levels*6+1;
        }
        Pos p(int u,int y,int v){return new Pos(origin.x()+dx*v-dz*u,origin.y()+y,origin.z()+dz*v+dx*u);}
        CaveSurvey.Material at(Pos p){return terrain.at(p.x(),p.y(),p.z());}
        void set(int u,int y,int v,Stone s){masonry.put(p(u,y,v),s);}
        void erase(int u,int y,int v){masonry.remove(p(u,y,v));}
        boolean support(Pos p){
            for(int d=1;d<=24;d++){
                var q=new Pos(p.x(),p.y()-d,p.z());
                var m=at(q);
                if(m==CaveSurvey.Material.ROCK){anchors.add(q);return true;}
                if(m!=CaveSurvey.Material.AIR)return false;
                masonry.putIfAbsent(q,COBBLED_DEEPSLATE);
            }
            return false;
        }
        /** Build a tall portal on the exposed side of the actual cliff.
         * Its entire footprint is optional; the excavated room remains
         * valid if a rocky obstruction makes this particular facade impossible. */
        void exposedPortal(){
            int width=Math.min(6,half-1),top=Math.min(16,height+2);
            for(int v=Math.min(front-3,26);v>=3;v--){
                // The gateway should stand beside rock, not in the middle of
                // an open plaza. At least one nearby column must meet the cliff.
                if(at(p(0,5,v+3))!=CaveSurvey.Material.ROCK&&
                   at(p(-width,5,v+3))!=CaveSurvey.Material.ROCK&&
                   at(p(width,5,v+3))!=CaveSurvey.Material.ROCK)continue;
                Map<Pos,Stone> facade=new HashMap<>();
                Set<Pos> footing=new HashSet<>();
                for(int u=-width;u<=width;u++)for(int y=0;y<=top;y++){
                    int abs=Math.abs(u);
                    int aperture=y<=top-5?2:y<=top-3?1:0;
                    if(y<top-1&&abs<=aperture)continue;
                    if(y==0&&abs<=2)continue;
                    boolean column=abs==width||abs==width-1;
                    boolean arch=abs==aperture+1;
                    boolean band=y==top||y==top-1||y==1;
                    if(!column&&!arch&&!band&&y>=3&&y<=top-4&&abs==width-2)continue;
                    facade.put(p(u,y,v),column?POLISHED_DEEPSLATE:
                        arch||band?STONE_BRICKS:DEEPSLATE_BRICKS);
                    if(column&&y<=top-2)facade.put(p(u,y,v-1),y==1||y==top-2?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);
                }
                // A stepped crown and twin pinnacles give the entrance a
                // readable silhouette from a bridge across the cavern.
                for(int u=-width;u<=width;u++)facade.put(p(u,top+1,v),DEEPSLATE_TILES);
                for(int side:new int[]{-1,1}){
                    facade.put(p(side*(width-1),top+2,v),POLISHED_DEEPSLATE);
                    facade.put(p(side*(width-1),top+3,v),CHISELED_STONE_BRICKS);
                }
                boolean valid=true;
                for(var q:List.copyOf(facade.keySet())){
                    if(at(q)!=CaveSurvey.Material.AIR||occupied.test(q)||masonry.containsKey(q)||
                        cut.contains(q)||clear.contains(q)||shell.contains(q)||anchors.contains(q)){valid=false;break;}
                    if(q.y()!=origin.y())continue;
                    boolean grounded=false;
                    for(int d=1;d<=24;d++){
                        var f=new Pos(q.x(),q.y()-d,q.z());
                        if(occupied.test(f)||cut.contains(f)||clear.contains(f)||masonry.containsKey(f)||shell.contains(f)){valid=false;break;}
                        var material=at(f);
                        if(material==CaveSurvey.Material.ROCK){footing.add(f);grounded=true;break;}
                        if(material!=CaveSurvey.Material.AIR){valid=false;break;}
                        facade.putIfAbsent(f,COBBLED_DEEPSLATE);
                    }
                    if(!grounded){valid=false;break;}
                }
                if(!valid)continue;
                // Keep the portal attached to the original accessible tunnel.
                // Any obstruction of circulation rejects only the ornament.
                var combined=new HashMap<>(masonry);combined.putAll(facade);
                CaveSurvey.Terrain finished=(x,y,z)->cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
                if(!Walkability.reachable(combined,finished,origin).containsAll(landings))continue;
                masonry.putAll(facade);anchors.addAll(footing);return;
            }
        }
        /** Carve windows from the occupied chamber to the actual uneven
         * outer rock face. Each bay is a complete tapered aperture with
         * a carved jamb, never a freestanding facade pasted onto a shelf. */
        int cliffWindows(){
            int windows=0;
            for(int story=0;story<levels;story++)for(int off=4;off<=half-3;off+=6)for(int sideOfRoom:new int[]{-1,1}){
                int u=sideOfRoom*off; // leave the main doorway and stair axis intact
                int base=story*6;
                var opening=new HashSet<Pos>();var lining=new HashMap<Pos,Stone>();
                var outside=new HashSet<Pos>();var retained=new HashSet<Pos>();
                boolean valid=true;
                for(int y=2;y<=4&&valid;y++)for(int w=-(y==4?0:1);w<=(y==4?0:1);w++){
                    boolean emerged=false;
                    for(int v=front;v>=Math.max(1,front-14);v--){
                        var q=p(u+w,base+y,v);
                        if(occupied.test(q)||anchors.contains(q)||at(q)==CaveSurvey.Material.BLOCKED){valid=false;break;}
                        if(at(q)==CaveSurvey.Material.AIR){outside.add(q);emerged=true;break;}
                        if(v<front&&masonry.containsKey(q)){valid=false;break;}
                        opening.add(q);
                    }
                    if(!emerged)valid=false;
                }
                if(!valid)continue;
                // Carve polished jambs at the varying depth of the rock face.
                for(int side:new int[]{-1,1})for(int y=1;y<=4;y++){
                    for(int v=Math.max(1,front-14);v<=front;v++){
                        var q=p(u+side*2,base+y,v);
                        if(at(q)!=CaveSurvey.Material.ROCK)continue;
                        if(occupied.test(q)||anchors.contains(q)||cut.contains(q)||opening.contains(q)){valid=false;break;}
                        lining.put(q,y==1?CHISELED_STONE_BRICKS:POLISHED_DEEPSLATE);break;
                    }
                }
                if(!valid)continue;
                for(var q:opening)for(int x=-2;x<=2&&valid;x++)for(int y=-2;y<=2&&valid;y++)for(int z=-2;z<=2;z++){
                    var n=new Pos(q.x()+x,q.y()+y,q.z()+z);
                    if(opening.contains(n)||lining.containsKey(n)||masonry.containsKey(n)||cut.contains(n))continue;
                    var m=at(n);
                    if(m==CaveSurvey.Material.BLOCKED||occupied.test(n)){valid=false;break;}
                    if(m==CaveSurvey.Material.ROCK)retained.add(n);
                }
                if(!valid)continue;
                for(var q:opening){masonry.remove(q);replace.remove(q);cut.add(q);}
                masonry.putAll(lining);replace.addAll(lining.keySet());
                clear.addAll(outside);shell.addAll(retained);windows++;
            }
            return windows;
        }
        /** Project short, walkable stone loggias from windows already
         * excavated through the rock. The sill and the corbel behind each
         * balcony belong to the mountain; no foundation columns descend
         * into the abyss. Each accepted balcony is independently audited. */
        int cliffBalconies(){
            int accepted=0;
            if(half<11)return 0;
            for(int story=1;story<levels;story++)for(int sign:new int[]{-1,1}){
                if(accepted>=4)break;
                int u=sign*10,base=story*6;
                if(Math.abs(u)+2>=half)continue;
                int face=-1;
                for(int v=front;v>=Math.max(1,front-14);v--){
                    if(cut.contains(p(u,base+2,v))&&at(p(u,base+2,v-1))==CaveSurvey.Material.AIR){face=v;break;}
                }
                if(face<4)continue;
                var additions=new HashMap<Pos,Stone>();
                var rock=new HashSet<Pos>();var air=new HashSet<Pos>();
                boolean valid=true;
                // Continue the window sill outwards into a three-wide
                // walkable platform, preserving the original aperture.
                for(int v=face-3;v<=front&&valid;v++)for(int w=-1;w<=1;w++){
                    var q=p(u+w,base+1,v);
                    if(occupied.test(q)||cut.contains(q)||clear.contains(q)||anchors.contains(q)){valid=false;break;}
                    var m=at(q);
                    if(m==CaveSurvey.Material.BLOCKED){valid=false;break;}
                    var existing=masonry.get(q);
                    if(existing!=null&&!existing.fullCube()){valid=false;break;}
                    if(existing==null){
                        additions.put(q,DEEPSLATE_TILES);
                        if(m==CaveSurvey.Material.ROCK)rock.add(q);
                    }
                    // Full headroom on the central approach, and the same
                    // two-block clearance used for ordinary city circulation.
                    for(int h=2;h<=3;h++){
                        var head=p(u+w,base+h,v);
                        if(occupied.test(head)||masonry.containsKey(head)||
                            !(cut.contains(head)||at(head)==CaveSurvey.Material.AIR)){valid=false;break;}
                        if(at(head)==CaveSurvey.Material.AIR)air.add(head);
                    }
                }
                // A short stepped corbel under each side of the balcony.
                // Its rear must meet real rock, not an earlier excavation.
                for(int w:new int[]{-1,1})for(int step=1;step<=3&&valid;step++){
                    int y=base+1-step;
                    boolean rooted=false;
                    for(int v=face-4+step;v<=front;v++){
                        var q=p(u+w,y,v);
                        if(occupied.test(q)||cut.contains(q)||clear.contains(q)||anchors.contains(q)){valid=false;break;}
                        var m=at(q);
                        if(m==CaveSurvey.Material.ROCK){rooted=true;break;}
                        if(m!=CaveSurvey.Material.AIR){valid=false;break;}
                        if(!masonry.containsKey(q))additions.put(q,step==3?CHISELED_TUFF:POLISHED_DEEPSLATE);
                    }
                    if(!rooted)valid=false;
                }
                if(!valid)continue;
                // The outside corners are crowned by paired low stone
                // posts, leaving the central overlook usable.
                for(int w:new int[]{-1,1}){
                    var q=p(u+w,base+2,face-3);
                    if(at(q)!=CaveSurvey.Material.AIR||occupied.test(q)||clear.contains(q)||masonry.containsKey(q)){valid=false;break;}
                    additions.put(q,CHISELED_STONE_BRICKS);air.remove(q);
                }
                if(!valid)continue;
                var combined=new HashMap<>(masonry);combined.putAll(additions);
                var finished=(CaveSurvey.Terrain)(x,y,z)->cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
                var reached=Walkability.reachable(combined,finished,origin);
                var lookout=p(u,base+1,face-3);
                if(!reached.contains(lookout)||!reached.containsAll(landings))continue;
                masonry.putAll(additions);replace.addAll(rock);clear.addAll(air);
                landings.add(lookout);accepted++;
            }
            return accepted;
        }
        /** Dress the exposed rock itself, tracing the face independently
         * at every pilaster and arch shoulder. These connected frames
         * terminate into natural rock rather than flattening the mountain. */
        int cliffRelief(){
            int count=0;
            for(int story=0;story<levels;story++)for(int off=4;off<=half-3;off+=6)
                for(int sign:new int[]{-1,1}){
                    int u=sign*off,base=story*6,face=-1;
                    for(int v=front;v>=Math.max(1,front-14);v--)
                        if(cut.contains(p(u,base+2,v))&&at(p(u,base+2,v-1))==CaveSurvey.Material.AIR){face=v;break;}
                    if(face<3)continue;
                    var dressed=new HashMap<Pos,Stone>();var projected=new HashMap<Pos,Stone>();
                    boolean valid=true;
                    int piers=0;
                    for(int w=-2;w<=2&&valid;w++)for(int y=1;y<=5;y++){
                        if(Math.abs(w)!=2&&y!=5&&y!=1)continue;
                        // Follow the existing rock face at this height.
                        int v0=-1;
                        for(int v=Math.max(2,face-5);v<=Math.min(front,face+5);v++){
                            var q=p(u+w,base+y,v);
                            if(at(q)==CaveSurvey.Material.ROCK&&at(p(u+w,base+y,v-1))==CaveSurvey.Material.AIR){v0=v;break;}
                        }
                        if(v0<0){if(Math.abs(w)==2&&y>=2&&y<=4)valid=false;continue;}
                        var q=p(u+w,base+y,v0);var lip=p(u+w,base+y,v0-1);
                        if(occupied.test(q)||cut.contains(q)||clear.contains(q)||anchors.contains(q)){valid=false;break;}
                        Stone m=y==1||y==5?CHISELED_TUFF:POLISHED_DEEPSLATE;
                        if(!masonry.containsKey(q))dressed.put(q,m);
                        else if(!masonry.get(q).fullCube()){valid=false;break;}
                        if(Math.abs(w)==2&&y>=2&&y<=4)piers++;
                        // Project coherent capitals and sills, not random
                        // protrusions. Existing balcony floors take priority.
                        if((y==1||y==5)&&!occupied.test(lip)&&!cut.contains(lip)&&
                            !clear.contains(lip)&&!anchors.contains(lip)&&!masonry.containsKey(lip)&&
                            at(lip)==CaveSurvey.Material.AIR)
                            projected.put(lip,y==5?DEEPSLATE_BRICK_SLAB:STONE_BRICKS);
                    }
                    if(!valid||piers!=6||dressed.size()+projected.size()<4)continue;
                    // Every projected block must have its dressed full-block
                    // back support; no alteration of the window opening.
                    boolean supported=true;
                    for(var q:projected.keySet()){
                        var back=new Pos(q.x()+dx,q.y(),q.z()+dz);
                        var m=dressed.getOrDefault(back,masonry.get(back));
                        if(m==null||!m.fullCube()){supported=false;break;}
                    }
                    if(!supported)continue;
                    masonry.putAll(dressed);replace.addAll(dressed.keySet());masonry.putAll(projected);count++;
                }
            return count;
        }
        Optional<Complex> build(){
            int back=front+depth-1;
            // Reject invalid room interiors with cheap exact subset samples before
            // allocating thousands of masonry, excavation and shell coordinates.
            for(int v:new int[]{front,(front+back)/2,back})for(int u:new int[]{-half,0,half})for(int y:new int[]{0,height/2,height}){
                var q=p(u,y,v);
                if(occupied.test(q)||at(q)!=CaveSurvey.Material.ROCK)return Optional.empty();
            }
            // Do not assume a planar cliff surface: choose a room behind
            // the irregular face, and reserve two blocks of host rock.
            for(int v=front-2;v<=back+2;v++)for(int u=-half-2;u<=half+2;u++)for(int y=-2;y<=height+2;y++){
                boolean interior=v>=front&&v<=back&&Math.abs(u)<=half&&y>=0&&y<=height;
                var q=p(u,y,v);
                if(interior){
                    if(occupied.test(q)||at(q)!=CaveSurvey.Material.ROCK)return Optional.empty();
                }else if(v<front&&Math.abs(u)<=1&&y>=0&&y<=4){
                    // The access tunnel passes through the front shell.
                    if(at(q)==CaveSurvey.Material.BLOCKED)return Optional.empty();
                }else {
                    if(at(q)!=CaveSurvey.Material.ROCK)return Optional.empty();
                    shell.add(q);
                }
            }
            for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++)for(int y=0;y<=height;y++){
                boolean entrance=v==front&&Math.abs(u)<=1&&y>=1&&y<=4;
                boolean boundary=y==0||y==height||v==front||v==back||Math.abs(u)==half;
                if(boundary&&!entrance)set(u,y,v,y==0?DEEPSLATE_TILES:
                    y==height?POLISHED_DEEPSLATE:Math.abs(u)%5==0||y%6==0?STONE_BRICKS:DEEPSLATE_BRICKS);
                else if(y%6==0)set(u,y,v,DEEPSLATE_TILES);
                else if(Math.abs(u)==half-2&&(v-front)%5==2&&y%6!=0)
                    set(u,y,v,y%6==1||y%6==5?STONE_BRICKS:POLISHED_DEEPSLATE);
            }
            // Internal stair along one side of the gallery, with uninterrupted
            // ground-floor central processional aisle and a usable upper landing.
            int su=-half+3;
            landings.add(p(0,0,front+3));landings.add(p(0,0,back-2));
            for(int story=0;story<levels-1;story++){
                int base=story*6;
                // Alternate direction and side, leaving each floor with its
                // own central aisle and a continuous staircase network.
                int side=story%2==0?su:half-4;
                for(int k=0;k<=6;k++){
                    int v=front+2+(story%2==0?k:6-k);
                    for(int u=side;u<=side+1;u++){
                        set(u,base+k,v,POLISHED_DEEPSLATE);
                        for(int h=1;h<=3;h++)erase(u,base+k+h,v);
                    }
                }
                landings.add(p(side,base+6,front+2+(story%2==0?6:0)));
                landings.add(p(0,base+6,back-2));
            }
            // Entrance path uses the same floor datum as the street. Rock
            // replacements and natural-air foundations remain distinct.
            for(int v=0;v<front;v++)for(int u=-1;u<=1;u++){
                var floor=p(u,0,v);
                if(at(floor)==CaveSurvey.Material.ROCK){
                    masonry.put(floor,STONE_BRICKS);replace.add(floor);
                    var anchor=p(u,-1,v);if(at(anchor)!=CaveSurvey.Material.ROCK)return Optional.empty();anchors.add(anchor);
                }else if(at(floor)==CaveSurvey.Material.AIR){
                    masonry.put(floor,STONE_BRICKS);if(!support(floor))return Optional.empty();
                }else return Optional.empty();
                for(int y=1;y<=4;y++){
                    var q=p(u,y,v);
                    if(at(q)==CaveSurvey.Material.ROCK)cut.add(q);
                    else if(at(q)==CaveSurvey.Material.AIR)clear.add(q);
                    else return Optional.empty();
                }
            }
            // Furnish rooms deep inside the cliff, retaining the central
            // stair and door axes. Restore the original geometry if any
            // furnishing impedes access to an existing landing.
            if(half>=9){
                var original=new HashMap<>(masonry);
                for(int story=0;story<levels;story++)
                    AncientInteriors.furnish(masonry,p(0,story*6,back-7),7,
                        story%2==0?AncientInteriors.Program.RESIDENCE:AncientInteriors.Program.ARCHIVE,false);
                CaveSurvey.Terrain finished=(x,y,z)->{
                    int v=(x-origin.x())*dx+(z-origin.z())*dz;
                    int u=-(x-origin.x())*dz+(z-origin.z())*dx;
                    int h=y-origin.y();
                    return v>=front&&v<=back&&Math.abs(u)<=half&&h>=0&&h<=height||
                        cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
                };
                if(!Walkability.reachable(masonry,finished,origin).containsAll(landings)){
                    masonry.clear();masonry.putAll(original);
                }
            }
            // Carved transverse ribs are part of the room architecture.
            if(half>=9){
                var original=new HashMap<>(masonry);
                for(int story=0;story<levels;story++)
                    VaultedHall.furnish(masonry,p(0,story*6,back-7),dx,dz,half-2,5,6,story==0);
                CaveSurvey.Terrain finished=(x,y,z)->{
                    int v=(x-origin.x())*dx+(z-origin.z())*dz;
                    int u=-(x-origin.x())*dz+(z-origin.z())*dx;
                    int h=y-origin.y();
                    return v>=front&&v<=back&&Math.abs(u)<=half&&h>=0&&h<=height||cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
                };
                if(!Walkability.reachable(masonry,finished,origin).containsAll(landings)){masonry.clear();masonry.putAll(original);}
            }
            // Deep excavations contain a sequence of connected rooms,
            // not an uninterrupted rectangular hall on every floor.
            // A transverse carved screen leaves a broad central arch
            // and two subsidiary aisles through the stone.
            if(half>=11&&depth>=24){
                for(int story=0;story<levels;story++){
                    int base=story*6;
                    int v=front+depth/2;
                    var additions=new HashMap<Pos,Stone>();
                    for(int u=-half+1;u<half;u++){
                        int distance=Math.min(Math.abs(u),Math.min(Math.abs(u-half/2),Math.abs(u+half/2)));
                        for(int y=1;y<=5;y++){
                            int aperture=y<=3?2:y==4?1:0;
                            if(distance<=aperture)continue;
                            var q=p(u,base+y,v);
                            if(masonry.containsKey(q))continue;
                            additions.put(q,y==1?CHISELED_TUFF:y==5?STONE_BRICKS:POLISHED_DEEPSLATE);
                        }
                    }
                    var combined=new HashMap<>(masonry);combined.putAll(additions);
                    CaveSurvey.Terrain finished=(x,y,z)->{
                        int vv=(x-origin.x())*dx+(z-origin.z())*dz;
                        int uu=-(x-origin.x())*dz+(z-origin.z())*dx;
                        int h=y-origin.y();
                        return vv>=front&&vv<=back&&Math.abs(uu)<=half&&h>=0&&h<=height||
                            cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
                    };
                    if(Walkability.reachable(combined,finished,origin).containsAll(landings))
                        masonry.putAll(additions);
                }
            }
            // Exact interior classification after stair/headroom edits.
            for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++)for(int y=0;y<=height;y++){
                var q=p(u,y,v);
                if(masonry.containsKey(q))replace.add(q);else cut.add(q);
            }
            // Every rock tunnel cut has a checked neighborhood. Reserve
            // unchanged rock and air but never excavate a protected voxel.
            for(var q:List.copyOf(cut)){
                int v=(q.x()-origin.x())*dx+(q.z()-origin.z())*dz;
                if(v>=front)continue;
                for(int i=-2;i<=2;i++)for(int j=-2;j<=2;j++)for(int k=-2;k<=2;k++){
                    var n=new Pos(q.x()+i,q.y()+j,q.z()+k);
                    if(cut.contains(n)||masonry.containsKey(n))continue;
                    var m=at(n);
                    if(m==CaveSurvey.Material.ROCK)shell.add(n);
                    else if(m==CaveSurvey.Material.AIR)clear.add(n);
                    else return Optional.empty();
                }
            }
            int windows=cliffWindows();
            if(windows>0&&Boolean.getBoolean("frostinferno.worldgenDebug"))
                System.out.println("FROST_CLIFF_WINDOWS count="+windows);
            exposedPortal();
            int balconies=cliffBalconies();
            if(balconies>0&&Boolean.getBoolean("frostinferno.worldgenDebug"))System.out.println("FROST_CLIFF_BALCONIES count="+balconies);
            int relief=cliffRelief();
            if(relief>0&&Boolean.getBoolean("frostinferno.worldgenDebug"))System.out.println("FROST_CLIFF_RELIEF bays="+relief);
            shell.removeAll(cut);shell.removeAll(masonry.keySet());
            anchors.removeAll(masonry.keySet());anchors.removeAll(cut);
            clear.removeAll(cut);clear.removeAll(masonry.keySet());
            CaveSurvey.Terrain finished=(x,y,z)->cut.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:terrain.at(x,y,z);
            var reached=Walkability.reachable(masonry,finished,origin);
            if(!reached.containsAll(landings))return Optional.empty();
            return Optional.of(new Complex(new CityBlueprint.Piece(masonry,clear,anchors),
                new CityBlueprint.RockWorks(cut,replace,shell),origin,landings));
        }
    }
    public static Optional<Complex> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int halfWidth,int depth){
        return fit(terrain,street,dx,dz,front,halfWidth,depth,2);
    }
    public static Optional<Complex> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int halfWidth,int depth,int levels){
        return fit(terrain,street,dx,dz,front,halfWidth,depth,levels,q->false);
    }
    static Optional<Complex> fit(CaveSurvey.Terrain terrain,Pos street,int dx,int dz,int front,int halfWidth,int depth,int levels,java.util.function.Predicate<Pos> occupied){
        if(Math.abs(dx)+Math.abs(dz)!=1||front<4||front>40||halfWidth<6||halfWidth>16||depth<13||depth>32||levels<2||levels>4)
            throw new IllegalArgumentException("Invalid cliff arcade dimensions");
        return new Builder(terrain,street,dx,dz,front,halfWidth,depth,levels,occupied).build();
    }
}
