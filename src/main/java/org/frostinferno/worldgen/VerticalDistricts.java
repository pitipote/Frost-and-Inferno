package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Adds vertically layered quarters before excavated galleries, protecting
 * all existing public walking space. Candidates are ranked by actual
 * nearby terrain and deterministic seed, not fixed world coordinates. */
public final class VerticalDistricts {
    private VerticalDistricts(){}
    private record Candidate(Pos root,int dx,int dz,int relief,long rank){}
    private static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);
    }
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,MonumentalCavern.Field terrain,long seed,int limit){
        if(limit<0||limit>16)throw new IllegalArgumentException("Invalid vertical district limit");
        if(limit==0)return base;
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var ds=new ArrayList<>(base.districts());var rs=new ArrayList<>(base.routes());
        var palace=ds.getFirst().site();var root=new Pos(palace.x(),palace.y(),palace.z());
        var reached=Walkability.reachableCity(base,terrain);
        var walking=new HashSet<Pos>();for(var p:reached)for(int y=1;y<=3;y++)walking.add(new Pos(p.x(),p.y()+y,p.z()));
        List<Candidate> candidates=new ArrayList<>();
        for(var p:reached){
            if(GrandCauseway.reservedApproach(base,p))continue;
            if(Math.floorMod(p.x()+p.z(),7)!=0||
               Math.hypot(p.x()-palace.x(),p.z()-palace.z())<palace.radius()+24)continue;
            int local=terrain.floor(p.x(),p.z());
            if(local==Integer.MAX_VALUE||Math.abs((long)local-p.y())>5)continue;
            for(var d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                if(blocks.containsKey(new Pos(p.x()+d[0],p.y(),p.z()+d[1])))continue;
                int low=Integer.MAX_VALUE,high=Integer.MIN_VALUE;boolean valid=true;
                for(int v:new int[]{8,20,34,44})for(int u:new int[]{-8,0,8}){
                    int f=terrain.floor(p.x()+d[0]*v-d[1]*u,p.z()+d[1]*v+d[0]*u);
                    if(f==Integer.MAX_VALUE||f>p.y()+2||f<p.y()-35){valid=false;break;}
                    low=Math.min(low,f);high=Math.max(high,f);
                }
                if(!valid)continue;
                long h=hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L^d[0]*31L^d[1]*73L);
                candidates.add(new Candidate(p,d[0],d[1],high-low,h));
            }
        }
        candidates.sort(Comparator.comparingInt(Candidate::relief).reversed().thenComparingLong(Candidate::rank)
            .thenComparingInt(c->c.root.x()).thenComparingInt(c->c.root.y()).thenComparingInt(c->c.root.z())
            .thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz));
        int added=0,tried=0;
        outer:for(var c:candidates){
            if(added>=limit||tried++>=240)break;
            // Keep substantial terraces separated rather than filling the
            // entire abyss. Try a smaller fit only when the larger one fails.
            for(var size:new int[][]{{18,16,30},{14,13,26},{10,11,22}}){
                var spec=new VerticalTerrace.Spec(c.root,c.dx,c.dz,size[0],size[1],size[2],c.rank);
                var fit=VerticalTerrace.fit(spec,terrain,blocks,clear,walking);
                if(fit.isEmpty())continue;
                var m=fit.get();var g=m.geometry();var p=m.plaza();
                int id=ds.size();
                var nearest=ds.stream().min(Comparator.comparingDouble(d->{
                    var s=d.site();return Math.hypot(s.x()-c.root.x(),s.z()-c.root.z())+Math.abs(s.y()-c.root.y());
                })).orElseThrow();
                ds.add(new CityPlanner.District(new CityPlanner.Site(id,p.x(),p.y(),p.z(),size[1],24,1,false),CityPlanner.Kind.RESIDENCES));
                rs.add(new CityPlanner.Route(nearest.site().id(),id,size[0]+6));
                blocks.putAll(g.blocks());clear.addAll(g.clearance());anchors.addAll(g.anchors());added++;
                continue outer;
            }
        }
        var result=new CityBlueprint.SurveyedCity(ds,rs,new CityBlueprint.Piece(blocks,clear,anchors),base.rockWorks());
        if(!Walkability.audit(result,terrain).complete())return base;
        System.out.println("FROST_VERTICAL_DISTRICTS added="+added+" attempts="+Math.min(tried,240));
        return result;
    }
}
