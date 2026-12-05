package org.frostinferno.worldgen;

import java.util.*;

/** Bounded, read-only survey over a supplied terrain snapshot.
 * Unknown blocks and fluids must be reported as BLOCKED, never AIR.
 * Coarse sampling selects candidates; exact footprint validation is required before placement.
 */
public final class CaveSurvey {
    public enum Material { AIR, ROCK, BLOCKED }
    @FunctionalInterface public interface Terrain {
        Material at(int x, int y, int z);
    }
    public record Bounds(int minX,int minY,int minZ,int maxX,int maxY,int maxZ) {
        public Bounds {
            if ((long)maxX-minX<64 || (long)maxZ-minZ<64 || (long)maxY-minY<48
                || (long)maxX-minX>384 || (long)maxZ-minZ>384 || (long)maxY-minY>256
                || minX<Integer.MIN_VALUE+512 || minZ<Integer.MIN_VALUE+512
                || minY<Integer.MIN_VALUE+512 || maxX>Integer.MAX_VALUE-512
                || maxY>Integer.MAX_VALUE-512 || maxZ>Integer.MAX_VALUE-512)
                throw new IllegalArgumentException("Invalid bounded survey");
        }
        boolean contains(int x,int y,int z) {
            return x>=minX&&x<=maxX&&y>=minY&&y<=maxY&&z>=minZ&&z<=maxZ;
        }
    }
    public record Survey(List<CityPlanner.Site> sites,List<CityPlanner.Route> routes) {
        public Survey { sites=List.copyOf(sites); routes=List.copyOf(routes); }
        public Optional<CityPlanner.Plan> plan(long seed,int limit) {
            return CityPlanner.plan(sites,routes,seed,limit);
        }
    }
    private final Terrain terrain;
    private final Bounds bounds;
    private CaveSurvey(Terrain t,Bounds b) { terrain=Objects.requireNonNull(t); bounds=Objects.requireNonNull(b); }
    private Material at(int x,int y,int z) {
        if(!bounds.contains(x,y,z)) return Material.BLOCKED;
        Material m=terrain.at(x,y,z);
        return m==null?Material.BLOCKED:m;
    }
    private int clearance(int x,int y,int z,int max) {
        int n=0; while(n<max&&at(x,y+n,z)==Material.AIR) n++;
        return n;
    }
    private boolean rockDepth(int x,int y,int z,int depth) {
        for(int d=1;d<=depth;d++) if(at(x,y-d,z)!=Material.ROCK) return false;
        return true;
    }
    private record Fit(int radius,int height,double support) {}
    private Fit fit(int x,int y,int z) {
        for(int r:new int[]{32,24,18,12,8}) {
            int samples=0, supported=0, clear=60;
            for(int dx=-r;dx<=r;dx+=4) for(int dz=-r;dz<=r;dz+=4) {
                if(dx*dx+dz*dz>r*r) continue;
                samples++;
                clear=Math.min(clear,clearance(x+dx,y,z+dz,60));
                if(rockDepth(x+dx,y,z+dz,r>=24?6:3)) supported++;
            }
            double support=(double)supported/samples;
            if(clear>=(r>=24?42:12)&&support>=(r>=24?0.85:0.7)) return new Fit(r,clear,support);
        }
        return null;
    }
    private boolean cliff(int x,int y,int z,int radius) {
        int offset=radius+4;
        for(int[] d:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            int rock=0;
            for(int h=1;h<=12;h++) if(at(x+d[0]*offset,y+h,z+d[1]*offset)==Material.ROCK) rock++;
            if(rock>=10) return true;
        }
        return false;
    }
    /** Checks a straight candidate bridge or ramp corridor, including deck width and headroom.
     * No assumption of walkability for steep or obstructed connections.
     * Actual bridge foundations, approaches and block protection are a later placement concern.
     */
    private Optional<CityPlanner.Route> route(CityPlanner.Site a,CityPlanner.Site b) {
        double horizontal=Math.hypot((double)a.x()-b.x(),(double)a.z()-b.z());
        int dy=b.y()-a.y();
        if(horizontal<1||horizontal>96||Math.abs(dy)>horizontal/3) return Optional.empty();
        int steps=(int)Math.ceil(horizontal*2);
        double nx=-(b.z()-a.z())/horizontal, nz=(b.x()-a.x())/horizontal;
        int previous=a.y();
        for(int i=0;i<=steps;i++) {
            double t=(double)i/steps;
            int y=(int)Math.round(a.y()+t*dy);
            if(Math.abs(y-previous)>1) return Optional.empty();
            previous=y;
            for(int w=-2;w<=2;w++) {
                int x=(int)Math.round(a.x()+t*(b.x()-a.x())+nx*w);
                int z=(int)Math.round(a.z()+t*(b.z()-a.z())+nz*w);
                for(int h=0;h<4;h++) if(at(x,y+h,z)!=Material.AIR) return Optional.empty();
                Material below=at(x,y-1,z);
                if(below==Material.BLOCKED) return Optional.empty();
                if((i==0||i==steps)&&below!=Material.ROCK) return Optional.empty();
            }
        }
        return Optional.of(new CityPlanner.Route(a.id(),b.id(),horizontal+3.0*Math.abs(dy)));
    }
    public static Survey scan(Terrain terrain,Bounds bounds) {
        CaveSurvey s=new CaveSurvey(terrain,bounds);
        List<CityPlanner.Site> sites=new ArrayList<>();
        int id=0;
        for(int x=bounds.minX+8;x<=bounds.maxX-8;x+=16)
            for(int z=bounds.minZ+8;z<=bounds.maxZ-8;z+=16)
                for(int y=bounds.minY+6;y<=bounds.maxY-12;y++) {
                    if(!s.rockDepth(x,y,z,3)||s.clearance(x,y,z,12)<12) continue;
                    Fit f=s.fit(x,y,z);
                    if(f!=null) sites.add(new CityPlanner.Site(id++,x,y,z,f.radius,f.height,f.support,s.cliff(x,y,z,f.radius)));
                }
        // Keep a deterministic, bounded set; prioritize large supported platforms.
        sites.sort(Comparator.comparingInt(CityPlanner.Site::radius).reversed()
            .thenComparing(Comparator.comparingInt(CityPlanner.Site::clearance).reversed())
            .thenComparingInt(CityPlanner.Site::id));
        if(sites.size()>256) sites=new ArrayList<>(sites.subList(0,256));
        List<CityPlanner.Route> routes=new ArrayList<>();
        for(int i=0;i<sites.size();i++) for(int j=i+1;j<sites.size();j++)
            s.route(sites.get(i),sites.get(j)).ifPresent(routes::add);
        return new Survey(sites,routes);
    }
}
