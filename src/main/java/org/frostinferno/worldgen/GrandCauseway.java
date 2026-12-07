package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** The ceremonial approach is a single straight +Z axis, from the
 * royal gate to a surveyed front cavern boundary. It is planned before
 * the lower city, rather than repaired as a generic dangling road. */
final class GrandCauseway {
    private GrandCauseway(){}
    record Result(CityBlueprint.SurveyedCity city,List<Pos> axis,Set<Pos> promenade,
                  int wallZ,int piers,int width){}
    record Survey(int wall,double slope,int buried,int samples,double score){}
    static Pos q(Pos start,int u,int y,int v){return new Pos(start.x()+u,start.y()+y,start.z()+v);}
    static int rise(int v,double slope){return (int)Math.round(Math.max(0,v-8)*slope);}
    static int half(int v){return Math.min(7,4+Math.max(0,v-1)/2);}
    static Optional<Result> build(CityBlueprint.SurveyedCity old,MonumentalCavern.Field t){
        var site=old.districts().getFirst().site();
        var start=new Pos(site.x(),site.y(),site.z()+4);
        var prior=Walkability.reachableCity(old,t);
        if(!prior.contains(start))return Optional.empty();
        var profile=t.profile();int limit=profile.z()+profile.rz()*5/4-start.z();
        int near=profile.z()+profile.rz()*2/3-start.z();
        var surveys=new ArrayList<Survey>();
        for(double slope:new double[]{0,.035,-.035,.07,-.07,.10,-.10,.14,-.14,.18,-.18,.22,-.22}){
            int last=-1;
            // Last open section of the actual cave at the chosen grade.
            // A central rock pillar does not terminate the bridge.
            for(int v=1;v<=limit;v++){
                int y=rise(v,slope);
                int open=0;
                for(int u:new int[]{-4,0,4})if(t.at(start.x()+u,start.y()+y+3,start.z()+v)==CaveSurvey.Material.AIR)open++;
                if(open>=2)last=v;
            }
            int wall=last+1;
            if(wall<near||wall+13>limit)continue;
            boolean terminal=true;
            for(int v=wall+2;v<=wall+12&&terminal;v+=2)for(int u:new int[]{-5,0,5})
                for(int h:new int[]{2,5,8})
                    if(t.at(start.x()+u,start.y()+rise(wall,slope)+h,start.z()+v)!=CaveSurvey.Material.ROCK)terminal=false;
            if(!terminal)continue;
            int buried=0,samples=0;
            for(int v=1;v<wall;v+=2)for(int u:new int[]{-4,0,4})for(int h:new int[]{1,3,6}){
                var p=q(start,u,rise(v,slope)+h,v);
                var m=t.at(p.x(),p.y(),p.z());samples++;
                if(m!=CaveSurvey.Material.AIR)buried++;
            }
            surveys.add(new Survey(wall,slope,buried,samples,buried*1000.0/Math.max(1,samples)+Math.abs(slope)*80-wall*.025));
        }
        surveys.sort(Comparator.comparingDouble(Survey::score));
        for(var survey:surveys){
            var result=author(old,t,start,prior,survey);
            if(result.isPresent())return result;
        }
        System.out.println("V28_CAUSEWAY_REJECT surveys="+surveys);
        return Optional.empty();
    }
    private static Optional<Result> author(CityBlueprint.SurveyedCity old,MonumentalCavern.Field t,Pos start,Set<Pos> prior,Survey survey){
        var blocks=new HashMap<>(old.geometry().blocks());
        var clear=new HashSet<>(old.geometry().clearance());
        var roots=new HashSet<>(old.geometry().anchors());
        var cuts=new HashSet<>(old.rockWorks().excavations());
        var replaced=new HashSet<>(old.rockWorks().replacements());
        var shell=old.rockWorks().retainedShell();
        var axis=new ArrayList<Pos>();var promenade=new HashSet<Pos>();
        int wall=survey.wall,finish=wall+12;
        class Edit{
            boolean valid=true;
            CaveSurvey.Material rock(Pos p){return t.at(p.x(),p.y(),p.z());}
            void masonry(Pos p,Stone m){
                if(!valid)return;
                if(old.geometry().blocks().containsKey(p)){
                    if(old.geometry().blocks().get(p).fullCube()&&m.fullCube())return;
                    valid=false;return;
                }
                if(old.geometry().clearance().contains(p)||old.rockWorks().excavations().contains(p)||
                    old.geometry().anchors().contains(p)||shell.contains(p)||rock(p)==CaveSurvey.Material.BLOCKED){valid=false;return;}
                blocks.put(p,m);clear.remove(p);cuts.remove(p);roots.remove(p);
                if(rock(p)==CaveSurvey.Material.ROCK)replaced.add(p);
            }
            void head(Pos p){
                if(!valid)return;
                if(blocks.containsKey(p)||roots.contains(p)||shell.contains(p)||rock(p)==CaveSurvey.Material.BLOCKED){valid=false;return;}
                if(rock(p)==CaveSurvey.Material.ROCK){cuts.add(p);clear.remove(p);}
                else if(!cuts.contains(p))clear.add(p);
            }
            boolean rootColumn(int u,int v,int y){
                for(int drop=1;drop<=230;drop++){
                    Pos p=q(start,u,y-drop,v);
                    if(old.geometry().blocks().containsKey(p))return old.geometry().blocks().get(p).fullCube();
                    if(rock(p)==CaveSurvey.Material.ROCK&&!cuts.contains(p)){
                        if(!blocks.containsKey(p)&&!shell.contains(p))roots.add(p);
                        return true;
                    }
                    if(rock(p)!=CaveSurvey.Material.AIR)return false;
                    masonry(p,drop<=4?POLISHED_DEEPSLATE:drop%9==0?DEEPSLATE_TILES:DEEPSLATE_BRICKS);
                    if(!valid)return false;
                }
                return false;
            }
        }
        var e=new Edit();axis.add(start);
        // Three-block thick deck with a continuous processional inlay.
        // Width grows from the existing 9-wide gate to a 15-wide bridge.
        // Grade is fixed across each section; the centreline never turns.
        for(int v=1;v<=finish&&e.valid;v++){
            int y=rise(Math.min(v,wall),survey.slope),w=half(v);
            for(int u=-w;u<=w;u++){
                var p=q(start,u,y,v);
                Stone tile=Math.abs(u)==w?POLISHED_DEEPSLATE:Math.abs(u)==w-1?POLISHED_BLACKSTONE_BRICKS:
                    Math.abs(u)==2?POLISHED_DEEPSLATE:u==0&&v%8==0?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES;
                e.masonry(p,tile);
                for(int h=1;h<=2;h++)e.masonry(q(start,u,y-h,v),
                    Math.abs(u)==w?POLISHED_DEEPSLATE:h==2?DEEPSLATE_BRICKS:DEEPSLATE_TILES);
                if(Math.abs(u)<w){
                    promenade.add(p);
                    for(int h=1;h<=7;h++)e.head(q(start,u,y+h,v));
                }else if(v>6&&v<wall){
                    e.masonry(q(start,u,y+1,v),v%8==0?CHISELED_TUFF_BRICKS:DEEPSLATE_BRICKS);
                    if(v%8==0)e.masonry(q(start,u,y+2,v),POLISHED_DEEPSLATE);
                }else if(v>=wall){
                    for(int h=1;h<=9;h++)e.masonry(q(start,u,y+h,v),
                        h==1||h==8?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                }
            }
            axis.add(q(start,0,y,v));
            // An actual stone-lined entrance cut into the distant rock.
            if(v>=wall)for(int u=-w;u<=w;u++)for(int h=8;h<=9;h++)
                e.masonry(q(start,u,y+h,v),h==8?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
        }
        if(!e.valid)return Optional.empty();
        // Broad masonry piers, each rooted into actual native geology.
        // Two deep arch ribs between piers give the long silhouette
        // a viaduct rhythm rather than a row of unrelated thin shafts.
        var stations=new ArrayList<Integer>();stations.add(1);
        for(int v=20;v<wall-8;v+=26)stations.add(v);
        stations.add(wall);
        for(int v:stations){
            int y=rise(v,survey.slope),w=Math.min(half(v),5);
            for(int u=-w;u<=w;u++)for(int dz=-1;dz<=1;dz++){
                if(v+dz<1||v+dz>finish)continue;
                int yy=rise(Math.min(v+dz,wall),survey.slope);
                if(!e.rootColumn(u,v+dz,yy-2))return Optional.empty();
            }
        }
        for(int i=1;i<stations.size();i++){
            int a=stations.get(i-1),b=stations.get(i),len=b-a;
            if(len<9)continue;
            for(int v=a+1;v<b;v++){
                double f=(v-a)/(double)len;
                int depth=3+(int)Math.round(Math.min(14,len*.48)*Math.pow(Math.abs(2*f-1),1.7));
                int yy=rise(v,survey.slope);
                for(int side:new int[]{-1,1})for(int u=3;u<=5;u++){
                    if(u>half(v))continue;
                    for(int h=3;h<=depth;h++){
                        Pos p=q(start,side*u,yy-h,v);
                        if(e.rock(p)==CaveSurvey.Material.ROCK&&!cuts.contains(p))continue;
                        e.masonry(p,h==depth?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                    }
                }
            }
        }
        // Tall portal pilasters and stepped crown frame the approach
        // without placing statues or ornaments in the walking lanes.
        for(int v=wall;v<=wall+2;v++)for(int side:new int[]{-1,1}){
            int y=rise(wall,survey.slope);
            for(int u=7;u<=9;u++)for(int h=1;h<=12;h++)
                e.masonry(q(start,side*u,y+h,v),h<=2||h>=10?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
            for(int u=0;u<=9;u++)for(int h=10;h<=12;h++)
                e.masonry(q(start,side*u,y+h,v),h==12?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES);
        }
        if(!e.valid)return Optional.empty();
        clear.removeAll(blocks.keySet());clear.removeAll(cuts);
        roots.removeAll(blocks.keySet());roots.removeAll(cuts);
        var city=new CityBlueprint.SurveyedCity(old.districts(),old.routes(),
            new CityBlueprint.Piece(blocks,clear,roots),new CityBlueprint.RockWorks(cuts,replaced,shell));
        var reached=Walkability.reachableCity(city,t);
        if(!reached.containsAll(prior)||!reached.containsAll(axis)||!reached.containsAll(promenade)){
            System.out.println("V28_CAUSEWAY_ACCESS_REJECT wall="+wall+" slope="+survey.slope+
                " axis="+axis.stream().filter(reached::contains).count()+"/"+axis.size()+
                " lanes="+promenade.stream().filter(reached::contains).count()+"/"+promenade.size());
            return Optional.empty();
        }
        System.out.println("V28_CAUSEWAY_PASS start="+start+" end="+axis.getLast()+" wallZ="+(start.z()+wall)+
            " span="+(wall-1)+" portalDepth=12 width=15 walkingWidth=13 piers="+stations.size()+
            " straight=true surveyedRockFraction="+survey.buried+"/"+survey.samples);
        return Optional.of(new Result(city,List.copyOf(axis),Set.copyOf(promenade),start.z()+wall,stations.size(),15));
    }
    static boolean reservedApproach(CityBlueprint.SurveyedCity city,Pos q){
        var site=city.districts().getFirst().site();
        if(Math.abs(q.x()-site.x())>9||q.z()<=site.z()+4)return false;
        return city.geometry().blocks().get(new Pos(site.x(),site.y(),site.z()+12))==CHISELED_TUFF_BRICKS;
    }
    static void audit(Result r,CityBlueprint.SurveyedCity finalCity,MonumentalCavern.Field t){
        var reached=Walkability.reachableCity(finalCity,t);
        if(!reached.containsAll(r.axis))throw new AssertionError("V28 grand causeway axis obstructed after city assembly");
        int lanes=0;
        for(var p:r.promenade)if(reached.contains(p))lanes++;
        if(lanes!=r.promenade.size())throw new AssertionError("V28 grand causeway lanes obstructed "+lanes+"/"+r.promenade.size());
        System.out.println("V28_CAUSEWAY_FINAL_PASS axis="+r.axis.size()+" walkingCells="+lanes+" wallZ="+r.wallZ);
    }
}
