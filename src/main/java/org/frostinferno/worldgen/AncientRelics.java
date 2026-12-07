package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** The Chains of the First Crown and its forgotten sentinels. Stone
 * megasculptures, never disconnected decorative voxels or copied schematics. */
final class AncientRelics {
    private AncientRelics(){}
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z);
    private static Pos at(Pos a,int x,int y,int z){return new Pos(a.x()+x,a.y()+y,a.z()+z);}
    private static final class Edit{
        final CityBlueprint.SurveyedCity old;final MonumentalCavern.Field t;
        final Map<Pos,Stone> blocks;
        final Set<Pos> clear,anchors,prior,required=new HashSet<>(),occupiedFloors=new HashSet<>();
        final Set<Pos> cuts,retained;
        Edit(CityBlueprint.SurveyedCity old,MonumentalCavern.Field t,boolean reference){
            this.old=old;this.t=t;blocks=new HashMap<>(old.geometry().blocks());
            clear=new HashSet<>(old.geometry().clearance());anchors=new HashSet<>(old.geometry().anchors());
            cuts=old.rockWorks().excavations();retained=old.rockWorks().retainedShell();
            prior=Walkability.reachableCity(old,t);
            for(var d:old.districts()){var s=d.site();required.add(new Pos(s.x(),s.y(),s.z()));}
            if(reference){var s=old.districts().getFirst().site();required.addAll(ReferenceAcropolis.generate(s.x(),s.y(),s.z()-30,t.profile().seed()).landings());}
        }
        CaveSurvey.Material rock(Pos q){
            return retained.contains(q)?CaveSurvey.Material.ROCK:cuts.contains(q)?CaveSurvey.Material.AIR:t.at(q.x(),q.y(),q.z());
        }
        boolean free(Pos q,boolean honorClearance){
            return !blocks.containsKey(q)&&!anchors.contains(q)&&!retained.contains(q)&&
                !cuts.contains(q)&&rock(q)==CaveSurvey.Material.AIR&&(!honorClearance||!clear.contains(q));
        }
        void box(Map<Pos,Stone> m,Pos c,int x0,int y0,int z0,int x1,int y1,int z1,Stone material){
            for(int y=y0;y<=y1;y++)for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++)
                m.put(at(c,x,y,z),material);
        }
        // Faceted, full-voxel sculpture grammar. Local +Z is the
        // warrior's face; rotation aims the figure towards the capital.
        Pos figurePos(Pos c,int turn,int x,int y,int z){
            return switch(turn){
                case 0->at(c,x,y,z);case 1->at(c,-z,y,x);
                case 2->at(c,-x,y,-z);default->at(c,z,y,-x);
            };
        }
        Map<Pos,Stone> statue(Pos c,int style,int turn){
            var m=new HashMap<Pos,Stone>();
            class Sculpt {
                void put(int x,int y,int z,Stone material){m.put(figurePos(c,turn,x,y,z),material);}
                void block(int a,int b,int d,int e,int f,int g,Stone material){
                    for(int x=a;x<=e;x++)for(int y=b;y<=f;y++)for(int z=d;z<=g;z++)put(x,y,z,material);
                }
                void oval(int cx,int cy,int cz,int rx,int ry,int rz,Stone material){
                    for(int x=-rx;x<=rx;x++)for(int y=-ry;y<=ry;y++)for(int z=-rz;z<=rz;z++)
                        if(x*x/(double)(rx*rx)+y*y/(double)(ry*ry)+z*z/(double)(rz*rz)<=1.05)
                            put(cx+x,cy+y,cz+z,material);
                }
                void limb(int ax,int ay,int az,int bx,int by,int bz,int radius,Stone material){
                    int n=Math.max(Math.abs(ax-bx),Math.max(Math.abs(ay-by),Math.abs(az-bz)))*2+1;
                    for(int i=0;i<=n;i++){
                        double t=i/(double)n;
                        oval((int)Math.round(ax+(bx-ax)*t),(int)Math.round(ay+(by-ay)*t),
                            (int)Math.round(az+(bz-az)*t),radius,radius,radius,material);
                    }
                }
            }
            var b=new Sculpt();
            // Octagonal plinth with recessed relief panels and broad
            // moulded cornices, built as a separate monument.
            for(int y=1;y<=8;y++){
                int radius=y<=2?8:y==3||y>=7?7:6;
                for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
                    if(Math.abs(x)+Math.abs(z)>radius*1.55)continue;
                    b.put(x,y,z,y==1||y==7?POLISHED_BLACKSTONE_BRICKS:
                        y==2||y==8?POLISHED_DEEPSLATE:
                        (Math.abs(x)==radius||Math.abs(z)==radius)&&Math.floorMod(x+z,4)==0?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                }
            }
            // Hidden deterministic signature used only to locate the
            // actual final monument in the visual validation export.
            b.put(0,4,0,CHISELED_POLISHED_BLACKSTONE);
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                b.put(d[0],4,d[1],CHISELED_TUFF_BRICKS);
                b.put(d[0]*2,4,d[1]*2,POLISHED_BASALT);
            }
            // Contrapposto stance: two different leg poses and detailed
            // greaves, sandals and knees instead of a solid square trunk.
            b.block(-6,9,-2,-1,10,5,POLISHED_DEEPSLATE);
            b.block(1,9,-4,6,10,1,POLISHED_DEEPSLATE);
            b.limb(-4,12,1,-3,20,1,2,POLISHED_TUFF);
            b.limb(4,12,-2,3,20,0,2,POLISHED_TUFF);
            b.limb(-3,19,1,-2,27,0,3,POLISHED_DEEPSLATE);
            b.limb(3,19,0,2,27,0,3,POLISHED_DEEPSLATE);
            for(int side:new int[]{-1,1}){
                int z=side<0?4:1;
                b.block(side*4-1,11,z,side*4+1,17,z,POLISHED_BLACKSTONE_BRICKS);
                b.oval(side*3,19,side<0?3:2,2,2,1,CHISELED_TUFF);
            }
            // Segmented armor skirt, belt, sculpted waist, chest and
            // asymmetric shoulder guard. Narrow gaps separate the straps.
            b.oval(0,27,0,5,4,3,POLISHED_DEEPSLATE);
            for(int x=-5;x<=5;x+=2)for(int z:new int[]{-3,3})
                b.block(x,23+Math.floorMod(x,2),z,x,27,z,DEEPSLATE_TILES);
            b.block(-5,27,-3,5,28,3,POLISHED_BLACKSTONE_BRICKS);
            b.block(-1,27,4,1,28,4,CHISELED_TUFF_BRICKS);
            b.oval(0,33,0,6,6,4,POLISHED_DEEPSLATE);
            b.oval(-3,35,3,3,3,2,POLISHED_TUFF);
            b.oval(3,35,3,3,3,2,POLISHED_TUFF);
            b.block(0,30,4,0,35,4,CHISELED_TUFF);
            b.oval(-6,36,0,3,3,3,DEEPSLATE_TILES);
            b.oval(6,36,0,3,3,3,POLISHED_DEEPSLATE);
            b.block(-2,38,-2,2,41,2,POLISHED_DEEPSLATE);
            // Gladiator helmet: cheek guards, black visor, broad brim,
            // sculpted brow and a high ridged crest.
            b.oval(0,43,0,4,4,4,POLISHED_TUFF);
            b.block(-4,43,-3,4,44,4,POLISHED_BLACKSTONE_BRICKS);
            b.block(-3,42,4,3,42,4,CHISELED_POLISHED_BLACKSTONE);
            b.block(-4,40,2,-3,43,4,DEEPSLATE_BRICKS);
            b.block(3,40,2,4,43,4,DEEPSLATE_BRICKS);
            b.block(-1,41,4,1,43,4,POLISHED_DEEPSLATE);
            for(int z=-4;z<=3;z++){
                int height=3+(int)Math.round(3*Math.sqrt(Math.max(0,1-z*z/20.0)));
                b.block(-1,46,z,1,46+height,z,style==1?CRACKED_DEEPSLATE_TILES:DEEPSLATE_TILES);
            }
            // Shield-bearing arm. A convex circular shield with a raised
            // rim, concentric relief and central boss, entirely in stone.
            b.limb(-6,35,0,-9,30,2,2,POLISHED_TUFF);
            b.limb(-9,30,2,-8,27,5,2,POLISHED_DEEPSLATE);
            for(int x=-7;x<=7;x++)for(int y=-8;y<=8;y++){
                double d=x*x/49.0+y*y/64.0;
                if(d>1.02)continue;
                int z=d>.74?6:d>.22?7:8;
                b.block(-8+x,29+y,5,-8+x,29+y,z,d>.74?POLISHED_BLACKSTONE_BRICKS:
                    d<.10?CHISELED_TUFF_BRICKS:d<.22?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
            }
            // Each pose has a distinctive silhouette: tall spear,
            // raised gladius, or damaged blade held at the waist.
            if(style==0){
                b.limb(6,35,0,10,31,1,2,POLISHED_TUFF);
                b.limb(10,31,1,12,34,3,2,POLISHED_DEEPSLATE);
                b.block(11,10,2,12,55,3,POLISHED_BASALT);
                for(int y=56;y<=62;y++){
                    int w=Math.max(0,2-Math.abs(y-58)/2);
                    b.block(11-w,y,2,12+w,y,3,POLISHED_ANDESITE);
                }
            }else if(style==1){
                b.limb(6,35,0,9,38,1,2,POLISHED_TUFF);
                b.limb(9,38,1,11,43,2,2,POLISHED_DEEPSLATE);
                b.block(10,40,2,11,46,3,POLISHED_BASALT);
                b.block(8,46,2,13,47,3,CHISELED_TUFF_BRICKS);
                b.block(9,48,2,12,59,3,POLISHED_ANDESITE);
                b.block(10,60,2,11,62,3,POLISHED_DEEPSLATE);
            }else{
                b.limb(6,35,0,9,29,1,2,POLISHED_TUFF);
                b.limb(9,29,1,11,27,3,2,POLISHED_DEEPSLATE);
                b.block(10,24,2,11,29,3,POLISHED_BASALT);
                b.block(8,24,2,13,25,3,CHISELED_TUFF);
                b.block(9,12,2,12,23,3,CRACKED_DEEPSLATE_TILES);
            }
            // Keep the plinth signature and foundation footprint, but
            // contract the warrior above it. Muted stone preserves the
            // gladiator identity without rivaling the royal silhouette.
            var quieter=new HashMap<Pos,Stone>();
            m.entrySet().stream().sorted(Map.Entry.comparingByKey(ORDER)).forEach(entry->{
                var q=entry.getKey();int h=q.y()-c.y();
                if(h<=8){quieter.put(q,entry.getValue());return;}
                int x=(int)Math.round((q.x()-c.x())*.72);
                int z=(int)Math.round((q.z()-c.z())*.72);
                int y=8+(int)Math.round((h-8)*.58);
                Stone material=entry.getValue()==POLISHED_TUFF||entry.getValue()==POLISHED_ANDESITE?
                    POLISHED_DEEPSLATE:entry.getValue()==CHISELED_TUFF_BRICKS?CHISELED_POLISHED_BLACKSTONE:entry.getValue();
                quieter.put(at(c,x,y,z),material);
            });
            return quieter;
        }
        Pos root(){var s=old.districts().getFirst().site();return new Pos(s.x(),s.y(),s.z());}
        record MonumentSite(Pos center,int turn,int sector,double rank){}
        final Map<String,Integer> statueRejects=new TreeMap<>();
        boolean rejectStatue(String why){statueRejects.merge(why,1,Integer::sum);return false;}
        boolean installStatue(MonumentSite site,int style){
            Pos center=site.center;var proposal=statue(center,style,site.turn);
            var roots=new HashSet<Pos>();int supported=0,total=0;
            // Keep the monument on a natural shoulder. Its broad cornice
            // can project a little over the rock, with inward-stepping
            // foundations instead of a perfectly flat 17x17 land parcel.
            for(int x=-8;x<=8;x++)for(int z=-8;z<=8;z++){
                if(Math.abs(x)+Math.abs(z)>12)continue;
                total++;
                if(originalRock(at(center,x,-1,z))&&originalRock(at(center,x,-3,z)))supported++;
                boolean rooted=false;
                for(int d=0;d<=20;d++){
                    int xx=x-Integer.signum(x)*Math.min(Math.max(0,Math.abs(x)-3),d/2);
                    int zz=z-Integer.signum(z)*Math.min(Math.max(0,Math.abs(z)-3),d/2);
                    Pos q=at(center,xx,-d,zz);
                    if(originalRock(q)){
                        if(!originalRock(at(q,0,-1,0)))return rejectStatue("thin-rock");
                        roots.add(q);rooted=true;break;
                    }
                    if(!free(q,true))return rejectStatue("foundation-conflict");
                    proposal.put(q,d<3?POLISHED_BLACKSTONE_BRICKS:COBBLED_DEEPSLATE);
                    // Fill the horizontal transition in the corbel.
                    if(d>0&&d%2==0){
                        int px=x-Integer.signum(x)*Math.min(Math.max(0,Math.abs(x)-3),(d-1)/2);
                        int pz=z-Integer.signum(z)*Math.min(Math.max(0,Math.abs(z)-3),(d-1)/2);
                        for(Pos link:new Pos[]{at(center,px,-d,pz),at(center,xx,-d,pz)}){
                            if(originalRock(link)){roots.add(link);continue;}
                            if(!free(link,true))return rejectStatue("corbel-conflict");
                            proposal.put(link,COBBLED_DEEPSLATE);
                        }
                    }
                }
                if(!rooted)return rejectStatue("no-root");
            }
            if(supported*5<total*2||roots.size()<50)return rejectStatue("insufficient-host");
            // Natural protrusions may be retained inside the base of the
            // plinth, but never inside the figure. Nothing is excavated.
            for(var q:List.copyOf(proposal.keySet())){
                if(q.y()<=center.y()+3&&originalRock(q)){proposal.remove(q);roots.add(q);continue;}
                if(!free(q,true))return rejectStatue("sculpture-conflict");
                for(int y=0;y<=3;y++)if(prior.contains(at(q,0,-y,0)))return rejectStatue("public-route");
            }
            // Flood from every genuine natural-rock contact. A few
            // disconnected ornament voxels can be discarded, but not a
            // detached limb, helmet or shield.
            var seen=new HashSet<Pos>();var todo=new ArrayDeque<Pos>();
            for(var q:roots)for(var d:FACES){
                var n=at(q,d[0],d[1],d[2]);if(proposal.containsKey(n)&&seen.add(n))todo.add(n);
            }
            while(!todo.isEmpty()){
                var q=todo.removeFirst();
                for(var d:FACES){
                    var n=at(q,d[0],d[1],d[2]);if(proposal.containsKey(n)&&seen.add(n))todo.add(n);
                }
            }
            int loose=proposal.size()-seen.size();
            if(loose>24)return rejectStatue("detached-sculpture");
            proposal.keySet().retainAll(seen);
            blocks.putAll(proposal);
            var expected=new HashSet<>(prior);expected.removeAll(occupiedFloors);
            if(!Walkability.reachable(blocks,(x,y,z)->rock(new Pos(x,y,z)),root()).containsAll(expected)){
                proposal.keySet().forEach(blocks::remove);return rejectStatue("reachability");
            }
            anchors.addAll(roots);
            int height=proposal.keySet().stream().mapToInt(Pos::y).max().orElse(center.y())-center.y();
            System.out.println("ANCIENT_SENTINEL_PASS type="+(style==0?"SPEAR_GLADIATOR":style==1?"GLADIUS_GLADIATOR":"BROKEN_BLADE_GLADIATOR")+
                " center="+center+" blocks="+proposal.size()+" height="+height+" roots="+roots.size()+" sector="+site.sector+" occupiedWalkCells=0 discardedOrnaments="+loose);
            return true;
        }
        int statues(){
            var p=t.profile();var royal=root();var candidates=new ArrayList<MonumentSite>();
            // Survey independent rock crowns across the abyss, rather than
            // selecting hallways or public walking surfaces. Rank broad,
            // exposed promontories visible from the capital.
            for(int x=-Math.min(270,p.rx()-30);x<=Math.min(270,p.rx()-30);x+=7)
                for(int z=-Math.min(260,p.rz()-30);z<=Math.min(260,p.rz()-30);z+=7){
                    double dist=Math.hypot(x,z);
                    if(dist<125||dist>290||Math.abs(x)<40&&z>royal.z()-p.z())continue;
                    int xx=p.x()+x,zz=p.z()+z;
                    for(var air:t.airIntervals(xx,zz)){
                        int y=air.floor();
                        if(y<royal.y()-100||y>royal.y()+65||air.roof()-y<44)continue;
                        var center=new Pos(xx,y,zz);
                        if(blocks.containsKey(center)||!originalRock(at(center,0,-1,0)))continue;
                        int good=0,total=0;
                        for(int dx:new int[]{-7,0,7})for(int dz:new int[]{-7,0,7}){
                            total++;
                            if(originalRock(at(center,dx,-2,dz))&&free(at(center,dx,5,dz),true)&&
                                free(at(center,dx,24,dz),true))good++;
                        }
                        if(good<5)continue;
                        int vx=royal.x()-xx,vz=royal.z()-zz;
                        int turn=Math.abs(vx)>Math.abs(vz)?(vx>0?3:1):(vz>0?0:2);
                        // Unobstructed line of sight from the balcony/city
                        // towards the helmet, plus a clear near foreground.
                        int visible=0;
                        for(int i=2;i<=10;i++){
                            double f=i/12.0;
                            Pos q=new Pos((int)Math.round(xx+(royal.x()-xx)*f),
                                (int)Math.round(y+29+(royal.y()+12-y-29)*f),
                                (int)Math.round(zz+(royal.z()-zz)*f));
                            if(free(q,false))visible++;
                        }
                        if(visible<4)continue;
                        int sector=Math.floorMod((int)Math.round(Math.atan2(z,x)*4/Math.PI),8);
                        candidates.add(new MonumentSite(center,turn,sector,Math.abs(dist-205)*.3+
                            Math.abs(y-royal.y()+45)*.55-visible*2));
                    }
                }
            candidates.sort(Comparator.comparingDouble(MonumentSite::rank).thenComparing(MonumentSite::center,ORDER));
            var installed=new ArrayList<Pos>();var sectors=new HashSet<Integer>();int tried=0;
            for(int pass=0;pass<2;pass++)for(var q:candidates){
                if(installed.size()>=2||tried>=1500)break;
                if(pass==0&&sectors.contains(q.sector))continue;
                if(installed.stream().anyMatch(a->Math.hypot(a.x()-q.center.x(),a.z()-q.center.z())<65))continue;
                tried++;
                for(int lift:new int[]{0,2,4}){
                    var adjusted=new MonumentSite(at(q.center,0,lift,0),q.turn,q.sector,q.rank);
                    if(installStatue(adjusted,installed.size()%3)){installed.add(adjusted.center);sectors.add(q.sector);break;}
                }
            }
            System.out.println("V30_DISCREET_GLADIATORS accepted="+installed.size()+" candidates="+candidates.size()+" tried="+tried+" sectors="+sectors+" rejected="+statueRejects);
            return installed.size();
        }
        // Great Chains: hollow circular stone rings follow the tangent of
        // a gravity-sagging span between two natural rock faces.
        record RockAnchor(Pos face,int dx,int dz,String kind){}
        record Socket(Map<Pos,Stone> masonry,Set<Pos> roots){}
        record Pair(RockAnchor a,RockAnchor b,double distance,double rank){}
        record Vec(double x,double y,double z){
            Vec plus(Vec v){return new Vec(x+v.x,y+v.y,z+v.z);}
            Vec times(double f){return new Vec(x*f,y*f,z*f);}
            double dot(Vec v){return x*v.x+y*v.y+z*v.z;}
            Vec minus(Vec v){return plus(v.times(-1));}
            double length(){return Math.sqrt(dot(this));}
            Vec unit(){return times(1/length());}
            static Vec of(Pos p){return new Vec(p.x(),p.y(),p.z());}
        }
        boolean safe(Pos q){
            if(!free(q,true))return false;
            for(int dy=1;dy<=4;dy++)if(prior.contains(at(q,0,-dy,0)))return false;
            return true;
        }
        // A natural anchor is the first air cell next to a real rock
        // face. Require a solid core several blocks deep; never build a
        // freestanding tower, artificial stalagmite, or vertical column.
        boolean originalRock(Pos q){
            return t.at(q.x(),q.y(),q.z())==CaveSurvey.Material.ROCK&&
                !cuts.contains(q)&&!blocks.containsKey(q);
        }
        RockAnchor naturalAnchor(Pos face,int dx,int dz){
            if(!safe(face))return null;
            int solid=0;
            for(int w=-2;w<=2;w++)for(int h=-2;h<=2;h++){
                boolean backed=true;
                for(int d=1;d<=4;d++){
                    Pos q=at(face,-dx*d-dz*w,h,-dz*d+dx*w);
                    if(!originalRock(q)){backed=false;break;}
                }
                if(backed)solid++;
            }
            if(solid<12)return null;
            // Classification is based on actual rock continuity, not
            // an invented structure label or the raw cave heightmap.
            int bx=face.x()-dx*5,bz=face.z()-dz*5;
            boolean below=rock(new Pos(bx,face.y()-18,bz))==CaveSurvey.Material.ROCK;
            boolean above=rock(new Pos(bx,face.y()+18,bz))==CaveSurvey.Material.ROCK;
            String kind=above&&!below?"HANGING_ROCK":below&&!above?"RISING_ROCK":
                above&&below?"ROCK_COLUMN_OR_CLIFF":"ROCK_OUTCROP";
            return new RockAnchor(face,dx,dz,kind);
        }
        // True toroidal links: equal radius in both plane axes, with
        // alternating orthogonal planes sharing the local span tangent.
        Map<Pos,Stone> ring(Vec center,Vec tangent,Vec radial,double radius,int index){
            var m=new HashMap<Pos,Stone>();double tube=1.30;
            int r=(int)Math.ceil(radius+tube+1);
            for(int x=(int)Math.floor(center.x)-r;x<=(int)Math.ceil(center.x)+r;x++)
                for(int y=(int)Math.floor(center.y)-r;y<=(int)Math.ceil(center.y)+r;y++)
                    for(int z=(int)Math.floor(center.z)-r;z<=(int)Math.ceil(center.z)+r;z++){
                        Vec v=new Vec(x-center.x,y-center.y,z-center.z);
                        double u=v.dot(tangent),w=v.dot(radial);
                        double rho=Math.hypot(u,w),normal2=Math.max(0,v.dot(v)-u*u-w*w);
                        if((rho-radius)*(rho-radius)+normal2>tube*tube)continue;
                        m.put(new Pos(x,y,z),index%3==0?POLISHED_DEEPSLATE:POLISHED_BLACKSTONE_BRICKS);
                    }
            return m;
        }
        // Equal-height supports use an actual catenary. For unequal
        // supports the linear term adds the difference in anchor levels.
        Vec curve(Vec a,Vec b,double t,double sag){
            double k=2.1;
            double offset=sag*(Math.cosh(k*(t-.5))-Math.cosh(k*.5))/(Math.cosh(k*.5)-1);
            return a.times(1-t).plus(b.times(t)).plus(new Vec(0,offset,0));
        }
        // Conforming short stone socket. Every cross-section ray
        // terminates inside existing rock; the irregular formation
        // remains intact and visible. No foundation towers.
        Socket socket(RockAnchor a,Vec direction,Vec side){
            var m=new HashMap<Pos,Stone>();var roots=new HashSet<Pos>();
            Vec face=Vec.of(a.face);
            for(int w=-2;w<=2;w++)for(int h=-2;h<=2;h++){
                if(Math.abs(w)+Math.abs(h)>3)continue;
                Vec base=face.plus(side.times(w)).plus(new Vec(0,h,0));
                var ray=new HashMap<Pos,Stone>();Pos root=null;
                for(int d=5;d>=-8;d--){
                    Vec v=base.plus(direction.times(d));
                    Pos q=new Pos((int)Math.round(v.x),(int)Math.round(v.y),(int)Math.round(v.z));
                    if(rock(q)==CaveSurvey.Material.ROCK){
                        if(!originalRock(q))return null;
                        // Reject a detached paper-thin flake.
                        Pos back=at(q,-a.dx,0,-a.dz);
                        if(!originalRock(back))return null;
                        root=q;break;
                    }
                    if(!safe(q))return null;
                    ray.put(q,d>=3?CHISELED_POLISHED_BLACKSTONE:POLISHED_BLACKSTONE_BRICKS);
                }
                if(root==null||ray.isEmpty())return null;
                roots.add(root);m.putAll(ray);
            }
            if(roots.size()<6||m.isEmpty()||!connected(m.keySet())||!adjacent(m.keySet(),roots))return null;
            return new Socket(m,roots);
        }
        static final int[][] FACES={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        boolean adjacent(Set<Pos> a,Set<Pos> b){
            for(var q:a){
                if(b.contains(q))return true;
                for(var d:FACES)if(b.contains(at(q,d[0],d[1],d[2])))return true;
            }
            return false;
        }
        boolean connected(Set<Pos> shape){
            var todo=new ArrayDeque<Pos>();var seen=new HashSet<Pos>();
            var first=shape.iterator().next();todo.add(first);seen.add(first);
            while(!todo.isEmpty()){
                var q=todo.removeFirst();
                for(var d:FACES){var n=at(q,d[0],d[1],d[2]);if(shape.contains(n)&&seen.add(n))todo.add(n);}
            }
            return seen.size()==shape.size();
        }
        boolean span(RockAnchor a,RockAnchor b,double distance,int phase){
            Vec aa=Vec.of(a.face),bb=Vec.of(b.face);
            Vec horizontal=new Vec(bb.x-aa.x,0,bb.z-aa.z).unit();
            // The first and last rings attach to short sockets set
            // directly against naturally generated rock.
            aa=aa.plus(horizontal.times(8));bb=bb.minus(horizontal.times(8));
            double sag=Math.min(30,Math.max(12,distance*.24));
            Vec side=new Vec(-horizontal.z,0,horizontal.x);
            var sa=socket(a,horizontal,side);var sb=socket(b,horizontal.times(-1),side);
            if(sa==null||sb==null)return false;
            var supportA=sa.masonry;var supportB=sb.masonry;
            if(!Collections.disjoint(supportA.keySet(),supportB.keySet()))return false;
            var points=new ArrayList<Vec>();
            points.add(curve(aa,bb,0,sag));
            double length=0;
            Vec prev=points.getFirst();
            for(int i=1;i<=240;i++){
                Vec q=curve(aa,bb,i/240.0,sag);
                length+=q.minus(prev).length();points.add(q);prev=q;
            }
            int count=Math.max(5,(int)Math.round(length/7.1)+1);
            var chain=new HashMap<Pos,Stone>();
            int cursor=1;double passed=0;Set<Pos> last=null;
            for(int i=0;i<count;i++){
                double target=length*i/(count-1.0);
                while(cursor<points.size()-1&&passed+points.get(cursor).minus(points.get(cursor-1)).length()<target){
                    passed+=points.get(cursor).minus(points.get(cursor-1)).length();cursor++;
                }
                Vec p0=points.get(cursor-1),p1=points.get(cursor);
                double f=Math.max(0,Math.min(1,(target-passed)/p1.minus(p0).length()));
                Vec center=p0.times(1-f).plus(p1.times(f)),tangent=p1.minus(p0).unit();
                Vec up=new Vec(0,1,0);up=up.minus(tangent.times(up.dot(tangent))).unit();
                Vec radial=((i+phase)&1)==0?up:side;
                var link=ring(center,tangent,radial,4.6,i);
                if(link.size()<60||!connected(link.keySet()))return false;
                if(last!=null&&!adjacent(last,link.keySet()))return false;
                last=link.keySet();
                for(var q:link.keySet()){
                    if(supportA.containsKey(q)||supportB.containsKey(q)){
                        if(i!=0&&i!=count-1)return false;
                    }else if(!safe(q))return false;
                }
                chain.putAll(link);
            }
            if(!adjacent(chain.keySet(),supportA.keySet())||!adjacent(chain.keySet(),supportB.keySet()))return false;
            var proposal=new HashMap<>(supportA);proposal.putAll(supportB);
            chain.forEach(proposal::putIfAbsent);
            for(var q:proposal.keySet())if(!safe(q))return false;
            if(!Collections.disjoint(sa.roots,proposal.keySet())||!Collections.disjoint(sb.roots,proposal.keySet()))return false;
            blocks.putAll(proposal);
            var expected=new HashSet<>(prior);expected.removeAll(occupiedFloors);
            if(!Walkability.reachable(blocks,(x,y,z)->rock(new Pos(x,y,z)),root()).containsAll(expected)){
                proposal.keySet().forEach(blocks::remove);return false;
            }
            anchors.addAll(sa.roots);anchors.addAll(sb.roots);
            System.out.println("NATURAL_CHAIN_PASS a="+a.face+" b="+b.face+" rockTypes="+a.kind+","+b.kind+
                " rockRoots="+sa.roots.size()+","+sb.roots.size()+" links="+count+" length="+Math.round(length)+
                " sag="+Math.round(sag)+" chainBlocks="+chain.size()+" socketBlocks="+(supportA.size()+supportB.size()));
            return true;
        }
        int chains(){
            var p=t.profile();
            // Trace cross-sections through the real cavern. Consecutive
            // air runs between two natural faces give ideal opposed
            // anchors; other facing outcrops can be paired diagonally.
            var faces=new ArrayList<RockAnchor>();var pairs=new ArrayList<Pair>();
            var known=new HashSet<String>();
            int reach=Math.min(250,Math.min(p.rx(),p.rz())-20);
            int base=root().y();
            int top=Math.max(base+108,p.y()+p.ry()-12);
            for(int y=top;y>=base-108;y-=12)for(int cross=-reach;cross<=reach;cross+=10)
                for(int axis=0;axis<2;axis++){
                    int run=Integer.MIN_VALUE;
                    for(int along=-reach;along<=reach;along++){
                        int x=p.x()+(axis==0?along:cross),z=p.z()+(axis==0?cross:along);
                        boolean air=rock(new Pos(x,y,z))==CaveSurvey.Material.AIR;
                        if(air){if(run==Integer.MIN_VALUE)run=along;continue;}
                        if(run==Integer.MIN_VALUE)continue;
                        int lo=run,hi=along-1;run=Integer.MIN_VALUE;
                        int length=hi-lo;
                        if(length<48||lo==-reach)continue;
                        Pos left=new Pos(p.x()+(axis==0?lo:cross),y,p.z()+(axis==0?cross:lo));
                        Pos right=new Pos(p.x()+(axis==0?hi:cross),y,p.z()+(axis==0?cross:hi));
                        RockAnchor a=naturalAnchor(left,axis==0?1:0,axis==0?0:1);
                        RockAnchor b=naturalAnchor(right,axis==0?-1:0,axis==0?0:-1);
                        for(var f:new RockAnchor[]{a,b})if(f!=null){
                            String key=f.face+":"+f.dx+":"+f.dz;
                            if(known.add(key))faces.add(f);
                        }
                        if(a!=null&&b!=null&&length<=190)offer(pairs,a,b,p,base);
                    }
                }
            // Deterministic diagonal pairing, bounded for large caverns.
            // Pair within each vertical stratum separately, so a rich
            // middle shelf cannot consume the entire anchor search.
            for(int band=0;band<3;band++){
                final int level=band;
                int target=band==0?base-35:band==1?base+42:base+(top-base)*3/4;
                var selected=faces.stream().filter(f->band(f.face.y(),base,top)==level)
                    .sorted(Comparator.comparingDouble((RockAnchor f)->Math.abs(f.face.y()-target)*.65+
                        Math.hypot(f.face.x()-p.x(),f.face.z()-p.z())*.16).thenComparing(f->f.face,ORDER))
                    .limit(500).toList();
                for(int i=0;i<selected.size();i++)for(int j=i+1;j<selected.size();j++)
                    offer(pairs,selected.get(i),selected.get(j),p,base);
            }
            int installed=0,attempt=0;var used=new ArrayList<Pos>();
            var tried=new HashSet<String>();
            int[] counts=new int[3];var elevations=new ArrayList<Integer>();
            var types=new TreeMap<String,Integer>();
            // Prefer two near-roof spans, then mid and lower routes.
            // If one band genuinely cannot fit, use other surveyed faces.
            for(int wanted:new int[]{2,1,0,2,1,0,2,1,2,0}){
                if(installed>=8||attempt>=3200)break;
                final int target=wanted==0?base-35:wanted==1?base+42:base+(top-base)*(counts[2]==0?9:7)/10;
                var options=pairs.stream().filter(pair->band((pair.a.face.y()+pair.b.face.y())/2,base,top)==wanted)
                    .sorted(Comparator.comparingDouble(pair->pair.rank+Math.abs((pair.a.face.y()+pair.b.face.y())*.5-target)*1.1-
                        (types.containsKey(typeKey(pair))?0:32))).toList();
                int local=0;
                for(var pair:options){
                    if(local>=320||attempt>=3200)break;
                    if(used.stream().anyMatch(q->nearAnchor(q,pair.a.face)||nearAnchor(q,pair.b.face)))continue;
                    if(!tried.add(pair.a.face+":"+pair.b.face))continue;
                    Vec a=Vec.of(pair.a.face),b=Vec.of(pair.b.face);
                    Vec dir=new Vec(b.x-a.x,0,b.z-a.z).unit();
                    a=a.plus(dir.times(8));b=b.minus(dir.times(8));
                    double sag=Math.min(30,Math.max(12,pair.distance*.24));
                    boolean open=true;
                    for(int i=1;i<12;i++){
                        Vec v=curve(a,b,i/12.0,sag);
                        if(!safe(new Pos((int)Math.round(v.x),(int)Math.round(v.y),(int)Math.round(v.z)))){
                            open=false;break;
                        }
                    }
                    if(!open)continue;
                    attempt++;local++;
                    if(span(pair.a,pair.b,pair.distance,installed)){
                        installed++;counts[wanted]++;used.add(pair.a.face);used.add(pair.b.face);
                        int elevation=(pair.a.face.y()+pair.b.face.y())/2;
                        elevations.add(elevation);types.merge(typeKey(pair),1,Integer::sum);
                        int roofGap=0,roofSamples=0;
                        for(int i=1;i<=5;i++){
                            Vec v=curve(a,b,i/6.0,sag);
                            int xx=(int)Math.round(v.x),yy=(int)Math.round(v.y),zz=(int)Math.round(v.z);
                            for(var air:t.airIntervals(xx,zz))if(yy>=air.floor()&&yy<=air.roof()){
                                roofGap+=air.roof()-yy;roofSamples++;break;
                            }
                        }
                        System.out.println("V23_CHAIN_BAND band="+wanted+" elevation="+elevation+" roofDatum="+top+
                            " meanLocalRoofGap="+(roofSamples==0?-1:roofGap/roofSamples)+" type="+typeKey(pair));
                        break;
                    }
                }
            }
            System.out.println("V23_CHAIN_DIVERSITY low="+counts[0]+" mid="+counts[1]+" high="+counts[2]+" elevations="+elevations+" types="+types);
            System.out.println("NATURAL_CHAIN_SUMMARY faces="+faces.size()+" pairs="+pairs.size()+" attempts="+attempt+" spans="+installed+" artificialPylons=0");
            return installed;
        }
        int band(int y,int base,int top){
            if(y<base+5)return 0;
            return y>=base+Math.max(70,(top-base)*3/5)?2:1;
        }
        boolean nearAnchor(Pos a,Pos b){
            return Math.hypot(a.x()-b.x(),a.z()-b.z())<25&&Math.abs(a.y()-b.y())<28;
        }
        String typeKey(Pair p){
            return p.a.kind.compareTo(p.b.kind)<=0?p.a.kind+"/"+p.b.kind:p.b.kind+"/"+p.a.kind;
        }
        void offer(List<Pair> pairs,RockAnchor a,RockAnchor b,MonumentalCavern.Profile p,int base){
            double x=b.face.x()-a.face.x(),z=b.face.z()-a.face.z(),distance=Math.hypot(x,z);
            if(distance<55||distance>190||Math.abs(a.face.y()-b.face.y())>34)return;
            if((x*a.dx+z*a.dz)/distance<.80||(-x*b.dx-z*b.dz)/distance<.80)return;
            double mx=(a.face.x()+b.face.x())*.5,mz=(a.face.z()+b.face.z())*.5;
            double y=(a.face.y()+b.face.y())*.5;
            double rank=Math.abs(distance-100)*.7+Math.hypot(mx-p.x(),mz-p.z())*.16+
                Math.abs(a.face.y()-b.face.y())*.5;
            if(a.kind.equals("HANGING_ROCK")||a.kind.equals("RISING_ROCK"))rank-=9;
            if(b.kind.equals("HANGING_ROCK")||b.kind.equals("RISING_ROCK"))rank-=9;
            pairs.add(new Pair(a,b,distance,rank));
        }
        CityBlueprint.SurveyedCity result(){
            return new CityBlueprint.SurveyedCity(old.districts(),old.routes(),
                new CityBlueprint.Piece(blocks,clear,anchors),old.rockWorks());
        }
    }
    static List<Pos> monumentCenters(Map<Pos,Stone> blocks){
        return blocks.entrySet().stream().filter(e->e.getValue()==CHISELED_POLISHED_BLACKSTONE)
            .map(Map.Entry::getKey).filter(q->{
                for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}})
                    if(blocks.get(at(q,d[0],0,d[1]))!=CHISELED_TUFF_BRICKS||
                       blocks.get(at(q,d[0]*2,0,d[1]*2))!=POLISHED_BASALT)return false;
                return blocks.get(at(q,0,4,0))==POLISHED_DEEPSLATE;
            }).map(q->at(q,0,-4,0)).sorted(ORDER).toList();
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain,boolean reference){
        var e=new Edit(old,terrain,reference);
        int statues=e.statues(),chains=e.chains();
        var result=e.result();
        var expected=new HashSet<>(e.prior);expected.removeAll(e.occupiedFloors);
        var reached=Walkability.reachableCity(result,terrain);
        if(!reached.containsAll(expected)||!reached.containsAll(e.required)||!Walkability.audit(result,terrain).complete()){
            System.out.println("ANCIENT_RELICS_ROLLBACK");return old;
        }
        System.out.println("ANCIENT_RELICS_PASS statues="+statues+" chains="+chains);
        return result;
    }
}
