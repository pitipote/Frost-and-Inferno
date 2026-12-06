package org.frostinferno.worldgen;

import java.util.Optional;
import java.util.SplittableRandom;

/** Stateless geological field. Coordinates are absolute world blocks.
 * An adapter must supply terrain height and enforce natural-rock-only replacement.
 * No world writes or chunk loading occur here.
 */
public final class MegacaveField {
    public static final int CELL_SIZE=1024;
    /** Opt-in deep datapack profile; preserve legacy seed geometry unless explicitly enabled. */
    public static boolean abyssal() { return Boolean.getBoolean("frostinferno.abyssalCaverns"); }
    private static int cellSize() { return abyssal()?2048:CELL_SIZE; }
    public static boolean isAbyssal(Cavern c) { return c.ry()>=170; }
    /** Independent deterministic rarity: approximately one kingdom per three abyssal caverns. */
    public static boolean hasKingdom(Cavern c) { return !isAbyssal(c)||Math.floorMod(mix(c.seed()^0x524F59414C4CL),3)==0; }
    public static int royalFloor(Cavern c) { return isAbyssal(c)?(int)Math.floor(c.y()-0.32*c.ry())+1:c.y()-14; }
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
        long x=(long)cellX*cellSize()+cellSize()/2+r.nextInt(-96,97);
        long z=(long)cellZ*cellSize()+cellSize()/2+r.nextInt(-96,97);
        if(x<Integer.MIN_VALUE+512||x>Integer.MAX_VALUE-512||z<Integer.MIN_VALUE+512||z>Integer.MAX_VALUE-512) return Optional.empty();
        if(abyssal()) return Optional.of(new Cavern((int)x,r.nextInt(-480,-429),(int)z,r.nextInt(400,601),r.nextInt(170,251),r.nextInt(325,501),seed));
        return Optional.of(new Cavern((int)x,r.nextInt(-10,7),(int)z,r.nextInt(140,193),r.nextInt(38,49),r.nextInt(125,181),seed));
    }
    public static Optional<Cavern> candidateAt(long seed,int x,int z) {
        return candidate(seed,Math.floorDiv(x,cellSize()),Math.floorDiv(z,cellSize()));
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
        for(int ring=0;ring<(isAbyssal(c)?4:2);ring++) {
            int count=ring==0?4:6;
            for(int i=0;i<count;i++) {
                double a=angle+i*Math.PI*2/count+ring*0.28+random.nextDouble(-0.12,0.12);
                int distance=isAbyssal(c)?(ring==0?random.nextInt(90,105):ring==1?random.nextInt(132,163):ring==2?random.nextInt(205,246):random.nextInt(270,301)):(ring==0?random.nextInt(48,57):random.nextInt(84,101));
                int x=c.x+(int)Math.round(Math.cos(a)*distance);
                int z=c.z+(int)Math.round(Math.sin(a)*distance);
                int radius=isAbyssal(c)?random.nextInt(20,37):(ring==0?random.nextInt(12,17):random.nextInt(15,21));
                int y=isAbyssal(c)?royalFloor(c)-ring*14+random.nextInt(-12,10):c.y+(ring==0?random.nextInt(-19,-8):random.nextInt(-26,-13));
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
        if(isAbyssal(c)) return abyssalShape(c,x,y,z,dx,dy,dz);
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
    /** Large chambers joined by broad irregular galleries, with a retained central massif.
     * Coordinate-local evaluation keeps the generation independent of chunk order. */
    private static boolean abyssalShape(Cavern c,int x,int y,int z,double dx,double dy,double dz) {
        double u=dx/c.rx,v=dy/c.ry,w=dz/c.rz;
        double n=noise(c.seed,x/87.0,y/69.0,z/87.0);
        double fine=noise(c.seed^17,x/23.0,y/31.0,z/23.0);
        double phase=(c.seed>>>11)*0x1.0p-53*Math.PI*2;
        double a=u*Math.cos(phase)+w*Math.sin(phase);
        double b=-u*Math.sin(phase)+w*Math.cos(phase);
        double main=a*a+1.08*b*b+v*v;
        double west=Math.pow((a+0.52)/0.48,2)+Math.pow((b-0.18)/0.62,2)+Math.pow((v+0.12)/0.74,2);
        double east=Math.pow((a-0.48)/0.52,2)+Math.pow((b+0.24)/0.55,2)+Math.pow((v-0.10)/0.80,2);
        double shape=Math.min(main,Math.min(west,east));
        if(shape>1+0.22*n+0.065*fine)return false;
        // A broad royal plateau, stepped shoulders and buttresses rising from the floor.
        double radial=Math.hypot(dx,dz);
        double core=83+12*noise(c.seed^29,x/65.0,0,z/65.0);
        double top=c.y-0.32*c.ry-0.25*Math.max(0,radial-65);
        if(y<=top&&radial<core+Math.max(0,top-y)*0.60)return false;
        // Keep the existing validated inner district terraces.
        for(Terrace t:terraces(c)) {
            double d=Math.hypot((double)x-t.x(),(double)z-t.z());
            if(y<t.y()&&d<t.radius()+Math.max(0,t.y()-y)*0.42)return false;
        }
        // Larger irregular columns and tapered ceiling/floor formations.
        long gx=(long)Math.floor((dx+85)/170),gz=(long)Math.floor((dz+85)/170);
        long p=mix(c.seed^mix(gx)^mix(gz*137));
        double px=gx*170+((p>>>8)&31)-15,pz=gz*170+((p>>>16)&31)-15;
        if((gx!=0||gz!=0)&&(p&3)==0) {
            double r=12+((p>>>24)&15)+Math.abs(v)*38+5*n;
            if(Math.hypot(dx-px,dz-pz)<r)return false;
        }
        // Natural hanging and rising spires, each rooted into the outer envelope.
        // Reserve the central skyline so the palace can dominate the chamber.
        if(radial>105) {
            long sx=(long)Math.floor((dx+48)/96),sz=(long)Math.floor((dz+48)/96);
            long hash=mix(c.seed^mix(sx*131)^mix(sz*173)^0x5350495245L);
            double ox=sx*96+((hash>>>8)&31)-15,oz=sz*96+((hash>>>16)&31)-15;
            double d=Math.hypot(dx-ox,dz-oz);
            double tip=0.08+((hash>>>24)&31)/100.0;
            double width=12+((hash>>>32)&15);
            if((hash&3)!=0&&v>tip&&d<width*Math.pow((v-tip)/(1-tip),0.72)+2*n)return false;
            double floorTip=-0.20-((hash>>>40)&31)/100.0;
            if((hash&7)==0&&v<floorTip&&d<width*Math.pow((floorTip-v)/(1+floorTip),0.8)+2*n)return false;
        }
        // Vary the floor between flat basins, jagged ridges and terraced depressions.
        double floorStyle=noise(c.seed^0x464C4F4F52L,x/220.0,0,z/220.0);
        double floor=-0.83+0.12*floorStyle+0.09*n+(floorStyle>0.15?0.10*fine:0.02*fine);
        if(v<floor)return false;
        if(shape>0.48&&v< -0.22&&v> -0.74&&n>0.30)return false;
        return true;
    }
}
