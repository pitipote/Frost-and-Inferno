package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Side districts follow vertical rock faces rather than selecting the
 * highest floor of a column. Each proposal is transactional and all
 * previous public walking surfaces remain accessible. Lab only. */
final class HangingQuarters {
    private HangingQuarters(){}
    private record Site(Pos start,int dx,int dz,int distance,int half,int depth,int levels,int rise,long rank){
        int grade(int v){
            // Preserve the original street junction; the approach rises
            // gradually to the selected cliff's actual room elevation.
            double t=Math.max(0,Math.min(1,(v-2)/(double)Math.max(1,distance-5)));
            return (int)Math.round(rise*t);
        }
        int altitude(){return start.y()+rise;}
        int style(){return Math.floorMod(rank,5);}
        int halfAt(int level){return Math.max(5,half-(level>=2&&(style()==1||style()==3)?2:0)-(level>=3&&style()==3?1:0));}
        int backAt(int u,int level){return depth-(style()==2&&u>2?2:style()==4&&u< -2?2:0);}
    }
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x)
        .thenComparingInt(Pos::z).thenComparingInt(Pos::y);
    private static Pos pos(Site s,int u,int y,int v){
        return new Pos(s.start.x()+s.dx*v-s.dz*u,s.start.y()+s.grade(v)+y,s.start.z()+s.dz*v+s.dx*u);
    }
    private static int sector(Pos q,MonumentalCavern.Profile p){
        return Math.floorMod((int)Math.round(Math.atan2(q.z()-p.z(),q.x()-p.x())*4/Math.PI),8);
    }
    private static CaveSurvey.Material at(CaveSurvey.Terrain t,Pos p){return t.at(p.x(),p.y(),p.z());}
    private static boolean rock(CaveSurvey.Terrain t,Pos p){return at(t,p)==CaveSurvey.Material.ROCK;}
    private static boolean air(CaveSurvey.Terrain t,Pos p){return at(t,p)==CaveSurvey.Material.AIR;}
    private static final class Proposal{
        final Site site;final CaveSurvey.Terrain t;final CityBlueprint.SurveyedCity old;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final Set<Pos> cuts=new HashSet<>(),clear=new HashSet<>(),anchors=new HashSet<>(),replace=new HashSet<>();
        final List<Pos> landings=new ArrayList<>();
        boolean valid=true;
        final boolean adaptive;
        final Set<Pos> host=new HashSet<>();
        Proposal(Site s,CaveSurvey.Terrain t,CityBlueprint.SurveyedCity old,boolean adaptive){site=s;this.t=t;this.old=old;this.adaptive=adaptive;}
        Pos p(int u,int y,int v){return pos(site,u,y,v);}
        boolean reserved(Pos q){return old.geometry().anchors().contains(q)||old.rockWorks().retainedShell().contains(q)||host.contains(q);}
        void set(Pos q,Stone m,boolean reuse){
            if(!valid)return;
            Stone existing=old.geometry().blocks().get(q);
            if(existing!=null){
                if(!reuse||!existing.fullCube()){valid=false;return;}
                m=existing;
            }
            if(reserved(q)||old.geometry().clearance().contains(q)||old.rockWorks().excavations().contains(q)
                ||at(t,q)==CaveSurvey.Material.BLOCKED){valid=false;return;}
            if(rock(t,q))replace.add(q);
            cuts.remove(q);clear.remove(q);blocks.put(q,m);
        }
        void open(Pos q){
            if(!valid)return;
            if(old.geometry().blocks().containsKey(q)||reserved(q)||at(t,q)==CaveSurvey.Material.BLOCKED){
                valid=false;return;
            }
            blocks.remove(q);replace.remove(q);
            if(rock(t,q))cuts.add(q);else clear.add(q);
        }
        void path(int u,int v,int y,boolean reuse){
            set(p(u,y,v),DEEPSLATE_TILES,reuse);
            for(int k=1;k<=3;k++)open(p(u,y+k,v));
        }
        // Root the bridge piers to the actual next solid rock below them.
        // No need to fill every column of the balcony down to the abyss.
        boolean support(int u,int v,int y,int max){
            for(int k=1;k<=max;k++){
                var q=p(u,y-k,v);
                if(blocks.containsKey(q)||old.geometry().blocks().containsKey(q))return true;
                if(rock(t,q)&&!old.rockWorks().excavations().contains(q)&&!cuts.contains(q)){
                    anchors.add(q);return true;
                }
                if(!air(t,q)||clear.contains(q)||old.geometry().clearance().contains(q))return false;
                set(q,k<5?DEEPSLATE_BRICKS:COBBLED_DEEPSLATE,false);
                if(!valid)return false;
            }
            return false;
        }
        // Only original undisturbed geological rock counts. Artificial
        // shoulders or previously excavated chambers cannot qualify a site.
        boolean nativeRock(Pos q){
            return rock(t,q)&&!old.rockWorks().excavations().contains(q)&&
                !old.rockWorks().replacements().contains(q)&&!old.geometry().blocks().containsKey(q);
        }
        record Host(int buried,int total,int backed,int rear,int side,int sides,int floor,int feet){}
        Host hostSurvey(){
            int f=site.distance,h=site.half,d=site.depth,top=site.levels*7;
            int buried=0,total=0,backed=0,rear=0,side=0,sides=0,floor=0,feet=0;
            for(int y=2;y<top;y+=3){
                int width=site.halfAt(y/7);
                for(int u=-width+1;u<width;u+=2){
                    for(int v=f+1;v<f+site.backAt(u,y/7);v+=2){
                        total++;if(nativeRock(p(u,y,v)))buried++;
                    }
                    int back=f+site.backAt(u,y/7);rear++;
                    boolean thick=true;
                    for(int k=0;k<4;k++)if(!nativeRock(p(u,y,back+k)))thick=false;
                    if(thick)backed++;
                }
                for(int u:new int[]{-width,width})for(int v=f+3;v<f+d-2;v+=3){
                    sides++;if(nativeRock(p(u,y,v))&&nativeRock(p(u+Integer.signum(u),y,v)))side++;
                }
            }
            for(int u=-h+1;u<h;u+=2)for(int v=f+2;v<f+d;v+=3){
                feet++;if(nativeRock(p(u,-1,v))&&nativeRock(p(u,-3,v)))floor++;
            }
            return new Host(buried,total,backed,rear,side,sides,floor,feet);
        }
        List<CliffRoomInterior.Use> furnish(List<Pos> required){
            var installed=new ArrayList<CliffRoomInterior.Use>();
            int f=site.distance,d=site.depth;
            var uses=CliffRoomInterior.Use.values();
            int variant=Math.floorMod(site.rank,uses.length);
            for(int l=0;l<site.levels;l++){
                int width=site.halfAt(l)-1;
                var use=uses[(variant+l)%uses.length];
                var program=switch(use){
                    case GUARDROOM -> InteriorGrammar.Use.GUARD;
                    case SHRINE -> InteriorGrammar.Use.SANCTUARY;
                    case ARCHIVE -> InteriorGrammar.Use.ARCHIVE;
                    case WORKSHOP -> InteriorGrammar.Use.WORKSHOP;
                    case COUNCIL -> InteriorGrammar.Use.AUDIENCE;
                    case OVERLOOK -> InteriorGrammar.Use.CORRIDOR;
                    default -> InteriorGrammar.Use.RESIDENCE;
                };
                int len=Math.max(2,(d-3)/2);
                var proposed=new HashMap<>(blocks);
                InteriorGrammar.apply(proposed,p(0,l*7,f+2+len),site.dx,site.dz,
                    InteriorGrammar.plan(width,len,7,5,program));
                var added=new HashMap<Pos,Stone>();var painted=new HashMap<Pos,Stone>();
                for(var e:proposed.entrySet()){
                    var q=e.getKey();
                    if(blocks.containsKey(q)){
                        if(blocks.get(q)!=e.getValue())painted.put(q,e.getValue());
                        continue;
                    }
                    if(old.geometry().blocks().containsKey(q)||reserved(q)||
                        old.geometry().clearance().contains(q)||old.rockWorks().excavations().contains(q)||
                        !cuts.contains(q)&&!clear.contains(q))continue;
                    added.put(q,e.getValue());
                }
                // Validate the complete authored bay. Never clip a pier
                // or screen at a geological boundary, leaving fragments.
                if(added.size()!=proposed.size()-blocks.size()||added.isEmpty())continue;
                var originalFloor=new HashMap<Pos,Stone>();
                painted.forEach((q,m)->originalFloor.put(q,blocks.put(q,m)));
                var removedCuts=new HashSet<Pos>();var removedClear=new HashSet<Pos>();
                added.forEach((q,m)->{
                    if(cuts.remove(q)){removedCuts.add(q);replace.add(q);}
                    if(clear.remove(q))removedClear.add(q);
                    blocks.put(q,m);
                });
                CaveSurvey.Terrain finished=(x,y,z)->{
                    var q=new Pos(x,y,z);
                    return cuts.contains(q)||old.rockWorks().excavations().contains(q)?CaveSurvey.Material.AIR:t.at(x,y,z);
                };
                if(Walkability.reachable(blocks,finished,site.start).containsAll(required)){
                    installed.add(use);
                    System.out.println("V25_HANGING_ROOM type="+program+" level="+l+" masonry="+added.size());
                }else{
                    for(var q:added.keySet()){blocks.remove(q);replace.remove(q);}
                    blocks.putAll(originalFloor);cuts.addAll(removedCuts);clear.addAll(removedClear);
                }
            }
            return List.copyOf(installed);
        }
        // Native shoulder follows the cliff, tapering away from the
        // building. Only fill air connected to existing geological rock,
        // outside every authored room, window and circulation envelope.
        void blendHost(int f,int h,int d,int top,boolean tower){
            var proposal=new HashSet<Pos>();var seeds=new ArrayDeque<Pos>();
            for(int y=-22;y<=top+7;y++)for(int u=-h-8;u<=h+8;u++)for(int v=f-5;v<=f+d+5;v++){
                double flank=Math.max(0,Math.abs(u)-h);
                boolean below=y<0;
                // Uneven shoulder under the balcony, broken side ridges,
                // and a small overhanging crown above the roof.
                double noise=OrganicCaveDensity.noise(site.rank,u/5.0,y/9.0,v/6.0);
                double taper=below?Math.max(0,1+y/24.0):1;
                boolean shoulder=below&&Math.abs(u)<h+4+noise*3&&v>=f-3+(1-taper)*4&&v<=f+d;
                boolean side=flank>=1&&flank<5+noise*3&&v>=f-1+noise*3&&v<=f+d+3&&y>=-8&&y<=top+4;
                boolean crown=y>top&&y<top+5+noise*3&&Math.abs(u)<h+2&&v>=f+2&&v<=f+d+2;
                if(!shoulder&&!side&&!crown)continue;
                var q=p(u,y,v);
                if(!air(t,q)||blocks.containsKey(q)||cuts.contains(q)||clear.contains(q)||anchors.contains(q)||
                    old.geometry().blocks().containsKey(q)||old.geometry().clearance().contains(q)||
                    old.geometry().anchors().contains(q)||old.rockWorks().excavations().contains(q)||
                    old.rockWorks().retainedShell().contains(q))continue;
                // Do not fill the space immediately around old walls
                // or floors, including unregistered three-block headroom.
                boolean nearOld=false;
                for(int yy=1;yy<=3;yy++)if(old.geometry().blocks().containsKey(new Pos(q.x(),q.y()-yy,q.z()))){nearOld=true;break;}
                if(nearOld)continue;
                proposal.add(q);
            }
            int[][] faces={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
            for(var q:proposal)for(var a:faces){
                var n=new Pos(q.x()+a[0],q.y()+a[1],q.z()+a[2]);
                if(rock(t,n)&&!cuts.contains(n)&&!blocks.containsKey(n)&&!old.rockWorks().excavations().contains(n)&&
                   !old.geometry().blocks().containsKey(n)){host.add(q);seeds.add(q);break;}
            }
            while(!seeds.isEmpty()){
                var q=seeds.removeFirst();
                for(var a:faces){
                    var n=new Pos(q.x()+a[0],q.y()+a[1],q.z()+a[2]);
                    if(proposal.contains(n)&&host.add(n))seeds.add(n);
                }
            }
        }
        Optional<CityBlueprint.SurveyedCity> build(){
            int f=site.distance,h=site.half,d=site.depth,levels=site.levels,top=levels*7;
            // Keep a visible face and a substantial buried rear body.
            int visible=0,buried=0,n=0;
            for(int u=-h+1;u<h;u+=2)for(int y=2;y<top;y+=3){
                n++;
                if(air(t,p(u,y,f-2)))visible++;
                if(rock(t,p(u,y,f+d-2)))buried++;
            }
            boolean tower=levels>=4;
            if(visible*4<n||buried*2<n)return Optional.empty();
            var geology=hostSurvey();
            // Require at least 40% of the actual room volume to be
            // inside rock, a thick rear face, and substantial floor or
            // flank enclosure. An isolated nib is never enough.
            if(geology.total==0||geology.buried*5<geology.total*2||
                geology.backed*2<geology.rear||
                (geology.floor*2<geology.feet&&geology.side*2<geology.sides))
                return Optional.empty();
            if(tower){
                int host=0,total=0;
                for(int y=2;y<top;y+=3)for(int v=f+2;v<f+d;v+=3)
                    for(int u:new int[]{-h,h}){
                        total++;if(rock(t,p(u,y,v)))host++;
                    }
                // A tower is a stack of rock-cut rooms, not a narrow
                // freestanding building placed next to a cliff.
                if(adaptive?host*2<total:host*3<total*2)return Optional.empty();
            }
            // Straight or gently broken elevated streets meet the wall.
            // Start with the one already reachable floor, expand width
            // outside the old architecture to avoid blocking its rooms.
            for(int v=0;v<=f-3&&valid;v++){
                int width=v<3?0:1;
                for(int u=-width;u<=width;u++)path(u,v,0,true);
                if(v>=3&&(v%12==0||v==f-3)&&!support(0,v,0,180))return Optional.empty();
                if(v>=4&&v<f-5&&v%3==0)for(int u:new int[]{-2,2}){
                    var q=p(u,0,v);
                    if(air(t,q)&&!old.geometry().blocks().containsKey(q)&&!reserved(q)&&!old.geometry().clearance().contains(q)){
                        set(q,POLISHED_DEEPSLATE,false);
                        var rail=p(u,1,v);
                        if(air(t,rail)&&!old.geometry().blocks().containsKey(rail)&&!old.geometry().clearance().contains(rail)&&!reserved(rail))
                            set(rail,DEEPSLATE_BRICK_WALL,false);
                    }
                }
            }
            if(!valid)return Optional.empty();
            // Recessed halls meet natural rock at the rear. The face is
            // articulated as a balcony and deep open pointed arcades.
            for(int y=0;y<=top&&valid;y++)for(int u=-h;u<=h;u++)for(int v=f-3;v<=f+d;v++){
                // The upper pavilion recedes, leaving a lower terrace
                // instead of the same rectangular extrusion at each level.
                int localHalf=site.halfAt(Math.min(levels-1,Math.max(0,(y-1)/7)));
                if(Math.abs(u)>localHalf||v>f+site.backAt(u,Math.min(levels-1,Math.max(0,(y-1)/7))))continue;
                boolean balcony=v<f,facade=v==f;
                if(balcony){
                    if(tower&&y>=7&&y<top&&y/7%2==1)continue;
                    if(tower&&y==top)continue;
                    if(y%7==0)set(p(u,y,v),y==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES,false);
                    else if(v==f-3&&Math.abs(u)==h&&y%7==1)set(p(u,y,v),DEEPSLATE_BRICK_WALL,false);
                    else open(p(u,y,v));
                    continue;
                }
                int level=y%7;
                if(level==0){set(p(u,y,v),DEEPSLATE_TILES,false);continue;}
                boolean side=Math.abs(u)==localHalf||site.backAt(u-1,Math.min(levels-1,y/7))+f<v||site.backAt(u+1,Math.min(levels-1,y/7))+f<v,back=v==f+site.backAt(u,Math.min(levels-1,y/7));
                if(facade){
                    int pitch=site.style()==0?5:site.style()==4?4:7;
                    int bay=Math.abs(Math.floorMod(u+pitch/2,pitch)-pitch/2);
                    int aperture=site.style()==4?(level>=2&&level<=4?0:-1):
                        level<=3?(pitch==7?2:1):level==4?1:level==5?0:-1;
                    if(!side&&bay<=aperture){
                        // Narrow deeply recessed windows in the host rock.
                        // Only open a shaft if it reaches existing cave air.
                        if(tower&&y>=7&&y/7%2==1){
                            int mouth=f-1;
                            while(mouth>=f-8&&rock(t,p(u,y,mouth)))mouth--;
                            if(mouth>=f-8&&air(t,p(u,y,mouth))){
                                for(int vv=mouth+1;vv<=f;vv++)open(p(u,y,vv));
                            }else if(!rock(t,p(u,y,v)))set(p(u,y,v),DEEPSLATE_BRICKS,false);
                        }else open(p(u,y,v));
                    }else if(!tower||!rock(t,p(u,y,v))||bay==pitch/2)
                        set(p(u,y,v),bay>=pitch/2?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS,false);
                }else if(side||back){
                    // Keep the host rock on unexposed walls instead of
                    // lining every buried block with manufactured stone.
                    if(!rock(t,p(u,y,v)))set(p(u,y,v),DEEPSLATE_BRICKS,false);
                }else open(p(u,y,v));
            }
            if(!valid)return Optional.empty();
            // Carved doorway connects the bridge and all internal floors.
            for(int l=0;l<levels;l++)for(int u=-1;u<=1;u++)
                for(int v=tower&&l%2==1?f+1:f-3;v<=f+2;v++)
                    path(u,v,l*7,false);
            // Upper rooms are reachable by alternating straight stairs.
            for(int l=0;l<levels-1;l++){
                int z=f+4+(l%2)*3;
                for(int k=0;k<=7;k++){
                    int u=l%2==0?-4+k:3-k;
                    path(u,z,l*7+k,false);path(u,z+1,l*7+k,false);
                }
                landings.add(p(l%2==0?3:-4,(l+1)*7,z));
            }
            // Overhanging stone cornices and short stepped corbels hug
            // the face. The corbel ends in natural cliff rock, not a pole.
            int rooted=0;
            for(int u=-h+1;u<h;u+=4){
                var corbel=new LinkedHashSet<Pos>();Pos root=null;
                for(int k=0;k<8;k++){
                    var q=p(u,-1-k,f-2+k);
                    if(nativeRock(q)&&!cuts.contains(q)&&!blocks.containsKey(q)){root=q;break;}
                    if(!air(t,q))break;
                    corbel.add(q);
                    // Join consecutive steps by a face, not just a corner.
                    var shoulder=p(u,-1-k,f-1+k);
                    if(nativeRock(shoulder)&&!cuts.contains(shoulder)&&!blocks.containsKey(shoulder)){root=shoulder;break;}
                    if(!air(t,shoulder))break;
                    corbel.add(shoulder);
                }
                if(root!=null){
                    for(var q:corbel)set(q,DEEPSLATE_BRICKS,false);
                    anchors.add(root);rooted++;
                }
            }
            if(rooted<2||!valid)return Optional.empty();
            for(int u=-h;u<=h&&!tower;u++){
                var q=p(u,top+1,f-3);
                if(air(t,q))set(q,DEEPSLATE_BRICK_WALL,false);
            }
            // A pair of facade columns with moulded feet and capitals.
            for(int u:new int[]{-h+1,h-1})for(int y=1;y<top;y++){
                if(y%7==0||tower&&y/7%2==1)continue;
                if(tower&&rock(t,p(u,y,f-1)))continue;
                set(p(u,y,f-1),y%7==1||y%7==6?CHISELED_TUFF:POLISHED_DEEPSLATE,false);
            }
            // Build actual projecting floor ledges and carved jambs,
            // not contrasting colored stripes on otherwise flat walls.
            for(int l=0;l<levels;l++){
                if(tower&&l%2==1)continue;
                int width=site.halfAt(l);
                for(int u=-width;u<=width;u++){
                    if(Math.abs(u)>2||l>0){
                        var rail=p(u,l*7+1,f-3);
                        if(air(t,rail)&&!old.geometry().clearance().contains(rail))
                            set(rail,DEEPSLATE_BRICK_WALL,false);
                    }
                    if(l>0){
                        var ledge=p(u,l*7-1,f-4);
                        if(air(t,ledge)&&!old.geometry().clearance().contains(ledge))
                            set(ledge,DEEPSLATE_BRICK_SLAB,false);
                    }
                    int pitch=levels==3?7:5;
                    if(Math.abs(u)<=2||Math.abs(Math.floorMod(u+pitch/2,pitch)-pitch/2)!=pitch/2)continue;
                    for(int yy=1;yy<=6;yy++){
                        var q=p(u,l*7+yy,f-1);
                        if(air(t,q)&&!old.geometry().clearance().contains(q))
                            set(q,yy==1||yy==6?CHISELED_TUFF:POLISHED_DEEPSLATE,false);
                    }
                }
            }
            if(levels>=3&&site.halfAt(2)<h)for(int u:new int[]{-h,h})for(int v=f-3;v<=f+Math.min(d,site.backAt(u,1));v++){
                var q=p(u,15,v);
                var below=new Pos(q.x(),q.y()-1,q.z());
                if(air(t,q)&&blocks.containsKey(below)&&blocks.get(below).fullCube())set(q,DEEPSLATE_BRICK_WALL,false);
            }
            // Distinct crowns only occupy roof cells supported by masonry.
            if(!tower)for(int u=-site.halfAt(levels-1);u<=site.halfAt(levels-1);u++){
                if(Math.abs(u)<2)continue;
                int v=f+(site.style()==2?1:0);
                var foot=p(u,top,v);
                if(!blocks.containsKey(foot)||!blocks.get(foot).fullCube())continue;
                int height=site.style()==1?Math.max(0,3-Math.abs(u)/3):
                    site.style()==3?Math.max(0,3-Math.abs(u+2)/2):
                    site.style()==4?Math.floorMod(u,3)==0?2:0:1;
                for(int yy=1;yy<=height;yy++){
                    var q=p(u,top+yy,v);
                    if(!air(t,q)||reserved(q)||old.geometry().blocks().containsKey(q)||
                        old.geometry().clearance().contains(q)||clear.contains(q)||cuts.contains(q))break;
                    set(q,yy==height?CHISELED_TUFF_BRICKS:POLISHED_BLACKSTONE_BRICKS,false);
                }
            }
            // Preserve a solid rock shell at the rear wall where present.
            for(int u=-h+1;u<h;u+=2){
                var q=p(u,-1,f+d-1);
                if(rock(t,q)&&!cuts.contains(q)&&!blocks.containsKey(q))anchors.add(q);
            }
            if(!valid)return Optional.empty();
            // The new façade is sculpted into a localized native-rock
            // shoulder. Preserve most of the host and connect any added
            // rock to real rock; no isolated artificial boulders.
            // Do not fabricate a large rock shell around a weak building.
            // Every accepted building is supported by original geology.
            var center=p(0,0,f+3);landings.add(center);
            for(int l=0;l<levels;l++)landings.add(p(0,l*7,tower&&l%2==1?f+3:f-2));
            var furnished=furnish(landings);
            var allBlocks=new HashMap<>(old.geometry().blocks());allBlocks.putAll(blocks);
            var allCuts=new HashSet<>(old.rockWorks().excavations());allCuts.addAll(cuts);
            var allClear=new HashSet<>(old.geometry().clearance());allClear.addAll(clear);
            var allAnchors=new HashSet<>(old.geometry().anchors());allAnchors.addAll(anchors);
            var allReplace=new HashSet<>(old.rockWorks().replacements());allReplace.addAll(replace);
            allClear.removeAll(allBlocks.keySet());allClear.removeAll(allCuts);
            allAnchors.removeAll(allBlocks.keySet());allAnchors.removeAll(allCuts);
            var ds=new ArrayList<>(old.districts());var rs=new ArrayList<>(old.routes());
            int id=ds.size();
            int nearest=old.districts().stream().min(Comparator.comparingDouble(e->{
                var a=e.site();return Math.hypot(a.x()-site.start.x(),a.z()-site.start.z())+Math.abs(a.y()-site.start.y());
            })).orElseThrow().site().id();
            ds.add(new CityPlanner.District(new CityPlanner.Site(id,center.x(),center.y(),center.z(),h,top,1,true),tower?CityPlanner.Kind.TOWER:CityPlanner.Kind.CLIFF_HOMES));
            rs.add(new CityPlanner.Route(nearest,id,Math.max(1,f)));
            var shell=new HashSet<>(old.rockWorks().retainedShell());shell.addAll(host);
            var result=new CityBlueprint.SurveyedCity(ds,rs,new CityBlueprint.Piece(allBlocks,allClear,allAnchors),
                new CityBlueprint.RockWorks(allCuts,allReplace,shell));
            // New buildings and their synthetic rock shoulders must not
            // intersect the walkable volume of ANY previously accepted room.
            // Testing only district roots misses blocked side rooms and paths.
            var prior=Walkability.reachableCity(old,t);
            var after=Walkability.reachableCity(result,t);
            if(!after.containsAll(landings)||!after.containsAll(prior)||
                !Walkability.audit(result,t).complete())return Optional.empty();
            System.out.println((tower?"EMBEDDED_TOWER_PASS center=":"HANGING_QUARTER_PASS center=")+center+" levels="+levels+" visible="+visible+"/"+n+
                " carved="+cuts.size()+" rootedCorbels="+rooted+" route="+f+" rise="+site.rise+" furnished="+furnished+" nativeShoulder="+host.size());
            System.out.println("V23_CLIFF_PASS center="+center+" style="+site.style()+" orientation="+site.dx+","+site.dz+
                " levels="+levels+" buried="+geology.buried+"/"+geology.total+" backed="+geology.backed+"/"+geology.rear+
                " flanks="+geology.side+"/"+geology.sides+" floor="+geology.floor+"/"+geology.feet+" corbels="+rooted);
            return Optional.of(result);
        }
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,MonumentalCavern.Field terrain,int limit){
        return enrich(base,terrain,limit,false,false);
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,MonumentalCavern.Field terrain,int limit,boolean towers){
        return enrich(base,terrain,limit,towers,false);
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,MonumentalCavern.Field terrain,int limit,boolean towers,boolean adaptive){
        var city=base;var profile=terrain.profile();
        var reached=Walkability.reachableCity(base,terrain);
        var origins=reached.stream().filter(q->!GrandCauseway.reservedApproach(base,q)).filter(q->Math.hypot(q.x()-profile.x(),q.z()-profile.z())>=43&&Math.floorMod(q.x()+q.z(),4)==0)
            .sorted(ORDER).toList();
        var candidates=new ArrayList<Site>();
        var seen=new HashSet<String>();
        for(var q:origins){
            // Four cardinal facades; a radial distribution of buildings
            // includes diagonal sectors without diagonal collision-prone stairs.
            for(int[] direction:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                int dx=direction[0],dz=direction[1];
                if(base.geometry().blocks().containsKey(new Pos(q.x()+dx,q.y()+1,q.z()+dz)))continue;
                String key=dx+":"+dz+":"+Math.floorDiv(q.x(),7)+":"+Math.floorDiv(q.z(),7)+":"+Math.floorDiv(q.y(),7);
                if(!seen.add(key))continue;
                for(int distance=adaptive?9:12;distance<=(adaptive?120:105);distance+=3){
                    for(int rise:new int[]{0,-8,8,-16,16,-24,24,-32,32}){
                        if(Math.abs(rise)*3>distance-5)continue;
                        var s=new Site(q,dx,dz,distance,8,11,2,rise,OrganicCaveDensity.hash(profile.seed()^q.x()*73428767L^q.y()*131071L^q.z()*912931L^distance^rise*73939L));
                        if(!air(terrain,pos(s,0,3,distance-3))||!rock(terrain,pos(s,0,4,distance+6)))continue;
                        if(!adaptive&&(!air(terrain,pos(s,0,9,distance-3))||!rock(terrain,pos(s,0,9,distance+7))))continue;
                        if(towers&&(!rock(terrain,pos(s,0,24,distance+7))||
                            !rock(terrain,pos(s,0,17,distance+7))))continue;
                        // Reject a route running through an occupied room
                        // before expensive rock and masonry validation.
                        boolean obstructed=false;int open=0;
                        for(int v=3;v<distance-3;v+=3){
                            var h=pos(s,0,2,v);
                            if(base.geometry().blocks().containsKey(h)||base.geometry().anchors().contains(h)){
                                obstructed=true;break;
                            }
                            if(air(terrain,h))open++;
                        }
                        if(obstructed||open<Math.max(1,(distance-6)/9))continue;
                        candidates.add(s);
                    }
                    // Continue surveying other cliff depths: a shallow
                    // rock outcrop need not hide a taller usable wall.
                }
            }
        }
        candidates.sort(Comparator.comparingInt((Site s)->s.distance+Math.abs(s.rise)/3).thenComparingLong(Site::rank));
        // Round-robin height bands and sides so the attempt budget is
        // not exhausted on one particularly crowded upper terrace.
        var bands=new TreeMap<String,ArrayDeque<Site>>();
        for(var s:candidates){
            String key=sector(pos(s,0,0,s.distance+3),profile)+":"+Math.floorDiv(s.altitude(),15);
            bands.computeIfAbsent(key,k->new ArrayDeque<>()).add(s);
        }
        candidates.clear();
        while(bands.values().stream().anyMatch(q->!q.isEmpty()))
            for(var queue:bands.values())if(!queue.isEmpty())candidates.add(queue.removeFirst());
        var accepted=new ArrayList<Pos>();int attempts=0;
        int[] sectors=new int[8];var orientations=new HashMap<String,Integer>();var shapes=new TreeMap<Integer,Integer>();
        for(var district:base.districts()){
            var a=district.site();
            if(district.kind()==CityPlanner.Kind.CLIFF_HOMES||district.kind()==CityPlanner.Kind.TOWER&&a.cliff())
                sectors[sector(new Pos(a.x(),a.y(),a.z()),profile)]++;
        }
        // A bounded diverse pool prevents one rich horizontal ledge
        // from consuming the entire budget. Retain multiple alternatives
        // in each side/elevation band, then favor uncovered elevations.
        var pool=new ArrayList<Site>();
        var quotas=new HashMap<String,Integer>();
        for(var s:candidates){
            String key=sector(pos(s,0,0,s.distance+3),profile)+":"+Math.floorDiv(s.altitude(),10);
            if(quotas.merge(key,1,Integer::sum)<=(adaptive?160:90))pool.add(s);
        }
        while(!pool.isEmpty()&&accepted.size()<limit&&attempts<(adaptive?1800:towers?850:640)){
            int best=0;double score=Double.POSITIVE_INFINITY;
            for(int i=0;i<pool.size();i++){
                var a=pool.get(i);
                var c=pos(a,0,0,a.distance+3);
                double cost=a.distance+Math.abs(a.rise)*.5+sectors[sector(c,profile)]*85+
                    orientations.getOrDefault(a.dx+","+a.dz,0)*20;
                for(var q:accepted){
                    int dy=Math.abs(q.y()-c.y());
                    if(dy<12)cost+=adaptive?40:95;
                    if(sector(q,profile)==sector(c,profile))cost+=25;
                    if(Math.hypot(q.x()-c.x(),q.z()-c.z())<(adaptive?18:27)&&dy<19)cost+=10000;
                }
                if(cost<score){score=cost;best=i;}
            }
            var s=pool.remove(best);
            var center=pos(s,0,0,s.distance+3);
            if(accepted.stream().anyMatch(q->Math.hypot(q.x()-center.x(),q.z()-center.z())<(adaptive?18:27)&&Math.abs(q.y()-center.y())<19))continue;
            attempts++;
            int[][] sizes=towers?new int[][]{{8,12,5},{7,11,4},{6,9,4}}:
                new int[][]{{10,13,3},{8,12,3},{6,10,2},{5,9,2},{6,9,1},{5,8,1}};
            int shift=Math.floorMod(s.rank,sizes.length);
            for(int k=0;k<sizes.length;k++){
                var size=sizes[(k+shift)%sizes.length];
                var v=new Site(s.start,s.dx,s.dz,s.distance,size[0],size[1],size[2],s.rise,s.rank);
                var result=new Proposal(v,terrain,city,adaptive).build();
                if(result.isPresent()){city=result.get();accepted.add(center);sectors[sector(center,profile)]++;
                    orientations.merge(v.dx+","+v.dz,1,Integer::sum);shapes.merge(v.style(),1,Integer::sum);break;}
            }
        }
        System.out.println((towers?"EMBEDDED_TOWERS accepted=":"HANGING_QUARTERS accepted=")+accepted.size()+" candidates="+candidates.size()+" attempts="+attempts+
            " elevations="+accepted.stream().map(Pos::y).distinct().sorted().toList());
        System.out.println("V23_CLIFF_DISTRIBUTION sectors="+Arrays.toString(sectors)+" orientations="+orientations+" styles="+shapes);
        return city;
    }
}
