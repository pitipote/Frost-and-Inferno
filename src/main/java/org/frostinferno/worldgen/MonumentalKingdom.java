package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A large-city prototype over the analytic geological field. One connected
 * royal terrace and a growing network of stepped civic streets; no arbitrary
 * block overwrites, copied static city layouts, or loaded-chunk surveys.
 */
public final class MonumentalKingdom {
    private MonumentalKingdom(){}
    private record Column(int x,int z){}
    private record Hub(Pos pos,int id,int radius){}
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y);
    /** Exact linear-time max envelope of the minimum road elevations.
     * Each constraint falls by one block per three horizontal blocks.
     * Split each direction into the last three cells and the recurrence
     * from three cells earlier; this is equivalent to all-pairs evaluation. */
    static int[] terrainGrades(int[] minimum){
        int n=minimum.length;
        int[] left=new int[n],right=new int[n];
        for(int i=0;i<n;i++){
            int v=minimum[i];
            if(i>=1)v=Math.max(v,minimum[i-1]);
            if(i>=2)v=Math.max(v,minimum[i-2]);
            if(i>=3)v=Math.max(v,left[i-3]-1);
            left[i]=v;
        }
        for(int i=n-1;i>=0;i--){
            int v=minimum[i];
            if(i+1<n)v=Math.max(v,minimum[i+1]);
            if(i+2<n)v=Math.max(v,minimum[i+2]);
            if(i+3<n)v=Math.max(v,right[i+3]-1);
            right[i]=v;
        }
        for(int i=0;i<n;i++)left[i]=Math.max(left[i],right[i]);
        return left;
    }
    private static final class Builder {
        final MonumentalCavern.Field terrain;
        final Map<Pos,Stone> blocks=new HashMap<>();
        final Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>();
        final List<CityPlanner.District> districts=new ArrayList<>();
        final List<CityPlanner.Route> routes=new ArrayList<>();
        final List<Hub> hubs=new ArrayList<>();
        boolean referenceStyle;
        CivicCore.Use civicUse;
        final EnumSet<CivicCore.Use> civicPlaced=EnumSet.noneOf(CivicCore.Use.class);
        final Map<String,Integer> civicRejects=new TreeMap<>();
        boolean civicReject(String reason){if(civicUse!=null)civicRejects.merge(reason,1,Integer::sum);return false;}
        int civicFloor(int x,int z,int radius){
            int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
            for(int dx=-radius;dx<=radius;dx++)for(int dz=-radius;dz<=radius;dz++){
                if(dx*dx+dz*dz>radius*radius)continue;
                int f=terrain.floor(x+dx,z+dz);
                if(f==Integer.MAX_VALUE)return f;
                min=Math.min(min,f);max=Math.max(max,f);
            }
            // Terraces may be raised over moderately uneven rock, with
            // continuous foundations and the existing full geometry audit.
            return max-min<=48?max:Integer.MAX_VALUE;
        }
        boolean addCivic(int x,int z,int radius,int height,CivicCore.Use use){
            civicUse=use;
            try{
                int y=civicFloor(x,z,radius);
                if(y==Integer.MAX_VALUE)return civicReject("terrain");
                boolean ok=addDistrictAt(x,z,y,radius,height,CityPlanner.Kind.HALL,true);
                if(ok){civicPlaced.add(use);System.out.println("CIVIC_CORE_PASS type="+use+" x="+x+" z="+z+" radius="+radius);}
                return ok;
            }finally{civicUse=null;}
        }
        // Give the civic precincts first claim on terrain close to an
        // existing public street. A failed candidate leaves no masonry.
        int civicPrecincts(List<int[]> sites){
            int added=0;
            for(var use:CivicCore.Use.values()){
                boolean accepted=false;int attempts=0;civicRejects.clear();
                var ranked=new ArrayList<>(sites);
                ranked.sort(Comparator.comparingDouble(q->hubs.stream()
                    .mapToDouble(h->Math.hypot(q[0]-h.pos().x(),q[1]-h.pos().z())+Math.abs(q[2]-h.pos().y())*.65)
                    .min().orElse(10000)));
                int[] radii=use==CivicCore.Use.ARENA?new int[]{26,22,18}:
                    use==CivicCore.Use.FOUNTAIN_SQUARE?new int[]{23,19,16}:new int[]{22,18,16};
                int height=use==CivicCore.Use.FOUNTAIN_SQUARE?20:
                    use==CivicCore.Use.COUNCIL?34:use==CivicCore.Use.ARCHIVE?30:26;
                for(var q:ranked){
                    if(attempts++>=300)break;
                    for(int radius:radii)if(addCivic(q[0],q[1],radius,height,use)){
                        accepted=true;added++;break;
                    }
                    if(accepted)break;
                }
                if(!accepted)System.out.println("CIVIC_CORE_UNPLACED type="+use+" reasons="+civicRejects);
            }
            System.out.println("CIVIC_CORE_SUMMARY accepted="+added+" planned="+CivicCore.Use.values().length);
            return added;
        }
        Builder(MonumentalCavern.Field terrain){this.terrain=terrain;}
        boolean canMerge(CityBlueprint.Piece p){
            // Always iterate the new, small proposal rather than the
            // entire existing metropolis for each candidate road or building.
            for(var e:p.blocks().entrySet()){
                if(clear.contains(e.getKey()))return false;
                var old=blocks.get(e.getKey());
                if(old!=null&&old!=e.getValue())return false;
            }
            for(var q:p.clearance())if(blocks.containsKey(q))return false;
            return true;
        }
        void merge(CityBlueprint.Piece p){blocks.putAll(p.blocks());clear.addAll(p.clearance());anchors.addAll(p.anchors());}
        boolean air(Pos p){return terrain.at(p.x(),p.y(),p.z())==CaveSurvey.Material.AIR;}
        Optional<CityBlueprint.Piece> fitBuilding(CityPlanner.District d){
            var s=d.site();
            if(civicUse!=null){
                var design=CivicCore.generate(s,civicUse,terrain.profile().seed());
                return fitGeometry(s,design.blocks(),design.landings());
            }
            if(referenceStyle&&d.kind()==CityPlanner.Kind.RESIDENCES&&s.radius()>=13){
                var quarter=ReferenceLowerQuarter.generate(s,terrain.profile().seed());
                var fit=fitGeometry(s,quarter.blocks(),List.of());
                if(fit.isPresent()&&canMerge(fit.get()))return fit;
            }
            // The paired open towers are reserved for important civic
            // landmarks and a minority of large residential ensembles.
            if(s.radius()>=24&&s.clearance()>=44&&
                (d.kind()==CityPlanner.Kind.HALL||d.kind()==CityPlanner.Kind.GATE||
                 d.kind()==CityPlanner.Kind.RESIDENCES&&Math.floorMod(terrain.profile().seed()^s.x()*29L^s.z()*43L,4)==0)){
                var citadel=CrownedCitadel.generate(s,terrain.profile().seed());
                if(citadel.isPresent()){
                    var fit=fitGeometry(s,citadel.get().blocks(),citadel.get().landings());
                    if(fit.isPresent()&&canMerge(fit.get()))return fit;
                }
            }
            if(d.kind()==CityPlanner.Kind.RESIDENCES&&s.radius()>=28){
                var complex=AbyssalComplex.generate(s,terrain.profile().seed());
                if(complex.isPresent()){
                    var fit=fitGeometry(s,complex.get().blocks(),complex.get().landings());
                    if(fit.isPresent()&&canMerge(fit.get()))return fit;
                }
            }
            // A failed monumental residential ensemble must not turn
            // into a collection of small detached houses.
            if(d.kind()==CityPlanner.Kind.RESIDENCES&&s.radius()>=28)return Optional.empty();
            var original=d.kind()==CityPlanner.Kind.RESIDENCES&&s.radius()>=28?
                V6Quarter.generate(s,terrain.profile().seed()):Optional.<V6Quarter.Design>empty();
            if(original.isEmpty()&&s.radius()>32)return Optional.empty();
            var blueprint=original.isPresent()?new StoneArchitecture.Blueprint(original.get().blocks()):
                d.kind()==CityPlanner.Kind.RESIDENCES&&s.radius()>=20?
                UrbanQuarter.generate(s,terrain.profile().seed()):
                s.radius()>=15&&s.clearance()>=25&&d.kind()!=CityPlanner.Kind.RESIDENCES?
                    CivicArchitecture.generate(d,terrain.profile().seed()):StoneArchitecture.generate(d,terrain.profile().seed());
            return fitGeometry(s,blueprint.blocks(),original.map(V6Quarter.Design::landings).orElse(List.of()));
        }
        Optional<CityBlueprint.Piece> fitGeometry(CityPlanner.Site s,Map<Pos,Stone> geometry,List<Pos> landings){
            var b=new HashMap<>(geometry);
            Set<Pos> a=new HashSet<>(),c=new HashSet<>();
            for(var p:List.copyOf(b.keySet())){
                if(!air(p))return Optional.empty();
                if(p.y()==s.y()&&!pier(b,a,p.x(),p.y()-1,p.z(),civicUse!=null?52:24))return Optional.empty();
            }
            c.addAll(CityBlueprint.buildingClearance(b,s.y()));
            if(!landings.isEmpty()){
                var reached=Walkability.reachable(b,terrain,new Pos(s.x(),s.y(),s.z()));
                if(!reached.containsAll(landings))return Optional.empty();
                for(var floor:reached)for(int dy=1;dy<=2;dy++)c.add(new Pos(floor.x(),floor.y()+dy,floor.z()));
            }
            if(c.stream().anyMatch(p->!air(p)))return Optional.empty();
            return Optional.of(new CityBlueprint.Piece(b,c,a));
        }
        boolean pier(Map<Pos,Stone> b,Set<Pos> a,int x,int y,int z,int limit){
            for(int i=0;i<=limit;i++){
                var p=new Pos(x,y-i,z);
                var m=terrain.at(x,y-i,z);
                if(m==CaveSurvey.Material.ROCK){a.add(p);return true;}
                if(m!=CaveSurvey.Material.AIR)return false;
                b.putIfAbsent(p,COBBLED_DEEPSLATE);
            }
            return false;
        }
        // Enrich a verified road without sacrificing its original path.
        // Vault-shaped spandrels and broad piers are optional only where
        // every extra voxel fits the measured cavern and existing city.
        int bridgeDetails(Pos a,Pos b,int width,Map<Column,Integer> deck,
                Map<Pos,Stone> masonry,Set<Pos> open,Set<Pos> supports,int span){
            int dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.max(Math.abs(dx),Math.abs(dz));
            boolean alongX=Math.abs(dx)>=Math.abs(dz);
            int finished=0;
            for(int start=0;start+span<=dist;start+=span){
                var additions=new HashMap<Pos,Stone>();var anchors=new HashSet<Pos>();
                boolean valid=true;int exposed=0;
                for(int i=start;i<=start+span&&valid;i++){
                    int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                    Integer y=deck.get(new Column(x,z));
                    if(y==null){valid=false;break;}
                    double t=(i-start)/(double)span;
                    int rise=span>=24?2+(int)Math.round((span==36?22:14)*(1-Math.sqrt(Math.max(0,1-Math.pow(2*t-1,2))))):
                        2+(int)Math.round(6*Math.pow(2*t-1,2));
                    for(int w=-1;w<=1&&valid;w++){
                        int xx=x+(alongX?0:w),zz=z+(alongX?w:0);
                        for(int yy=y-rise;yy<y;yy++){
                            var q=new Pos(xx,yy,zz);
                            var terrainState=terrain.at(xx,yy,zz);
                            if(terrainState==CaveSurvey.Material.BLOCKED||open.contains(q)||clear.contains(q)){valid=false;break;}
                            if(terrainState==CaveSurvey.Material.ROCK){anchors.add(q);continue;}
                            if(blocks.containsKey(q)&&!masonry.containsKey(q)){valid=false;break;}
                            if(!masonry.containsKey(q)){
                                additions.put(q,yy==y-rise?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);exposed++;
                            }
                        }
                    }
                }
                // Strengthen the main supporting pier on both sides.
                int x=a.x()+(int)Math.round(dx*start/(double)dist),z=a.z()+(int)Math.round(dz*start/(double)dist);
                Integer y=deck.get(new Column(x,z));
                if(valid&&y!=null&&exposed>=12){
                    for(int w=-1;w<=1;w++){
                        if(!pier(additions,anchors,x+(alongX?0:w),y-1,z+(alongX?w:0),terrain.profile().ry()>=170?180:100)){valid=false;break;}
                    }
                    if(valid)for(var q:additions.keySet())if(open.contains(q)||clear.contains(q)||
                        (blocks.containsKey(q)&&!masonry.containsKey(q))){valid=false;break;}
                    if(valid){additions.forEach(masonry::putIfAbsent);supports.addAll(anchors);finished++;}
                }
            }
            return finished;
        }
        // Open-sided monumental loggia above a deep span. The existing
        // bridge remains the load-bearing deck; side columns grow only
        // from extensions attached to it, never from empty air.
        void bridgeLoggia(Pos a,Pos b,int width,Map<Column,Integer> deck,
                Map<Pos,Stone> masonry,Set<Pos> open){
            int dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.max(Math.abs(dx),Math.abs(dz));
            boolean alongX=Math.abs(dx)>=Math.abs(dz);
            if(dist<34||Math.min(Math.abs(dx),Math.abs(dz))>dist/5)return;
            for(int start=6;start+24<dist-5;start+=24){
                int cx=a.x()+(int)Math.round(dx*(start+12)/(double)dist);
                int cz=a.z()+(int)Math.round(dz*(start+12)/(double)dist);
                Integer base=deck.get(new Column(cx,cz));
                int floor=terrain.floor(cx,cz);
                if(base==null||floor==Integer.MAX_VALUE||base-floor<32)continue;
                Map<Pos,Stone> additions=new HashMap<>();
                boolean valid=true;
                for(int i=start;i<=start+24&&valid;i++){
                    int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                    Integer y=deck.get(new Column(x,z));
                    if(y==null||Math.abs(y-base)>2){valid=false;break;}
                    int bay=(i-start)%8;
                    // Taller openings with stepped arch shoulders.
                    for(int side:new int[]{-1,1}){
                        int w=side*(width+1),xx=x+(alongX?0:w),zz=z+(alongX?w:0);
                        for(int h=0;h<=7;h++){
                            boolean solid=h==0||h==7||bay==0||bay==1||
                                (h>=5&&(bay==2||bay==7))||(h>=6&&(bay==3||bay==6));
                            if(!solid)continue;
                            additions.put(new Pos(xx,y+h,zz),
                                h==0||h==7?DEEPSLATE_TILES:bay<=1?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                        }
                    }
                    // Shallow roof and raised spine above clear headroom.
                    for(int w=-width;w<=width;w++)
                        additions.put(new Pos(x+(alongX?0:w),y+7,z+(alongX?w:0)),DEEPSLATE_TILES);
                    additions.put(new Pos(x,y+8,z),CHISELED_STONE_BRICKS);
                }
                if(valid)for(var q:additions.keySet()){
                    if(!air(q)||open.contains(q)||clear.contains(q)||blocks.containsKey(q)||masonry.containsKey(q)||anchors.contains(q)){
                        valid=false;break;
                    }
                }
                if(valid){masonry.putAll(additions);return;}
            }
        }
        // Add an integral moulded edge to deep roads. The fascia is
        // attached to the deck, and rails sit OUTSIDE the walking lanes.
        // Leave entrances and junctions untouched; no isolated ornaments.
        int promenadeEdges(Pos a,Pos b,int width,Map<Column,Integer> deck,
                Map<Pos,Stone> masonry,Set<Pos> open,Set<Pos> roots){
            int dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.max(Math.abs(dx),Math.abs(dz));
            if(dist<14)return 0;
            boolean alongX=Math.abs(dx)>=Math.abs(dz);
            int decorated=0;
            for(int side:new int[]{-1,1})for(int start=4;start+5<=dist-4;start+=6){
                var detail=new HashMap<Pos,Stone>();
                boolean valid=true;int exposed=0;
                for(int i=start;i<=start+5&&valid;i++){
                    int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                    Integer y=deck.get(new Column(x,z));
                    if(y==null){valid=false;break;}
                    int xx=x+(alongX?0:side*width),zz=z+(alongX?side*width:0);
                    var edge=new Pos(xx,y,zz);
                    if(!masonry.containsKey(edge)){valid=false;break;}
                    int ox=xx+(alongX?0:side),oz=zz+(alongX?side:0);
                    for(int h=0;h>=-2;h--){
                        var q=new Pos(ox,y+h,oz);
                        if(terrain.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.AIR||
                            open.contains(q)||clear.contains(q)||blocks.containsKey(q)||
                            masonry.containsKey(q)||roots.contains(q)||anchors.contains(q)){valid=false;break;}
                        detail.put(q,h==0?POLISHED_DEEPSLATE:h==-1?DEEPSLATE_TILES:
                            i==start||i==start+5?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                    }
                    if(!valid)break;
                    var rail=new Pos(ox,y+1,oz);
                    var cap=new Pos(ox,y+2,oz);
                    if(!air(rail)||open.contains(rail)||clear.contains(rail)||blocks.containsKey(rail)||
                        masonry.containsKey(rail)||roots.contains(rail)||anchors.contains(rail)){valid=false;break;}
                    detail.put(rail,i==start||i==start+5?POLISHED_BLACKSTONE_BRICKS:DEEPSLATE_BRICK_WALL);
                    if(i==start&&air(cap)&&!open.contains(cap)&&!clear.contains(cap)&&!blocks.containsKey(cap)&&
                        !masonry.containsKey(cap)&&!roots.contains(cap)&&!anchors.contains(cap))
                        detail.put(cap,DEEPSLATE_TILE_SLAB);
                    if(air(new Pos(ox,y-4,oz)))exposed++;
                }
                if(valid&&exposed>=4){masonry.putAll(detail);decorated++;}
            }
            return decorated;
        }
        // Continuous, cardinally walkable three-wide route. Supports are
        // sampled every twelve blocks and must reach actual retained rock.
        Optional<CityBlueprint.Piece> street(Pos a,Pos b,int width){return street(a,b,width,false);}
        Optional<CityBlueprint.Piece> street(Pos a,Pos b,int width,boolean followTerrain){
            int dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.max(Math.abs(dx),Math.abs(dz));
            if(dist<1||dist>190||Math.abs(b.y()-a.y())>dist/3)return Optional.empty();
            int[] grades=new int[dist+1];
            for(int i=0;i<=dist;i++)grades[i]=a.y()+(int)Math.round((b.y()-a.y())*i/(double)dist);
            if(followTerrain){
                // Lift the deck over natural rises, maintaining a walkable slope.
                // Each terrain constraint propagates a maximum one-block rise per three horizontal blocks.
                int[] minimum=grades.clone();
                for(int i=0;i<=dist;i++){
                    int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                    for(int w=-width;w<=width;w++){
                        int ground=terrain.floor(x+(Math.abs(dx)<Math.abs(dz)?w:0),z+(Math.abs(dx)>=Math.abs(dz)?w:0));
                        if(ground==Integer.MAX_VALUE)return Optional.empty();
                        minimum[i]=Math.max(minimum[i],ground);
                    }
                }
                grades=terrainGrades(minimum);
                if(grades[0]!=a.y()||grades[dist]!=b.y())return Optional.empty();
            }
            Map<Column,Integer> deck=new LinkedHashMap<>();
            for(int i=0;i<=dist;i++){
                int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                int y=grades[i];
                for(int w=-width;w<=width;w++){
                    int xx=x+(Math.abs(dx)<Math.abs(dz)?w:0),zz=z+(Math.abs(dx)>=Math.abs(dz)?w:0);
                    var key=new Column(xx,zz);
                    Integer prev=deck.putIfAbsent(key,y);
                    if(prev!=null&&Math.abs(prev-y)>1)return Optional.empty();
                }
            }
            Map<Pos,Stone> masonry=new HashMap<>();Set<Pos> open=new HashSet<>(),supports=new HashSet<>();
            for(var e:deck.entrySet()){
                var q=e.getKey();int y=e.getValue();var p=new Pos(q.x(),y,q.z());
                if(!air(p))return Optional.empty();
                masonry.put(p,blocks.getOrDefault(p,DEEPSLATE_TILES));
                for(int h=1;h<=4;h++){
                    var r=new Pos(q.x(),y+h,q.z());
                    if(!air(r))return Optional.empty();open.add(r);
                }
            }
            int deep=0,samples=0;
            boolean candidate=terrain.profile().ry()>=170&&dist>=48&&
                Math.min(Math.abs(dx),Math.abs(dz))<=(referenceStyle?dist/2:dist/5)&&
                Math.abs(a.y()-b.y())<=(referenceStyle?dist/5:dist/8);
            if(candidate)for(int i=4;i<dist-4;i+=8){
                int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                int floor=terrain.floor(x,z);samples++;
                if(floor!=Integer.MAX_VALUE&&grades[i]-floor>=40)deep++;
            }
            // Preserve narrow supports on ordinary roads. A high, nearly
            // straight span gets a wider 24-block arcade only if every
            // complete arch and its foundation actually fits.
            int[] spans=candidate&&samples>0&&deep*(referenceStyle?3:2)>=samples?
                (dist>=72?new int[]{36,24,12}:new int[]{24,12}):new int[]{12};
            for(int span:spans){
                var built=new HashMap<>(masonry);
                var foot=new HashSet<Pos>();
                var walking=new HashSet<>(open);
                boolean supported=true;
                for(int i=0;;i=Math.min(dist,i+span)){
                    int x=a.x()+(int)Math.round(dx*i/(double)dist),z=a.z()+(int)Math.round(dz*i/(double)dist);
                    Integer y=deck.get(new Column(x,z));
                    if(y==null||!pier(built,foot,x,y-1,z,terrain.profile().ry()>=170?180:100)){supported=false;break;}
                    // Deep viaducts need articulated piers, not thin
                    // unbroken cobbled shafts. Add a tapered stone jacket
                    // only if all of it fits and remains anchored to rock.
                    if(referenceStyle&&span>=24){
                        int ground=terrain.floor(x,z);
                        if(ground!=Integer.MAX_VALUE&&y-ground>28){
                            var jacket=new HashMap<Pos,Stone>();var roots=new HashSet<Pos>();
                            boolean valid=true;int drop=y-ground;
                            for(int off=-2;off<=2&&valid;off++)for(int cross=-2;cross<=2&&valid;cross++){
                                if(Math.abs(off)+Math.abs(cross)>3||off==0&&cross==0)continue;
                                int xx=x+(Math.abs(dx)>=Math.abs(dz)?off:cross);
                                int zz=z+(Math.abs(dx)>=Math.abs(dz)?cross:off);
                                // Chamfered foot and capital, slender middle.
                                for(int yy=y-1;yy>=ground-8;yy--){
                                    int depth=y-yy;
                                    int radius=depth<=5||yy-ground<=7?2:1;
                                    if(Math.abs(off)>radius||Math.abs(cross)>radius)continue;
                                    var q=new Pos(xx,yy,zz);var m=terrain.at(xx,yy,zz);
                                    if(m==CaveSurvey.Material.ROCK){roots.add(q);break;}
                                    if(m!=CaveSurvey.Material.AIR||open.contains(q)||clear.contains(q)||
                                        blocks.containsKey(q)&&!built.containsKey(q)){valid=false;break;}
                                    jacket.put(q,depth%16==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                                }
                            }
                            if(valid&&!roots.isEmpty()){jacket.forEach(built::putIfAbsent);foot.addAll(roots);}
                        }
                    }
                    if(i==dist)break;
                }
                if(!supported)continue;
                walking.removeAll(built.keySet());
                if(!Walkability.connects(built,terrain,a,b))continue;
                int arches=bridgeDetails(a,b,width,deck,built,walking,foot,span);
                if(span>=24&&arches!=dist/span)continue;
                bridgeLoggia(a,b,width,deck,built,walking);
                var styled=new HashMap<>(built);
                int edgeBays=promenadeEdges(a,b,width,deck,styled,walking,foot);
                if(edgeBays>0&&canMerge(new CityBlueprint.Piece(styled,walking,foot))&&
                    Walkability.connects(styled,terrain,a,b)){
                    built=styled;
                    if(Boolean.getBoolean("frostinferno.worldgenDebug")||referenceStyle)
                        System.out.println("V30_BRIDGE_EDGES bays="+edgeBays+" length="+dist);
                }
                foot.removeAll(built.keySet());
                if(!Walkability.connects(built,terrain,a,b))continue;
                var result=new CityBlueprint.Piece(built,walking,foot);
                if(canMerge(result)){
                    if(span>=24&&Boolean.getBoolean("frostinferno.worldgenDebug"))
                        System.out.println("FROST_LONG_VIADUCT span="+span+" arches="+arches+" length="+dist);
                    return Optional.of(result);
                }
            }
            return Optional.empty();
        }
        Optional<CityBlueprint.Piece> connect(Pos a,Pos b){
            // Follow local rock first where a modest rise can turn a
            // raised street into a hillside route. Do not trade a genuinely
            // deep abyssal crossing for a winding descent to its floor.
            int middleX=a.x()+(b.x()-a.x())/2,middleZ=a.z()+(b.z()-a.z())/2;
            int local=terrain.floor(middleX,middleZ);
            if(local!=Integer.MAX_VALUE&&Math.abs((long)local-((long)a.y()+b.y())/2)<=14){
                var grounded=street(a,b,1,true);
                if(grounded.isPresent()&&canMerge(grounded.get()))return grounded;
            }
            var direct=street(a,b,2);
            if(direct.isPresent()&&canMerge(direct.get()))return direct;
            direct=street(a,b,1);
            if(direct.isPresent()&&canMerge(direct.get()))return direct;
            if(terrain.profile().ry()>=170){
                direct=street(a,b,1,true);
                if(direct.isPresent()&&canMerge(direct.get()))return direct;
            }
            double dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.hypot(dx,dz);
            if(dist<14||dist>190)return Optional.empty();
            for(int offset:new int[]{0,18,-18,36,-36,54,-54}){
                int x=(int)Math.round((a.x()+b.x())*0.5-dz/dist*offset);
                int z=(int)Math.round((a.z()+b.z())*0.5+dx/dist*offset);
                int ground=terrain.floor(x,z);
                if(ground==Integer.MAX_VALUE)continue;
                int mid=Math.max(ground,(a.y()+b.y())/2);
                for(int rise:new int[]{0,8,16}){
                    var pivot=new Pos(x,mid+rise,z);
                    var left=street(a,pivot,1);
                    if(terrain.profile().ry()>=170&&(left.isEmpty()||!canMerge(left.get())))left=street(a,pivot,1,true);
                    if(left.isEmpty()||!canMerge(left.get()))continue;
                    var right=street(pivot,b,1);
                    if(terrain.profile().ry()>=170&&(right.isEmpty()||!canMerge(right.get())))right=street(pivot,b,1,true);
                    if(right.isEmpty()||!canMerge(right.get()))continue;
                    var masonry=new HashMap<>(left.get().blocks());
                    boolean conflict=false;
                    for(var e:right.get().blocks().entrySet()){
                        var previous=masonry.putIfAbsent(e.getKey(),e.getValue());
                        if(previous!=null&&previous!=e.getValue()){conflict=true;break;}
                    }
                    if(conflict)continue;
                    var clear=new HashSet<>(left.get().clearance());clear.addAll(right.get().clearance());
                    clear.removeAll(masonry.keySet());
                    var anchors=new HashSet<>(left.get().anchors());anchors.addAll(right.get().anchors());
                    var joined=new CityBlueprint.Piece(masonry,clear,anchors);
                    if(canMerge(joined)&&Walkability.connects(masonry,terrain,a,b))return Optional.of(joined);
                }
            }
            return Optional.empty();
        }
        /** Secondary streets make the city a network, not a single tree. */
        void addLoops(int limit){
            record Pair(Hub a,Hub b,double distance){}
            List<Pair> pairs=new ArrayList<>();
            Set<Long> linked=new HashSet<>();
            for(var r:routes)linked.add(((long)Math.min(r.from(),r.to())<<32)|(Math.max(r.from(),r.to())&0xffffffffL));
            for(int i=0;i<hubs.size();i++)for(int j=i+1;j<hubs.size();j++){
                var a=hubs.get(i);var b=hubs.get(j);
                if(a.id()==b.id()||linked.contains(((long)Math.min(a.id(),b.id())<<32)|(Math.max(a.id(),b.id())&0xffffffffL)))continue;
                double d=Math.hypot(a.pos().x()-b.pos().x(),a.pos().z()-b.pos().z());
                if(d<18||d>95||Math.abs(a.pos().y()-b.pos().y())>d/3)continue;
                pairs.add(new Pair(a,b,d));
            }
            pairs.sort(Comparator.comparingDouble(Pair::distance).thenComparingInt(p->p.a.id()).thenComparingInt(p->p.b.id()));
            int added=0,tried=0;
            for(var p:pairs){
                if(added>=limit||tried++>=180)break;
                long key=((long)Math.min(p.a.id(),p.b.id())<<32)|(Math.max(p.a.id(),p.b.id())&0xffffffffL);
                if(linked.contains(key))continue;
                var road=street(p.a.pos(),p.b.pos(),1);
                if(road.isEmpty()||!canMerge(road.get()))continue;
                merge(road.get());
                routes.add(new CityPlanner.Route(p.a.id(),p.b.id(),p.distance));
                linked.add(key);added++;
            }
        }
        /** A lower passage should follow its own altitude, not the top
         * surface. Try a direct bridge or a two-leg route through the
         * intervening valley with a floor at the intended depth. */
        Optional<CityBlueprint.Piece> connectLower(Pos a,Pos b){
            var direct=street(a,b,1);
            if(direct.isPresent()&&canMerge(direct.get()))return direct;
            double dx=b.x()-a.x(),dz=b.z()-a.z(),dist=Math.hypot(dx,dz);
            if(dist<15||dist>190)return Optional.empty();
            for(int offset:new int[]{0,18,-18,36,-36}){
                int x=(int)Math.round((a.x()+b.x())*.5-dz/dist*offset);
                int z=(int)Math.round((a.z()+b.z())*.5+dx/dist*offset);
                int mid=(a.y()+b.y())/2;
                int ground=terrain.floorNear(x,z,mid,24,5);
                if(ground==Integer.MAX_VALUE)continue;
                var pivot=new Pos(x,Math.max(mid,ground),z);
                var left=street(a,pivot,1);if(left.isEmpty()||!canMerge(left.get()))continue;
                var right=street(pivot,b,1);if(right.isEmpty()||!canMerge(right.get()))continue;
                var masonry=new HashMap<>(left.get().blocks());
                boolean conflict=false;
                for(var e:right.get().blocks().entrySet()){
                    var previous=masonry.putIfAbsent(e.getKey(),e.getValue());
                    if(previous!=null&&previous!=e.getValue()){conflict=true;break;}
                }
                if(conflict)continue;
                var clearance=new HashSet<>(left.get().clearance());clearance.addAll(right.get().clearance());
                clearance.removeAll(masonry.keySet());
                var supports=new HashSet<>(left.get().anchors());supports.addAll(right.get().anchors());
                supports.removeAll(masonry.keySet());
                var joined=new CityBlueprint.Piece(masonry,clearance,supports);
                if(canMerge(joined)&&Walkability.connects(masonry,terrain,a,b))return Optional.of(joined);
            }
            return Optional.empty();
        }
        int foundationFloor(int x,int z,int radius){
            int max=Integer.MIN_VALUE,min=Integer.MAX_VALUE;
            for(int dz=-radius;dz<=radius;dz+=Math.max(1,radius/3))for(int dx=-radius;dx<=radius;dx+=Math.max(1,radius/3)){
                int f=terrain.floor(x+dx,z+dz);
                if(f==Integer.MAX_VALUE)return f;
                max=Math.max(max,f);min=Math.min(min,f);
            }
            return max-min<=20?max:Integer.MAX_VALUE;
        }
        boolean addDistrict(int x,int z,int radius,int height,CityPlanner.Kind kind){
            int y=foundationFloor(x,z,radius);
            return addDistrictAt(x,z,y,radius,height,kind,false);
        }
        boolean addDistrictAt(int x,int z,int y,int radius,int height,CityPlanner.Kind kind,boolean lower){
            if(y==Integer.MAX_VALUE)return false;
            var center=new Pos(x,y,z);
            for(var h:hubs)if(Math.hypot(x-h.pos().x(),z-h.pos().z())<radius+h.radius()+4&&
                (!lower||Math.abs(y-h.pos().y())<height+12))return civicReject("hub-spacing");
            int id=districts.size();
            var d=new CityPlanner.District(new CityPlanner.Site(id,x,y,z,radius,height,1.0,false),kind);
            var building=fitBuilding(d);
            if(building.isEmpty()||!canMerge(building.get()))return civicReject("building-fit-or-collision");
            // Enter via an axial doorway rather than cutting across the facade.
            var nearby=hubs.stream().sorted(Comparator.comparingDouble(h->Math.hypot(x-h.pos().x(),z-h.pos().z())+
                (lower?2*Math.abs(y-h.pos().y()):0))).limit(lower?14:10).toList();
            for(var h:nearby){
                int sx=Integer.signum(h.pos().x()-x),sz=Integer.signum(h.pos().z()-z);
                var entry=Math.abs(h.pos().x()-x)>=Math.abs(h.pos().z()-z)
                    ?new Pos(x+sx*(radius+2),y,z):new Pos(x,y,z+sz*(radius+2));
                var access=civicUse!=null?connect(h.pos(),entry):lower?connectLower(h.pos(),entry):connect(h.pos(),entry);
                if(access.isEmpty()||!canMerge(access.get()))continue;
                // The short approach to the entrance uses the building floor
                // material where it already exists and checks all headroom.
                var local=new HashMap<>(building.get().blocks());
                var a=new HashSet<>(building.get().anchors());var c=new HashSet<>(building.get().clearance());
                int lx=Integer.signum(x-entry.x()),lz=Integer.signum(z-entry.z());
                boolean ok=true;
                for(int t=0;t<=radius+2;t++){
                    int xx=entry.x()+lx*t,zz=entry.z()+lz*t;var q=new Pos(xx,y,zz);
                    if(!air(q)){ok=false;break;}
                    local.putIfAbsent(q,DEEPSLATE_TILES);
                    if(!pier(local,a,xx,y-1,zz,civicUse!=null?52:16)){ok=false;break;}
                    for(int dy=1;dy<=3;dy++){
                        var head=new Pos(xx,y+dy,zz);
                        if(local.containsKey(head)||!air(head)){ok=false;break;}
                        c.add(head);
                    }
                    if(!ok)break;
                }
                if(!ok)continue;
                c.removeAll(local.keySet());
                var combined=new CityBlueprint.Piece(local,c,a);
                if(!canMerge(combined)||!Collections.disjoint(combined.blocks().keySet(),access.get().clearance())
                    ||!Collections.disjoint(combined.clearance(),access.get().blocks().keySet()))continue;
                // Shared approach endpoint uses a single floor material.
                for(var e:access.get().blocks().entrySet())if(local.containsKey(e.getKey()))local.put(e.getKey(),e.getValue());
                if(!Walkability.connects(local,terrain,entry,center))continue;
                merge(access.get());merge(new CityBlueprint.Piece(local,c,a));
                districts.add(d);routes.add(new CityPlanner.Route(h.id(),id,Math.max(1,Math.hypot(x-h.pos().x(),z-h.pos().z()))));
                // Keep external entrances as future street junctions.
                hubs.add(new Hub(entry,id,radius));
                return true;
            }
            return civicReject("no-verified-road");
        }
    }
    private static boolean blocksOnEdge(Builder b,Pos q,Set<Pos> reached){
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            var n=new Pos(q.x()+d[0],q.y(),q.z()+d[1]);
            if(!reached.contains(n)&&b.air(n)&&!b.blocks.containsKey(n)&&
                b.air(new Pos(n.x(),n.y()+1,n.z())))return true;
        }
        return false;
    }
    /** Reference Lab only: grow a lower city from reachable edges of the
     * authored acropolis. Use the same audited terrain-aware street and
     * house generator as survival, but never replace the central study. */
    static SeededKingdom.Plan referenceLowerCity(SeededKingdom.Plan core,MonumentalCavern.Field terrain){
        try(var audit=Walkability.session()){
            var original=core.city();
            var approach=GrandCauseway.build(original,terrain).orElseThrow(()->new IllegalStateException("No safe straight front causeway fits the reference geology"));
            var base=approach.city();var b=new Builder(terrain);b.referenceStyle=true;
            b.merge(base.geometry());b.districts.addAll(base.districts());b.routes.addAll(base.routes());
            var root=base.districts().getFirst().site();
            // Outer districts may not use the monumental approach as a side-road hub.
            var reached=Walkability.reachableCity(original,terrain);
            // Real reachable edge exits, not imaginary connection points.
            for(int[] edge:new int[][]{{-84,-30},{86,-30},{0,0},{-62,-74},{66,-71},{-62,5},{66,6}}){
                var q=new Pos(root.x()+edge[0],root.y(),root.z()+edge[1]);
                if(reached.contains(q))b.hubs.add(new Hub(q,0,3));
            }
            for(int[] edge:new int[][]{{-62,-10,-74},{-62,-10,5},{66,-20,-71},{66,-20,6}}){
                var q=new Pos(root.x()+edge[0],root.y()+edge[1],root.z()+edge[2]);
                if(reached.contains(q))b.hubs.add(new Hub(q,0,3));
            }
            if(b.hubs.isEmpty())b.hubs.add(new Hub(new Pos(root.x(),root.y(),root.z()),0,3));
            var rng=new SplittableRandom(terrain.profile().seed()^0x4c4f574552L);
            record Option(int x,int z,double rank){}
            var options=new ArrayList<Option>();
            var p=terrain.profile();
            for(int radius:new int[]{108,135,162,190,224,255}){
                int n=radius/7;
                double offset=rng.nextDouble(0,6.283185307);
                for(int i=0;i<n;i++){
                    double a=offset+i*6.283185307/n;
                    int x=p.x()+(int)Math.round(radius*Math.cos(a)),z=p.z()+(int)Math.round(radius*.77*Math.sin(a));
                    if(Math.abs(x-p.x())<95&&z-p.z()>-59&&z-p.z()<65)continue;
                    if(Math.abs(x-root.x())<35&&z>root.z()+4)continue;
                    int y=terrain.floor(x,z);
                    if(y==Integer.MAX_VALUE||y>=root.y()+3)continue;
                    options.add(new Option(x,z,Math.abs(y-root.y()+15)+radius*.15+rng.nextDouble(0,15)));
                }
            }
            options.sort(Comparator.comparingDouble(Option::rank));
            // The flanks are not leftover village space: reserve their
            // natural rock crowns for independent monumental silhouettes.
            // Use verified exits from the outer galleries at all levels.
            for(int side:new int[]{-1,1}){
                var edgeFloors=reached.stream().filter(q->side*(q.x()-p.x())>=73&&
                    side*(q.x()-p.x())<=87&&Math.floorMod(q.z(),5)==0)
                    .sorted(Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y)).toList();
                var used=new HashSet<Integer>();
                for(var q:edgeFloors)if(used.add(Math.floorDiv(q.z(),12)))
                    b.hubs.add(new Hub(q,0,2));
            }
            // Public civic precincts form the intermediate-scale urban
            // fabric around the palace, ahead of the residential infill.
            var civicSites=new ArrayList<int[]>();
            for(var q:options){
                int y=terrain.floor(q.x(),q.z());
                if(y!=Integer.MAX_VALUE&&Math.hypot(q.x()-p.x(),q.z()-p.z())<=255)
                    civicSites.add(new int[]{q.x(),q.z(),y});
            }
            // Sample closer side courts and the forecourt, including
            // positions missed by the sparse radial outer-city survey.
            for(int x=-190;x<=190;x+=12)for(int z=-160;z<=185;z+=12){
                if(Math.abs(x)<85&&z>-65&&z<60)continue;
                if(Math.abs(p.x()+x-root.x())<35&&p.z()+z>root.z()+4)continue;
                int xx=p.x()+x,zz=p.z()+z,y=terrain.floor(xx,zz);
                if(y!=Integer.MAX_VALUE)civicSites.add(new int[]{xx,zz,y});
            }
            // The low and upper rock shelves can be very uneven. Use
            // actual reachable public floors as additional road junctions.
            var civicHubCells=new HashSet<String>();
            for(var q:reached.stream().sorted(ORDER.thenComparingInt(Pos::y)).toList()){
                int dx=q.x()-p.x(),dz=q.z()-p.z();
                if(Math.abs(dx)<63&&dz<50&&dz>-55)continue;
                if(q.y()>root.y()+15||q.y()<root.y()-25)continue;
                if(!blocksOnEdge(b,q,reached))continue;
                String cell=Math.floorDiv(q.x(),9)+":"+Math.floorDiv(q.y(),10)+":"+Math.floorDiv(q.z(),9);
                if(civicHubCells.add(cell))b.hubs.add(new Hub(q,0,1));
            }
            b.civicPrecincts(civicSites);
            int flankMonuments=0;
            // Keep the old west/east landmarks, but survey the fore and
            // rear ravines and diagonal shelves as independent sectors.
            // Every accepted building must still fit and connect.
            for(int[] target:new int[][]{{-169,-42},{182,64},{-65,155},{0,-155},
                {-110,125},{105,-125},{110,125},{-105,-125}}){
                boolean accepted=false;
                for(int offset:new int[]{0,-12,12,-24,24}){
                    for(int dx:new int[]{0,-12,12}){
                        int xx=p.x()+target[0]+dx,zz=p.z()+target[1]+offset;
                        if(b.addDistrict(xx,zz,24,52,CityPlanner.Kind.HALL)||
                           b.addDistrict(xx,zz,20,44,CityPlanner.Kind.HALL)||
                           b.addDistrict(xx,zz,16,36,CityPlanner.Kind.HALL)){
                            flankMonuments++;accepted=true;
                            System.out.println("V23_OUTER_MONUMENT_PASS x="+xx+" z="+zz+" target="+Arrays.toString(target));break;
                        }
                    }
                    if(accepted)break;
                }
            }
            System.out.println("REFERENCE_FLANK_MONUMENTS accepted="+flankMonuments);
            int houses=0,attempt=0,quarters=0;
            // Seek larger multi-house districts first, then grow smaller
            // houses from their streets. Rank the gaps around accepted hubs.
            for(var q:options){
                if(quarters>=5||attempt++>=90)break;
                if(b.addDistrict(q.x(),q.z(),18,26,CityPlanner.Kind.RESIDENCES)||
                   b.addDistrict(q.x(),q.z(),14,24,CityPlanner.Kind.RESIDENCES)){
                    quarters++;houses++;
                }
            }
            var clusterOptions=new ArrayList<>(options);
            clusterOptions.sort(Comparator.comparingDouble(q->q.rank()*.4+b.hubs.stream()
                .filter(h->h.id()>0).mapToDouble(h->Math.hypot(q.x()-h.pos().x(),q.z()-h.pos().z()))
                .min().orElse(100)));
            attempt=0;
            for(var q:clusterOptions){
                if(houses>=30||attempt++>=220)break;
                int radius=houses%4==0?13:houses%3==0?10:8;
                var kind=houses%6==5?CityPlanner.Kind.HALL:CityPlanner.Kind.RESIDENCES;
                if(b.addDistrict(q.x(),q.z(),radius,kind==CityPlanner.Kind.HALL?27:23,kind))houses++;
            }
            System.out.println("REFERENCE_QUARTERS accepted="+quarters+" lowerDistricts="+houses);
            b.clear.removeAll(b.blocks.keySet());b.anchors.removeAll(b.blocks.keySet());
            b.clear.removeAll(base.rockWorks().excavations());
            b.anchors.removeAll(base.rockWorks().replacements());
            b.anchors.removeAll(base.rockWorks().excavations());
            var city=new CityBlueprint.SurveyedCity(b.districts,b.routes,new CityBlueprint.Piece(b.blocks,b.clear,b.anchors),base.rockWorks());
            if(!Walkability.audit(city,terrain).complete())city=base;
            int lower=city.districts().size()-1;
            city=CivicTerraces.enrich(city,terrain,city==base?Set.of():b.civicPlaced);
            city=HangingQuarters.enrich(city,terrain,8);
            city=HangingQuarters.enrich(city,terrain,3,true);
            city=VerticalDistricts.enrich(city,terrain,p.seed(),5);
            city=MonumentalCliffDistricts.enrich(city,terrain,p.seed(),12,true);
            city=RoyalSkyline.enrich(city,terrain);
            // Room geometry is now authored inside each building before assembly.
            // Preserve the accepted V15 plan as a baseline. Each new
            // wave explores exits from the preceding wave, so cliff
            // neighborhoods can grow across and around a rock massif.
            int baseline=city.districts().size();
            city=HangingQuarters.enrich(city,terrain,10,false,true);
            city=HangingQuarters.enrich(city,terrain,4,true,true);
            city=HangingQuarters.enrich(city,terrain,10,false,true);
            long addedRock=city.rockWorks().retainedShell().stream()
                .filter(q->terrain.at(q.x(),q.y(),q.z())==CaveSurvey.Material.AIR).count();
            System.out.println("V16_EXPANSION baseline="+baseline+" total="+city.districts().size()+
                " added="+(city.districts().size()-baseline)+" nativeRockAdded="+addedRock);

            city=CirculationPolish.enrich(city,terrain,true);
            city=UrbanDetail.enrich(city,terrain);
            city=AncientRelics.enrich(city,terrain,true);
            city=CarvedPassages.enrich(city,terrain);
            city=CirculationPolish.finalAudit(city,terrain);
            GrandCauseway.audit(approach,city,terrain);
            System.out.println("REFERENCE_LOWER_CITY houses="+lower+" totalDistricts="+city.districts().size());
            return SeededKingdom.partition(p.cavern(),city);
        }
    }
    public static Optional<SeededKingdom.Plan> plan(MonumentalCavern.Field terrain){
        try(var audit=Walkability.session()){return planInternal(terrain);}
    }
    private static void stage(String name,long start){
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))System.out.println("FROST_PLAN_STAGE "+name+" ms="+((System.nanoTime()-start)/1000000));
    }
    private static Optional<SeededKingdom.Plan> planInternal(MonumentalCavern.Field terrain){
        long start=System.nanoTime();
        var p=terrain.profile();var b=new Builder(terrain);
        // Determine the royal platform altitude using the actual local rock
        // crown and try several footprints, without assuming every site fits.
        MonumentalPalace.Spec chosen=null;CityBlueprint.Piece royal=null;
        for(int[] size:new int[][]{{108,74,200},{98,66,184},{88,58,160},{80,54,136},{68,44,112},{54,36,96},{42,30,80}}){
            int y=Integer.MIN_VALUE;boolean valid=true;
            for(int x=-size[0];x<=size[0];x+=4)for(int z=-size[1];z<=size[1];z+=4){
                int f=terrain.floor(p.x()+x,p.z()+z);
                if(f==Integer.MAX_VALUE){valid=false;break;}y=Math.max(y,f);
            }
            if(!valid)continue;
            var spec=new MonumentalPalace.Spec(p.x(),y,p.z(),size[0],size[1],size[2],p.seed());
            var fit=FusedCapital.fit(spec,terrain,32);
            if(fit.isPresent()){chosen=spec;royal=fit.get();break;}
        }
        if(chosen==null)return Optional.empty();
        b.merge(royal);
        var spec=chosen;
        System.out.println("FROST_FUSED_CAPITAL width="+(2*spec.halfWidth()+1)+" height="+spec.height()+" depth="+(2*spec.halfDepth()+1)+" masonry="+royal.blocks().size());
        // The palace entrance is the root of all audited urban movement.
        var root=new Pos(spec.x(),spec.y(),spec.z()+spec.halfDepth()-3);
        b.districts.add(new CityPlanner.District(new CityPlanner.Site(0,root.x(),root.y(),root.z(),spec.halfWidth(),spec.height(),1,false),CityPlanner.Kind.PALACE));
        // Axial doors and broad forecourts connect the four sides of the
        // palace with terrain-adaptive civic streets.
        for(var q:List.of(root,new Pos(spec.x(),spec.y(),spec.z()-spec.halfDepth()+3),
                new Pos(spec.x()-spec.halfWidth()+4,spec.y(),spec.z()),
                new Pos(spec.x()+spec.halfWidth()-4,spec.y(),spec.z())))
            b.hubs.add(new Hub(q,0,4));
        // Composition first: large inhabited monuments linked across rock
        // masses, not radial village infill. Reserve the low valleys as
        // negative space. Candidate spacing varies with local geology.
        var rng=new SplittableRandom(p.seed()^0xDD61A8L);
        record SiteOption(int x,int z,int floor,int relief,double distance){}
        var sites=new ArrayList<SiteOption>();
        var seen=new HashSet<Column>();
        int rings=Math.max(4,Math.min(9,(Math.min(p.rx(),p.rz())-30)/32));
        for(int ring=0;ring<rings;ring++){
            int distance=110+ring*39,count=12+ring*3;
            double offset=rng.nextDouble(0,Math.PI*2);
            for(int j=0;j<count;j++){
                double angle=offset+j*2*Math.PI/count;
                double aspect=Math.max(.82,Math.min(1.18,Math.sqrt(p.rx()/(double)p.rz())));
                double radial=distance*(1+.10*Math.sin(angle*(2+p.shapeFamily())));
                int x=p.x()+(int)Math.round(Math.cos(angle)*radial*aspect)+rng.nextInt(-8,9);
                int z=p.z()+(int)Math.round(Math.sin(angle)*radial/aspect)+rng.nextInt(-8,9);
                if(Math.abs(x-spec.x())<=spec.halfWidth()+20&&Math.abs(z-spec.z())<=spec.halfDepth()+20)continue;
                int y=terrain.floor(x,z);
                if(y==Integer.MAX_VALUE||!seen.add(new Column(x,z)))continue;
                int relief=0;
                for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                    int f=terrain.floor(x+d[0]*40,z+d[1]*40);
                    if(f!=Integer.MAX_VALUE)relief=Math.max(relief,y-f);
                }
                sites.add(new SiteOption(x,z,y,relief,Math.hypot(x-p.x(),z-p.z())));
            }
        }
        // Give natural mountain crowns first-class candidate status.
        for(var mountain:terrain.promontories()){
            int cx=p.x()+(int)Math.round(mountain.x()),cz=p.z()+(int)Math.round(mountain.z());
            for(int dx:new int[]{-20,0,20})for(int dz:new int[]{-20,0,20}){
                int x=cx+dx,z=cz+dz,y=terrain.floor(x,z);
                if(y!=Integer.MAX_VALUE&&seen.add(new Column(x,z)))
                    sites.add(new SiteOption(x,z,y,70,Math.hypot(x-p.x(),z-p.z())));
            }
        }
        sites.sort(Comparator.comparingDouble((SiteOption q)->q.distance()-Math.min(70,q.relief())*.75)
            .thenComparingInt(SiteOption::x).thenComparingInt(SiteOption::z));
        var civicSites=new ArrayList<int[]>();
        for(var q:sites)if(q.distance()<235)civicSites.add(new int[]{q.x(),q.z(),q.floor()});
        b.civicPrecincts(civicSites);
        int ensembleBudget=Math.max(10,Math.min(28,p.rx()*p.rz()/8500));
        int attempts=0,major=0;
        for(var q:sites){
            if(major>=ensembleBudget||attempts++>=200)break;
            // Each accepted district is a substantial connected complex
            // or a major civic monument. No 10-block house fallback.
            boolean added=false;
            if(p.ry()>=170&&q.relief()>=22)
                added=b.addDistrict(q.x(),q.z(),48,64,CityPlanner.Kind.RESIDENCES)||
                      b.addDistrict(q.x(),q.z(),38,60,CityPlanner.Kind.RESIDENCES);
            if(!added)added=b.addDistrict(q.x(),q.z(),38,54,CityPlanner.Kind.RESIDENCES)||
                b.addDistrict(q.x(),q.z(),28,48,CityPlanner.Kind.RESIDENCES)||
                b.addDistrict(q.x(),q.z(),24,48,CityPlanner.Kind.HALL);
            if(added)major++;
        }
        // Secondary approaches should be monumental gateways rather
        // than a new residential suburb. Bound their number strictly.
        int gateways=0;
        if(major<8)for(var q:sites){
            if(gateways>=6||major+gateways>=10)break;
            if(b.addDistrict(q.x(),q.z(),20,40,CityPlanner.Kind.GATE))gateways++;
        }
        System.out.println("FROST_MONUMENTAL_COMPOSITION ensembles="+major+" gateways="+gateways+" attempts="+attempts);
        // In the layered caves, select a few genuinely lower sites beneath
        // an intact upper rock surface. Small sanctuaries and gatehouses
        // are preferable to filling every natural hollow with masonry.
        int lowerAccepted=0,lowerTried=0;
        if(p.ry()>=170)for(var mountain:terrain.promontories()){
            int cx=p.x()+(int)Math.round(mountain.x()),cz=p.z()+(int)Math.round(mountain.z());
            var lowerSites=new ArrayList<int[]>();
            for(int dx=-64;dx<=64;dx+=8)for(int dz=-64;dz<=64;dz+=8){
                int x=cx+dx,z=cz+dz;
                var spans=terrain.intervals(x,z);
                if(spans.size()!=2)continue;
                var low=spans.getFirst();var high=spans.getLast();
                if(high.floor()-low.roof()<8||low.roof()-low.floor()<24)continue;
                int floor=terrain.floorNear(x,z,low.floor()+2,8,21);
                if(floor==Integer.MAX_VALUE)continue;
                int max=floor,min=floor;boolean fits=true;
                for(int u=-8;u<=8&&fits;u+=4)for(int v=-8;v<=8;v+=4){
                    int f=terrain.floorNear(x+u,z+v,floor,10,20);
                    if(f==Integer.MAX_VALUE){fits=false;break;}
                    max=Math.max(max,f);min=Math.min(min,f);
                }
                if(!fits||max-min>9)continue;
                int altitude=max;
                double approach=b.hubs.stream().mapToDouble(h->Math.hypot(x-h.pos().x(),z-h.pos().z())+
                    2*Math.abs(altitude-h.pos().y())).min().orElse(1000);
                lowerSites.add(new int[]{x,z,altitude,(int)approach});
            }
            lowerSites.sort(Comparator.comparingInt((int[] q)->q[3]).thenComparingInt(q->q[0]).thenComparingInt(q->q[1]));
            int localAttempts=0;
            for(var q:lowerSites){
                if(localAttempts++>=10||lowerAccepted>=5)break;
                lowerTried++;
                if(b.addDistrictAt(q[0],q[1],q[2],8,17,CityPlanner.Kind.GATE,true)||
                   b.addDistrictAt(q[0],q[1],q[2],7,15,CityPlanner.Kind.RESIDENCES,true)){
                    lowerAccepted++;break;
                }
            }
        }
        System.out.println("FROST_LOWER_DISTRICTS accepted="+lowerAccepted+" attempts="+lowerTried);
        stage("districts",start);start=System.nanoTime();
        b.addLoops(28);
        b.clear.removeAll(b.blocks.keySet());b.anchors.removeAll(b.blocks.keySet());
        var city=new CityBlueprint.SurveyedCity(b.districts,b.routes,new CityBlueprint.Piece(b.blocks,b.clear,b.anchors));
        if(b.districts.size()<2||!Walkability.audit(city,terrain).complete())return Optional.empty();
        stage("initial-audit",start);start=System.nanoTime();
        city=CivicTerraces.enrich(city,terrain,b.civicPlaced);
        city=MonumentalCliffDistricts.enrich(city,terrain,p.seed(),16);
        city=HangingQuarters.enrich(city,terrain,6,false,true);
        stage("cliffs",start);start=System.nanoTime();
        // Do not refill the core with isolated terrace houses.
        city=VerticalDistricts.enrich(city,terrain,p.seed(),3);
        stage("terraces",start);start=System.nanoTime();
        city=RoyalSkyline.enrich(city,terrain);
        city=AgedStoneDetail.enrich(city,terrain,p.seed());
        city=CirculationPolish.enrich(city,terrain,false);
        // V25: avoid the old scattered-furniture finish on planned rooms.
        city=AncientRelics.enrich(city,terrain,false);
        city=CarvedPassages.enrich(city,terrain);
        city=CirculationPolish.finalAudit(city,terrain);
        stage("stone-detail",start);start=System.nanoTime();
        var plan=SeededKingdom.partition(p.cavern(),city);
        stage("partition",start);
        return Optional.of(plan);
    }
}
