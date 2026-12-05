package org.frostinferno.worldgen;

import java.util.Optional;
import java.util.SplittableRandom;

/** Stateless geological field. Coordinates are absolute world blocks.
 * An adapter must supply terrain height and enforce natural-rock-only replacement.
 * No world writes or chunk loading occur here.
 */
public final class MegacaveField {
    public static final int CELL_SIZE=1024;
    public record Cavern(int x,int y,int z,int rx,int ry,int rz,long seed) {}
    private MegacaveField() {}
    private static long mix(long x) {
        x=(x^(x>>>30))*0xbf58476d1ce4e5b9L;
        x=(x^(x>>>27))*0x94d049bb133111ebL;
        return x^(x>>>31);
    }
    public static Optional<Cavern> candidate(long worldSeed,int cellX,int cellZ) {
        long seed=mix(worldSeed^mix(cellX*0x9E3779B97F4A7C15L)^mix(cellZ*0xD1B54A32D192ED03L));
        var r=new SplittableRandom(seed);
        if(r.nextInt(8)!=0) return Optional.empty();
        long x=(long)cellX*CELL_SIZE+CELL_SIZE/2+r.nextInt(-96,97);
        long z=(long)cellZ*CELL_SIZE+CELL_SIZE/2+r.nextInt(-96,97);
        if(x<Integer.MIN_VALUE+512||x>Integer.MAX_VALUE-512||z<Integer.MIN_VALUE+512||z>Integer.MAX_VALUE-512) return Optional.empty();
        return Optional.of(new Cavern((int)x,r.nextInt(-10,7),(int)z,r.nextInt(140,193),r.nextInt(38,49),r.nextInt(125,181),seed));
    }
    public static Optional<Cavern> candidateAt(long seed,int x,int z) {
        return candidate(seed,Math.floorDiv(x,CELL_SIZE),Math.floorDiv(z,CELL_SIZE));
    }
    public record Terrace(int x,int y,int z,int radius) {}
    private record TerraceCache(Cavern cave,java.util.List<Terrace> list) {}
    private static final ThreadLocal<TerraceCache> LAST_TERRACES=new ThreadLocal<>();
    public static java.util.List<Terrace> terraces(Cavern c) {
        TerraceCache previous=LAST_TERRACES.get();
        if(previous!=null&&previous.cave.equals(c)) return previous.list;
        var list=new java.util.ArrayList<Terrace>();
        var random=new SplittableRandom(c.seed^0x73C6A7L);
        double angle=random.nextDouble(0,Math.PI*2);
        for(int ring=0;ring<2;ring++) {
            int count=ring==0?4:6;
            for(int i=0;i<count;i++) {
                double a=angle+i*Math.PI*2/count+ring*0.28+random.nextDouble(-0.12,0.12);
                int distance=ring==0?random.nextInt(48,57):random.nextInt(84,101);
                int x=c.x+(int)Math.round(Math.cos(a)*distance);
                int z=c.z+(int)Math.round(Math.sin(a)*distance);
                int radius=ring==0?random.nextInt(12,17):random.nextInt(15,21);
                int y=c.y+(ring==0?random.nextInt(-19,-8):random.nextInt(-26,-13));
                list.add(new Terrace(x,y,z,radius));
            }
        }
        var result=java.util.List.copyOf(list);
        LAST_TERRACES.set(new TerraceCache(c,result));
        return result;
    }
    private static double lerp(double a,double b,double t) { return a+(b-a)*t; }
    private static double smooth(double t) { return t*t*(3-2*t); }
    private static double lattice(long seed,long x,long y,long z) {
        return ((mix(seed^mix(x*0x9E3779B97F4A7C15L)^mix(y*0xBF58476D1CE4E5B9L)^mix(z*0x94D049BB133111EBL))>>>11)*0x1.0p-53)*2-1;
    }
    private static double noise(long seed,double x,double y,double z) {
        long ix=(long)Math.floor(x),iy=(long)Math.floor(y),iz=(long)Math.floor(z);
        double tx=smooth(x-ix),ty=smooth(y-iy),tz=smooth(z-iz);
        return lerp(lerp(lerp(lattice(seed,ix,iy,iz),lattice(seed,ix+1,iy,iz),tx),
                          lerp(lattice(seed,ix,iy+1,iz),lattice(seed,ix+1,iy+1,iz),tx),ty),
                    lerp(lerp(lattice(seed,ix,iy,iz+1),lattice(seed,ix+1,iy,iz+1),tx),
                          lerp(lattice(seed,ix,iy+1,iz+1),lattice(seed,ix+1,iy+1,iz+1),tx),ty),tz);
    }
    /** true only for prospective air. surfaceY is the actual column's surface;
     * minBuildY/maxBuildY are inclusive bounds. Fluids and non-rock are handled by adapter.
     */
    public static boolean shouldCarve(Cavern c,int x,int y,int z,int surfaceY,int minBuildY,int maxBuildY) {
        if((long)y<minBuildY+8L || (long)y>maxBuildY-8L || (long)y>surfaceY-24L) return false;
        double dx=(double)x-c.x,dz=(double)z-c.z,dy=(double)y-c.y;
        if(Math.abs(dx)>c.rx*1.16||Math.abs(dz)>c.rz*1.16||Math.abs(dy)>c.ry*1.16) return false;
        double n=noise(c.seed,x/35.0,y/27.0,z/35.0);
        double fine=noise(c.seed^17,x/11.0,y/13.0,z/11.0);
        double shape=dx*dx/(c.rx*(double)c.rx)+dz*dz/(c.rz*(double)c.rz)+dy*dy/(c.ry*(double)c.ry);
        if(shape>1+0.20*n+0.055*fine) return false;
        // A broad, connected central pedestal with an irregular terraced crown.
        double radial=Math.hypot(dx,dz);
        double coreRadius=37+5*noise(c.seed^29,x/23.0,0,z/23.0);
        double top=c.y-15-0.22*Math.max(0,radial-30);
        if(radial<coreRadius+Math.max(0,top-y)*0.45 && y<=top) return false;
        // Broad terraces retained from the host rock, with seed-specific azimuth and altitude.
        for (Terrace t : terraces(c)) {
            double d=Math.hypot((double)x-t.x(),(double)z-t.z());
            if(d<=t.radius()+Math.max(0,t.y()-y)*0.30 && y<t.y()) return false;
        }
        // Sparse persistent pillars, tapering through the cavern height.
        long gx=(long)Math.floor((dx+40)/80),gz=(long)Math.floor((dz+40)/80);
        if(gx!=0||gz!=0) {
            long p=mix(c.seed^mix(gx)^mix(gz*137));
            if((p&3)==0) {
                double px=gx*80+((p>>>8)&15)-7,pz=gz*80+((p>>>16)&15)-7;
                double radius=7+((p>>>24)&7)+Math.abs(dy)*0.12+2*n;
                if(Math.hypot(dx-px,dz-pz)<radius) return false;
            }
        }
        // Secondary lower shelves, preserved only where they join an outer wall.
        if(shape>0.48 && dy< -12 && dy>-29 && n>0.32) return false;
        return true;
    }
}
