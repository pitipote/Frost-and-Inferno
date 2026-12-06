package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Audits player-scale walking connectivity over the proposed masonry.
 * No flying, jumping gaps, ladders, excavation or movement through rock.
 * This intentionally checks the architecture itself, not shortcuts across natural terrain.
 */
public final class Walkability {
    private Walkability(){}
    public record Report(int reachableDistricts,int totalDistricts,int reachableFloors,List<Integer> unreachableIds) {
        public Report {unreachableIds=List.copyOf(unreachableIds);}
        public boolean complete(){return totalDistricts>0&&reachableDistricts==totalDistricts;}
    }
    private static Pos offset(Pos p,int dx,int dy,int dz) {return new Pos(p.x()+dx,p.y()+dy,p.z()+dz);}
    static Set<Pos> reachable(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos root) {
        if(blocks.size()>=100000){
            var dense=reachableDense(blocks,terrain,root);
            if(dense!=null)return dense;
        }
        return reachableSparse(blocks,terrain,root);
    }
    /** Exact same graph as the sparse audit, represented by packed integer
     * cell indices and bitsets for large bounded city geometry. A modest
     * dense occupancy index avoids millions of temporary Pos allocations.
     * Return null for extremely sparse or oversized bounds. */
    static Set<Pos> reachableDense(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos root) {
        if(blocks.isEmpty()||!blocks.containsKey(root))return Set.of();
        int x0=Integer.MAX_VALUE,y0=Integer.MAX_VALUE,z0=Integer.MAX_VALUE;
        int x1=Integer.MIN_VALUE,y1=Integer.MIN_VALUE,z1=Integer.MIN_VALUE;
        for(var p:blocks.keySet()){
            x0=Math.min(x0,p.x());x1=Math.max(x1,p.x());
            y0=Math.min(y0,p.y());y1=Math.max(y1,p.y());
            z0=Math.min(z0,p.z());z1=Math.max(z1,p.z());
        }
        if(y1>Integer.MAX_VALUE-3)return null;
        long width=(long)x1-x0+1,depth=(long)z1-z0+1,height=(long)y1-y0+4;
        if(width>200000000||depth>200000000||height>200000000||width*depth>200000000)return null;
        long volume=width*depth*height;
        if(volume>200000000||volume>Math.max(4096L,blocks.size()*320L))return null;
        int w=(int)width,d=(int)depth,plane=w*d,capacity=(int)volume;
        var solid=new BitSet(capacity);var floors=new BitSet(capacity);
        for(var p:blocks.keySet())solid.set((p.y()-y0)*plane+(p.z()-z0)*w+p.x()-x0);
        int count=0;
        for(var p:blocks.keySet()){
            int k=(p.y()-y0)*plane+(p.z()-z0)*w+p.x()-x0;
            if(blocks.get(p).fullCube()&&!solid.get(k+plane)&&!solid.get(k+2*plane)
                &&terrain.at(p.x(),p.y()+1,p.z())==CaveSurvey.Material.AIR
                &&terrain.at(p.x(),p.y()+2,p.z())==CaveSurvey.Material.AIR){
                floors.set(k);count++;
            }
        }
        int first=(root.y()-y0)*plane+(root.z()-z0)*w+root.x()-x0;
        if(!floors.get(first))return Set.of();
        // Clear floors as they enter the queue; queue is also the exact
        // visited set, so there is no third full-volume bitset.
        var queue=new int[count];int read=0,write=0;
        queue[write++]=first;floors.clear(first);
        int[] steps={1,-1,w,-w};
        while(read<write){
            int k=queue[read++],layer=k/plane,within=k%plane,z=within/w,x=within%w;
            for(int direction=0;direction<4;direction++){
                if(direction==0&&x==w-1||direction==1&&x==0||
                   direction==2&&z==d-1||direction==3&&z==0)continue;
                int next=k+steps[direction];
                for(int dy=-1;dy<=1;dy++){
                    int q=next+dy*plane;
                    if(q<0||q>=capacity||!floors.get(q))continue;
                    if(dy!=0){
                        int lower=dy>0?k:q,head=lower+3*plane;
                        if(solid.get(head))continue;
                        int pos=lower%plane;
                        if(terrain.at(x0+pos%w,y0+lower/plane+3,z0+pos/w)!=CaveSurvey.Material.AIR)continue;
                    }
                    floors.clear(q);queue[write++]=q;
                }
            }
        }
        var result=HashSet.<Pos>newHashSet(write);
        for(int i=0;i<write;i++){
            int k=queue[i],pos=k%plane;
            result.add(new Pos(x0+pos%w,y0+k/plane,z0+pos/w));
        }
        return result;
    }
    static Set<Pos> reachableSparse(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos root) {
        Set<Pos> floors=new HashSet<>();
        for(var p:blocks.keySet()) {
            var a=offset(p,0,1,0);var b=offset(p,0,2,0);
            if(blocks.get(p).fullCube()&&!blocks.containsKey(a)&&!blocks.containsKey(b)
                &&terrain.at(a.x(),a.y(),a.z())==CaveSurvey.Material.AIR
                &&terrain.at(b.x(),b.y(),b.z())==CaveSurvey.Material.AIR)floors.add(p);
        }
        Set<Pos> visited=new HashSet<>();
        ArrayDeque<Pos> queue=new ArrayDeque<>();
        if(floors.contains(root)){visited.add(root);queue.add(root);}
        int[][] directions={{1,0},{-1,0},{0,1},{0,-1}};
        while(!queue.isEmpty()) {
            var p=queue.removeFirst();
            for(var d:directions)for(int dy=-1;dy<=1;dy++) {
                var q=offset(p,d[0],dy,d[1]);
                if(!floors.contains(q)||visited.contains(q))continue;
                // The higher stair requires head clearance over the lower step.
                if(dy!=0) {
                    var lower=dy>0?p:q;
                    var head=offset(lower,0,3,0);
                    if(blocks.containsKey(head)||terrain.at(head.x(),head.y(),head.z())!=CaveSurvey.Material.AIR)continue;
                }
                visited.add(q);queue.addLast(q);
            }
        }
        return visited;
    }
    public static boolean connects(Map<Pos,StoneArchitecture.Stone> blocks,CaveSurvey.Terrain terrain,Pos from,Pos to) {
        return reachable(blocks,terrain,from).contains(to);
    }
    /** Scoped one-entry memo of the last audited immutable city. A new
     * geometry or terrain always invalidates it. Never cached across plans. */
    static final class Session implements AutoCloseable {
        private CityBlueprint.SurveyedCity city;
        private CaveSurvey.Terrain terrain;
        private Set<Pos> visited;
        private final Session previous;
        private Session(){previous=ACTIVE.get();ACTIVE.set(this);}
        @Override public void close(){city=null;terrain=null;visited=null;if(previous==null)ACTIVE.remove();else ACTIVE.set(previous);}
    }
    private static final ThreadLocal<Session> ACTIVE=new ThreadLocal<>();
    static Session session(){return new Session();}
    static Set<Pos> reachableCity(CityBlueprint.SurveyedCity city,CaveSurvey.Terrain terrain){
        var cache=ACTIVE.get();
        if(cache!=null&&cache.city==city&&cache.terrain==terrain)return cache.visited;
        if(city.districts().isEmpty())return Set.of();
        var royal=city.districts().getFirst().site();
        var cuts=city.rockWorks().excavations();
        var nativeShell=city.rockWorks().retainedShell();
        CaveSurvey.Terrain finished=cuts.isEmpty()&&nativeShell.isEmpty()?terrain:
            (x,y,z)->{
                var q=new Pos(x,y,z);
                return cuts.contains(q)?CaveSurvey.Material.AIR:nativeShell.contains(q)?CaveSurvey.Material.ROCK:terrain.at(x,y,z);
            };
        var visited=Collections.unmodifiableSet(reachable(city.geometry().blocks(),finished,new Pos(royal.x(),royal.y(),royal.z())));
        if(cache!=null){cache.city=city;cache.terrain=terrain;cache.visited=visited;}
        return visited;
    }
    public static Report audit(CityBlueprint.SurveyedCity city,CaveSurvey.Terrain terrain) {
        var districts=city.districts();
        if(districts.isEmpty())return new Report(0,0,0,List.of());
        var visited=reachableCity(city,terrain);
        List<Integer> missing=new ArrayList<>();
        for(var d:districts) {
            var s=d.site();
            if(!visited.contains(new Pos(s.x(),s.y(),s.z())))missing.add(s.id());
        }
        return new Report(districts.size()-missing.size(),districts.size(),visited.size(),missing);
    }
}
