package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Reference-first composition: a narrow ascending street between two
 * banks of interconnected, human-scaled arcaded halls and domed pavilions.
 * Windows span real storeys, not a grid of openings across a huge shell. */
public final class ReferenceAcropolis {
    private ReferenceAcropolis(){}
    public record Design(Map<Pos,Stone> blocks,Pos root,List<Pos> landings,Set<Pos> rooms,Set<Pos> foundations){}
    private static final class Builder{
        final Map<Pos,Stone> blocks=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        final Set<Pos> rooms=new HashSet<>(),foundations=new HashSet<>();
        record Stair(int x,int z,int base,int levels){}
        final List<Stair> stairs=new ArrayList<>();
        final int ox,oy,oz;
        Builder(int x,int y,int z){ox=x;oy=y;oz=z;}
        Pos p(int x,int y,int z){return new Pos(ox+x,oy+y,oz+z);}
        void put(int x,int y,int z,Stone m){blocks.put(p(x,y,z),m);}
        void clear(int x,int y,int z){blocks.remove(p(x,y,z));}
        void floor(int x0,int x1,int z0,int z1,int y){
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)put(x,y,z,DEEPSLATE_TILES);
        }
        void path(int x0,int x1,int z0,int z1,int y){
            floor(x0,x1,z0,z1,y);
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)for(int k=1;k<=3;k++)clear(x,y+k,z);
        }
        void tread(int x,int y,int z){put(x,y,z,POLISHED_DEEPSLATE);for(int a=1;a<=3;a++)clear(x,y+a,z);}
        void stair(int cx,int cz,int base,int levels){stairs.add(new Stair(cx,cz,base,levels));}
        void buildStair(int cx,int cz,int base,int levels){
            for(int l=0;l<levels;l++){
                int y=base+l*10;
                for(int k=0;k<=5;k++){
                    tread(cx-2+k,y+k,cz-2);
                    tread(cx+3-k,y+5+k,cz+2);
                }
                for(int z=cz-2;z<=cz+2;z++){tread(cx+3,y+5,z);tread(cx-2,y+10,z);}
                landings.add(p(cx-2,y+10,cz));
            }
        }
        boolean window(int axis,int y,int pitch,int level){
            int bay=Math.abs(Math.floorMod(axis+pitch/2,pitch)-pitch/2);
            int span=level==0?Math.max(1,pitch/2-2):1;
            return y>=1&&y<=8&&bay<=(y<=5?span:y<=7?Math.max(0,span-1):0);
        }
        void hall(int x0,int x1,int z0,int z1,int base,int levels,int roofStyle){
            int cx=(x0+x1)/2,cz=(z0+z1)/2,top=base+levels*10;
            int pitch=levels>=5?11:roofStyle==1?9:7;
            var plans=new ArrayList<InteriorGrammar.Plan>();
            for(int l=0;l<levels;l++){
                var use=levels>=5?(l==0?InteriorGrammar.Use.SANCTUARY:l%3==0?InteriorGrammar.Use.AUDIENCE:InteriorGrammar.Use.ARCHIVE):
                    roofStyle==1?(l==0?InteriorGrammar.Use.AUDIENCE:l%2==0?InteriorGrammar.Use.GUARD:InteriorGrammar.Use.ARCHIVE):
                    l==0?InteriorGrammar.Use.WORKSHOP:InteriorGrammar.Use.RESIDENCE;
                plans.add(InteriorGrammar.plan(Math.max(5,(x1-x0)/2-1),Math.max(5,(z1-z0)/2-1),10,pitch,use));
            }
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                foundations.add(p(x,base,z));
                if(x>x0&&x<x1&&z>z0&&z<z1)for(int y=base+1;y<top;y++)rooms.add(p(x,y,z));
            }
            for(int l=0;l<=levels;l++){
                int y=base+l*10;floor(x0,x1,z0,z1,y);
                for(int x=x0-2;x<=x1+2;x++)for(int z=z0-2;z<=z1+2;z++){
                    int dist=Math.max(Math.max(x0-x,x-x1),Math.max(z0-z,z-z1));
                    if(dist==1){put(x,y,z,POLISHED_DEEPSLATE);if(l>0)put(x,y-1,z,DEEPSLATE_BRICKS);}
                    if(dist==2&&l>0)put(x,y,z,DEEPSLATE_BRICK_SLAB);
                }
            }
            for(int y=base+1;y<top;y++){
                int local=(y-base)%10;if(local==0)continue;
                for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                    boolean ex=x==x0||x==x1,ez=z==z0||z==z1;
                    if(!ex&&!ez)continue;
                    int axis=ex?z-cz:x-cx;
                    // Broader ceremonial bays, narrower domestic windows
                    // and varied pilaster spacing, dictated by the building.
                    int storey=(y-base)/10;
                    var room=plans.get(storey);
                    if(!(ex&&ez)&&room.window(axis,local))continue;
                    put(x,y,z,DEEPSLATE_BRICKS);
                    // Recessed windows between paired dressed shafts,
                    // two-layer plinths and corbel capitals.
                    if(Math.abs(Math.floorMod(axis+pitch/2,pitch)-pitch/2)>=pitch/2-1||ex&&ez){
                        int dx=x==x0?-1:x==x1?1:0,dz=z==z0?-1:z==z1?1:0;
                        put(x+dx,y,z+dz,local==1||local==8?CHISELED_TUFF:POLISHED_DEEPSLATE);
                        if(local==1||local>=8)put(x+2*dx,y,z+2*dz,DEEPSLATE_BRICKS);
                    }
                }
            }
            if(roofStyle==1){
                for(int i=1;i<=6;i++){
                    int a=x0+i,b=x1-i,c=z0+i/2,d=z1-i/2;
                    if(a>b||c>d)break;
                    for(int x=a;x<=b;x++)for(int z=c;z<=d;z++)
                        if(x==a||x==b||z==c||z==d||i==6)put(x,top+i,z,DEEPSLATE_TILES);
                }
            }else{
                for(int x=x0;x<=x1;x++)for(int z:new int[]{z0,z1})put(x,top+1,z,DEEPSLATE_BRICK_WALL);
                for(int z=z0+1;z<z1;z++)for(int x:new int[]{x0,x1})put(x,top+1,z,DEEPSLATE_BRICK_WALL);
            }
            stair(cx,cz,base,levels);
            int doubleRooms=0;
            boolean grand=roofStyle==1&&levels>=3&&(x1-x0)>=26&&(z1-z0)>=28;
            int width=(x1-x0)/2-2,backLength=(z1-cz-7)/2;
            if(grand&&backLength>=4){
                int rear=cz+5+backLength;
                doubleRooms=InteriorGrammar.duplex(blocks,p(cx,base,rear),width,backLength,pitch);
            }
            for(int l=0;l<levels;l++){
                int y=base+l*10;
                if(doubleRooms>0&&l<2){
                    int len=(cz-z0-6)/2;
                    InteriorGrammar.apply(blocks,p(cx,y,z0+1+len),0,1,
                        InteriorGrammar.plan(width,Math.max(2,len),10,pitch,plans.get(l).use()));
                }else InteriorGrammar.apply(blocks,p(cx,y,cz),0,1,plans.get(l));
            }

        }
        boolean oct(int x,int z,int r){return Math.max(Math.abs(x),Math.abs(z))<=r&&Math.abs(x)+Math.abs(z)<=r*3/2;}
        void disk(int cx,int cz,int y,int r,Stone m){
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(oct(x,z,r))put(cx+x,y,cz+z,m);
        }
        void pavilion(int cx,int cz,int r,int base,int levels,boolean pointed){
            int drum=base+levels*10,top=drum+14;
            for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)if(oct(x,z,r)){
                foundations.add(p(cx+x,base,cz+z));
                if(oct(x,z,r-1))for(int y=base+1;y<top;y++)rooms.add(p(cx+x,y,cz+z));
            }
            for(int y=base;y<=top;y++){
                int l=(y-base)%10;
                if(y<=drum&&l==0||y==top){disk(cx,cz,y,r,DEEPSLATE_TILES);continue;}
                for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
                    if(!oct(x,z,r)||oct(x,z,r-1))continue;
                    double angle=Math.atan2(z,x);
                    double bay=Math.abs(Math.IEEEremainder(angle,Math.PI/4))/(Math.PI/8);
                    int level=y>drum?y-drum:l;
                    int height=y>drum?14:10;
                    double aperture=level<=height-4?.60:level<=height-2?.38:.10;
                    if(bay<aperture&&level<height-1)continue;
                    put(cx+x,y,cz+z,bay>.72?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    // Faceted drum shafts, with projecting plinths and
                    // capitals. The long open bays remain genuinely open.
                    if(bay>.75){
                        int xx=x+(Math.abs(x)>=Math.abs(z)?Integer.signum(x):0);
                        int zz=z+(Math.abs(z)>=Math.abs(x)?Integer.signum(z):0);
                        if(!oct(xx,zz,r)){
                            put(cx+xx,y,cz+zz,level==1||level>=height-2?CHISELED_TUFF:POLISHED_DEEPSLATE);
                        }
                    }
                }
            }
            for(int y=base+10;y<=drum;y+=10)rim(cx,cz,y,r);
            rim(cx,cz,top,r);
            // Dome rises directly from the colonnaded drum, with thick eaves.
            int height=r+4;
            for(int y=1;y<=height;y++){
                double t=y/(double)height;
                int rr=(int)Math.round((r+1)*(pointed?Math.pow(1-t,.66):Math.sqrt(1-t*t)));
                for(int x=-rr;x<=rr;x++)for(int z=-rr;z<=rr;z++)
                    if(oct(x,z,rr)&&(!oct(x,z,rr-2)||y==height))put(cx+x,top+y,cz+z,DEEPSLATE_TILES);
            }
            int cap=top+height;
            disk(cx,cz,cap,2,POLISHED_DEEPSLATE);
            for(int y=1;y<=4;y++)for(int x:new int[]{-1,1})for(int z:new int[]{-1,1})put(cx+x,cap+y,cz+z,POLISHED_DEEPSLATE);
            disk(cx,cz,cap+5,2,DEEPSLATE_TILES);put(cx,cap+6,cz,CHISELED_TUFF);
            int roomHalf=Math.max(3,r*2/3-1);
            for(int l=0;l<=levels;l++){
                int hh=l==levels?14:10;
                InteriorGrammar.apply(blocks,p(cx,base+l*10,cz),0,1,
                    InteriorGrammar.plan(roomHalf,roomHalf,hh,7,l==levels?InteriorGrammar.Use.SANCTUARY:
                        l%3==0?InteriorGrammar.Use.AUDIENCE:l%3==1?InteriorGrammar.Use.ARCHIVE:InteriorGrammar.Use.RESIDENCE));
            }
            stair(cx,cz,base,levels);
        }
        void rim(int cx,int cz,int y,int r){
            for(int x=-r-2;x<=r+2;x++)for(int z=-r-2;z<=r+2;z++){
                if(oct(x,z,r+1)&&!oct(x,z,r-1))put(cx+x,y-1,cz+z,POLISHED_DEEPSLATE);
                if(oct(x,z,r+2)&&!oct(x,z,r))put(cx+x,y,cz+z,DEEPSLATE_BRICKS);
            }
        }
        void gallery(int x0,int x1,int z,int y){
            path(x0,x1,z-3,z+3,y);
            for(int x=x0;x<=x1;x++){
                int bay=Math.abs(Math.floorMod(x+3,7)-3);
                for(int zz=z-3;zz<=z+3;zz++)put(x,y+9,zz,DEEPSLATE_TILES);
                for(int zz:new int[]{z-3,z+3})for(int k=1;k<=8;k++)
                    if(bay>=2||k>=8||k==7&&bay>=1)put(x,y+k,zz,POLISHED_DEEPSLATE);
            }
            if(x1-x0>=12)InteriorGrammar.apply(blocks,p((x0+x1)/2,y,z),1,0,
                InteriorGrammar.plan(3,Math.max(5,(x1-x0)/2-1),9,7,InteriorGrammar.Use.CORRIDOR));
            landings.add(p((x0+x1)/2,y,z));
        }
        Design build(long seed){
            var rng=new SplittableRandom(seed);
            // Foreground twin buildings are related, not mirrored:
            // a tall domed corner and long hall on each side of the street.
            hall(-39,-13,-8,24,0,3,1);
            pavilion(-29,21,10,0,4,rng.nextBoolean());
            hall(-38,-8,-42,-8,0,2,0);
            pavilion(-28,-37,11,0,3,false);
            hall(12,38,-5,25,0,3,0);
            pavilion(24,22,12,0,3,rng.nextBoolean());
            hall(8,41,-43,-5,0,4,1);
            pavilion(31,-35,9,0,4,true);
            // The higher rear silhouette is a cluster of halls and towers,
            // not a solitary square shaft. It shares the urban street.
            // The higher royal sanctuary is framed by two lesser domed
            // bodies. Its upper section recedes into a different footprint
            // rather than extending the same rectangular walls indefinitely.
            hall(-14,14,-63,-39,0,6,0);
            // The central sanctuary grows in several distinct setbacks.
            // Keep the original connected stair core and silhouette below.
            int royalLevels=4+(int)Math.floorMod(seed,2);
            hall(-10,10,-60,-42,60,royalLevels,0);
            hall(-7,7,-57,-45,60+royalLevels*10,1,1);
            pavilion(-15,-54,10,0,8,false);
            pavilion(15,-55,9,0,6+(int)Math.floorMod(seed>>>3,2),true);
            // Join the sanctuary's upper floors into the western pavilion.
            for(int y:new int[]{40,50,60,70})
                path(-17,2,-56,-52,y);
            // Open street framed by close monumental facades.
            path(-4,4,-66,32,0);
            path(-43,44,-2,2,0);
            path(-32,32,12,16,0);
            // Axial connections through shared walls at several elevations.
            for(int y:new int[]{0,10,20}){
                path(-32,-26,-13,-3,y);path(22,28,-10,1,y);
                path(-30,-24,15,23,y);path(22,28,16,24,y);
                path(-29,-23,-42,-34,y);path(27,33,-40,-30,y);
                path(-16,16,-56,-52,y);
                path(-12,12,-45,-40,y);
            }
            // The screenshot's foreground is a pair of tall open domed
            // pavilions joined by an inhabited arcade, with a much taller
            // sanctuary behind. Frame that view at the entrance itself.
            gallery(-29,24,22,30);
            // Keep the middle street open to the cavern ceiling.
            // A single rear crossing frames the distant sanctuary.

            gallery(-12,12,-42,30);
            for(int y:new int[]{0,10,20,30}){
                path(-14,-8,-22,-16,y);path(8,14,-22,-16,y);
                path(-16,16,-56,-52,y);
            }
            path(-16,16,-45,-39,30);
            // Four attached monumental bodies inspired by La Faille's
            // layered urban composition and Gondorian attached halls.
            // Each has a different roofline, width and use; no detached
            // houses at this scale. The central domes remain the highest.
            hall(-81,-43,-43,-12,-10,4+(int)Math.floorMod(seed>>>5,2),1);
            pavilion(-65,-36,10,-10,4,false);
            hall(-78,-43,1,29,-10,3,0);
            pavilion(-62,20,9,-10,3,true);
            hall(43,83,-40,-10,-20,5+(int)Math.floorMod(seed>>>7,2),0);
            pavilion(70,-24,11,-20,4,true);
            hall(43,77,2,33,-20,4,1);
            pavilion(66,25,9,-20,4,false);
            // Shared floors and inhabited connector wings, rather than
            // isolated structures linked by thin bridges.
            for(int y:new int[]{0,10,20}){
                path(-67,-25,-29,-24,y);
                path(25,70,-26,-21,y);
                path(-64,-24,12,17,y);
                path(24,66,12,17,y);
                path(-66,-60,-15,4,y);
                path(62,68,-13,5,y);
            }
            gallery(-44,-36,-27,20);gallery(36,44,-24,20);
            gallery(-44,-36,15,10);gallery(36,44,15,20);
            path(-84,86,-2,2,0);
            path(-65,-59,-44,35,0);
            path(63,69,-41,36,0);
            // Connect ground entrances to the local stairs explicitly.
            for(int[] q:new int[][]{{-23,8,14},{-23,-25,-2},{23,10,14},{24,-24,-2},
                {-62,-27,-2},{-60,15,14},{63,-25,-2},{60,17,14},{0,-51,-40}}){
                path(q[0]-2,q[0]+2,Math.min(q[1],q[2]),Math.max(q[1],q[2]),0);
            }
            // A wide lower approach, not a blank circular plinth.
            path(-4,4,26,34,0);
            // Open forecourt between the projecting domed pavilions.
            // Do not turn it into a continuous covered corridor.
            path(-10,10,5,20,0);
            // Sculpt a deep ceremonial entrance between the two pavilions.
            // Keep the entire walking axis open, with moulded shoulders.
            for(int side:new int[]{-1,1}){
                for(int z=25;z<=29;z++)for(int x=5;x<=7;x++)for(int yy=1;yy<=15;yy++)
                    put(side*x,yy,z,yy<=2||yy>=13?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                for(int yy=11;yy<=16;yy++){
                    int reach=Math.min(5,yy-10);
                    for(int x=5-reach;x<=7;x++)for(int z=26;z<=28;z++)
                        put(side*x,yy,z,yy==16?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
            // The final circulation pass must run AFTER every overlapping
            // pavilion, hall and connector has been assembled.
            for(var st:stairs){
                for(int l=0;l<=st.levels;l++){
                    int y=st.base+10*l;
                    path(st.x-4,st.x+5,st.z-4,st.z+4,y);
                }
                buildStair(st.x,st.z,st.base,st.levels);
            }
            // Short axial access between stair cores and shared corridors.
            for(var st:stairs){
                int y=Math.max(0,st.base);
                int nearest=st.z<0?-2:14;
                if(st.z<-40)nearest=-54;
                path(st.x-2,st.x+2,Math.min(st.z+4,nearest),Math.max(st.z+4,nearest),y);
            }
            // Reapply flights after the access corridors.
            for(var st:stairs)buildStair(st.x,st.z,st.base,st.levels);
            // Lower-side streets and sheltered arch passages.
            path(-65,-59,-44,35,-10);
            path(63,69,-41,36,-20);
            for(var st:stairs)if(st.base<0){
                int street=st.x<0?-62:66;
                path(Math.min(st.x,street),Math.max(st.x,street),st.z+3,st.z+5,st.base);
            }
            CivicCore.referenceCourt(blocks,p(0,0,30),landings,seed);
            // Reserve real room volumes and all public walking headroom
            // within the designed architecture, not the surrounding cliff.
            for(var q:blocks.keySet())if(blocks.get(q).fullCube())
                for(int k=1;k<=2;k++)rooms.add(new Pos(q.x(),q.y()+k,q.z()));
            rooms.removeAll(blocks.keySet());
            Pos root=p(0,0,30);
            return new Design(Map.copyOf(blocks),root,List.copyOf(new LinkedHashSet<>(landings)),
                Set.copyOf(rooms),Set.copyOf(foundations));
        }
    }
    public static Design generate(int x,int y,int z,long seed){
        // The lab now uses the new room-piece assembly as its actual
        // capital. Legacy is an explicit comparison option, never a
        // silent fallback when a template fails.
        if(Boolean.getBoolean("frostinferno.legacyAcropolis"))return new Builder(x,y,z).build(seed);
        return TemplateCapital.generate(x,y,z,seed);
    }
    public static SeededKingdom.Plan plan(MonumentalCavern.Field terrain){
        var profile=terrain.profile();
        int ox=profile.x(),oz=profile.z()+20;
        int y=Integer.MIN_VALUE;
        // Measure the actual crown beneath the compact composition.
        for(int x=-40;x<=40;x++)for(int z=-68;z<=38;z++){
            int f=terrain.floor(ox+x,oz+z);
            if(f==Integer.MAX_VALUE)throw new IllegalStateException("Missing acropolis rock");
            y=Math.max(y,f);
        }
        var design=generate(ox,y,oz,profile.seed());
        var blocks=new HashMap<>(design.blocks());
        var anchors=new HashSet<Pos>();
        var cuts=new HashSet<Pos>();var replaced=new HashSet<Pos>();
        record Column(int x,int z){}
        var lowest=new HashMap<Column,Integer>();
        for(var q:design.blocks().keySet())lowest.merge(new Column(q.x(),q.z()),q.y(),Math::min);
        for(var q:design.blocks().keySet()){
            var material=terrain.at(q.x(),q.y(),q.z());
            if(material==CaveSurvey.Material.BLOCKED)throw new IllegalStateException("Acropolis blocked "+q);
            if(material==CaveSurvey.Material.ROCK)replaced.add(q);
            // An upper-floor connection must not fill a whole lower hall
            // with masonry piers. Only the lowest authored floors root
            // into natural rock; upper floors belong to the building.
            if(q.y()!=lowest.get(new Column(q.x(),q.z())))continue;
            boolean foundation=design.foundations().contains(q);
            if(!foundation&&q.y()!=y)continue;
            // Small projecting floors and upper streets are connected to
            // the inhabited structure. Do not root their every voxel.
            if(!foundation&&Math.abs(q.x()-ox)>42)continue;
            boolean rooted=false;
            for(int drop=1;drop<=42;drop++){
                var below=new Pos(q.x(),q.y()-drop,q.z());
                var m=terrain.at(below.x(),below.y(),below.z());
                if(m==CaveSurvey.Material.ROCK){anchors.add(below);rooted=true;break;}
                if(design.blocks().containsKey(below)){rooted=true;break;}
                if(m!=CaveSurvey.Material.AIR)break;
                blocks.putIfAbsent(below,COBBLED_DEEPSLATE);
            }
            if(!rooted)throw new IllegalStateException("Unsupported acropolis floor "+q+" datum="+y+" terrainFloor="+terrain.floor(q.x(),q.z()));
        }
        for(var q:design.rooms())if(!blocks.containsKey(q)&&terrain.at(q.x(),q.y(),q.z())==CaveSurvey.Material.ROCK)
            cuts.add(q);
        anchors.removeAll(blocks.keySet());anchors.removeAll(cuts);
        var finished=(CaveSurvey.Terrain)(x,yy,z)->cuts.contains(new Pos(x,yy,z))?CaveSurvey.Material.AIR:terrain.at(x,yy,z);
        var reached=Walkability.reachable(blocks,finished,design.root());
        if(reached.size()<100)throw new IllegalStateException("Acropolis street disconnected");
        var clear=new HashSet<Pos>();
        for(var q:reached)for(int dy=1;dy<=2;dy++)clear.add(new Pos(q.x(),q.y()+dy,q.z()));
        // Dress only exposed portions of the native rock surface below
        // the outer buildings. Buried masonry is kept out of the picture:
        // the irregular host rock remains the visible load-bearing mass.
        // Each tapered buttress terminates in rock, never a free pillar.
        int buttresses=0;
        var retained=new HashSet<Pos>();
        for(int side:new int[]{-1,1})for(int z=-40;z<=30;z+=7){
            Pos edge=null;
            for(var q:design.foundations()){
                if(q.z()!=oz+z||side*(q.x()-ox)<55)continue;
                if(edge==null||side*q.x()>side*edge.x()||
                    q.x()==edge.x()&&q.y()<edge.y())edge=q;
            }
            if(edge==null)continue;
            var add=new HashMap<Pos,Stone>();var roots=new HashSet<Pos>();
            var dress=new HashSet<Pos>();boolean valid=true;
            // Unequal corbels follow the slope at the end of each wall.
            // Never replace a passage or bridge landing with an ornament.
            int reach=3+Math.floorMod(z+side,3);
            for(int step=0;step<=reach&&valid;step++)for(int w=-1;w<=1;w++){
                int x=edge.x()+side*step,zz=edge.z()+w;
                int top=edge.y()+5-step*2;
                int ground=terrain.floor(x,zz);
                if(ground==Integer.MAX_VALUE||top-ground>15){valid=false;break;}
                int first=Math.min(top,ground);
                for(int yy=first;yy<=top;yy++){
                    var q=new Pos(x,yy,zz);var m=terrain.at(x,yy,zz);
                    if(clear.contains(q)||cuts.contains(q)||anchors.contains(q)||m==CaveSurvey.Material.BLOCKED){valid=false;break;}
                    if(blocks.containsKey(q)){if(!blocks.get(q).fullCube())valid=false;continue;}
                    // Only dress rock with a visible face; preserve the
                    // uncut volume behind the architectural shoulder.
                    if(m==CaveSurvey.Material.ROCK){
                        if(terrain.at(x+side,yy,zz)!=CaveSurvey.Material.AIR&&
                           terrain.at(x,yy+1,zz)!=CaveSurvey.Material.AIR)continue;
                        dress.add(q);
                    }
                    add.put(q,yy==top?POLISHED_DEEPSLATE:
                        yy-ground<3?COBBLED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
                var foot=new Pos(x,first-1,zz);
                if(terrain.at(foot.x(),foot.y(),foot.z())==CaveSurvey.Material.ROCK&&
                   !blocks.containsKey(foot)&&!cuts.contains(foot))roots.add(foot);
            }
            if(!valid||add.size()<6||roots.isEmpty())continue;
            // Existing entrances and all reachable landing positions
            // are unchanged because the additions avoid their headroom.
            blocks.putAll(add);replaced.addAll(dress);anchors.addAll(roots);
            buttresses++;
        }
        // Keep native rock in buried wall positions where it is not part
        // of a walking floor and does not face a carved room or the air.
        int naturalWalls=0;
        for(var q:new ArrayList<>(replaced)){
            if(Math.abs(q.x()-ox)<48||q.y()>y+9||reached.contains(q)||
                design.foundations().contains(q)||!blocks.get(q).fullCube())continue;
            boolean buried=true;
            for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}){
                var n=new Pos(q.x()+d[0],q.y()+d[1],q.z()+d[2]);
                if(cuts.contains(n)||clear.contains(n)||
                   terrain.at(n.x(),n.y(),n.z())!=CaveSurvey.Material.ROCK){buried=false;break;}
            }
            if(!buried)continue;
            blocks.remove(q);replaced.remove(q);retained.add(q);naturalWalls++;
        }
        anchors.removeAll(blocks.keySet());anchors.removeAll(cuts);
        var finalReached=Walkability.reachable(blocks,finished,design.root());
        if(!finalReached.containsAll(design.landings()))
            throw new IllegalStateException("Rock-fused acropolis lost landings: "+
                design.landings().stream().filter(q->!finalReached.contains(q)).toList());
        System.out.println("REFERENCE_ROCK_FUSION buttresses="+buttresses+" preservedNativeRock="+naturalWalls+
            " retainedShell="+retained.size()+" dressedRock="+replaced.size()+" excavations="+cuts.size());
        clear.removeAll(cuts);
        var root=design.root();
        int height=design.blocks().keySet().stream().mapToInt(Pos::y).max().orElse(root.y())-root.y()+1;
        var site=new CityPlanner.Site(0,root.x(),root.y(),root.z(),86,height,1,false);
        var city=new CityBlueprint.SurveyedCity(List.of(new CityPlanner.District(site,CityPlanner.Kind.PALACE)),List.of(),
            new CityBlueprint.Piece(blocks,clear,anchors),new CityBlueprint.RockWorks(cuts,replaced,retained));
        System.out.println("REFERENCE_ACROPOLIS masonry="+blocks.size()+" reachable="+reached.size()+" auditedLandings="+design.landings().stream().filter(reached::contains).count()+"/"+design.landings().size()+" excavatedRock="+cuts.size()+" dressedRock="+replaced.size());
        System.out.println("REFERENCE_MISSING_LANDINGS "+design.landings().stream().filter(q->!reached.contains(q)).limit(12).toList());
        return SeededKingdom.partition(profile.cavern(),city);
    }

}
