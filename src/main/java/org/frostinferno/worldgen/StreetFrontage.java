package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Continuous street-facing fabric, added to the already walkable city.
 * Ground-floor arcades and upper townhouses occupy only verified air, with
 * bounded stone foundations. Local checks avoid copying a metropolis for
 * every proposed building; one final global audit protects connectivity. */
public final class StreetFrontage {
    private StreetFrontage(){}
    private record Candidate(Pos street,int dx,int dz,int half,int depth,int height,int style,long rank){}
    private record Module(CityBlueprint.Piece geometry,Pos center){}
    private static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);
    }
    private static Pos at(Candidate c,int u,int y,int v){
        return new Pos(c.street.x()+c.dx*v-c.dz*u,c.street.y()+y,c.street.z()+c.dz*v+c.dx*u);
    }
    private static boolean air(CaveSurvey.Terrain t,Pos p){return t.at(p.x(),p.y(),p.z())==CaveSurvey.Material.AIR;}
    private static Optional<Module> fit(Candidate c,CaveSurvey.Terrain t,Map<Pos,Stone> existing,Set<Pos> reserved,Set<Pos> protectedWalking){
        var b=new HashMap<Pos,Stone>();var clear=new HashSet<Pos>();var anchors=new HashSet<Pos>();
        int front=3,back=front+c.depth,half=c.half,top=c.height;
        for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++){
            b.put(at(c,u,0,v),DEEPSLATE_TILES);
            for(int y=1;y<=top;y++){
                boolean edge=Math.abs(u)==half||v==front||v==back;
                boolean portal=v==front&&Math.abs(u)<=2&&y<=4;
                boolean window=edge&&Math.floorMod(v==front||v==back?u:v,5)==2&&y%7>=2&&y%7<=4;
                if(y==7||y==top)b.put(at(c,u,y,v),DEEPSLATE_TILES);
                else if(edge&&!portal&&!window)b.put(at(c,u,y,v),y%7==1||y%7==6?STONE_BRICKS:
                    Math.abs(u)==half||Math.floorMod(u,5)==0?POLISHED_DEEPSLATE:DEEPSLATE_BRICKS);
                else clear.add(at(c,u,y,v));
            }
        }
        // Ground arcade and supported upper street-facing balcony.
        for(int u=-half;u<=half;u++){
            b.put(at(c,u,0,front-1),STONE_BRICKS);
            b.put(at(c,u,7,front-1),STONE_BRICKS);
            for(int y=1;y<7;y++)clear.add(at(c,u,y,front-1));
            if(Math.abs(u)==half||Math.floorMod(u,5)==0&&Math.abs(u)>2)
                for(int y=1;y<7;y++)b.put(at(c,u,y,front-1),POLISHED_DEEPSLATE);
        }
        for(int v=front;v<=back;v++)for(int u=-half;u<=half;u++){
            int roof=c.style==0?half-Math.abs(u):c.style==1?Math.min(3,Math.min(half-Math.abs(u),Math.min(v-front,back-v))):0;
            if(roof>0)b.put(at(c,u,top+roof,v),DEEPSLATE_TILES);
            if(c.style==2&&(Math.abs(u)==half||v==front||v==back)&&(u+v)%2==0)
                b.put(at(c,u,top+1,v),CHISELED_STONE_BRICKS);
        }
        // Stair to the second floor. No ladders or inaccessible decorative floors.
        for(int k=0;k<=7;k++){
            var p=at(c,-half+2,k,front+1+k);
            b.put(p,POLISHED_DEEPSLATE);
            for(int dy=1;dy<=3;dy++){
                var q=new Pos(p.x(),p.y()+dy,p.z());b.remove(q);clear.add(q);
            }
        }
        for(int v=0;v<front;v++){
            var p=at(c,0,0,v);b.put(p,existing.getOrDefault(p,b.getOrDefault(p,DEEPSLATE_TILES)));
            for(int y=1;y<=3;y++)clear.add(at(c,0,y,v));
        }
        for(var p:List.copyOf(b.keySet())){
            if(!air(t,p)||reserved.contains(p)||protectedWalking.contains(p))return Optional.empty();
            var old=existing.get(p);
            if(old!=null){
                // The only allowed shared masonry is an existing approach floor.
                int v=(p.x()-c.street.x())*c.dx+(p.z()-c.street.z())*c.dz;
                if(p.y()!=c.street.y()||v<0||v>=front||old!=b.get(p))return Optional.empty();
                continue;
            }
            if(p.y()!=c.street.y())continue;
            boolean found=false;
            for(int d=1;d<=12;d++){
                var q=new Pos(p.x(),p.y()-d,p.z());
                var m=t.at(q.x(),q.y(),q.z());
                if(m==CaveSurvey.Material.ROCK){anchors.add(q);found=true;break;}
                if(m!=CaveSurvey.Material.AIR||reserved.contains(q)||protectedWalking.contains(q)||existing.containsKey(q))return Optional.empty();
                b.putIfAbsent(q,COBBLED_DEEPSLATE);
            }
            if(!found)return Optional.empty();
        }
        clear.removeAll(b.keySet());
        for(var p:clear)if(!air(t,p)||existing.containsKey(p))return Optional.empty();
        var center=at(c,0,0,front+2);
        var reached=Walkability.reachable(b,t,c.street);
        if(!reached.contains(center)||!reached.contains(at(c,0,7,back-2)))return Optional.empty();
        return Optional.of(new Module(new CityBlueprint.Piece(b,clear,anchors),center));
    }
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,long seed,int limit){
        if(limit<0||limit>120)throw new IllegalArgumentException("Invalid frontage limit");
        if(limit==0)return base;
        var blocks=new HashMap<>(base.geometry().blocks());
        var clear=new HashSet<>(base.geometry().clearance());
        var anchors=new HashSet<>(base.geometry().anchors());
        var ds=new ArrayList<>(base.districts());var rs=new ArrayList<>(base.routes());
        var royal=ds.getFirst().site();var root=new Pos(royal.x(),royal.y(),royal.z());
        var reached=Walkability.reachable(blocks,terrain,root);
        var protectedWalking=new HashSet<Pos>();
        for(var p:reached)for(int y=1;y<=3;y++)protectedWalking.add(new Pos(p.x(),p.y()+y,p.z()));
        List<Candidate> options=new ArrayList<>();
        for(var p:reached){
            if(Math.floorMod(p.x(),3)!=0||Math.floorMod(p.z(),3)!=0||
                Math.hypot(p.x()-royal.x(),p.z()-royal.z())<royal.radius()+12)continue;
            // Do not build on upper roofs or unsupported bridge edges.
            boolean nearGround=false;
            for(int y=1;y<=5;y++)if(terrain.at(p.x(),p.y()-y,p.z())==CaveSurvey.Material.ROCK){nearGround=true;break;}
            if(!nearGround)continue;
            for(var d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
                if(blocks.containsKey(new Pos(p.x()+d[0],p.y(),p.z()+d[1])))continue;
                long h=hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L^d[0]*31L^d[1]*73L);
                options.add(new Candidate(p,d[0],d[1],4+(int)(h&1),11+(int)((h>>>1)&3),
                    13+(int)((h>>>3)&3),(int)Math.floorMod(h>>>5,3),h));
            }
        }
        options.sort(Comparator.comparingLong(Candidate::rank).thenComparingInt(c->c.street.x())
            .thenComparingInt(c->c.street.y()).thenComparingInt(c->c.street.z()).thenComparingInt(Candidate::dx).thenComparingInt(Candidate::dz));
        int added=0,attempted=0;
        for(var c:options){
            if(added>=limit||attempted++>=2400)break;
            var result=fit(c,terrain,blocks,clear,protectedWalking);
            if(result.isEmpty())continue;
            var m=result.get();var g=m.geometry();
            var nearest=ds.stream().min(Comparator.comparingDouble(d->{
                var s=d.site();return Math.hypot(s.x()-c.street.x(),s.z()-c.street.z())+Math.abs(s.y()-c.street.y());
            })).orElseThrow();
            int id=ds.size();var p=m.center();
            ds.add(new CityPlanner.District(new CityPlanner.Site(id,p.x(),p.y(),p.z(),7,c.height+5,1,false),CityPlanner.Kind.RESIDENCES));
            rs.add(new CityPlanner.Route(nearest.site().id(),id,5));
            blocks.putAll(g.blocks());clear.addAll(g.clearance());anchors.addAll(g.anchors());added++;
        }
        var result=new CityBlueprint.SurveyedCity(ds,rs,new CityBlueprint.Piece(blocks,clear,anchors),base.rockWorks());
        if(!Walkability.audit(result,terrain).complete())return base;
        System.out.println("FROST_STREET_FRONTAGE added="+added+" attempts="+Math.min(attempted,2400));
        return result;
    }
}
