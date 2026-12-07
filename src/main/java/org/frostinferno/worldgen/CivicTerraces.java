package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Grow civic parcels from actual accessible street edges at their own
 * altitude. Commit rock works only after complete route audits. */
final class CivicTerraces {
    private CivicTerraces(){}
    private static final int[][] D={{1,0},{-1,0},{0,1},{0,-1}};
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y);
    private record Candidate(Pos start,Pos center,int dx,int dz,int gap,int radius,int score){}
    private static Pos p(Pos a,int x,int y,int z){return new Pos(a.x()+x,a.y()+y,a.z()+z);}
    private static boolean full(Map<Pos,Stone> b,Pos q){var m=b.get(q);return m!=null&&m.fullCube();}
    private static final class Survey {
        final CityBlueprint.SurveyedCity old;final MonumentalCavern.Field terrain;
        final Map<Pos,Stone> existing;final Set<Pos> prior,oldClear,oldCuts,oldRoots,shell;
        final Pos root;final Map<String,Integer> rejects=new TreeMap<>();
        Survey(CityBlueprint.SurveyedCity city,MonumentalCavern.Field t){
            old=city;terrain=t;existing=city.geometry().blocks();prior=Walkability.reachableCity(city,t);
            oldClear=city.geometry().clearance();oldCuts=city.rockWorks().excavations();
            oldRoots=city.geometry().anchors();shell=city.rockWorks().retainedShell();
            var s=city.districts().getFirst().site();root=new Pos(s.x(),s.y(),s.z());
        }
        Optional<CityBlueprint.SurveyedCity> reject(String why){rejects.merge(why,1,Integer::sum);return Optional.empty();}
        CaveSurvey.Material at(Pos q){return oldCuts.contains(q)?CaveSurvey.Material.AIR:shell.contains(q)?CaveSurvey.Material.ROCK:terrain.at(q.x(),q.y(),q.z());}
        boolean free(Pos q){return !existing.containsKey(q)&&!oldClear.contains(q)&&!oldCuts.contains(q)&&!oldRoots.contains(q)&&!shell.contains(q)&&at(q)!=CaveSurvey.Material.BLOCKED;}
        boolean head(Pos q){return !existing.containsKey(q)&&!oldRoots.contains(q)&&!shell.contains(q)&&at(q)!=CaveSurvey.Material.BLOCKED;}
        boolean grounded(Pos q,int depth){
            for(int y=0;y<=depth;y++){var a=p(q,0,-y,0);if(at(a)==CaveSurvey.Material.ROCK||full(existing,a))return true;if(at(a)==CaveSurvey.Material.BLOCKED)return false;}
            return false;
        }
        List<Candidate> candidates(int radius){
            var result=new ArrayList<Candidate>();var chosen=new HashSet<String>();
            for(var q:prior.stream().sorted(ORDER).toList()){
                if(GrandCauseway.reservedApproach(old,q))continue;
                if(q.y()<root.y()-35||q.y()>root.y()+15||Math.floorMod(q.x(),4)!=0&&Math.floorMod(q.z(),4)!=0)continue;
                if(Math.hypot(q.x()-terrain.profile().x(),q.z()-terrain.profile().z())>175)continue;
                for(var d:D){
                    if(d[0]*(q.x()-terrain.profile().x())+d[1]*(q.z()-terrain.profile().z())<20)continue;
                    if(prior.contains(p(q,d[0],0,d[1]))||!head(p(q,d[0],1,d[1])))continue;
                    for(int gap:new int[]{7,13,22,32})for(int dy:new int[]{0,-6,6,-12,12}){
                        if(Math.abs(dy)*2>gap-1)continue;
                        var c=p(q,d[0]*(radius+gap),dy,d[1]*(radius+gap));
                        if(Math.hypot(c.x()-terrain.profile().x(),c.z()-terrain.profile().z())>205)continue;
                        String key=c.x()+":"+c.y()+":"+c.z()+":"+d[0]+":"+d[1]+":"+gap;
                        if(!chosen.add(key))continue;
                        int n=0,air=0,support=0;boolean collision=false;
                        for(int x=-radius;x<=radius&&!collision;x+=6)for(int z=-radius;z<=radius;z+=6){
                            if(x*x+z*z>radius*radius)continue;
                            var a=p(c,x,0,z);n++;
                            if(!free(a)||!head(p(a,0,6,0))){collision=true;break;}
                            if(at(p(a,0,8,0))==CaveSurvey.Material.AIR)air++;
                            if(grounded(a,64))support++;
                        }
                        if(collision||n==0||air*3<n||support!=n)continue;
                        int score=(int)(Math.hypot(c.x()-root.x(),c.z()-root.z())*.5)+gap+Math.abs(dy)*2-air*35/n;
                        result.add(new Candidate(q,c,d[0],d[1],gap,radius,score));
                    }
                }
            }
            result.sort(Comparator.comparingInt(Candidate::score).thenComparing(Candidate::center,ORDER).thenComparing(Candidate::start,ORDER));
            return result;
        }
        Optional<CityBlueprint.SurveyedCity> fit(Candidate c,CivicCore.Use use,int height){
            int id=old.districts().size();var center=c.center;
            var site=new CityPlanner.Site(id,center.x(),center.y(),center.z(),c.radius,height,1,false);
            var design=CivicCore.generate(site,use,terrain.profile().seed());
            var add=new HashMap<>(design.blocks());var open=CityBlueprint.buildingClearance(add,center.y());
            var floors=new HashSet<Pos>();for(var q:add.keySet())if(q.y()==center.y()&&full(add,q))floors.add(q);
            var road=new ArrayList<Pos>();var reused=new HashMap<Pos,Stone>();reused.put(c.start,existing.get(c.start));
            for(int i=1;i<=c.gap;i++){
                int y=(int)Math.round((center.y()-c.start.y())*i/(double)c.gap);
                var q=p(c.start,c.dx*i,y,c.dz*i);road.add(q);
                for(int w=-1;w<=1;w++){
                    var a=p(q,-c.dz*w,0,c.dx*w);
                    if(existing.containsKey(a)){
                        if(!prior.contains(a)||!full(existing,a))return reject("road-floor-collision");
                        reused.put(a,existing.get(a));
                    }else{add.putIfAbsent(a,DEEPSLATE_TILES);floors.add(a);}
                    for(int h=1;h<=3;h++)open.add(p(a,0,h,0));
                }
            }
            if(!Collections.disjoint(add.keySet(),open))return reject("self-overlap");
            var cuts=new HashSet<Pos>();var replace=new HashSet<Pos>();var roots=new HashSet<Pos>();
            for(var q:add.keySet()){
                if(!free(q))return reject("parcel-collision");
                if(at(q)==CaveSurvey.Material.ROCK)replace.add(q);
            }
            for(var q:open){
                if(!head(q))return reject("headroom-collision");
                if(at(q)==CaveSurvey.Material.ROCK)cuts.add(q);
            }
            if(cuts.size()>open.size()*.60)return reject("too-deeply-buried");
            var supports=new HashMap<Pos,Stone>();
            for(var q:floors){
                boolean edge=false;for(var d:D)if(!floors.contains(p(q,d[0],0,d[1])))edge=true;
                if(!edge&&(Math.floorMod(q.x(),5)!=0||Math.floorMod(q.z(),5)!=0))continue;
                boolean rooted=false;
                for(int depth=1;depth<=64;depth++){
                    var a=p(q,0,-depth,0);
                    if(open.contains(a)||cuts.contains(a)||oldClear.contains(a)||oldCuts.contains(a))break;
                    if(full(add,a)||full(supports,a)||full(existing,a)){rooted=true;break;}
                    if(at(a)==CaveSurvey.Material.ROCK){roots.add(a);rooted=true;break;}
                    if(!free(a))break;
                    supports.put(a,depth<=3?DEEPSLATE_BRICKS:COBBLED_DEEPSLATE);
                }
                if(!rooted)return reject("foundation");
            }
            supports.forEach(add::putIfAbsent);
            var local=new HashMap<>(add);local.putAll(reused);
            CaveSurvey.Terrain field=(x,y,z)->cuts.contains(new Pos(x,y,z))?CaveSurvey.Material.AIR:at(new Pos(x,y,z));
            var localWalk=Walkability.reachable(local,field,c.start);
            if(!localWalk.containsAll(road)||!localWalk.contains(center)||!localWalk.containsAll(design.landings()))return reject("local-walk");
            for(var q:localWalk)for(int dy=1;dy<=2;dy++)open.add(p(q,0,dy,0));
            var blocks=new HashMap<>(existing);blocks.putAll(add);
            var allCuts=new HashSet<>(oldCuts);allCuts.addAll(cuts);
            var allReplace=new HashSet<>(old.rockWorks().replacements());allReplace.addAll(replace);
            var allClear=new HashSet<>(oldClear);allClear.addAll(open);allClear.removeAll(allCuts);allClear.removeAll(blocks.keySet());
            var allRoots=new HashSet<>(oldRoots);allRoots.addAll(roots);allRoots.removeAll(blocks.keySet());allRoots.removeAll(allCuts);
            var districts=new ArrayList<>(old.districts());districts.add(new CityPlanner.District(site,CityPlanner.Kind.HALL));
            var routes=new ArrayList<>(old.routes());
            int from=old.districts().stream().min(Comparator.comparingDouble(d->Math.hypot(d.site().x()-c.start.x(),d.site().z()-c.start.z())+Math.abs(d.site().y()-c.start.y()))).orElseThrow().site().id();
            routes.add(new CityPlanner.Route(from,id,c.gap+c.radius));
            var result=new CityBlueprint.SurveyedCity(districts,routes,new CityBlueprint.Piece(blocks,allClear,allRoots),new CityBlueprint.RockWorks(allCuts,allReplace,shell));
            var reached=Walkability.reachableCity(result,terrain);
            if(!reached.containsAll(prior)||!reached.containsAll(design.landings())||!Walkability.audit(result,terrain).complete())return reject("global-walk");
            System.out.println("CIVIC_TERRACE_PASS type="+use+" center="+center+" radius="+c.radius+" masonry="+add.size()+" carved="+cuts.size()+" anchored="+roots.size());
            return Optional.of(result);
        }
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity initial,MonumentalCavern.Field terrain,Set<CivicCore.Use> already){
        var city=initial;int count=0;
        for(var use:new CivicCore.Use[]{CivicCore.Use.ARENA,CivicCore.Use.FOUNTAIN_SQUARE,CivicCore.Use.MARKET,CivicCore.Use.COUNCIL,CivicCore.Use.ARCHIVE,CivicCore.Use.CISTERN,CivicCore.Use.GUARD}){
            if(already.contains(use))continue;
            var survey=new Survey(city,terrain);boolean placed=false;
            int height=use==CivicCore.Use.COUNCIL?34:use==CivicCore.Use.ARCHIVE?30:26;
            for(int radius:use==CivicCore.Use.ARENA?new int[]{24,20,18}:new int[]{20,18,16,14}){
                var options=survey.candidates(radius);int attempts=0;
                for(var candidate:options){
                    if(attempts++>=160)break;
                    var result=survey.fit(candidate,use,height);
                    if(result.isPresent()){city=result.get();count++;placed=true;break;}
                }
                System.out.println("CIVIC_TERRACE_SEARCH type="+use+" radius="+radius+" candidates="+options.size()+" attempted="+attempts+" accepted="+placed+" rejects="+survey.rejects);
                if(placed)break;
            }
        }
        System.out.println("CIVIC_TERRACE_SUMMARY accepted="+count+" already="+already.size()+" total="+(count+already.size())+" planned=7");return city;
    }
}
