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
        // Orthogonal alternating oval links (11 blocks high, 9 wide,
        // two-block section). Their overlapping end arcs are interlocked
        // in three dimensions. Every chain is attached to real rock.
        Map<Pos,Stone> links(Pos top,int count,int phase){
            var m=new HashMap<Pos,Stone>();
            for(int k=0;k<count;k++){
                int cy=-6-k*7;
                boolean plane=((k+phase)&1)==0;
                for(int u=-4;u<=4;u++)for(int v=-5;v<=5;v++)for(int w=-1;w<=1;w++){
                    double ellipse=u*u/16.0+v*v/25.0;
                    if(ellipse>1.18||ellipse<.44||Math.abs(w)==1&&ellipse<.65)continue;
                    var q=at(top,plane?u:w,cy+v,plane?w:u);
                    m.put(q,Math.abs(v)>=4?CHISELED_POLISHED_BLACKSTONE:
                        (k%3==0?POLISHED_DEEPSLATE:POLISHED_BLACKSTONE_BRICKS));
                }
            }
            // Stone collar and three-wide cap physically meet the roof.
            box(m,top,-1,0,-1,1,0,1,CHISELED_TUFF_BRICKS);
            box(m,top,0,-2,0,0,0,0,POLISHED_BASALT);
            return m;
        }
        boolean installChain(int x,int z,MonumentalCavern.Column span,int count,int phase,boolean floorAnchor){
            int roof=span.roof(),floor=span.floor();
            // Hang the wide collar beneath the irregular actual ceiling;
            // extend a central stone bolt up to the exact rock boundary.
            var top=new Pos(x,roof-7,z);var proposal=links(top,count,phase);
            for(int y=top.y()+1;y<=roof;y++)proposal.put(new Pos(x,y,z),POLISHED_BASALT);
            int lowest=proposal.keySet().stream().mapToInt(Pos::y).min().orElse(roof);
            if(lowest<floor+4)return false;
            if(floorAnchor){
                int gap=lowest-floor;
                if(gap>12)return false;
                // Lower collar and plinth visually pin the chain to rock.
                for(int y=floor;y<lowest;y++){
                    int rad=y<=floor+1?2:0;
                    for(int dx=-rad;dx<=rad;dx++)for(int dz=-rad;dz<=rad;dz++)
                        proposal.put(new Pos(x+dx,y,z+dz),y<=floor+1?POLISHED_DEEPSLATE:POLISHED_BASALT);
                }
            }
            var roofAnchor=new Pos(x,roof+1,z);
            var lowerAnchor=new Pos(x,floor-1,z);
            if(t.at(x,roof+1,z)!=CaveSurvey.Material.ROCK||cuts.contains(roofAnchor)||
                blocks.containsKey(roofAnchor))return false;
            if(floorAnchor&&(t.at(x,floor-1,z)!=CaveSurvey.Material.ROCK||cuts.contains(lowerAnchor)||
                blocks.containsKey(lowerAnchor)))return false;
            for(var q:proposal.keySet()){
                if(!free(q,true))return false;
                for(int dy=1;dy<=3;dy++)if(prior.contains(at(q,0,-dy,0)))return false;
            }
            // Verify every component is physically joined to the collar
            // in the voxel model, not just visually adjacent in a render.
            var seen=new HashSet<Pos>();var todo=new ArrayDeque<Pos>();
            todo.add(top);seen.add(top);
            int[][] faces={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
            while(!todo.isEmpty()){
                var q=todo.removeFirst();
                for(var d:faces){
                    var n=at(q,d[0],d[1],d[2]);
                    if(proposal.containsKey(n)&&seen.add(n))todo.add(n);
                }
            }
            // Orthogonal links are allowed to be separate solids if
            // mechanically interlocked, but require no stray singletons.
            for(var q:proposal.keySet())if(!seen.contains(q)){
                boolean adjacent=false;
                for(var d:faces)if(proposal.containsKey(at(q,d[0],d[1],d[2])))adjacent=true;
                if(!adjacent)return false;
            }
            blocks.putAll(proposal);anchors.add(roofAnchor);if(floorAnchor)anchors.add(lowerAnchor);
            System.out.println("ANCIENT_CHAIN_PASS x="+x+" z="+z+" links="+count+" length="+(roof-lowest+1)+
                " anchoredFloor="+floorAnchor+" connectedVoxels="+seen.size()+" total="+proposal.size());
            return true;
        }
        int chains(){
            var p=t.profile();var random=new SplittableRandom(p.seed()^0x434841494e53L);
            record Site(int x,int z,int score){}
            var sites=new ArrayList<Site>();
            for(int x=-150;x<=150;x+=13)for(int z=-155;z<=155;z+=13){
                double d=Math.hypot(x,z);
                if(d<48||d>185)continue;
                sites.add(new Site(p.x()+x,p.z()+z,(int)Math.abs(d-100)+random.nextInt(0,40)));
            }
            sites.sort(Comparator.comparingInt(Site::score).thenComparingInt(Site::x).thenComparingInt(Site::z));
            var installed=new ArrayList<Pos>();
            for(var site:sites){
                if(installed.size()>=5)break;
                if(installed.stream().anyMatch(a->Math.hypot(a.x()-site.x,a.z()-site.z)<45))continue;
                for(var span:t.airIntervals(site.x,site.z).reversed()){
                    int h=span.roof()-span.floor();
                    if(h<50)continue;
                    int count=Math.min(16,(h-15)/7);
                    boolean ok=false;
                    // At least one full tether if the span is suitable;
                    // other chains hang in the void like broken ancient works.
                    if(installed.isEmpty()&&count>=5)
                        ok=installChain(site.x,site.z,span,count,installed.size(),true);
                    if(!ok){
                        count=Math.min(count,6+installed.size()%4*2);
                        ok=installChain(site.x,site.z,span,count,installed.size(),false);
                    }
                    if(ok){installed.add(new Pos(site.x,span.roof(),site.z));break;}
                }
            }
            return installed.size();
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
