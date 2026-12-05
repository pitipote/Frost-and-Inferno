package org.frostinferno.worldgen;

/** Conservative player exclusion region, independent of Minecraft APIs.
 * A pending city is abandoned for this session if a player approaches its
 * underground construction volume. Surface exploration well above it is allowed.
 */
public final class ConstructionGuard {
    public static final int HORIZONTAL_MARGIN=32;
    public static final int VERTICAL_MARGIN=20;
    private ConstructionGuard(){}
    public static boolean near(int minX,int maxX,int minY,int maxY,int minZ,int maxZ,
                               double x,double y,double z) {
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z))return true;
        return x>=minX-(double)HORIZONTAL_MARGIN&&x<=maxX+(double)HORIZONTAL_MARGIN
            &&z>=minZ-(double)HORIZONTAL_MARGIN&&z<=maxZ+(double)HORIZONTAL_MARGIN
            &&y>=minY-(double)VERTICAL_MARGIN&&y<=maxY+(double)VERTICAL_MARGIN;
    }
}
