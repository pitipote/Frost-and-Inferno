package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** The central city is one architectural composition, before outer districts
 * are considered. Two asymmetric banks of contiguous inhabited volumes
 * frame a narrow processional street. Shared floors, doors and galleries
 * connect the banks to a rear sanctuary; no generic terrace or village. */
public final class FusedCapital {
    private FusedCapital(){}
    public record Design(Map<Pos,Stone> blocks,Pos root,List<Pos> landings,int wings,int galleries){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);}
    }
    private enum Form { BELVEDERE, LONG_HALL, TERRACED_COURT }
    private record Wing(int side,int inner,int outer,int z0,int z1,int top,Form form){}
    public static Design generate(MonumentalPalace.Spec s){return new Builder(s,null).build();}
    static Design generate(MonumentalPalace.Spec s,CaveSurvey.Terrain terrain){return new Builder(s,terrain).build();}
    private static final class Builder{
        final MonumentalPalace.Spec s;
        final CaveSurvey.Terrain terrain;
        final int w,d,h,inner=7,stairX;
        final SplittableRandom rng;
        final Map<Pos,Stone> b=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        final List<Wing> wings=new ArrayList<>();
        int galleries;
        Builder(MonumentalPalace.Spec s,CaveSurvey.Terrain terrain){
            this.s=s;this.terrain=terrain;w=s.halfWidth();d=s.halfDepth();h=s.height();
            stairX=Math.max(16,w/3);rng=new SplittableRandom(s.seed()^0x4341504954414cL);
        }
        Pos p(int x,int y,int z){return new Pos(s.x()+x,s.y()+y,s.z()+z);}
        void set(int x,int y,int z,Stone m){
            if(Math.abs(x)>w||Math.abs(z)>d||y<0||y>=h)throw new IllegalArgumentException("Capital outside envelope");
            b.put(p(x,y,z),m);
        }
        void erase(int x,int y,int z){b.remove(p(x,y,z));}
        void floor(int x0,int x1,int z0,int z1,int y,Stone m){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)set(x,y,z,m);
        }
        void tread(int x,int y,int z){
            set(x,y,z,POLISHED_DEEPSLATE);
            for(int dy=1;dy<=3;dy++)erase(x,y+dy,z);
        }
        // Independent, repeatable switchback flight inside each inhabited volume.
        void stairs(int cx,int cz,int top){
            for(int base=0;base<top;base+=8){
                int dir=(base/8)%2==0?1:-1,z=cz+(dir>0?-6:-2);
                for(int k=0;k<=8;k++)for(int dz=0;dz<2;dz++)
                    tread(cx+dir*(k-4),base+k,z+dz);
                int x=cx+dir*4,y=base+8;
                for(int zz=cz-6;zz<=cz-1;zz++)tread(x,y,zz);
                landings.add(p(x,y,cz-4));
            }
        }
        // Taper each occupied body into distinct projecting pavilions.
        // Setbacks expose real roof terraces and break the continuous
        // rectangular envelope, without interrupting the lower shared floor.
        int outerAt(Wing q,int y){
            int shrink=(y/24)*(q.form==Form.BELVEDERE?7:q.form==Form.TERRACED_COURT?5:2);
            return Math.max(stairX+7,q.outer-shrink);
        }
        int endInset(Wing q,int y){
            return Math.min((y/24)*(q.form==Form.BELVEDERE?5:q.form==Form.TERRACED_COURT?3:1),Math.max(0,(q.z1-q.z0)/2-9));
        }
        int innerAt(Wing q,int y){
            // Towers narrow on both sides; long halls keep their full nave.
            return Math.min(stairX-7,q.inner+(y/32)*(q.form==Form.BELVEDERE?4:q.form==Form.TERRACED_COURT?2:0));
        }
        InteriorGrammar.Plan roomPlan(Wing q,int y){
            int outer=outerAt(q,y),in=innerAt(q,y),inset=endInset(q,y);
            int half=Math.max(2,(outer-in)/2-2),length=Math.max(5,(q.z1-q.z0)/2-inset-2);
            var use=q.form==Form.LONG_HALL?(y==0?InteriorGrammar.Use.AUDIENCE:InteriorGrammar.Use.ARCHIVE):
                q.form==Form.BELVEDERE?(y==0?InteriorGrammar.Use.SANCTUARY:InteriorGrammar.Use.GUARD):
                    y==0?InteriorGrammar.Use.WORKSHOP:InteriorGrammar.Use.RESIDENCE;
            return InteriorGrammar.plan(half,length,8,q.form==Form.BELVEDERE?8:q.form==Form.LONG_HALL?14:10,use);
        }
        void wing(Wing q){
            int cz=(q.z0+q.z1)/2;
            for(int y=0;y<=q.top;y++){
                int level=y%16;
                int outer=outerAt(q,y),inset=endInset(q,y);
                int in=innerAt(q,y);
                int x0=q.side>0?in:-outer,x1=q.side>0?outer:-in;
                int z0=q.z0+inset,z1=q.z1-inset,center=(x0+x1)/2;
                if(y%8==0){
                    // A change of envelope leaves the previous section's
                    // roof as a real occupied terrace, not floating bands.
                    int lastOuter=outerAt(q,Math.max(0,y-1)),lastInset=endInset(q,Math.max(0,y-1));
                    int lastInner=innerAt(q,Math.max(0,y-1));
                    int a=q.side>0?lastInner:-lastOuter,c=q.side>0?lastOuter:-lastInner;
                    int recess=level==8&&y!=q.top?2:0;
                    floor(a+recess,c-recess,q.z0+lastInset+recess,q.z1-lastInset-recess,y,DEEPSLATE_TILES);
                }
                if(y==0||y==q.top||level==0)continue;
                for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                    boolean ex=x==x0||x==x1,ez=z==z0||z==z1;
                    if(!ex&&!ez)continue;
                    int axis=ex?z-cz:x-center;
                    var plan=roomPlan(q,y/8*8);
                    int pitch=plan.pitch(),bay=plan.bay(axis);
                    if(!(ex&&ez)&&plan.window(axis,y%8))continue;
                    set(x,y,z,bay>=pitch/2-1?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    // Real deep piers and moulded shoulders in a unified
                    // dark palette. Don't lighten every structural band.
                    if(bay>=pitch/2-1){
                        int dx=x==x0?-1:x==x1?1:0,dz=z==z0?-1:z==z1?1:0;
                        for(int depth=1;depth<=(level<=2||level>=13?2:1);depth++){
                            int xx=x+dx*depth,zz=z+dz*depth;
                            if(Math.abs(xx)<=w&&Math.abs(zz)<=d)
                                set(xx,y,zz,level==1?CHISELED_TUFF:POLISHED_DEEPSLATE);
                        }
                    }
                }
            }
            for(int y=16;y<=q.top;y+=16){
                int outer=outerAt(q,y-1),inset=endInset(q,y-1);
                int in=innerAt(q,y-1);
                int x0=q.side>0?in:-outer,x1=q.side>0?outer:-in;
                int z0=q.z0+inset,z1=q.z1-inset;
                for(int x=x0-2;x<=x1+2;x++)for(int z:new int[]{z0-2,z0-1,z1+1,z1+2})
                    if(Math.abs(x)<=w&&Math.abs(z)<=d)set(x,y,z,POLISHED_DEEPSLATE);
                for(int z=z0;z<=z1;z++)for(int x:new int[]{x0-2,x0-1,x1+1,x1+2})
                    if(Math.abs(x)<=w)set(x,y,z,POLISHED_DEEPSLATE);
            }
            int outer=outerAt(q,q.top-1),inset=endInset(q,q.top-1);
            int in=innerAt(q,q.top-1);
            int x0=q.side>0?in:-outer,x1=q.side>0?outer:-in;
            int center=(x0+x1)/2,z0=q.z0+inset,z1=q.z1-inset;
            // Pavilions are now substantial upper storeys, not small
            // decorative cupolas sitting on a large empty roof.
            int r=Math.min(Math.min((x1-x0)/2-1,(z1-z0)/2-1),Math.max(7,w/5));
            if(q.form==Form.BELVEDERE&&r>=5){
                int drum=Math.min(24,h-q.top-r-5);
                if(drum>=7){
                    for(int y=1;y<=drum;y++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                        int dd=x*x+z*z;
                        if(dd>r*r||dd<(r-2)*(r-2)&&y!=drum)continue;
                        double bay=Math.abs(Math.IEEEremainder(Math.atan2(z,x),Math.PI/4))/(Math.PI/8);
                        if(y<drum-2&&bay<.69)continue;
                        set(center+x,q.top+y,cz+z,bay>.72?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    }
                    dome(center,cz,q.top+drum,r,Math.min(r+3,h-q.top-drum-2));
                }
            }else if(q.form==Form.TERRACED_COURT){
                // Accessible open terrace rather than another repeated roof.
                for(int x=x0;x<=x1;x++)for(int z:new int[]{z0,z1}){
                    set(x,q.top+1,z,DEEPSLATE_BRICK_WALL);
                    if(Math.floorMod(x,7)==0)set(x,q.top+2,z,CHISELED_TUFF);
                }
                for(int z=z0+1;z<z1;z++)for(int x:new int[]{x0,x1})
                    set(x,q.top+1,z,DEEPSLATE_BRICK_WALL);
            }else{
                // Elongated hipped stone hall roof, with stepped eaves.
                int height=Math.min(q.form==Form.LONG_HALL?14:6,h-q.top-2);
                for(int y=1;y<=height;y++){
                    int xs=Math.min((x1-x0)/2,y),zs=Math.min((z1-z0)/2,y/2);
                    for(int x=x0+xs;x<=x1-xs;x++)for(int z=z0+zs;z<=z1-zs;z++)
                        if(x==x0+xs||x==x1-xs||z==z0+zs||z==z1-zs||y==height)
                            set(x,q.top+y,z,DEEPSLATE_TILES);
                }
            }
        }
        void dome(int cx,int cz,int base,int r,int height){
            for(int y=1;y<=height;y++){
                double t=y/(double)height;
                int rr=(int)Math.round(r*Math.sqrt(Math.max(0,1-t*t)));
                for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++){
                    int dd=x*x+z*z;
                    if(dd<=rr*rr&&(dd>=Math.max(0,rr-2)*Math.max(0,rr-2)||y==height))
                        set(cx+x,base+y,cz+z,DEEPSLATE_TILES);
                }
            }
            int cap=base+height;
            if(cap+6<h){
                floor(cx-2,cx+2,cz-2,cz+2,cap,STONE_BRICKS);
                for(int y=1;y<=4;y++)for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})
                    set(cx+x,cap+y,cz+z,POLISHED_DEEPSLATE);
                floor(cx-2,cx+2,cz-2,cz+2,cap+5,DEEPSLATE_TILES);
                set(cx,cap+6,cz,CHISELED_STONE_BRICKS);
            }
        }
        void passage(int x0,int x1,int z0,int z1,int y){
            floor(x0,x1,z0,z1,y,DEEPSLATE_TILES);
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int a=1;a<=3;a++)erase(x,y+a,z);
        }
        void gallery(int z,int y){
            // Ten-block-deep inhabited connector with an open ground street
            // below and tall pointed exterior arches. Shares both wing floors.
            int end=stairX;
            passage(-end,end,z-5,z+5,y);
            for(int x=-inner+1;x<inner;x++)for(int zz=z-5;zz<=z+5;zz++){
                if(y+8<h)set(x,y+8,zz,DEEPSLATE_TILES);
                if(zz!=z-5&&zz!=z+5)continue;
                int bay=Math.abs(Math.floorMod(x+4,8)-4);
                for(int level=1;level<8;level++)
                    if(bay>=3||level>=7||level>=5&&bay>=2)
                        set(x,y+level,zz,bay>=3?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            }
            landings.add(p(0,y,z));galleries++;
        }
        // A wide wing should not demand a massive retaining slab over a
        // dropping cliff. Measure support at its exposed edge, then shorten
        // the footprint while preserving the stair and public street.
        int supportedOuter(int side,int outer,int z0,int z1){
            if(terrain==null)return outer;
            int minimum=stairX+10;
            for(int x=outer;x>=minimum;x-=2){
                int poor=0,samples=0;
                for(int z=z0+2;z<=z1-2;z+=4){
                    samples++;boolean rooted=false;
                    for(int drop=1;drop<=14;drop++){
                        var m=terrain.at(s.x()+side*x,s.y()-drop,s.z()+z);
                        if(m==CaveSurvey.Material.ROCK){rooted=true;break;}
                        if(m==CaveSurvey.Material.BLOCKED)break;
                    }
                    if(!rooted)poor++;
                }
                if(samples>0&&poor*3<=samples)return x;
            }
            return minimum;
        }
        Design build(){
            int common=Math.max(24,(h*26/100)/8*8);
            // Compose the banks independently. Each contains a hall, a
            // tower and a terrace, but their sequence, proportions and
            // street setbacks differ. No paired rectangular template.
            for(int side:new int[]{-1,1}){
                int count=d>=66&&rng.nextBoolean()?4:3;
                var forms=new ArrayList<>(List.of(Form.values()));
                if(count==4)forms.add(rng.nextBoolean()?Form.LONG_HALL:Form.TERRACED_COURT);
                for(int i=count-1;i>0;i--)Collections.swap(forms,i,rng.nextInt(i+1));
                int[] edges=new int[count+1];edges[0]=-d+5;edges[count]=d-5;
                // Reserve stair clearance first, then allocate remaining
                // frontage by architectural function. A hall needs a longer
                // nave; a tower can occupy a narrower but taller parcel.
                int minimum=Math.min(24,(2*d-10)/count);
                int extra=2*d-10-minimum*count;
                double[] weights=new double[count];double total=0;
                for(int i=0;i<count;i++){
                    weights[i]=(forms.get(i)==Form.LONG_HALL?1.8:forms.get(i)==Form.BELVEDERE?.65:1.15)*rng.nextDouble(.8,1.2);
                    total+=weights[i];
                }
                int remaining=extra;
                for(int i=0;i<count-1;i++){
                    int add=Math.min(remaining,(int)Math.round(extra*weights[i]/total));
                    edges[i+1]=edges[i]+minimum+add;remaining-=add;
                }
                for(int i=0;i<count;i++){
                    var form=forms.get(i);
                    int outer=Math.max(stairX+10,w-4-rng.nextInt(0,Math.max(2,w/5))
                        -(form==Form.BELVEDERE?w/8:0));
                    int top=Math.min((h-28)/8*8,common+8*rng.nextInt(1,3)
                        +(form==Form.BELVEDERE?h/32*8:form==Form.LONG_HALL?h/64*8:0));
                    int in=Math.min(stairX-8,inner+rng.nextInt(0,6));
                    int gap=i==0?0:rng.nextInt(0,3);
                    outer=supportedOuter(side,outer,edges[i]+gap,edges[i+1]);
                    var q=new Wing(side,in,outer,edges[i]+gap,edges[i+1],top,form);
                    wings.add(q);wing(q);
                }
            }
            // Rear sanctuary grows directly into both residential/civic banks.
            // Unlike the old isolated central tower, it does not occupy the
            // middle of the primary street. The foreground wings mask it.
            int rearZ=-d/2,rx=Math.max(13,w/5),rz=Math.max(9,d/4);
            int coreTop=Math.min((h-16)/8*8,(h*82/100)/8*8);
            for(int y=0;y<=coreTop;y++){
                int shrink=Math.max(0,(y-common)/32)*2;
                int a=Math.max(10,rx-shrink),c=Math.max(8,rz-shrink);
                if(y%8==0)floor(-a,a,rearZ-c,rearZ+c,y,DEEPSLATE_TILES);
                if(y%16==0||y==coreTop)continue;
                int level=y%16;
                for(int x=-a;x<=a;x++)for(int z=-c;z<=c;z++){
                    if(Math.abs(x)!=a&&Math.abs(z)!=c)continue;
                    int axis=Math.abs(x)==a?z:x;
                    int bay=Math.abs(Math.floorMod(axis+5,10)-5);
                    if(level<=14&&bay<=(level<=10?3:level<=12?2:1))continue;
                    set(x,y,rearZ+z,POLISHED_DEEPSLATE);
                }
            }
            dome(0,rearZ,coreTop,Math.max(8,Math.min(rx,rz)-Math.max(0,(coreTop-common)/32)*2),h-coreTop-8);
            // Shared floors and through passages are authored before stairs.
            // No empty separation between adjoining wings at shared storeys.
            for(int side:new int[]{-1,1}){
                var bank=wings.stream().filter(q->q.side==side).toList();
                for(int i=0;i<bank.size()-1;i++){
                    var a=bank.get(i);var c=bank.get(i+1);
                    for(int y=0;y<=Math.min(common,Math.min(a.top,c.top));y+=8){
                        int reach=3+Math.max(endInset(a,y),endInset(c,y));
                        passage(side*stairX-2,side*stairX+2,a.z1-reach,c.z0+reach,y);
                    }
                }
            }
            // Narrow ground street and cross street follow the building mass,
            // not a paved rectangle extending beyond it.
            passage(-5,5,-d+3,d-3,0);
            passage(-w+4,w-4,-2,2,0);
            passage(-inner-3,inner+3,-d/2-2,-d/2+2,0);
            for(int side:new int[]{-1,1}){
                passage(Math.min(side*stairX,0)-2,Math.max(side*stairX,0)+2,-2,2,0);
                passage(Math.min(side*stairX,0)-2,Math.max(side*stairX,0)+2,d/2-2,d/2+2,0);
            }
            for(int y=16;y<common;y+=16){
                gallery(d/2,y);gallery(0,y);
                // Rear link connects the sanctuary and both banks.
                passage(-stairX,stairX,rearZ-2,rearZ+2,y);
                landings.add(p(0,y,rearZ));
            }
            for(var q:wings){
                int cx=q.side*stairX,cz=(q.z0+q.z1)/2;
                // At each level the staircase opens onto an inhabited floor.
                for(int y=0;y<q.top;y+=8){
                    passage(cx-2,cx+2,cz-1,cz+3,y);
                    landings.add(p(cx,y,cz+2));
                    var room=roomPlan(q,y);
                    int center=q.side*((innerAt(q,y)+outerAt(q,y))/2);
                    InteriorGrammar.apply(b,p(center,y,cz),0,1,room);
                }
                // Stair headroom is carved last, after floor and room edits.
                stairs(cx,cz,q.top);
            }
            stairs(0,rearZ,coreTop);
            for(int y=0;y<coreTop;y+=8){
                int shrink=Math.max(0,(y-common)/32)*2;
                int a=Math.max(10,rx-shrink),c=Math.max(8,rz-shrink);
                InteriorGrammar.apply(b,p(0,y,rearZ),0,1,InteriorGrammar.plan(a-2,c-2,8,10,
                    y==0?InteriorGrammar.Use.SANCTUARY:InteriorGrammar.Use.AUDIENCE));
            }
            // Restore the exact stair core after the authored rooms.
            stairs(0,rearZ,coreTop);
            var root=p(0,0,d-3);
            landings.add(p(-w+4,0,0));landings.add(p(w-4,0,0));landings.add(p(0,0,-d+3));
            return new Design(b,root,landings,wings.size(),galleries);
        }
    }
    public static Optional<CityBlueprint.Piece> fit(MonumentalPalace.Spec s,CaveSurvey.Terrain terrain,int maxFoundation){
        var design=generate(s,terrain);var blocks=new HashMap<>(design.blocks());
        var anchors=new HashSet<Pos>();
        for(var q:design.blocks().keySet()){
            if(terrain.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.AIR)return Optional.empty();
            if(q.y()!=s.y())continue;
            boolean rooted=false;
            for(int depth=1;depth<=maxFoundation+1;depth++){
                var below=new Pos(q.x(),q.y()-depth,q.z());
                var m=terrain.at(below.x(),below.y(),below.z());
                if(m==CaveSurvey.Material.ROCK){anchors.add(below);rooted=true;break;}
                if(m!=CaveSurvey.Material.AIR||depth>maxFoundation)return Optional.empty();
                blocks.put(below,COBBLED_DEEPSLATE);
            }
            if(!rooted)return Optional.empty();
        }
        var reached=Walkability.reachable(blocks,terrain,design.root());
        if(!reached.containsAll(design.landings()))return Optional.empty();
        var clear=new HashSet<Pos>();
        for(var q:reached)for(int dy=1;dy<=2;dy++)clear.add(new Pos(q.x(),q.y()+dy,q.z()));
        return Optional.of(new CityBlueprint.Piece(blocks,clear,anchors));
    }
}
