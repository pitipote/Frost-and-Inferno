package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Grow the royal precinct on verified dry terraces beside the main keep.
 * Reject entire extensions that intersect earlier masonry, reserved air, or
 * unsupported terrain. Never shrink or replace the accepted core plan.
 */
public final class RoyalPrecinct {
    private RoyalPrecinct(){}
    private record Option(Pos street,int dx,int dz,int gap,int width,int depth,int height,int style,long rank){}
    private record Wing(Map<Pos,StoneArchitecture.Stone> blocks,Set<Pos> clearance,Set<Pos> anchors,Pos center){}
    private static long hash(long n) {
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private static Pos local(Option o,int u,int y,int v) {
        return new Pos(o.street.x()+o.dx*v-o.dz*u,o.street.y()+y,o.street.z()+o.dz*v+o.dx*u);
    }
    private static boolean air(CaveSurvey.Terrain t,Pos p){return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.AIR;}
    private static Optional<Wing> fit(Option o,CaveSurvey.Terrain t,CityBlueprint.Piece base) {
        Map<Pos,StoneArchitecture.Stone> b=new HashMap<>();
        Set<Pos> clear=new HashSet<>(),anchors=new HashSet<>();
        int first=o.gap,last=first+o.depth;
        for(int v=1;v<first;v++)for(int u=-1;u<=1;u++) {
            Pos p=local(o,u,0,v);
            if(!base.blocks().containsKey(p))b.put(p,STONE_BRICKS);
            for(int y=1;y<=4;y++)clear.add(local(o,u,y,v));
        }
        for(int u=-o.width;u<=o.width;u++)for(int v=first;v<=last;v++) {
            b.put(local(o,u,0,v),(u==0||v==first)?POLISHED_DEEPSLATE:DEEPSLATE_TILES);
            for(int y=1;y<o.height;y++) {
                boolean edge=Math.abs(u)==o.width||v==first||v==last;
                boolean door=v==first&&Math.abs(u)<=1&&y<=4;
                boolean window=edge&&y>=3&&y<=o.height-3&&
                    (Math.abs(u)==o.width?v%4==2:Math.abs(u)%3==1);
                boolean column=(Math.abs(u)==o.width&&(v-first)%4==0)
                    ||(v==first||v==last)&&Math.abs(u)==o.width;
                if(edge&&!door&&(!window||column))
                    b.put(local(o,u,y,v),column?POLISHED_DEEPSLATE:y==o.height-2?STONE_BRICKS:DEEPSLATE_BRICKS);
                else clear.add(local(o,u,y,v));
            }
            b.put(local(o,u,o.height,v),STONE_BRICKS);
            // Seeded wing forms: pointed roof, stepped keep, or open battlements.
            if(o.style==0) {
                for(int y=1;y<=o.width-Math.abs(u);y++)
                    b.put(local(o,u,o.height+y,v),DEEPSLATE_TILES);
            } else if(o.style==1) {
                if(Math.abs(u)<=o.width-1&&v>first&&v<last)
                    b.put(local(o,u,o.height+1,v),DEEPSLATE_TILES);
                if(Math.abs(u)<=o.width-2&&v>first+1&&v<last-1)
                    b.put(local(o,u,o.height+2,v),POLISHED_DEEPSLATE);
            } else if((Math.abs(u)==o.width||v==first||v==last)&&((u+v)&1)==0)
                b.put(local(o,u,o.height+1,v),CHISELED_STONE_BRICKS);
        }
        for(var p:List.copyOf(b.keySet())) {
            if(base.blocks().containsKey(p)||base.clearance().contains(p)||!air(t,p))return Optional.empty();
            if(p.y()!=o.street.y())continue;
            boolean found=false;
            for(int d=1;d<=12;d++) {
                var q=new Pos(p.x(),p.y()-d,p.z());
                if(t.at(q.x(),q.y(),q.z())==CaveSurvey.Material.ROCK){anchors.add(q);found=true;break;}
                if(!air(t,q)||base.blocks().containsKey(q)||base.clearance().contains(q))return Optional.empty();
                b.put(q,POLISHED_DEEPSLATE);
            }
            if(!found)return Optional.empty();
        }
        clear.removeAll(b.keySet());
        for(var p:clear)if(!air(t,p)||base.blocks().containsKey(p))return Optional.empty();
        return Optional.of(new Wing(b,clear,anchors,local(o,0,0,first+1)));
    }
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,long seed,int limit) {
        if(limit<0||limit>4)throw new IllegalArgumentException("Invalid royal wing limit");
        if(limit==0)return base;
        var royal=base.districts().getFirst().site();
        var root=new Pos(royal.x(),royal.y(),royal.z());
        var floors=Walkability.reachable(base.geometry().blocks(),terrain,root);
        List<Option> options=new ArrayList<>();
        for(var p:floors) {
            double dist=Math.hypot((double)p.x()-royal.x(),(double)p.z()-royal.z());
            if(dist<4||dist>royal.radius()+8||Math.abs(p.y()-royal.y())>2)continue;
            for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
                if(base.geometry().blocks().containsKey(new Pos(p.x()+d[0],p.y(),p.z()+d[1])))continue;
                long h=hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L^d[0]*31L^d[1]*73L);
                for(int w:new int[]{5,4,3}) {
                    int depth=w+2,height=Math.min(12,2*w+2);
                    if(height+5>royal.clearance())continue;
                    options.add(new Option(p,d[0],d[1],2,w,depth,height,(int)Math.floorMod(h,3),h));
                }
            }
        }
        options.sort(Comparator.comparingInt(Option::width).reversed().thenComparingLong(Option::rank)
            .thenComparingInt(o->o.street.x()).thenComparingInt(o->o.street.z())
            .thenComparingInt(o->o.street.y()).thenComparingInt(Option::dx).thenComparingInt(Option::dz));
        var current=base;
        int nextId=base.districts().stream().mapToInt(d->d.site().id()).max().orElse(0)+1;
        int added=0,tried=0;
        for(var o:options) {
            if(added>=limit||tried++>=2400)break;
            var found=fit(o,terrain,current.geometry());
            if(found.isEmpty())continue;
            var w=found.get();
            var b=new HashMap<>(current.geometry().blocks());b.putAll(w.blocks());
            var c=new HashSet<>(current.geometry().clearance());c.addAll(w.clearance());
            var a=new HashSet<>(current.geometry().anchors());a.addAll(w.anchors());
            var ds=new ArrayList<>(current.districts());
            var rs=new ArrayList<>(current.routes());
            var p=w.center();
            var s=new CityPlanner.Site(nextId,p.x(),p.y(),p.z(),7,Math.max(12,o.height+4),1,false);
            ds.add(new CityPlanner.District(s,CityPlanner.Kind.HALL));
            rs.add(new CityPlanner.Route(royal.id(),s.id(),Math.max(1,o.gap)));
            var trial=new CityBlueprint.SurveyedCity(ds,rs,new CityBlueprint.Piece(b,c,a),current.rockWorks());
            if(!Walkability.audit(trial,terrain).complete())continue;
            current=trial;nextId++;added++;
        }
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_ROYAL_WINGS added={} attempts={} extraBlocks={}",
                added,Math.min(tried,2400),current.geometry().blocks().size()-base.geometry().blocks().size());
        return current;
    }
}
