package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Connected royal annexes of different sizes. Each building is a separate
 * transaction, fitted to actual masonry, walking surfaces and cave rock. */
final class RoyalSkyline {
    private RoyalSkyline(){}
    private static final int[][] D={{1,0},{-1,0},{0,1},{0,-1}};
    private record Spec(String name,int half,int depth,int levels,int roof,CityPlanner.Kind kind){}
    private record Candidate(Pos start,int dx,int dz,int gap,int rank){}
    private static final Spec[] TYPES={
        new Spec("high-citadel",8,19,7,2,CityPlanner.Kind.TOWER),
        new Spec("grand-archive",13,25,4,0,CityPlanner.Kind.HALL),
        new Spec("domed-court",10,21,3,1,CityPlanner.Kind.HALL),
        new Spec("stepped-bastion",7,17,5,2,CityPlanner.Kind.TOWER),
        new Spec("long-royal-wing",10,29,2,0,CityPlanner.Kind.HALL),
        new Spec("civic-pavilion",7,15,2,1,CityPlanner.Kind.HALL)
    };
    private static Pos offset(Pos p,int x,int y,int z){return new Pos(p.x()+x,p.y()+y,p.z()+z);}
    private static boolean full(Map<Pos,Stone> b,Pos p){Stone s=b.get(p);return s!=null&&s.fullCube();}
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z);
    private static final class Proposal{
        final Candidate c;final Spec s;
        final Map<Pos,Stone> b=new HashMap<>();
        final Set<Pos> access=new HashSet<>(),feet=new HashSet<>();
        final List<Pos> landings=new ArrayList<>();
        Proposal(Candidate c,Spec s){this.c=c;this.s=s;}
        Pos p(int u,int y,int v){return offset(c.start,-c.dz*u+c.dx*v,y,c.dx*u+c.dz*v);}
        void put(int u,int y,int v,Stone m){b.put(p(u,y,v),m);}
        void open(int u,int y,int v){b.remove(p(u,y,v));}
        void floor(int y,int width,int first,int last){
            for(int u=-width;u<=width;u++)for(int v=first;v<=last;v++)
                put(u,y,v,Math.abs(u)==width||v==first||v==last?POLISHED_DEEPSLATE:
                    Math.floorMod(u,6)==0||Math.floorMod(v-first,6)==0?POLISHED_BLACKSTONE_BRICKS:DEEPSLATE_TILES);
        }
        void tread(int u,int y,int v){
            put(u,y,v,POLISHED_DEEPSLATE);
            for(int h=1;h<=3;h++)open(u,y+h,v);
        }
        void build(){
            int f=c.gap,h=s.half,l=f+s.depth-1,mid=(f+l)/2;
            // Broad entrance with protected side rails; no large flat
            // plinth between the street and the building.
            for(int v=0;v<=f;v++)for(int u=-1;u<=1;u++){
                if(v>0)put(u,0,v,DEEPSLATE_TILES);
                if(v>0)for(int y=1;y<=3;y++)access.add(p(u,y,v));
            }
            for(int v=3;v<f-1;v++)for(int u:new int[]{-2,2}){
                put(u,0,v,POLISHED_DEEPSLATE);
                put(u,1,v,v%5==0?CHISELED_TUFF:DEEPSLATE_BRICK_WALL);
            }
            for(int v=3;v<f;v+=5)feet.add(p(0,0,v));
            int top=s.levels*10;
            for(int k=0;k<=s.levels;k++){
                int width=h-(s.roof==2?Math.max(0,k-2)/2:0);
                floor(k*10,width,f,l);
                if(k==0){
                    for(int u=-width;u<=width;u++)for(int v=f;v<=l;v++)
                        if(Math.abs(u)==width||v==f||v==l||
                            (u%5==0&&(v-f)%5==0))feet.add(p(u,0,v));
                }else {
                    for(int v=f;v<=l;v++)for(int u:new int[]{-width-1,width+1})
                        put(u,k*10-1,v,POLISHED_DEEPSLATE);
                }
            }
            for(int y=1;y<top;y++){
                int k=y/10,j=y%10;if(j==0)continue;
                int width=h-(s.roof==2?Math.max(0,k-2)/2:0);
                for(int u=-width;u<=width;u++)for(int v=f;v<=l;v++){
                    boolean side=Math.abs(u)==width,end=v==f||v==l;
                    if(!side&&!end)continue;
                    int axis=side?v-mid:u;
                    int pitch=s.roof==1?7:s.roof==2?6:9;
                    int bay=Math.abs(Math.floorMod(axis+pitch/2,pitch)-pitch/2);
                    if(end&&v==f&&Math.abs(u)<=1&&j<=4)continue;
                    if(!(side&&end)&&j<=7&&bay<=(j<=5?1:0))continue;
                    put(u,y,v,j==1||j==9?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    if(bay>=pitch/2-1||side&&end){
                        int du=side?Integer.signum(u):0,dv=end?(v==f?-1:1):0;
                        put(u+du,y,v+dv,j==1||j>=8?CHISELED_TUFF:POLISHED_DEEPSLATE);
                    }
                }
            }
            // Real connected storeys: two flights and intermediate landing.
            // Apply after the shells to reserve the complete stair headroom.
            for(int k=0;k<s.levels;k++){
                int y=k*10;
                for(int i=0;i<=5;i++){
                    tread(-2+i,y+i,mid-2);
                    tread(3-i,y+5+i,mid+2);
                }
                for(int v=mid-2;v<=mid+2;v++){
                    tread(3,y+5,v);tread(-2,y+10,v);
                }
                landings.add(p(-2,y+10,mid));
            }
            for(int v=f;v<=mid-3;v++)for(int u=-1;u<=1;u++){
                for(int y=1;y<=3;y++)open(u,y,v);
            }
            // Three recognizably different roof silhouettes.
            int width=h-(s.roof==2?Math.max(0,s.levels-2)/2:0);
            if(s.roof==0){
                for(int k=1;k<=width;k++)for(int v=f;v<=l;v++){
                    put(-width+k,top+k,v,DEEPSLATE_TILES);
                    put(width-k,top+k,v,DEEPSLATE_TILES);
                    if(v==f||v==l)for(int u=-width+k;u<=width-k;u++)
                        put(u,top+k,v,DEEPSLATE_BRICKS);
                }
            }else if(s.roof==1){
                int r=Math.min(width,(l-f)/2);
                for(int y=1;y<=r+2;y++){
                    double t=y/(double)(r+2);
                    int rr=(int)Math.round(r*Math.sqrt(Math.max(0,1-t*t)));
                    for(int u=-rr;u<=rr;u++)for(int v=-rr;v<=rr;v++){
                        int d=u*u+v*v;
                        if(d<=rr*rr&&d>=Math.max(0,rr-2)*Math.max(0,rr-2))
                            put(u,top+y,mid+v,DEEPSLATE_TILES);
                    }
                }
                put(0,top+r+3,mid,CHISELED_TUFF);
            }else{
                for(int k=1;k<=8;k++){
                    int w=Math.max(1,width-k/2);
                    int a=mid-w,z=mid+w;
                    for(int u=-w;u<=w;u++)for(int v=a;v<=z;v++)
                        if(Math.abs(u)==w||v==a||v==z||k==8)
                            put(u,top+k,v,k%3==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
                }
                put(0,top+9,mid,CHISELED_TUFF);
            }
            // Doorway projections may have extended into the bridge.
            for(var p:access)b.remove(p);
        }
    }
    private static boolean air(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain,Pos q){
        return !old.rockWorks().retainedShell().contains(q)&&!old.geometry().anchors().contains(q)&&
            (old.rockWorks().excavations().contains(q)||terrain.at(q.x(),q.y(),q.z())==CaveSurvey.Material.AIR);
    }
    private static Optional<CityBlueprint.SurveyedCity> fit(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain,
            Set<Pos> prior,Candidate c,Spec s){
        var prop=new Proposal(c,s);prop.build();
        var existing=old.geometry().blocks();
        for(var e:prop.b.entrySet()){
            Pos q=e.getKey();
            // The first step may use existing full masonry, but no
            // building shell can overwrite another building or room.
            if(existing.containsKey(q)){
                int v=(q.x()-c.start.x())*c.dx+(q.z()-c.start.z())*c.dz;
                if(q.y()!=c.start.y()||v>=c.gap||!full(existing,q))return Optional.empty();
                e.setValue(existing.get(q));
                continue;
            }
            if(!air(old,terrain,q)||old.geometry().clearance().contains(q)||
                old.rockWorks().excavations().contains(q))return Optional.empty();
        }
        for(var q:prop.access)if(existing.containsKey(q)||!air(old,terrain,q))return Optional.empty();
        var roots=new HashSet<Pos>();var support=new HashMap<Pos,Stone>();
        for(var foot:prop.feet){
            boolean anchored=false;
            for(int y=1;y<=42;y++){
                var q=offset(foot,0,-y,0);
                if(full(existing,q)||full(prop.b,q)||full(support,q)){anchored=true;break;}
                if(!old.rockWorks().excavations().contains(q)&&
                    (old.rockWorks().retainedShell().contains(q)||terrain.at(q.x(),q.y(),q.z())==CaveSurvey.Material.ROCK)){
                    roots.add(q);anchored=true;break;
                }
                if(!air(old,terrain,q)||old.geometry().clearance().contains(q)||old.rockWorks().excavations().contains(q))break;
                support.put(q,y<=3?DEEPSLATE_BRICKS:COBBLED_DEEPSLATE);
            }
            if(!anchored)return Optional.empty();
        }
        prop.b.putAll(support);
        // Check the entire new building, not just its front door.
        var local=new HashMap<>(prop.b);local.put(c.start,existing.get(c.start));
        CaveSurvey.Terrain field=(x,y,z)->air(old,terrain,new Pos(x,y,z))?CaveSurvey.Material.AIR:CaveSurvey.Material.ROCK;
        var reached=Walkability.reachable(local,field,c.start);
        if(!reached.containsAll(prop.landings))return Optional.empty();
        var newClear=new HashSet<>(old.geometry().clearance());
        for(var q:reached)for(int y=1;y<=2;y++){
            var h=offset(q,0,y,0);
            if(existing.containsKey(h)||!air(old,terrain,h))return Optional.empty();
            if(!old.rockWorks().excavations().contains(h))newClear.add(h);
        }
        var blocks=new HashMap<>(existing);blocks.putAll(prop.b);
        newClear.removeAll(blocks.keySet());
        var anchors=new HashSet<>(old.geometry().anchors());anchors.addAll(roots);
        anchors.removeAll(blocks.keySet());anchors.removeAll(old.rockWorks().excavations());
        var districts=new ArrayList<>(old.districts());var routes=new ArrayList<>(old.routes());
        var entry=prop.p(0,0,c.gap+1);int id=districts.size();
        if(!reached.contains(entry))return Optional.empty();
        districts.add(new CityPlanner.District(new CityPlanner.Site(id,entry.x(),entry.y(),entry.z(),
            s.half,s.levels*10+12,1,false),s.kind));
        int from=old.districts().stream().min(Comparator.comparingDouble(d->{
            var t=d.site();return Math.hypot(t.x()-c.start.x(),t.z()-c.start.z())+Math.abs(t.y()-c.start.y());
        })).orElseThrow().site().id();
        routes.add(new CityPlanner.Route(from,id,c.gap+1));
        var result=new CityBlueprint.SurveyedCity(districts,routes,new CityBlueprint.Piece(blocks,newClear,anchors),old.rockWorks());
        var after=Walkability.reachableCity(result,terrain);
        if(!after.containsAll(prior)||!after.containsAll(prop.landings)||!Walkability.audit(result,terrain).complete())return Optional.empty();
        System.out.println("ROYAL_SKYLINE_PASS type="+s.name+" base="+entry+" height="+(s.levels*10+12)+" width="+(2*s.half+1)+" masonry="+prop.b.size());
        return Optional.of(result);
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity initial,MonumentalCavern.Field terrain){
        var city=initial;
        var royal=initial.districts().getFirst().site();
        int placed=0;
        for(var spec:TYPES){
            var reached=Walkability.reachableCity(city,terrain);
            var candidates=new ArrayList<Candidate>();
            for(var q:reached){
                if(GrandCauseway.reservedApproach(city,q))continue;
                int x=q.x()-royal.x(),z=q.z()-royal.z(),y=q.y()-royal.y();
                if(Math.abs(x)>115||Math.abs(z)>135||y<-25||y>85||
                    Math.floorMod(q.x(),3)!=0&&Math.floorMod(q.z(),3)!=0)continue;
                for(var d:D){
                    if(reached.contains(offset(q,d[0],0,d[1]))||
                        !reached.contains(offset(q,-d[0],0,-d[1])))continue;
                    if(!air(city,terrain,offset(q,d[0],1,d[1])))continue;
                    int outward=x*d[0]+z*d[1];
                    if(outward<10)continue;
                    for(int gap:new int[]{5,9,14}){
                        var end=offset(q,d[0]*(gap+spec.depth/2),spec.levels*10+5,d[1]*(gap+spec.depth/2));
                        if(!air(city,terrain,end))continue;
                        int rank=Math.abs(y-(spec.roof==2?35:5))*2+
                            (int)Math.hypot(x,z)+gap+Math.floorMod(terrain.profile().seed()^q.hashCode(),17);
                        candidates.add(new Candidate(q,d[0],d[1],gap,rank));
                    }
                }
            }
            candidates.sort(Comparator.comparingInt(Candidate::rank).thenComparing(Candidate::start,ORDER)
                .thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz).thenComparingInt(Candidate::gap));
            int tried=0;
            for(var c:candidates){
                if(tried++>=220)break;
                var fit=fit(city,terrain,reached,c,spec);
                if(fit.isPresent()){city=fit.get();placed++;break;}
            }
        }
        System.out.println("ROYAL_SKYLINE added="+placed+" of "+TYPES.length);
        return city;
    }
}
