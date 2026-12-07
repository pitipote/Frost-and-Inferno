package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Vanilla-jigsaw-inspired assembly of complete, independently owned
 * room pieces. No interior fitting into overlapping exterior shells.
 * The piece graph, including vertical circulation, precedes block emission.
 * This is a custom voxel template system, not Minecraft's JigsawPlacement API. */
final class TemplateCapital {
    private TemplateCapital(){}
    enum Kind { NAVE, SANCTUARY, ARCHIVE, RESIDENCE, WORKSHOP, GUARD, VESTIBULE }
    record Lot(int x0,int x1,int z0,int z1,int floors,int height,int side,int roof,Kind use){}
    record Room(int x0,int x1,int z0,int z1,int y,int h,Kind kind,
                boolean north,boolean south,boolean west,boolean east,int variant){}
    static ReferenceAcropolis.Design generate(int ox,int oy,int oz,long seed){
        return new Build(ox,oy,oz,seed).build();
    }
    private static final class Build{
        final int ox,oy,oz;final SplittableRandom rng;
        Map<Pos,Stone> blocks=new HashMap<>();
        final Map<Pos,Stone> stairs=new HashMap<>();
        final Set<Pos> stairAir=new HashSet<>(),owned=new HashSet<>(),wall=new HashSet<>(),
            openings=new HashSet<>(),floorCells=new HashSet<>(),foundations=new HashSet<>(),
            street=new HashSet<>(),roomAir=new HashSet<>(),doorFloors=new HashSet<>();
        final List<Pos> landings=new ArrayList<>();
        final List<Room> pieces=new ArrayList<>();
        final List<Lot> lots=new ArrayList<>();
        final Set<Pos> galleryFloors=new HashSet<>(),galleryAir=new HashSet<>();
        int doubleHeightHalls=0;
        final Map<Kind,Integer> counts=new EnumMap<>(Kind.class);
        Build(int x,int y,int z,long seed){ox=x;oy=y;oz=z;rng=new SplittableRandom(seed);}
        Pos p(int x,int y,int z){return new Pos(ox+x,oy+y,oz+z);}
        void road(int x0,int x1,int z0,int z1){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                Pos q=p(x,0,z);street.add(q);foundations.add(q);
                blocks.put(q,Math.abs(x)==4||Math.abs(x)==7?POLISHED_DEEPSLATE:
                    Math.abs(x)==2?POLISHED_BLACKSTONE_BRICKS:
                    Math.floorMod(z,9)==0&&Math.abs(x)<=1?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES);
            }
        }
        void lot(Lot l){
            for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++){
                if(street.contains(p(x,0,z))||!owned.add(p(x,0,z)))
                    throw new AssertionError("Overlapping template parcel "+l);
                foundations.add(p(x,0,z));
            }
            lots.add(l);
        }
        // A 12- or 16-step spiral around an empty central well.
        // Every tread and its headroom are reserved BEFORE any room voxels.
        void stairs(Lot l,int base){
            int cx=(l.x0+l.x1)/2,cz=l.side==0?l.z0+6:(l.z0+l.z1)/2;
            int side=l.height/4;
            int sx=cx+5,sz=cz-2;
            if(l.side>0)sx=cx+5;
            if(l.side<0)sx=cx-5-side;
            for(int k=0;k<=l.height;k++){
                int edge=Math.min(3,k/side),i=k-edge*side;
                int x=sx,z=sz;
                switch(edge){
                    case 0 -> x+=i;
                    case 1 -> {x+=side;z+=i;}
                    case 2 -> {x+=side-i;z+=side;}
                    case 3 -> z+=side-i;
                }
                Pos tread=p(x,base+k,z);
                stairs.put(tread,POLISHED_DEEPSLATE);
                for(int h=1;h<=3;h++)stairAir.add(p(x,base+k+h,z));
                // Solid masonry stringer supports the steps and is not
                // a later operation that cuts an unrelated room.
                // One-block continuous stepped stringer joins each
                // tread to its predecessor. Full-height columns on an
                // upper flight would bury the previous flight's headroom.
                if(k>0)stairs.putIfAbsent(p(x,base+k-1,z),DEEPSLATE_BRICKS);
                // Outside companion lane and square corner landings.
                // The inner lane remains the certified reference path.
                int[] dx={0,1,0,-1},dz={-1,0,1,0};
                var offsets=new ArrayList<int[]>();offsets.add(new int[]{dx[edge],dz[edge]});
                if(k%side==0){
                    int previous=(edge+3)%4;
                    if(k==l.height)previous=0;
                    offsets.add(new int[]{dx[previous],dz[previous]});
                    offsets.add(new int[]{dx[edge]+dx[previous],dz[edge]+dz[previous]});
                }
                for(var off:offsets){
                    Pos extra=p(x+off[0],base+k,z+off[1]);
                    stairs.put(extra,k%side==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                    if(k>0)stairs.putIfAbsent(p(x+off[0],base+k-1,z+off[1]),DEEPSLATE_BRICKS);
                    for(int h=1;h<=3;h++)stairAir.add(p(x+off[0],base+k+h,z+off[1]));
                }
                if(k==0||k==l.height)landings.add(tread);
            }
            // Central carved newel, continuously supported from floor
            // to floor and kept outside both walking lanes.
            for(int h=1;h<l.height;h++)stairs.put(p(sx+1,base+h,sz+1),
                h==1||h==l.height-1?CHISELED_TUFF_BRICKS:
                h==2||h==l.height-2?POLISHED_DEEPSLATE:POLISHED_BASALT);
        }
        void planLot(Lot l){
            int cz=(l.z0+l.z1)/2,cx=(l.x0+l.x1)/2;
            // Each floor owns its own bottom slab; ceiling is the next
            // floor's slab. Each room owns both walls at matched portals.
            for(int f=0;f<l.floors;f++){
                int y=f*l.height,variant=rng.nextInt(4);
                Kind front=f==0?l.use:f%3==0?Kind.ARCHIVE:Kind.RESIDENCE;
                Kind rear=f==0?switch(l.use){
                    case NAVE -> Kind.SANCTUARY;case GUARD -> Kind.WORKSHOP;
                    case RESIDENCE -> Kind.RESIDENCE;default -> Kind.ARCHIVE;
                }:f%3==1?Kind.GUARD:f%3==2?Kind.ARCHIVE:Kind.SANCTUARY;
                if(l.side==0){
                    // Rear stair tower and a full-depth royal chamber:
                    // a long nave rather than two shallow end slices.
                    int seam=l.z0+12;
                    pieces.add(new Room(l.x0,l.x1,l.z0,seam,y,l.height,Kind.VESTIBULE,false,true,false,false,variant));
                    if(f==0){
                        // Two storeys belong to a single monumental nave.
                        // The mezzanine is an independently authored ring,
                        // not an accidental hole punched through a slab.
                        pieces.add(new Room(l.x0,l.x1,seam+1,l.z1,0,2*l.height,Kind.NAVE,true,true,false,false,variant));
                        doubleHeightHalls++;
                        reserveGallery(l);
                    }else if(f!=1)planChambers(l,seam+1,l.z1,y,f%3==0?Kind.SANCTUARY:Kind.ARCHIVE,true,false,variant);
                    if(f<l.floors-1)stairs(l,y);
                    doorFloors.add(p(cx,y,seam));doorFloors.add(p(cx,y,seam+1));
                    if(f==0)doorFloors.add(p(cx,0,l.z1));
                    continue;
                }
                planChambers(l,l.z0,cz-7,y,rear,false,true,variant);
                pieces.add(new Room(l.x0,l.x1,cz-6,cz+6,y,l.height,Kind.VESTIBULE,true,true,
                    f==0&&l.side>0,f==0&&l.side<0,variant));
                planChambers(l,cz+7,l.z1,y,front,true,f==0&&l.side==0,variant);
                if(f<l.floors-1)stairs(l,y);
                for(int z:new int[]{cz-7,cz-6,cz+6,cz+7})doorFloors.add(p(cx,y,z));
                if(f==0){
                    if(l.side==0)doorFloors.add(p(cx,0,l.z1));
                    else doorFloors.add(p(l.side>0?l.x0:l.x1,0,cz));
                }
            }
        }
        void planChambers(Lot l,int z0,int z1,int y,Kind use,boolean north,boolean south,int variant){
            int cx=(l.x0+l.x1)/2;
            if(use==Kind.NAVE||use==Kind.SANCTUARY||use==Kind.ARCHIVE&&variant%2==0){
                pieces.add(new Room(l.x0,l.x1,z0,z1,y,l.height,use,north,south,false,false,variant));
                return;
            }
            // Small functional chambers are real enclosed volumes, joined
            // to a central corridor by matched horizontal sockets.
            int cz=(z0+z1)/2;
            pieces.add(new Room(cx-3,cx+3,z0,z1,y,l.height,Kind.VESTIBULE,north,south,true,true,variant));
            pieces.add(new Room(l.x0,cx-4,z0,z1,y,l.height,use,false,false,false,true,variant));
            pieces.add(new Room(cx+4,l.x1,z0,z1,y,l.height,
                use==Kind.RESIDENCE&&variant==1?Kind.WORKSHOP:use,false,false,true,false,(variant+1)%4));
            for(int x:new int[]{cx-4,cx-3,cx+3,cx+4})doorFloors.add(p(x,y,cz));
        }
        boolean exterior(Room r,int x){
            return lots.stream().anyMatch(l->r.z0>=l.z0&&r.z1<=l.z1&&r.x0>=l.x0&&r.x1<=l.x1&&
                (x<=l.x0+1||x>=l.x1-1));
        }
        boolean exteriorZ(Room r,int z){
            return lots.stream().anyMatch(l->r.z0>=l.z0&&r.z1<=l.z1&&r.x0>=l.x0&&r.x1<=l.x1&&
                (z<=l.z0+1||z>=l.z1-1));
        }
        boolean portal(Room r,int x,int y,int z){
            int cx=(r.x0+r.x1)/2,cz=(r.z0+r.z1)/2,h=y-r.y;
            if(r.kind==Kind.NAVE&&r.h>=24&&r.north&&z<=r.z0+1&&h>=17&&h<=21)
                return Math.abs(x-cx)<=(h<=20?1:0);
            if(h<1||h>5)return false;
            int w=h<=4?1:0;
            return (r.north&&z<=r.z0+1||r.south&&z>=r.z1-1)&&Math.abs(x-cx)<=w||
                (r.west&&x<=r.x0+1||r.east&&x>=r.x1-1)&&Math.abs(z-cz)<=w;
        }
        boolean window(Room r,int x,int y,int z){
            // Only an exterior face has windows. Internal connectors
            // are authored doors, never accidental window-to-wall seams.
            int h=y-r.y,cx=(r.x0+r.x1)/2,cz=(r.z0+r.z1)/2;
            // Tall halls have two independently framed window tiers,
            // not a thirty-block slit.
            if(r.kind==Kind.NAVE&&r.h>=24){
                if(h==15||h==16||h==17)return false;
                h=(h-1)%16+1;
                if(h<4||h>13)return false;
            }
            if(h<3||h>r.h-3||r.kind==Kind.VESTIBULE&&h<5)return false;
            boolean xedge=x<=r.x0+1||x>=r.x1-1;
            boolean zedge=z<=r.z0+1||z>=r.z1-1;
            if(xedge&&zedge)return false;
            if(!(xedge&&exterior(r,x)||zedge&&exteriorZ(r,z)))return false;
            int axis=xedge?z-cz:x-cx,bay=Math.abs(Math.floorMod(axis+3,7)-3);
            int w=r.kind==Kind.GUARD?0:r.kind==Kind.NAVE||r.kind==Kind.SANCTUARY?2:1;
            int tier=r.kind==Kind.NAVE&&r.h>=24?16:r.h;
            if(h>=tier-4)w=Math.min(w,1);
            if(h==tier-3)w=0;
            if(r.kind==Kind.NAVE&&bay==0&&h>=5&&h<=tier-5)return false;
            return bay<=w;
        }
        void detail(Room r,int x,int y,int z,Stone m){
            Pos q=p(x,y,z);
            int cx=(r.x0+r.x1)/2,cz=(r.z0+r.z1)/2,h=y-r.y;
            // Each template owns a clear approach from its centre to
            // every enabled socket. Furniture and relief never occupy
            // that approach, even in narrow asymmetrical rooms.
            if(h>=1&&h<=3&&(
                Math.abs(x-cx)<=1&&Math.abs(z-cz)<=1||
                Math.abs(x-cx)<=1&&(r.north&&z<=cz||r.south&&z>=cz)||
                Math.abs(z-cz)<=1&&(r.west&&x<=cx||r.east&&x>=cx)))return;
            if(x<=r.x0+1||x>=r.x1-1||z<=r.z0+1||z>=r.z1-1||
                y<=r.y||y>=r.y+r.h||stairAir.contains(q)||stairs.containsKey(q)||galleryAir.contains(q)||galleryFloors.contains(q)||
                blocks.containsKey(q))return;
            blocks.put(q,m);
        }
        void emit(Room r){
            int cx=(r.x0+r.x1)/2,cz=(r.z0+r.z1)/2;
            int w=(r.x1-r.x0)/2,depth=r.z1-r.z0;
            counts.merge(r.kind,1,Integer::sum);
            for(int x=r.x0;x<=r.x1;x++)for(int z=r.z0;z<=r.z1;z++){
                int a=Math.abs(x-cx),b=Math.abs(z-cz);
                Pos q=p(x,r.y,z);
                if(!stairAir.contains(q)){
                    Stone tile=(x<=r.x0+2||x>=r.x1-2||z<=r.z0+2||z>=r.z1-2)?POLISHED_DEEPSLATE:
                        a==2?POLISHED_BLACKSTONE_BRICKS:
                        r.kind==Kind.NAVE&&a+b==4?POLISHED_ANDESITE:
                        r.kind==Kind.SANCTUARY&&a+b==3?CHISELED_TUFF_BRICKS:
                        a<=1&&b%5==0?CHISELED_TUFF_BRICKS:
                        r.variant==1&&r.kind==Kind.ARCHIVE?DEEPSLATE_BRICKS:
                        r.variant==2&&a+b==Math.max(3,w-3)?POLISHED_TUFF:DEEPSLATE_TILES;
                    blocks.put(q,tile);floorCells.add(q);
                }
                for(int y=r.y+1;y<r.y+r.h;y++){
                    int d=Math.min(Math.min(x-r.x0,r.x1-x),Math.min(z-r.z0,r.z1-z)),h=y-r.y;
                    Pos pos=p(x,y,z);
                    if(d>1){roomAir.add(pos);continue;}
                    if(portal(r,x,y,z)||window(r,x,y,z)){
                        openings.add(pos);roomAir.add(pos);continue;
                    }
                    // Exterior reveal belongs to one wall plane;
                    // continuous inner plane remains unless a real window.
                    if(d==0&&(x==r.x0||x==r.x1)&&exterior(r,x)&&Math.abs(Math.floorMod(z-cz+3,7)-3)<=1&&h>=3&&h<=r.h-3){
                        openings.add(pos);continue;
                    }
                    if(stairAir.contains(pos)||stairs.containsKey(pos))
                        throw new AssertionError("Stair intersects template wall "+pos);
                    wall.add(pos);
                    int axis=x<=r.x0+1||x>=r.x1-1?z-cz:x-cx;
                    int bay=Math.abs(Math.floorMod(axis+3,7)-3);
                    blocks.put(pos,h==1||h>=r.h-2?POLISHED_DEEPSLATE:
                        bay==3?POLISHED_BASALT:bay==2&&h==2?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                }
            }
            // Deep inner reveals, sills, jambs and moulded crowns
            // match the exterior apertures. Framing is physically inset
            // from the two-block outer wall, never a flat color pattern.
            for(int side:new int[]{-1,1}){
                int outer=side<0?r.x0:r.x1;
                if(!exterior(r,outer))continue;
                int x=outer-side*2;
                for(int z=r.z0+2;z<=r.z1-2;z++){
                    if((side<0?r.west:r.east)&&Math.abs(z-cz)<=3)continue;
                    int bay=Math.abs(Math.floorMod(z-cz+3,7)-3);
                    int aperture=r.kind==Kind.NAVE||r.kind==Kind.SANCTUARY?2:r.kind==Kind.GUARD?0:1;
                    if(bay==aperture+1){
                        for(int h=1;h<r.h;h++)detail(r,x,r.y+h,z,
                            h==1||h==r.h-2?CHISELED_TUFF_BRICKS:
                            h==2||h>=r.h-3?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    }else if(bay<=aperture){
                        detail(r,x,r.y+1,z,POLISHED_BLACKSTONE_BRICKS);
                        detail(r,x,r.y+2,z,DEEPSLATE_BRICK_SLAB);
                        detail(r,x,r.y+r.h-2,z,POLISHED_DEEPSLATE);
                        if(bay>=1)detail(r,x,r.y+r.h-3,z,DEEPSLATE_BRICK_SLAB);
                    }
                }
            }
            // Complete room-specific architectural composition. No use of
            // InteriorGrammar or AncientInteriors. Never touch the portals.
            if(r.kind!=Kind.VESTIBULE){
                int pier=r.kind==Kind.NAVE?Math.min(9,w-4):w>=13?w-4:w-3;
                for(int z=r.z0+3;z<=r.z1-3;z+=r.variant==2?5:7){
                    if(Math.abs(z-cz)<2||r.west||r.east)continue;
                    for(int sign:new int[]{-1,1}){
                        int x=cx+sign*pier;
                        for(int h=1;h<r.h;h++)detail(r,x,r.y+h,z,
                            h==1||h==r.h-2?CHISELED_TUFF_BRICKS:h==2||h>=r.h-3?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                        for(int dz:new int[]{-1,1})detail(r,x,r.y+1,z+dz,DEEPSLATE_TILE_SLAB);
                        for(int i=1;i<=pier;i++){
                            int h=r.h-1-(int)Math.round(Math.pow(i/(double)pier,1.7)*(r.kind==Kind.NAVE?10:4));
                            for(int yy=h;yy<r.h;yy++)detail(r,cx+sign*i,r.y+yy,z,yy==h?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                        }
                    }
                    detail(r,cx,r.y+r.h-1,z,CHISELED_TUFF_BRICKS);
                }
                // Furnish complete recessed side bays with deterministic
                // purpose-specific groupings, not scattered single props.
                for(int sign:new int[]{-1,1})for(int z=r.z0+3;z<=r.z1-3;z+=5){
                    int x=cx+sign*Math.max(2,w-3),y=r.y;
                    if(Math.abs(z-cz)<=2&&(r.west||r.east))continue;
                    if(r.kind==Kind.ARCHIVE){
                        for(int j:new int[]{-1,1})for(int h=1;h<=4;h++)detail(r,x,y+h,z+j,POLISHED_DEEPSLATE);
                        detail(r,x,y+1,z,CHISELED_STONE_BRICKS);detail(r,x,y+2,z,DEEPSLATE_TILE_SLAB);
                        detail(r,x,y+4,z,DEEPSLATE_BRICKS);
                    }else if(r.kind==Kind.RESIDENCE){
                        for(int j=-1;j<=1;j++)detail(r,x,y+1,z+j,DEEPSLATE_TILE_SLAB);
                        detail(r,x-sign*2,y+1,z,POLISHED_DEEPSLATE);
                        detail(r,x-sign*2,y+2,z,DEEPSLATE_TILE_SLAB);
                    }else if(r.kind==Kind.WORKSHOP||r.kind==Kind.GUARD){
                        detail(r,x,y+1,z,POLISHED_BLACKSTONE_BRICKS);
                        detail(r,x,y+2,z,ANVIL);detail(r,x,y+1,z+1,CAULDRON);
                        detail(r,x-sign,y+1,z-1,DEEPSLATE_TILE_SLAB);
                    }else{
                        detail(r,x,y+1,z,POLISHED_BLACKSTONE_BRICKS);
                        detail(r,x,y+2,z,CHISELED_TUFF_BRICKS);
                        detail(r,x,y+3,z,CHISELED_POLISHED_BLACKSTONE);
                    }
                }
            }else{
                // Long cross-corridor: coffered stone ceiling and wall
                // jambs frame the staircase without obstructing its core.
                for(int x=r.x0+3;x<=r.x1-3;x+=5){
                    for(int z=r.z0+2;z<=r.z1-2;z++)
                        detail(r,x,r.y+r.h-1,z,POLISHED_DEEPSLATE);
                }
            }
            // Carved end-wall composition: side niches and paired
            // recessed memorial plinths frame the nave's doorway.
            if(r.kind==Kind.NAVE&&depth>=10){
                for(int side:new int[]{-1,1}){
                    int x=cx+side*5,z=r.z0+2;
                    for(int u=-2;u<=2;u++)for(int v=0;v<=2;v++)
                        detail(r,x+u,r.y+1,z+v,POLISHED_BLACKSTONE_BRICKS);
                    for(int u:new int[]{-2,2})for(int h=2;h<=7;h++)
                        detail(r,x+u,r.y+h,z, h==2||h==7?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE);
                    for(int u=-1;u<=1;u++)detail(r,x+u,r.y+7,z,DEEPSLATE_BRICKS);
                    detail(r,x,r.y+2,z+1,CHISELED_POLISHED_BLACKSTONE);
                }
            }
            sculpt(r);
            landings.add(p(cx,r.y,cz));
        }
        // Every treatment belongs to the room buffer, so ornament can
        // never overwrite neighboring templates or their reserved sockets.
        void sculpt(Room r){
            int cx=(r.x0+r.x1)/2,cz=(r.z0+r.z1)/2;
            int w=(r.x1-r.x0)/2,d=(r.z1-r.z0)/2,H=r.h,y=r.y;
            if(w<5||d<4)return;
            switch(r.kind){
                case NAVE -> {
                    // The nave is surrounded by a second, lower arcade
                    // with layered plinth, shaft, impost and arch.
                    for(int z=r.z0+3;z<=r.z1-3;z+=6){
                        for(int sign:new int[]{-1,1}){
                            int x=cx+sign*9;
                            for(int h=1;h<=15;h++){
                                detail(r,x,y+h,z,h==1||h==14?CHISELED_TUFF_BRICKS:
                                    h<=3||h>=12?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                                if(h<=2||h>=12)detail(r,x+sign,y+h,z,POLISHED_DEEPSLATE);
                                if(h<=2||h>=13)detail(r,x,y+h,z+1,DEEPSLATE_BRICKS);
                            }
                            for(int u=9;u<=w-3;u++){
                                int h=15-(int)Math.round(Math.pow((u-9)/(double)Math.max(1,w-12),2)*5);
                                detail(r,cx+sign*u,y+h,z,POLISHED_DEEPSLATE);
                                detail(r,cx+sign*u,y+h+1,z,DEEPSLATE_BRICKS);
                            }
                        }
                    }
                    // Deeply articulated high clerestory and upper cornice.
                    for(int side:new int[]{-1,1})for(int z=r.z0+2;z<=r.z1-2;z++){
                        int x=cx+side*(w-3);
                        for(int h:new int[]{14,15,28,29})if(h<H-1)
                            detail(r,x,y+h,z,h%2==0?POLISHED_DEEPSLATE:DEEPSLATE_TILE_SLAB);
                    }
                    // Broad ceiling coffers rather than an empty flat lid.
                    for(int x=cx-7;x<=cx+7;x+=7)for(int z=r.z0+3;z<=r.z1-3;z+=5){
                        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)
                            if(Math.abs(a)==2||Math.abs(b)==2)
                                detail(r,x+a,y+H-2,z+b,POLISHED_DEEPSLATE);
                        detail(r,x,y+H-3,z,CHISELED_TUFF_BRICKS);
                        detail(r,x,y+H-2,z,DEEPSLATE_BRICKS);
                    }
                }
                case ARCHIVE -> {
                    // Tall recessed stone cabinets; an open shelf bay
                    // is bordered on all four sides by actual masonry.
                    for(int side:new int[]{-1,1})for(int z=r.z0+4;z<=r.z1-4;z+=5){
                        if(Math.abs(z-cz)<=3&&(r.west||r.east))continue;
                        int x=cx+side*(w-3);
                        for(int a:new int[]{-1,1})for(int h=1;h<=Math.min(H-3,8);h++)
                            detail(r,x,y+h,z+a,h==1||h==8?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE);
                        for(int h:new int[]{1,3,5,8})if(h<H-2)
                            detail(r,x,y+h,z,h==8?DEEPSLATE_BRICKS:DEEPSLATE_TILE_SLAB);
                        for(int h=1;h<=Math.min(H-3,8);h++)
                            detail(r,x+side,y+h,z,DEEPSLATE_BRICKS);
                    }
                    // Reading tables in the side aisle only, with
                    // coherent three-block stone seats.
                    for(int side:new int[]{-1,1}){
                        int x=cx+side*Math.max(3,w/2);
                        if(Math.abs(x-cx)<3)continue;
                        for(int z=cz-1;z<=cz+1;z++){
                            detail(r,x,y+1,z,POLISHED_BLACKSTONE_BRICKS);
                            detail(r,x,y+2,z,DEEPSLATE_TILE_SLAB);
                        }
                    }
                }
                case SANCTUARY -> {
                    int z=r.south?r.z0+3:r.z1-3;
                    for(int side:new int[]{-1,1}){
                        int x=cx+side*Math.max(3,w/2);
                        for(int a=-2;a<=2;a++)for(int b=-1;b<=1;b++)
                            detail(r,x+a,y+1,z+b,POLISHED_BLACKSTONE_BRICKS);
                        for(int h=2;h<=5;h++)detail(r,x,y+h,z,h==3?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE);
                        for(int a:new int[]{-2,2})for(int h=2;h<=7&&h<H-1;h++)
                            detail(r,x+a,y+h,z,POLISHED_BASALT);
                        for(int a=-2;a<=2;a++)detail(r,x+a,y+7,z,DEEPSLATE_BRICKS);
                    }
                }
                case RESIDENCE,WORKSHOP,GUARD -> {
                    // Recessed end niches with built-in benches and
                    // differentiated low ceiling alcoves.
                    for(int side:new int[]{-1,1}){
                        int x=cx+side*Math.max(3,w-3);
                        for(int z:new int[]{r.z0+3,r.z1-3}){
                            if(Math.abs(z-cz)<=2&&(r.west||r.east))continue;
                            for(int a=-1;a<=1;a++)detail(r,x,y+1,z+a,DEEPSLATE_TILE_SLAB);
                            for(int h=2;h<=4;h++)for(int a:new int[]{-2,2})
                                detail(r,x,y+h,z+a,POLISHED_DEEPSLATE);
                            for(int a=-2;a<=2;a++)detail(r,x,y+5,z+a,DEEPSLATE_BRICKS);
                        }
                    }
                }
                default -> {}
            }
        }
        void reserveGallery(Lot l){
            int y=l.height,z0=l.z0+13,z1=l.z1;
            for(int x=l.x0+2;x<=l.x1-2;x++)for(int z=z0+2;z<=z1-2;z++){
                if(z>z0+3&&Math.abs(x)<12)continue;
                if(z==z0+3&&Math.abs(x)<=12||Math.abs(x)==12&&z>z0+3)continue;
                var q=p(x,y,z);galleryFloors.add(q);
                for(int h=1;h<=3;h++)galleryAir.add(p(x,y+h,z));
            }
            // The paired upper socket is the only opening in the wall.
            for(int x=-1;x<=1;x++)for(int z=z0;z<=z0+1;z++){
                galleryFloors.add(p(x,y,z));
                for(int h=1;h<=3;h++)galleryAir.add(p(x,y+h,z));
            }
        }
        void royalGallery(Lot l){
            if(l.side!=0)return;
            int y=l.height,z0=l.z0+13,z1=l.z1;
            for(var q:galleryFloors)blocks.put(q,POLISHED_DEEPSLATE);
            for(int x=l.x0+2;x<=l.x1-2;x++)for(int z=z0+3;z<=z1-2;z++){
                boolean rail=z==z0+3&&Math.abs(x)<=12||Math.abs(x)==12&&z>z0+3;
                if(!rail)continue;
                Pos q=p(x,y,z);
                blocks.put(q,POLISHED_BLACKSTONE_BRICKS);
                Pos cap=p(x,y+1,z);
                if(!openings.contains(cap)&&!blocks.containsKey(cap))
                    blocks.put(cap,DEEPSLATE_BRICK_WALL);
            }
            landings.add(p(0,y,z0+1));
        }
        void roof(Lot l){
            int y=l.floors*l.height,cx=(l.x0+l.x1)/2,cz=(l.z0+l.z1)/2;
            for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++)
                blocks.put(p(x,y,z),DEEPSLATE_TILES);
            if(l.roof==0){
                for(int x=l.x0;x<=l.x1;x++)for(int z=l.z0;z<=l.z1;z++)
                    if((x==l.x0||x==l.x1||z==l.z0||z==l.z1)&&Math.floorMod(x+z,3)!=1)
                        blocks.put(p(x,y+1,z),DEEPSLATE_BRICK_WALL);
            }else{
                int rx=(l.x1-l.x0)/2,rz=(l.z1-l.z0)/2,ht=l.roof==2?Math.min(rx,rz)+3:7;
                for(int h=1;h<=ht;h++){
                    double t=h/(double)ht;
                    int a=l.roof==2?(int)Math.round(rx*Math.sqrt(1-t*t)):Math.max(1,rx-h);
                    int b=l.roof==2?(int)Math.round(rz*Math.sqrt(1-t*t)):Math.max(1,rz-h/2);
                    for(int x=-a;x<=a;x++)for(int z=-b;z<=b;z++)
                        if(Math.abs(x)>=Math.max(0,a-1)||Math.abs(z)>=Math.max(0,b-1)||h==ht)
                            blocks.put(p(cx+x,y+h,cz+z),DEEPSLATE_TILES);
                }
            }
        }
        // Facade pieces follow the real wall faces and room apertures.
        // Projecting courses begin above public headroom. All additions
        // are attached to a solid parent face and checked for collisions.
        void facade(Lot l){
            int cx=(l.x0+l.x1)/2,cz=(l.z0+l.z1)/2,top=l.floors*l.height;
            int style=l.side==0?2:l.roof==2?1:0;
            for(int face=0;face<4;face++){
                int dx=face==0?-1:face==1?1:0,dz=face==2?-1:face==3?1:0;
                int edge=dx<0?l.x0:dx>0?l.x1:dz<0?l.z0:l.z1;
                int lo=dx!=0?l.z0:l.x0,hi=dx!=0?l.z1:l.x1;
                int mid=(lo+hi)/2;
                for(int u=lo+1;u<hi;u++)for(int h=4;h<=top;h++){
                    int x=dx!=0?edge:u,z=dx!=0?u:edge;
                    Pos parent=p(x,h,z);
                    Stone old=blocks.get(parent);
                    if(old==null||!old.fullCube())continue;
                    int level=h%l.height;
                    int pitch=style==2?9:style==1?7:5;
                    int phase=Math.floorMod(u-mid,pitch);
                    boolean pilaster=phase==pitch/2||u==lo+1||u==hi-1;
                    boolean band=level==0||level==l.height-1||level==1&&h>4;
                    boolean plinth=pilaster&&(level==2||level>=l.height-3);
                    if(!pilaster&&!band&&!plinth)continue;
                    // The city gate and occupied passage mouths retain
                    // their complete clearance and unchanged portal shape.
                    if(Math.abs(u-mid)<=2&&h<7)continue;
                    Pos a=p(x+dx,h,z+dz);
                    if(openings.contains(a)||stairAir.contains(a)||blocks.containsKey(a)||owned.contains(new Pos(a.x(),oy,a.z())))continue;
                    Stone mat=band?level==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS:
                        plinth?CHISELED_TUFF_BRICKS:style==1?POLISHED_BASALT:DEEPSLATE_BRICKS;
                    blocks.put(a,mat);
                    if((style==2&&plinth||band&&level==0)&&h>=8){
                        Pos b=p(x+dx*2,h,z+dz*2);
                        if(!blocks.containsKey(b)&&!openings.contains(b)&&!stairAir.contains(b)&&!owned.contains(new Pos(b.x(),oy,b.z())))
                            blocks.put(b,level==0?DEEPSLATE_TILE_SLAB:POLISHED_DEEPSLATE);
                    }
                }
            }
            // Small solid corner pinnacles restore an irregular Gothic
            // skyline without introducing unconnected occupied rooms.
            int[] heights=l.side==0?new int[]{13,11,16,14}:l.roof==2?new int[]{8,5,10,6}:new int[]{6,10,5,8};
            int n=0;
            for(int x:new int[]{l.x0+3,l.x1-3})for(int z:new int[]{l.z0+3,l.z1-3}){
                int height=heights[n++];
                for(int h=1;h<=height;h++){
                    int radius=h<=2?2:h<=height-3?1:0;
                    for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++){
                        if(radius==2&&Math.abs(a)+Math.abs(b)>3)continue;
                        blocks.putIfAbsent(p(x+a,top+h,z+b),h==1||h==height-3?POLISHED_DEEPSLATE:
                            h==height?CHISELED_TUFF_BRICKS:h%4==0?DEEPSLATE_TILES:DEEPSLATE_BRICKS);
                    }
                }
            }
            if(l.side==0){
                int ht=Math.min((l.x1-l.x0)/2,(l.z1-l.z0)/2)+3;
                for(int h=1;h<=13;h++){
                    int radius=h<=3?2:h<=10?1:0;
                    for(int a=-radius;a<=radius;a++)for(int b=-radius;b<=radius;b++)
                        blocks.putIfAbsent(p(cx+a,top+ht+h,cz+b),h%4==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
        }
        ReferenceAcropolis.Design build(){
            road(-7,7,-39,30);road(-4,4,31,34);
            road(-41,41,-9,-5);
            road(-41,41,29,30);
            for(int side:new int[]{-1,1})for(int i=0;i<2;i++){
                int a=8,b=i==0?(side<0?39:41):(side<0?37:40),z0=i==0?-39:-4,z1=i==0?-10:28;
                // 25-block depth leaves two proper side rooms and an
                // independent 13-block stair hall. The shorter second
                // parcel is lengthened via the next street below.

                int x0=side>0?a:-b,x1=side>0?b:-a;
                lot(new Lot(x0,x1,z0,z1,i==0?4+rng.nextInt(2):side<0?3:2,12,side,i==0?2:side<0?1:0,
                    i==0?Kind.ARCHIVE:side>0?Kind.GUARD:Kind.RESIDENCE));
            }
            // Independent, dominant rear palace, never overlapping a wing.
            lot(new Lot(-21,21,-66,-40,6,16,0,2,Kind.NAVE));
            for(var l:lots)planLot(l);
            if(!Collections.disjoint(stairAir,stairs.keySet()))throw new AssertionError("Stair stringer intrudes into reserved headroom");
            // Each template is compiled into an independent voxel buffer.
            // A collision is a planning failure, not an overwrite rule.
            var assembled=blocks;
            for(var r:pieces){
                blocks=new HashMap<>();emit(r);
                for(var entry:blocks.entrySet())
                    if(assembled.putIfAbsent(entry.getKey(),entry.getValue())!=null)
                        throw new AssertionError("Template volume overlap "+entry.getKey());
            }
            blocks=assembled;
            for(var l:lots){roof(l);royalGallery(l);facade(l);}
            for(var q:stairAir)blocks.remove(q); // reserved before emission
            blocks.putAll(stairs);
            for(var q:wall)if(!blocks.containsKey(q))throw new AssertionError("Template wall hole "+q);
            for(var q:openings)if(blocks.containsKey(q))throw new AssertionError("Template portal filled "+q);
            for(var q:street)for(int h=1;h<=3;h++)if(blocks.containsKey(new Pos(q.x(),q.y()+h,q.z())))
                throw new AssertionError("Template street blocked "+q);
            Pos root=p(0,0,30);
            var reached=Walkability.reachable(blocks,(x,y,z)->CaveSurvey.Material.AIR,root);
            if(!reached.containsAll(landings)||!reached.containsAll(doorFloors)||!reached.containsAll(street))
                throw new AssertionError("Disconnected template sockets "+landings.stream().filter(q->!reached.contains(q)).limit(12).toList()+
                    " doors="+doorFloors.stream().filter(q->!reached.contains(q)).limit(12).toList());
            landings.addAll(doorFloors);
            long reachableGallery=galleryFloors.stream().filter(reached::contains).count();
            if(reachableGallery!=galleryFloors.size())throw new AssertionError("Royal gallery inaccessible "+reachableGallery+"/"+galleryFloors.size()+" "+galleryFloors.stream().filter(q->!reached.contains(q)).limit(10).toList());
            landings.addAll(galleryFloors);
            System.out.println("V31_GRAND_HALL_PASS doubleHeight="+doubleHeightHalls+" galleryReachable="+reachableGallery+"/"+galleryFloors.size());
            roomAir.removeAll(blocks.keySet());
            for(var q:reached)for(int h=1;h<=3;h++)roomAir.add(new Pos(q.x(),q.y()+h,q.z()));
            roomAir.removeAll(blocks.keySet());
            System.out.println("V29_TEMPLATE_CAPITAL_PASS lots="+lots.size()+" pieces="+pieces.size()+" types="+counts+
                " matchedPortals="+doorFloors.size()+" requiredWalls="+wall.size()+" unintendedHoles=0"+
                " reachableLandings="+landings.size()+" streetCells="+street.size());
            return new ReferenceAcropolis.Design(Map.copyOf(blocks),root,List.copyOf(new LinkedHashSet<>(landings)),
                Set.copyOf(roomAir),Set.copyOf(foundations));
        }
    }
}
