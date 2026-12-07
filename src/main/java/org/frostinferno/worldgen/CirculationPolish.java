package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Final circulation QA. A connected district root is not sufficient:
 * an approach must meet another deck or a usable natural landing.
 * Work on a transactional copy; never erase existing architecture. */
final class CirculationPolish {
    private CirculationPolish(){}
    private static final int[][] D={{1,0},{-1,0},{0,1},{0,-1}};
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::y).thenComparingInt(Pos::x).thenComparingInt(Pos::z);
    private record Tip(Pos p,int dx,int dz,int half){}
    private record Target(Pos p,int length,int turn,int score){}
    private static Pos p(Pos a,int x,int y,int z){return new Pos(a.x()+x,a.y()+y,a.z()+z);}
    private static Pos cross(Pos a,int dx,int dz,int u,int y,int v){return p(a,dx*v-dz*u,y,dz*v+dx*u);}
    private static final class Edit {
        final CityBlueprint.SurveyedCity old;final MonumentalCavern.Field terrain;
        final Map<Pos,Stone> blocks;final Set<Pos> cuts,clear,anchors,replacements,protectedFloor;
        final Set<Pos> prior;
        Edit(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain,Set<Pos> protect){
            this.old=old;this.terrain=terrain;blocks=new HashMap<>(old.geometry().blocks());
            cuts=new HashSet<>(old.rockWorks().excavations());clear=new HashSet<>(old.geometry().clearance());
            anchors=new HashSet<>(old.geometry().anchors());replacements=new HashSet<>(old.rockWorks().replacements());
            prior=Walkability.reachableCity(old,terrain);protectedFloor=new HashSet<>(protect);
            for(var d:old.districts()){var s=d.site();protectedFloor.add(new Pos(s.x(),s.y(),s.z()));}
        }
        CaveSurvey.Material at(Pos q){
            if(old.rockWorks().retainedShell().contains(q))return CaveSurvey.Material.ROCK;
            return cuts.contains(q)?CaveSurvey.Material.AIR:terrain.at(q.x(),q.y(),q.z());
        }
        boolean air(Pos q){return !blocks.containsKey(q)&&at(q)==CaveSurvey.Material.AIR;}
        boolean solid(Pos q){return blocks.containsKey(q)||at(q)!=CaveSurvey.Material.AIR;}
        boolean floor(Pos q){
            var b=blocks.get(q);
            return (b!=null?b.fullCube():at(q)==CaveSurvey.Material.ROCK)&&air(p(q,0,1,0))&&air(p(q,0,2,0));
        }
        boolean natural(Pos q){
            return !blocks.containsKey(q)&&at(q)==CaveSurvey.Material.ROCK&&
                air(p(q,0,1,0))&&air(p(q,0,2,0))&&air(p(q,0,3,0));
        }
        boolean naturalLanding(Pos q){
            if(!natural(q))return false;
            var seen=new HashSet<Pos>();var todo=new ArrayDeque<Pos>();
            seen.add(q);todo.add(q);
            while(!todo.isEmpty()&&seen.size()<18){
                var a=todo.removeFirst();
                for(var d:D)for(int y=-1;y<=1;y++){
                    var n=p(a,d[0],y,d[1]);
                    if(Math.abs(n.y()-q.y())>5||!natural(n))continue;
                    if(y!=0&&!air(p(y>0?a:n,0,3,0)))continue;
                    if(seen.add(n))todo.add(n);
                }
            }
            return seen.size()>=18;
        }
        boolean drop(Pos q){
            for(int y=0;y>=-5;y--)if(solid(p(q,0,y,0)))return false;
            return true;
        }
        boolean hasForward(Pos q,int dx,int dz){
            for(int y=-1;y<=1;y++)if(floor(p(q,dx,y,dz)))return true;
            return false;
        }
        boolean openSky(Pos q){
            for(int y=3;y<=6;y++)if(solid(p(q,0,y,0)))return false;
            return true;
        }
        // Identify a narrow, exposed deck end, not a wide terrace, roof
        // or an enclosed room. Both edges must be true drop-offs.
        List<Tip> tips(){
            var out=new ArrayList<Tip>();var seen=new HashSet<Pos>();
            for(var q:prior.stream().sorted(ORDER).toList()){
                if(!openSky(q))continue;
                for(var d:D){
                    if(hasForward(q,d[0],d[1])||!prior.contains(cross(q,d[0],d[1],0,0,-1)))continue;
                    for(int half:new int[]{2,1,0}){
                        boolean ok=true;
                        for(int u=-half;u<=half&&ok;u++){
                            var a=cross(q,d[0],d[1],u,0,0);
                            if(!prior.contains(a)||!openSky(a)||hasForward(a,d[0],d[1])||
                                !drop(cross(a,d[0],d[1],0,0,1)))ok=false;
                            for(int v=-1;v>=-3&&ok;v--)if(!prior.contains(cross(a,d[0],d[1],0,0,v)))ok=false;
                        }
                        if(!ok)continue;
                        for(int side:new int[]{-1,1})for(int v=0;v>=-2;v--)
                            if(!drop(cross(q,d[0],d[1],side*(half+1),0,v)))ok=false;
                        if(!ok)continue;
                        if(seen.add(q))out.add(new Tip(q,d[0],d[1],half));
                        break;
                    }
                }
            }
            return out;
        }
        boolean canDeck(Pos q,Map<Pos,Stone> add,Set<Pos> replace){
            if(old.rockWorks().retainedShell().contains(q)||anchors.contains(q))return false;
            var b=blocks.get(q);
            if(b!=null)return b.fullCube()&&floor(q);
            if(clear.contains(q)||cuts.contains(q))return false;
            var m=at(q);
            if(m==CaveSurvey.Material.BLOCKED)return false;
            if(m==CaveSurvey.Material.ROCK){if(!natural(q))return false;replace.add(q);}
            add.put(q,DEEPSLATE_TILES);return true;
        }
        // Build an orthogonal straight or one-turn route. The grade is
        // at most one block per two horizontal steps. Every new pier is
        // rooted and every lane has actual unobstructed headroom.
        boolean connect(Tip tip,Target target){
            Pos start=tip.p,end=target.p;int dx=tip.dx,dz=tip.dz;
            int forward=(end.x()-start.x())*dx+(end.z()-start.z())*dz;
            int lateral=(end.z()-start.z())*dx-(end.x()-start.x())*dz;
            int total=forward+Math.abs(lateral),dy=end.y()-start.y();
            if(forward<2||Math.abs(dy)*2>total||total>130)return false;
            var add=new HashMap<Pos,Stone>();var opened=new HashSet<Pos>();
            var replace=new HashSet<Pos>();var root=new HashSet<Pos>();
            var centers=new ArrayList<Pos>();
            int half=Math.max(0,Math.min(1,tip.half));
            int gradeDen=Math.max(1,total-2);
            for(int i=1;i<=total;i++){
                int f=Math.min(forward,i),u=i<=forward?0:Integer.signum(lateral)*(i-forward);
                int y=(int)Math.round(dy*Math.min(gradeDen,Math.max(0,i-1))/(double)gradeDen);
                var center=cross(start,dx,dz,u,y,f);centers.add(center);
                int ax=i<=forward?dx:-dz*Integer.signum(lateral),az=i<=forward?dz:dx*Integer.signum(lateral);
                for(int w=-half;w<=half;w++){
                    var q=cross(center,ax,az,w,0,0);
                    if(!canDeck(q,add,replace))return false;
                    for(int h=1;h<=3;h++){
                        var a=p(q,0,h,0);
                        if(!air(a)||add.containsKey(a))return false;
                        opened.add(a);
                    }
                }
                // Fill the inside corner, never leave a diagonal-only join.
                if(i==forward&&lateral!=0)for(int a=-half;a<=half;a++)for(int b=-half;b<=half;b++){
                    var q=p(center,a,0,b);
                    if(!canDeck(q,add,replace))return false;
                    for(int h=1;h<=3;h++){var n=p(q,0,h,0);if(!air(n))return false;opened.add(n);}
                }
            }
            if(!Collections.disjoint(add.keySet(),opened))return false;
            for(int i=0;i<centers.size();i+=8){
                var center=centers.get(i);boolean rooted=false;
                for(int y=1;y<=80;y++){
                    var q=p(center,0,-y,0);
                    if(opened.contains(q)||clear.contains(q)||cuts.contains(q))break;
                    if(blocks.containsKey(q)||add.containsKey(q)){rooted=true;break;}
                    if(at(q)==CaveSurvey.Material.ROCK){root.add(q);rooted=true;break;}
                    if(at(q)!=CaveSurvey.Material.AIR)break;
                    add.put(q,y<=3?DEEPSLATE_BRICKS:COBBLED_DEEPSLATE);
                }
                if(!rooted)return false;
            }
            if(!Collections.disjoint(add.keySet(),opened))return false;
            // All new route centers must actually be reachable. Use a
            // local graph first, followed by a whole-city invariant.
            var test=new HashMap<>(add);test.put(start,blocks.get(start));
            for(var q:centers)if(blocks.containsKey(q))test.put(q,blocks.get(q));
            CaveSurvey.Terrain field=(x,y,z)->at(new Pos(x,y,z));
            var reached=Walkability.reachable(test,field,start);
            if(!reached.containsAll(centers))return false;
            blocks.putAll(add);clear.addAll(opened);replacements.addAll(replace);anchors.addAll(root);
            clear.removeAll(cuts);clear.removeAll(blocks.keySet());anchors.removeAll(blocks.keySet());
            return true;
        }
        List<Target> targets(Tip tip,boolean entrance){
            var result=new ArrayList<Target>();
            int max=entrance?100:18;
            for(int v=entrance?5:3;v<=max;v++)for(int u=entrance?-24:0;u<=(entrance?24:0);u+=entrance?4:1){
                var horizontal=cross(tip.p,tip.dx,tip.dz,u,0,v);
                int length=v+Math.abs(u);
                for(int y=-Math.min(60,length/2);y<=Math.min(12,length/2);y++){
                    var q=p(horizontal,0,y,0);
                    if(prior.contains(q)&&v>=3||naturalLanding(q))
                        result.add(new Target(q,length,u,length+Math.abs(y)*2+Math.abs(u)*2+(prior.contains(q)?0:5)));
                }
            }
            result.sort(Comparator.comparingInt(Target::score).thenComparing(Target::p,ORDER));
            return result;
        }
        boolean tryConnect(Tip tip,boolean entrance){
            int tried=0;
            for(var target:targets(tip,entrance)){
                if(tried++>=120)break;
                if(connect(tip,target)){
                    System.out.println("CIRCULATION_LINK "+tip.p+" -> "+target.p+" length="+target.length+" entrance="+entrance);
                    return true;
                }
            }
            return false;
        }
        // Only cap a truly exposed dead end when no safe destination
        // exists. Preserve all district entrances and named landings.
        boolean cap(Tip tip,Set<Pos> changed){
            var add=new ArrayList<Pos>();
            for(int u=-tip.half;u<=tip.half;u++){
                var q=cross(tip.p,tip.dx,tip.dz,u,0,0);
                if(protectedFloor.contains(q)||!prior.contains(q)||!air(p(q,0,1,0))||
                    !air(p(q,0,2,0)))return false;
                add.add(q);
            }
            for(var q:add){
                var rail=p(q,0,1,0);blocks.put(rail,DEEPSLATE_BRICK_WALL);
                clear.remove(rail);changed.add(q);
            }
            return true;
        }
        CityBlueprint.SurveyedCity snapshot(){
            return new CityBlueprint.SurveyedCity(old.districts(),old.routes(),
                new CityBlueprint.Piece(blocks,clear,anchors),
                new CityBlueprint.RockWorks(cuts,replacements,old.rockWorks().retainedShell()));
        }
    }
    // Recover genuine sealed rooms, not every ornamental roof or
    // isolated stair tread counted by the broad quality heuristic.
    static boolean roofed(Edit e,Pos q){
        for(int h=4;h<=18;h++)if(e.blocks.containsKey(p(q,0,h,0)))return true;
        return false;
    }
    static boolean doorway(Edit e,Pos a,Pos b,int dx,int dz,Set<Pos> removed){
        // A three-cell wall segment separates two actual floors.
        // Leave the full lintel and both jambs intact; no rock excavation.
        Pos wall=p(a,dx,0,dz);
        if(!e.blocks.containsKey(wall)||!e.blocks.get(wall).fullCube())return false;
        for(int h=1;h<=3;h++){
            Pos q=p(wall,0,h,0);
            Stone m=e.blocks.get(q);
            if(m==null||!m.fullCube()||e.at(q)!=CaveSurvey.Material.AIR||
                e.anchors.contains(q)||e.replacements.contains(q)||
                e.old.rockWorks().retainedShell().contains(q))return false;
            for(int side:new int[]{-1,1})
                if(!e.blocks.containsKey(p(q,-dz*side,0,dx*side)))return false;
        }
        if(!e.blocks.containsKey(p(wall,0,4,0)))return false;
        if(!e.air(p(a,0,3,0))||!e.air(p(b,0,3,0)))return false;
        for(int h=1;h<=3;h++)removed.add(p(wall,0,h,0));
        return true;
    }
    static CityBlueprint.SurveyedCity recoverRooms(CityBlueprint.SurveyedCity city,MonumentalCavern.Field terrain){
        var e=new Edit(city,terrain,Set.of());
        var candidates=new HashSet<Pos>();
        for(var q:e.blocks.keySet())if(!e.prior.contains(q)&&e.floor(q)&&roofed(e,q)&&
            e.blocks.get(q).fullCube())candidates.add(q);
        var visited=new HashSet<Pos>();var openings=new LinkedHashSet<Pos>();var targets=new HashSet<Pos>();
        int components=0;
        for(var seed:candidates.stream().sorted(ORDER).toList()){
            if(!visited.add(seed))continue;
            var component=new ArrayList<Pos>();var queue=new ArrayDeque<Pos>();queue.add(seed);
            while(!queue.isEmpty()){
                var q=queue.removeFirst();component.add(q);
                for(var d:D){
                    var n=p(q,d[0],0,d[1]);
                    if(candidates.contains(n)&&visited.add(n))queue.add(n);
                }
            }
            if(component.size()<12||openings.size()>=72)continue;
            // A proper floor area needs width and length, not an
            // inaccessible decorative ledge or top of a cupboard.
            int minX=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,minZ=Integer.MAX_VALUE,maxZ=Integer.MIN_VALUE;
            for(var q:component){minX=Math.min(minX,q.x());maxX=Math.max(maxX,q.x());
                minZ=Math.min(minZ,q.z());maxZ=Math.max(maxZ,q.z());}
            if(maxX-minX<3||maxZ-minZ<3)continue;
            boolean found=false;
            for(var b:component){
                if(found)break;
                for(var d:D){
                    Pos a=p(b,d[0]*2,0,d[1]*2);
                    if(!e.prior.contains(a)||!roofed(e,a))continue;
                    // Need a landing on both sides, not a single tread.
                    if(!e.prior.contains(p(a,-d[1],0,d[0]))||
                       !candidates.contains(p(b,-d[1],0,d[0])))continue;
                    var cut=new LinkedHashSet<Pos>();
                    if(!doorway(e,a,b,-d[0],-d[1],cut)||!Collections.disjoint(openings,cut))continue;
                    openings.addAll(cut);targets.add(b);components++;found=true;break;
                }
            }
        }
        if(openings.isEmpty()){System.out.println("V26_ROOM_RECOVERY doors=0 gained=0");return city;}
        for(var q:openings){e.blocks.remove(q);e.clear.add(q);}
        var result=e.snapshot();var reached=Walkability.reachableCity(result,terrain);
        if(!reached.containsAll(e.prior)||!reached.containsAll(targets)||!Walkability.audit(result,terrain).complete()){
            System.out.println("V26_ROOM_RECOVERY_ROLLBACK candidates="+components);return city;
        }
        System.out.println("V26_ROOM_RECOVERY doors="+components+" gained="+(reached.size()-e.prior.size()));
        return result;
    }
    /** Report additional defect candidates after decoration. Do not treat
     * an ornamental roof, intentional window, or balcony as a proven bug. */
    static CityBlueprint.SurveyedCity finalAudit(CityBlueprint.SurveyedCity city,MonumentalCavern.Field terrain){
        city=recoverRooms(city,terrain);
        var e=new Edit(city,terrain,Set.of());
        var floating=new ArrayList<Pos>();var looseFixtures=new ArrayList<Pos>();
        var slit=new HashSet<Pos>();var inaccessible=new HashSet<Pos>();
        int[][] faces={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        for(var q:e.blocks.keySet()){
            var m=e.blocks.get(q);
            boolean supported=false;
            for(var d:faces)if(e.solid(p(q,d[0],d[1],d[2]))){supported=true;break;}
            if(!supported&&!e.replacements.contains(q)&&!e.anchors.contains(q))floating.add(q);
            if(m==LANTERN||m==SOUL_LANTERN||m==ANVIL||m==CAULDRON){
                if(!e.solid(p(q,0,-1,0))&&
                    ((m!=LANTERN&&m!=SOUL_LANTERN)||!e.solid(p(q,0,1,0))))looseFixtures.add(q);
            }
            if(!m.fullCube()||e.prior.contains(q)||!e.floor(q))continue;
            // Only flag roofed floors with at least one nearby inaccessible
            // floor; avoid reporting every decorative exposed roof tile.
            boolean ceiling=false;
            for(int y=4;y<=10;y++)if(e.solid(p(q,0,y,0))){ceiling=true;break;}
            if(ceiling)inaccessible.add(q);
        }
        // Thin, exposed slots between neighboring accessible decks.
        for(var q:e.prior)for(var d:new int[][]{{1,0},{0,1}})for(int w=1;w<=2;w++){
            if(!e.prior.contains(p(q,d[0]*(w+1),0,d[1]*(w+1))))continue;
            for(int i=1;i<=w;i++){
                var a=p(q,d[0]*i,0,d[1]*i);
                if(e.drop(a)&&e.air(p(a,0,1,0))&&e.air(p(a,0,2,0)))slit.add(a);
            }
        }
        // Only remove truly detached, non-walkable decorative blocks.
        // Never remove full structural cubes, rock replacements, or
        // unsupported-looking geometry that is attached to a building.
        int removed=0,isolatedRemoved=0;
        // A truly solitary voxel in air cannot support any adjacent
        // masonry. Remove only non-geological isolated blocks that
        // are not themselves a reachable walking cell or an anchor.
        for(var q:floating){
            if(e.prior.contains(q)||e.protectedFloor.contains(q)||e.replacements.contains(q)||
                e.anchors.contains(q)||e.at(q)!=CaveSurvey.Material.AIR)continue;
            e.blocks.remove(q);e.clear.add(q);isolatedRemoved++;
        }
        var loose=new TreeSet<Pos>(ORDER);loose.addAll(floating);loose.addAll(looseFixtures);
        for(var q:loose){
            var m=e.blocks.get(q);
            if(m==null||m.fullCube()||e.replacements.contains(q)||e.anchors.contains(q))continue;
            if(m!=LANTERN&&m!=SOUL_LANTERN&&m!=ANVIL&&m!=CAULDRON)continue;
            if(e.blocks.containsKey(p(q,0,1,0)))continue;
            e.blocks.remove(q);removed++;
        }
        var result=e.snapshot();
        if(!Walkability.reachableCity(result,terrain).containsAll(e.prior)||
            !Walkability.audit(result,terrain).complete())return city;
        var unresolvedTips=e.tips();
        System.out.println("CITY_QUALITY_AUDIT openTips="+unresolvedTips.size()+
            " exposedSlotCells="+slit.size()+" detachedBlocks="+floating.size()+
            " looseFixtures="+looseFixtures.size()+" removedFixtures="+removed+
            " inaccessibleRoofedFloorCells="+inaccessible.size());
        for(var tip:unresolvedTips.stream().limit(20).toList())System.out.println("CITY_QUALITY_TIP "+tip);
        System.out.println("CITY_QUALITY_SLOT_EXAMPLES "+slit.stream().sorted(ORDER).limit(12).toList());
        System.out.println("CITY_QUALITY_DETACHED_EXAMPLES "+floating.stream().sorted(ORDER).limit(12).toList());
        System.out.println("CITY_QUALITY_INACCESSIBLE_EXAMPLES "+inaccessible.stream().sorted(ORDER).limit(12).toList());
        return result;
    }
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity old,MonumentalCavern.Field terrain,boolean reference){
        var protect=new HashSet<Pos>();
        if(reference){
            var s=old.districts().getFirst().site();
            protect.addAll(ReferenceAcropolis.generate(s.x(),s.y(),s.z()-30,terrain.profile().seed()).landings());
        }
        var e=new Edit(old,terrain,protect);
        int linked=0,capped=0,unresolved=0;
        if(reference){
            var s=old.districts().getFirst().site();
            // The authored ceremonial road ends at local z=34. Follow
            // actual terrain rather than extending a fixed floating stub.
            var end=new Pos(s.x(),s.y(),s.z()+4);
            if(e.prior.contains(end)&&!e.hasForward(end,0,1)){
                if(e.tryConnect(new Tip(end,0,1,4),true))linked++;
                else {unresolved++;System.out.println("CIRCULATION_ENTRANCE_UNRESOLVED "+end);}
            }
        }
        var afterEntrance=e.snapshot();
        if(!Walkability.reachableCity(afterEntrance,terrain).containsAll(e.prior)){
            System.out.println("CIRCULATION_ENTRANCE_ROLLBACK");
            afterEntrance=old;linked=0;unresolved++;
        }
        e=new Edit(afterEntrance,terrain,protect);
        var tips=e.tips();var changed=new HashSet<Pos>();
        // Bound the finishing budget, log every unprocessed candidate.
        int processed=0;
        for(var tip:tips){
            if(processed++>=48){unresolved++;continue;}
            if(e.hasForward(tip.p,tip.dx,tip.dz))continue;
            if(e.tryConnect(tip,false))linked++;
            else if(e.cap(tip,changed))capped++;
            else unresolved++;
        }
        var result=e.snapshot();var reached=Walkability.reachableCity(result,terrain);
        var required=new HashSet<>(e.prior);required.removeAll(changed);
        if(!reached.containsAll(required)||!reached.containsAll(e.protectedFloor)||!Walkability.audit(result,terrain).complete()){
            System.out.println("CIRCULATION_POLISH_ROLLBACK candidates="+tips.size()+" attemptedLinks="+linked+" attemptedCaps="+capped);
            return afterEntrance;
        }
        System.out.println("CIRCULATION_POLISH_PASS candidates="+tips.size()+" linked="+linked+" capped="+capped+" unresolved="+unresolved);
        return result;
    }
}
