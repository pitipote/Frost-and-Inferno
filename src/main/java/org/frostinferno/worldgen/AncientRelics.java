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
        Map<Pos,Stone> statue(Pos c,int style){
            var m=new HashMap<Pos,Stone>();
            box(m,c,-3,1,-3,3,1,3,POLISHED_BLACKSTONE_BRICKS);
            box(m,c,-2,2,-2,2,2,2,CHISELED_TUFF_BRICKS);
            box(m,c,-2,3,-2,2,3,2,DEEPSLATE_TILES);
            if(style==0){
                // First Crown: colossal robed king, crown and sceptre.
                for(int side:new int[]{-1,1})
                    box(m,c,side*2,4,-1,side*2,8,1,DEEPSLATE_BRICKS);
                box(m,c,-2,8,-2,2,13,1,POLISHED_DEEPSLATE);
                box(m,c,-3,12,-2,3,14,1,DEEPSLATE_BRICKS);
                box(m,c,-4,9,-1,-3,13,0,POLISHED_DEEPSLATE);
                box(m,c,3,10,-1,4,13,0,POLISHED_DEEPSLATE);
                box(m,c,4,4,0,4,17,0,POLISHED_BASALT);
                box(m,c,3,17,-1,5,17,1,CHISELED_TUFF);
                box(m,c,-1,15,-1,1,17,1,CHISELED_TUFF);
                box(m,c,-2,18,-2,2,18,2,POLISHED_BLACKSTONE_BRICKS);
                for(int x:new int[]{-2,0,2})box(m,c,x,19,-1,x,20,1,CHISELED_TUFF_BRICKS);
            }else{
                // Forgotten Sentinel: bowed head, shield, fractured sword
                // arm. The asymmetric damage is deliberate and supported.
                box(m,c,-2,4,-1,-1,7,1,DEEPSLATE_BRICKS);
                box(m,c,1,4,-1,2,6,2,CRACKED_DEEPSLATE_BRICKS);
                box(m,c,-2,7,-1,2,11,1,POLISHED_DEEPSLATE);
                box(m,c,-3,10,-1,3,11,1,DEEPSLATE_BRICKS);
                box(m,c,-3,7,-1,-3,10,1,POLISHED_DEEPSLATE);
                box(m,c,-4,6,-2,-3,10,0,POLISHED_BLACKSTONE_BRICKS);
                box(m,c,-4,8,-3,-4,9,1,CHISELED_POLISHED_BLACKSTONE);
                box(m,c,3,10,0,3,11,0,CRACKED_DEEPSLATE_TILES);
                box(m,c,-1,12,0,1,14,2,CHISELED_TUFF);
                box(m,c,-2,14,0,2,14,1,POLISHED_DEEPSLATE);
                box(m,c,0,15,0,0,15,1,CHISELED_TUFF_BRICKS);
            }
            return m;
        }
        boolean installStatue(Pos center,int style){
            // A broad existing plaza supports a real pedestal. Keep
            // surrounding aisles and all named district roots accessible.
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)
                if(!prior.contains(at(center,x,0,z)))return false;
            var proposal=statue(center,style);
            for(var q:proposal.keySet()){
                if(!free(q,false))return false;
                for(int y=1;y<=3;y++)if(required.contains(at(q,0,-y,0)))return false;
            }
            var changed=new HashSet<Pos>();
            for(var q:proposal.keySet())for(int y=1;y<=2;y++){
                var below=at(q,0,-y,0);if(prior.contains(below))changed.add(below);
            }
            if(!Collections.disjoint(required,changed))return false;
            blocks.putAll(proposal);
            var expected=new HashSet<>(prior);expected.removeAll(occupiedFloors);expected.removeAll(changed);
            if(!Walkability.reachable(blocks,(x,y,z)->rock(new Pos(x,y,z)),root()).containsAll(expected)){
                proposal.keySet().forEach(blocks::remove);return false;
            }
            clear.removeAll(proposal.keySet());occupiedFloors.addAll(changed);
            System.out.println("ANCIENT_SENTINEL_PASS type="+(style==0?"FIRST_CROWN":"FORGOTTEN_GUARDIAN")+" center="+center+" blocks="+proposal.size());
            return true;
        }
        Pos root(){var s=old.districts().getFirst().site();return new Pos(s.x(),s.y(),s.z());}
        int statues(){
            var root=root();var candidates=prior.stream().filter(q->Math.floorMod(q.x(),3)==0&&Math.floorMod(q.z(),3)==0&&
                Math.hypot(q.x()-root.x(),q.z()-root.z())>12&&Math.hypot(q.x()-root.x(),q.z()-root.z())<180&&
                q.y()<root.y()+15).sorted(Comparator.comparingDouble((Pos q)->Math.hypot(q.x()-root.x(),q.z()-root.z())+
                Math.abs(q.y()-root.y())*.8).thenComparing(ORDER)).toList();
            var installed=new ArrayList<Pos>();
            int tries=0;
            for(var q:candidates){
                if(tries++>=4000||installed.size()>=4)break;
                if(installed.stream().anyMatch(a->Math.hypot(a.x()-q.x(),a.z()-q.z())<30))continue;
                if(installStatue(q,installed.size()%2))installed.add(q);
            }
            return installed.size();
        }
        // Great Chains: hollow circular stone rings follow the tangent of
        // a gravity-sagging span between two independently founded pylons.
        record Pylon(Pos crown,int ground,Map<Pos,Stone> masonry,Set<Pos> roots){}
        record Pair(Pylon a,Pylon b,double distance,double rank){}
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
        // Broad octagonal plinth, chamfered and fluted shaft, capitals
        // and a monumental crowned socket. Every column meets rock.
        Pylon pylon(int x,int z,int top,int ground){
            int h=top-ground;
            if(h<30||h>135)return null;
            var center=new Pos(x,top,z);
            var masonry=new HashMap<Pos,Stone>();
            var roots=new HashSet<Pos>();
            for(int dx=-7;dx<=7;dx++)for(int dz=-7;dz<=7;dz++){
                int radius=Math.max(Math.abs(dx),Math.abs(dz));
                int diagonal=Math.abs(dx)+Math.abs(dz);
                if(radius>7||diagonal>11)continue;
                int topY=radius<=4&&diagonal<=7?top+5:
                    radius<=6&&diagonal<=9?top+1:ground+4;
                // Build each column from its own actual rock surface.
                int bottom=Integer.MIN_VALUE;
                for(int y=topY;y>=ground-38;y--){
                    var q=new Pos(x+dx,y,z+dz);
                    if(rock(q)==CaveSurvey.Material.ROCK){
                        if(cuts.contains(q)||blocks.containsKey(q))return null;
                        bottom=y+1;roots.add(q);break;
                    }
                    if(!safe(q))return null;
                }
                if(bottom==Integer.MIN_VALUE)return null;
                for(int y=bottom;y<=topY;y++){
                    int age=y-ground,capital=top-y;
                    int width=age<=4?7:age<=8?6:capital<=5?6:capital<=10?5:4;
                    if(radius>width||diagonal>width+3)continue;
                    // Upper capital and its projecting cornice are
                    // supported by the shaft; no floating perimeter.
                    Stone stone=age<=2||capital==0||capital==4||capital==9?POLISHED_DEEPSLATE:
                        capital<2?CHISELED_POLISHED_BLACKSTONE:
                        age<8?POLISHED_BLACKSTONE_BRICKS:
                        (Math.abs(dx)==4||Math.abs(dz)==4)&&Math.floorMod(dx+dz,2)==0?POLISHED_BASALT:
                        Math.floorMod(age,12)==0?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS;
                    masonry.put(new Pos(x+dx,y,z+dz),stone);
                }
            }
            if(!masonry.containsKey(center)||roots.size()<25)return null;
            return new Pylon(center,ground,masonry,roots);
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
        // Project a carved stone collar toward the opposite support.
        // This leaves the circular end ring outside the tower silhouette.
        Map<Pos,Stone> socket(Pylon p,Vec direction,Vec side){
            var m=new HashMap<>(p.masonry);
            Vec crown=Vec.of(p.crown);
            for(double d=0;d<=7.5;d+=.5)for(int w=-2;w<=2;w++)for(int h=-2;h<=2;h++){
                if(Math.abs(w)+Math.abs(h)>3)continue;
                Vec q=crown.plus(direction.times(d)).plus(side.times(w)).plus(new Vec(0,h,0));
                var pos=new Pos((int)Math.round(q.x),(int)Math.round(q.y),(int)Math.round(q.z));
                m.putIfAbsent(pos,d>=6?CHISELED_POLISHED_BLACKSTONE:POLISHED_BLACKSTONE_BRICKS);
            }
            return m;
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
        boolean span(Pylon a,Pylon b,double distance,int phase){
            Vec aa=Vec.of(a.crown),bb=Vec.of(b.crown);
            Vec horizontal=new Vec(bb.x-aa.x,0,bb.z-aa.z).unit();
            // The first/last links enter the socket on the facing
            // capital, not the middle of the stone shaft.
            aa=aa.plus(horizontal.times(9));bb=bb.minus(horizontal.times(9));
            double sag=Math.min(30,Math.max(12,distance*.24));
            Vec side=new Vec(-horizontal.z,0,horizontal.x);
            var supportA=socket(a,horizontal,side);var supportB=socket(b,horizontal.times(-1),side);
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
            if(!Collections.disjoint(a.roots,proposal.keySet())||!Collections.disjoint(b.roots,proposal.keySet()))return false;
            blocks.putAll(proposal);
            var expected=new HashSet<>(prior);expected.removeAll(occupiedFloors);
            if(!Walkability.reachable(blocks,(x,y,z)->rock(new Pos(x,y,z)),root()).containsAll(expected)){
                proposal.keySet().forEach(blocks::remove);return false;
            }
            anchors.addAll(a.roots);anchors.addAll(b.roots);
            System.out.println("GREAT_CHAIN_PASS a="+a.crown+" b="+b.crown+" pillarHeights="+(a.crown.y()-a.ground)+","+(b.crown.y()-b.ground)+
                " links="+count+" length="+Math.round(length)+" sag="+Math.round(sag)+" chainBlocks="+chain.size()+" masonry="+proposal.size());
            return true;
        }
        int chains(){
            var p=t.profile();var random=new SplittableRandom(p.seed()^0x434841494e53L);
            record Site(int x,int z,int score){}
            var sites=new ArrayList<Site>();
            for(int x=-210;x<=210;x+=12)for(int z=-204;z<=204;z+=12){
                double d=Math.hypot(x,z);
                if(d<80||d>235)continue;
                sites.add(new Site(p.x()+x,p.z()+z,(int)Math.abs(d-138)+random.nextInt(0,20)));
            }
            sites.sort(Comparator.comparingInt(Site::score).thenComparingInt(Site::x).thenComparingInt(Site::z));
            var pylons=new ArrayList<Pylon>();
            for(var site:sites){
                if(pylons.size()>=90)break;
                for(var air:t.airIntervals(site.x,site.z).reversed()){
                    int floor=air.floor();
                    for(int elevation:new int[]{root().y()+52,root().y()+70,root().y()+35,floor+65,floor+42}){
                        if(elevation-floor<30||elevation-floor>135||elevation+10>air.roof())continue;
                        if(!safe(new Pos(site.x,elevation,site.z)))continue;
                        var candidate=pylon(site.x,site.z,elevation,floor);
                        if(candidate!=null){pylons.add(candidate);break;}
                    }
                    if(!pylons.isEmpty()&&pylons.getLast().crown.x()==site.x&&pylons.getLast().crown.z()==site.z)break;
                }
            }
            var pairs=new ArrayList<Pair>();
            for(int i=0;i<pylons.size();i++)for(int j=i+1;j<pylons.size();j++){
                var a=pylons.get(i);var b=pylons.get(j);
                double distance=Math.hypot(a.crown.x()-b.crown.x(),a.crown.z()-b.crown.z());
                if(distance<55||distance>150||Math.abs(a.crown.y()-b.crown.y())>24)continue;
                double mx=(a.crown.x()+b.crown.x())*.5,mz=(a.crown.z()+b.crown.z())*.5;
                // Favor the city-facing spans and visible negative space.
                double rank=Math.abs(distance-96)+Math.hypot(mx-p.x(),mz-p.z())*.17+
                    Math.abs(a.crown.y()-b.crown.y())*.8;
                pairs.add(new Pair(a,b,distance,rank));
            }
            pairs.sort(Comparator.comparingDouble(Pair::rank));
            int installed=0,attempt=0;var used=new ArrayList<Pos>();
            for(var pair:pairs){
                if(installed>=4||attempt>=700)break;
                if(used.stream().anyMatch(q->Math.hypot(q.x()-pair.a.crown.x(),q.z()-pair.a.crown.z())<27||
                    Math.hypot(q.x()-pair.b.crown.x(),q.z()-pair.b.crown.z())<27))continue;
                attempt++;
                if(span(pair.a,pair.b,pair.distance,installed)){
                    installed++;used.add(pair.a.crown);used.add(pair.b.crown);
                }
            }
            System.out.println("GREAT_CHAIN_SUMMARY pylons="+pylons.size()+" pairs="+pairs.size()+" attempts="+attempt+" spans="+installed);
            return installed;
        }
        CityBlueprint.SurveyedCity result(){
            return new CityBlueprint.SurveyedCity(old.districts(),old.routes(),
                new CityBlueprint.Piece(blocks,clear,anchors),old.rockWorks());
        }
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
