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
    public record RankedSite(CityPlanner.Site site,double quality) {}
    public record FlexibleSurvey(List<RankedSite> palaces,List<RankedSite> districts) {
        public FlexibleSurvey {palaces=List.copyOf(palaces);districts=List.copyOf(districts);}
    }
    private int supportDepth(int x,int y,int z,int limit) {
        for(int d=1;d<=limit;d++) {
            var m=at(x,y-d,z);
            if(m==Material.ROCK)return d;
            if(m!=Material.AIR)return Integer.MAX_VALUE;
        }
        return Integer.MAX_VALUE;
    }
    private record Sample(double support,double free) {}
    private Sample sample(int x,int y,int z,int radius,int height) {
        int step=Math.max(3,radius/3),n=0,supported=0,air=0,total=0;
        for(int dx=-radius;dx<=radius;dx+=step)for(int dz=-radius;dz<=radius;dz+=step) {
            if(dx*dx+dz*dz>radius*radius)continue;
            n++;
            if(supportDepth(x+dx,y,z+dz,5)<=5)supported++;
            for(int h=0;h<height;h+=4) {
                total++;
                if(at(x+dx,y+h,z+dz)==Material.AIR)air++;
            }
        }
        return new Sample((double)supported/n,(double)air/total);
    }
    private static int rect(int[] sums,int stride,int x0,int z0,int x1,int z1) {
        return sums[(z1+1)*stride+x1+1]-sums[z0*stride+x1+1]
            -sums[(z1+1)*stride+x0]+sums[z0*stride+x0];
    }
    /** Exact fast scan of the smallest royal tier, including every individual floor column.
     * Dense search catches narrow dry platforms that a coarse grid can miss.
     */
    private List<RankedSite> compactRoyalSites(int palaceX,int palaceZ,int radius,int firstId) {
        int pad=6,h=22;
        int x0=Math.max(bounds.minX,palaceX-radius-pad),x1=Math.min(bounds.maxX,palaceX+radius+pad);
        int z0=Math.max(bounds.minZ,palaceZ-radius-pad),z1=Math.min(bounds.maxZ,palaceZ+radius+pad);
        int width=x1-x0+1,depth=z1-z0+1,height=bounds.maxY-bounds.minY+1,area=width*depth;
        if(width<13||depth<13)return List.of();
        byte[] vertical=new byte[area*height];
        for(int y=height-1;y>=0;y--)for(int z=0;z<depth;z++)for(int x=0;x<width;x++) {
            int k=y*area+z*width+x;
            if(at(x0+x,bounds.minY+y,z0+z)==Material.AIR)
                vertical[k]=(byte)Math.min(h,1+(y+1<height?vertical[k+area]:0));
        }
        int[] support=new int[area];Arrays.fill(support,99);
        int stride=width+1;
        int[] dry=new int[stride*(depth+1)],strong=new int[dry.length];
        List<RankedSite> result=new ArrayList<>();
        int id=firstId;
        for(int y=1;y+h<=height;y++) {
            for(int z=0;z<depth;z++)for(int x=0;x<width;x++) {
                int k=z*width+x;
                var below=at(x0+x,bounds.minY+y-1,z0+z);
                support[k]=below==Material.ROCK?1:below==Material.AIR&&support[k]<12?support[k]+1:99;
                boolean valid=vertical[y*area+k]>=h&&support[k]<=12;
                int q=(z+1)*stride+x+1;
                dry[q]=(valid?1:0)+dry[q-1]+dry[q-stride]-dry[q-stride-1];
                strong[q]=(valid&&support[k]<=5?1:0)+strong[q-1]+strong[q-stride]-strong[q-stride-1];
            }
            if(y<5)continue;
            for(int z=pad;z<depth-pad;z++)for(int x=pad;x<width-pad;x++) {
                double d=Math.hypot((double)x0+x-palaceX,(double)z0+z-palaceZ);
                if(d>radius||rect(dry,stride,x-pad,z-pad,x+pad,z+pad)!=169)continue;
                double ratio=rect(strong,stride,x-pad,z-pad,x+pad,z+pad)/169.0;
                if(ratio<0.72)continue;
                var site=new CityPlanner.Site(id++,x0+x,bounds.minY+y,z0+z,12,h,ratio,false);
                result.add(new RankedSite(site,200+ratio*30-d*0.24-support[z*width+x]));
            }
        }
        result.sort(Comparator.comparingDouble(RankedSite::quality).reversed().thenComparingInt(a->a.site.id()));
        return result.size()>160?List.copyOf(result.subList(0,160)):List.copyOf(result);
    }
    /** Coarse ranking for exact geometry fitting. Unlike the conservative cylinder
     * survey this does not assert that every sampled site is fully buildable.
     * Each final block, opening, and foundation is checked by CityBlueprint.
     */
    public static FlexibleSurvey flexibleSites(Terrain terrain,Bounds bounds,int palaceX,int palaceZ,int palaceRadius) {
        var s=new CaveSurvey(terrain,bounds);
        NavigableMap<Integer,List<RankedSite>> palaceTiers=new TreeMap<>();
        Map<Long,List<RankedSite>> districtBins=new HashMap<>();
        int id=0;
        int[][] royal=MegacaveField.abyssal()?new int[][]{{48,96},{40,76},{28,50},{24,42},{20,34},{16,28},{12,22}}:new int[][]{{28,50},{24,42},{20,34},{16,28},{12,22}};
        int[][] urban={{16,28},{12,22},{10,18},{8,14},{7,12}};
        for(int x=bounds.minX+8;x<=bounds.maxX-8;x+=4)for(int z=bounds.minZ+8;z<=bounds.maxZ-8;z+=4) {
            double dist=Math.hypot((double)x-palaceX,(double)z-palaceZ);
            boolean central=dist<=palaceRadius;
            boolean urbanGrid=Math.floorMod(x-bounds.minX-8,8)==0&&Math.floorMod(z-bounds.minZ-8,8)==0;
            if(!central&&!urbanGrid)continue;
            for(int y=bounds.minY+5;y<=bounds.maxY-12;y++) {
                if(s.at(x,y,z)!=Material.AIR)continue;
                int support=s.supportDepth(x,y,z,4);
                if(support>4)continue;
                if(s.clearance(x,y,z,8)<8)continue;
                if(central)for(var tier:royal) {
                    int r=tier[0],h=tier[1];
                    if(y+h>bounds.maxY||x-r<bounds.minX||x+r>bounds.maxX||z-r<bounds.minZ||z+r>bounds.maxZ)continue;
                    Sample fit=s.sample(x,y,z,r,h);
                    if(fit.support<0.72||fit.free<0.77)continue;
                    var site=new CityPlanner.Site(id++,x,y,z,r,h,fit.support,false);
                    double quality=fit.free*120+fit.support*30-dist*0.24-support*1.5;
                    palaceTiers.computeIfAbsent(r,k->new ArrayList<>()).add(new RankedSite(site,quality));
                }
                if(urbanGrid)for(var tier:urban) {
                    int r=tier[0],h=tier[1];
                    if(y+h>bounds.maxY||x-r<bounds.minX||x+r>bounds.maxX||z-r<bounds.minZ||z+r>bounds.maxZ)continue;
                    Sample fit=s.sample(x,y,z,r,h);
                    if(fit.support<0.65||fit.free<0.80)continue;
                    var site=new CityPlanner.Site(id++,x,y,z,r,h,fit.support,s.cliff(x,y,z,r));
                    double quality=fit.free*100+fit.support*25+r*1.5+h*0.25-support;
                    long bin=((long)Math.floorDiv(x-bounds.minX,16)<<32)|(Math.floorDiv(z-bounds.minZ,16)&0xffffffffL);
                    districtBins.computeIfAbsent(bin,k->new ArrayList<>()).add(new RankedSite(site,quality));
                }
            }
        }
        var exact= s.compactRoyalSites(palaceX,palaceZ,palaceRadius,id);
        palaceTiers.computeIfAbsent(12,k->new ArrayList<>()).addAll(exact);
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_EXACT_COMPACT_SITES {}",exact.size());
        Comparator<RankedSite> quality=Comparator.comparingDouble(RankedSite::quality).reversed()
            .thenComparingInt(a->a.site.id());
        List<RankedSite> palaces=new ArrayList<>(),districts=new ArrayList<>();
        for(var tier:palaceTiers.descendingKeySet()) {
            var options=palaceTiers.get(tier);options.sort(quality);
            Map<Long,Integer> perCell=new HashMap<>();
            int kept=0;
            for(var candidate:options) {
                var site=candidate.site;
                long key=((long)Math.floorDiv(site.x(),8)<<32)|(Math.floorDiv(site.z(),8)&0xffffffffL);
                if(perCell.getOrDefault(key,0)>=3)continue;
                palaces.add(candidate);perCell.merge(key,1,Integer::sum);
                if(++kept>=(tier>=40?8:28))break;
            }
        }
        for(var options:districtBins.values()) {
            options.sort(quality);
            Set<Integer> radii=new HashSet<>();
            int kept=0;
            // Keep compact alternatives, not only the largest fit in a bin.
            for(var candidate:options) {
                if(!radii.add(candidate.site.radius()))continue;
                districts.add(candidate);
                if(++kept>=3)break;
            }
        }
        districts.sort(quality);
        if(districts.size()>420)districts=new ArrayList<>(districts.subList(0,420));
        return new FlexibleSurvey(palaces,districts);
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
