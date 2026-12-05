package org.frostinferno.worldgen;

/** Conservative player exclusion region, independent of Minecraft APIs.
 * A pending city is abandoned for this session if a player approaches its
 * underground construction volume. Surface exploration well above it is allowed.
 */
public final class ConstructionGuard {
    public static final int HORIZONTAL_MARGIN=32;
    public static final int VERTICAL_MARGIN=20;
    public static final int SURFACE_CLEARANCE=8;
    public static final int MASONRY_CLEARANCE=16;
    private ConstructionGuard(){}
    /** Unknown surface information never grants the surface exemption. */
    public static boolean underground(double y,Integer surfaceY) {
        return !Double.isFinite(y)||surfaceY==null||y<surfaceY-SURFACE_CLEARANCE;
    }
    public static boolean nearMasonry(double x,double y,double z,StoneArchitecture.Pos p) {
        double dx=x-(p.x()+0.5),dy=y-(p.y()+0.5),dz=z-(p.z()+0.5);
        return !Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz)
            ||dx*dx+dy*dy+dz*dz<=MASONRY_CLEARANCE*(double)MASONRY_CLEARANCE;
    }
    public static boolean near(int minX,int maxX,int minY,int maxY,int minZ,int maxZ,
                               double x,double y,double z) {
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))return true;
        return x>=minX-(double)HORIZONTAL_MARGIN&&x<=maxX+(double)HORIZONTAL_MARGIN
            &&z>=minZ-(double)HORIZONTAL_MARGIN&&z<=maxZ+(double)HORIZONTAL_MARGIN
            &&y>=minY-(double)VERTICAL_MARGIN&&y<=maxY+(double)VERTICAL_MARGIN;
    }
}
