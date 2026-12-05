package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Add small civic and residential modules beside genuinely reachable streets.
 * Every candidate is fitted to the measured cave, including its access path,
 * foundation, interior and surrounding rock. No existing masonry is removed.
 */
public final class UrbanInfill {
    private UrbanInfill() {}
    private record Candidate(Pos street,int dx,int dz,int gap,int width,int depth,int height,
                             boolean cliff,int variant,long rank) {}
    private static Pos local(Candidate c,int u,int y,int v) {
        return new Pos(c.street.x()+c.dx*v-c.dz*u,c.street.y()+y,c.street.z()+c.dz*v+c.dx*u);
    }
    private static long hash(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private static boolean air(CaveSurvey.Terrain t,Pos p) {
        return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.AIR;
    }
    private static boolean rock(CaveSurvey.Terrain t,Pos p) {
        return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.ROCK;
    }
    private record Module(Map<Pos,StoneArchitecture.Stone> blocks,Set<Pos> clear,Set<Pos> anchors,Pos center) {}
    private static Optional<Module> module(Candidate c,CaveSurvey.Terrain t,
            Map<Pos,StoneArchitecture.Stone> existing,Set<Pos> reserved) {
        Map<Pos,StoneArchitecture.Stone> blocks=new HashMap<>();
        Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>();
        int first=c.gap,last=first+c.depth;
        for(int v=1;v<first;v++) {
            for(int u=-1;u<=1;u++) {
                Pos p=local(c,u,0,v);
                if(!existing.containsKey(p))blocks.put(p,STONE_BRICKS);
                for(int h=1;h<=3;h++)clear.add(local(c,u,h,v));
            }
        }
        // Floor, articulated facade, side walls, and upper stone roof.
        // Open arcades have wider entrances and a raised central roof.
        for(int v=first;v<=last;v++)for(int u=-c.width;u<=c.width;u++) {
            blocks.put(local(c,u,0,v),v==first?STONE_BRICKS:DEEPSLATE_TILES);
            for(int y=1;y<=c.height;y++) {
                boolean edge=Math.abs(u)==c.width||v==first||v==last;
                boolean front=v==first;
                boolean entry=front&&Math.abs(u)<=1&&y<=3;
                boolean arch=c.variant==1&&front&&Math.abs(u)<c.width&&y<=2;
                boolean window=!front&&v!=last&&Math.abs(u)==c.width&&v%3==0&&y>=2&&y<=3;
                if(y==c.height)blocks.put(local(c,u,y,v),DEEPSLATE_TILES);
                else if(edge&&!entry&&!arch&&!window)
                    blocks.put(local(c,u,y,v),y==c.height-1||Math.abs(u)==c.width&&v==first
                        ?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                else clear.add(local(c,u,y,v));
            }
        }
        // Three distinct silhouettes, all built out of actual stone blocks.
        for(int v=first;v<=last;v++)for(int u=-c.width;u<=c.width;u++) {
            if(c.variant==0) {
                int rise=Math.max(0,c.width-Math.abs(u));
                for(int y=1;y<=rise;y++)blocks.put(local(c,u,c.height+y,v),DEEPSLATE_TILES);
            } else if(c.variant==1) {
                if(Math.abs(u)==c.width&&(v-first)%2==0||v==last&&u%2==0)
                    blocks.put(local(c,u,c.height+1,v),CHISELED_STONE_BRICKS);
            } else if(Math.abs(u)<=1&&v>=first+1&&v<=last-1) {
                blocks.put(local(c,u,c.height+1,v),POLISHED_DEEPSLATE);
                if(u==0)blocks.put(local(c,u,c.height+2,v),DEEPSLATE_TILES);
            }
        }
        // A three-dimensional rock-facing recess, not an excavation.
        // Only classify it as cliff-side if a measured stone wall is adjacent.
        if(c.cliff) {
            for(int u:new int[]{-c.width,c.width}) {
                blocks.put(local(c,u,c.height+1,last),CHISELED_STONE_BRICKS);
            }
        }
        for(var p:List.copyOf(blocks.keySet())) {
            if(existing.containsKey(p)||reserved.contains(p)||!air(t,p))return Optional.empty();
            if(p.y()!=c.street.y())continue;
            boolean found=false;
            for(int d=1;d<=8;d++) {
                Pos q=new Pos(p.x(),p.y()-d,p.z());
                if(rock(t,q)){anchors.add(q);found=true;break;}
                if(existing.containsKey(q)||reserved.contains(q)||!air(t,q))return Optional.empty();
                blocks.put(q,POLISHED_DEEPSLATE);
            }
            if(!found)return Optional.empty();
        }
        clear.removeAll(blocks.keySet());
        for(var p:clear)if(existing.containsKey(p)||!air(t,p))return Optional.empty();
        return Optional.of(new Module(blocks,clear,anchors,local(c,0,0,first+1)));
    }
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,
                                                    long seed,int limit) {
        if(limit<0||limit>12)throw new IllegalArgumentException("Invalid infill limit");
        if(limit==0)return base;
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var districts=new ArrayList<>(base.districts());
        var routes=new ArrayList<>(base.routes());
        var royal=districts.getFirst().site();
        Pos root=new Pos(royal.x(),royal.y(),royal.z());
        var accessible=Walkability.reachable(blocks,terrain,root);
        List<Candidate> options=new ArrayList<>();
        for(var p:accessible) {
            // Keep the royal mass dominant and avoid decorating roofs.
            if(Math.hypot(p.x()-royal.x(),p.z()-royal.z())<royal.radius()+5)continue;
            if(base.districts().stream().noneMatch(d->Math.abs(p.y()-d.site().y())<=2))continue;
            for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                if(blocks.containsKey(new Pos(p.x()+dir[0],p.y(),p.z()+dir[1])))continue;
                long h=hash(seed^((long)p.x()*73428767)^((long)p.z()*912931)^((long)p.y()*131071)^dir[0]*31L^dir[1]*73L);
                if((h&3)!=0)continue;
                int width=(h&4)==0?2:3,depth=4+(int)((h>>>4)&1),height=4+(int)((h>>>5)&1);
                int gap=2+(int)((h>>>6)&1);
                int variant=(int)Math.floorMod(h>>>8,3);
                Candidate trial=new Candidate(p,dir[0],dir[1],gap,width,depth,height,false,variant,h);
                int support=0;
                for(int u=-width;u<=width;u++)for(int y=1;y<=3;y++)
                    if(rock(terrain,local(trial,u,y,gap+depth+1)))support++;
                boolean cliff=support>=(width*2+1)*2;
                options.add(new Candidate(p,dir[0],dir[1],gap,width,depth,height,cliff,variant,h));
            }
        }
        options.sort(Comparator.comparing(Candidate::cliff).reversed().thenComparingLong(Candidate::rank)
            .thenComparingInt(c->c.street.x()).thenComparingInt(c->c.street.y()).thenComparingInt(c->c.street.z())
            .thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz));
        int nextId=districts.stream().mapToInt(d->d.site().id()).max().orElse(0)+1;
        int added=0,tried=0;
        for(var c:options) {
            if(added>=limit||tried++>=1800)break;
            var found=module(c,terrain,blocks,clear);
            if(found.isEmpty())continue;
            var m=found.get();
            Map<Pos,StoneArchitecture.Stone> combined=new HashMap<>(blocks);combined.putAll(m.blocks());
            if(!Walkability.connects(combined,terrain,root,m.center()))continue;
            var nearest=districts.stream().min(Comparator.comparingDouble(d->{
                var s=d.site();return Math.hypot(s.x()-c.street.x(),s.z()-c.street.z())+Math.abs(s.y()-c.street.y());
            })).orElseThrow();
            var center=m.center();
            var site=new CityPlanner.Site(nextId++,center.x(),center.y(),center.z(),7,12,1,c.cliff);
            var kind=c.cliff?CityPlanner.Kind.CLIFF_HOMES:c.variant==1?CityPlanner.Kind.HALL:CityPlanner.Kind.RESIDENCES;
            var trialDistricts=new ArrayList<>(districts);
            trialDistricts.add(new CityPlanner.District(site,kind));
            var trialRoutes=new ArrayList<>(routes);
            trialRoutes.add(new CityPlanner.Route(nearest.site().id(),site.id(),Math.max(1,c.gap)));
            var trial=new CityBlueprint.SurveyedCity(trialDistricts,trialRoutes,new CityBlueprint.Piece(combined,Set.of(),Set.of()));
            if(!Walkability.audit(trial,terrain).complete())continue;
            blocks.putAll(m.blocks());clear.addAll(m.clear());anchors.addAll(m.anchors());
            districts=trialDistricts;routes=trialRoutes;added++;
        }
        clear.removeAll(blocks.keySet());
        return new CityBlueprint.SurveyedCity(districts,routes,new CityBlueprint.Piece(blocks,clear,anchors));
    }
}
