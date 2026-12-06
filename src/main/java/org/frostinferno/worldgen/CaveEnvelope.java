package org.frostinferno.worldgen;

/** Chunk-local, deterministic one-block skin around a prospective dry cavern.
 * Samples one block beyond the chunk, but only through the pure geological field:
 * no neighbor chunk reads, no dependence on chunk generation order.
 */
public final class CaveEnvelope {
    @FunctionalInterface public interface Field {boolean inside(int x,int y,int z);}
    public enum Zone { OUTSIDE, SKIN, INTERIOR }
    private final int x0,z0,low,high;
    private final boolean[] cells;
    private static final int SIDE=18,AREA=SIDE*SIDE;
    public CaveEnvelope(int x0,int z0,int low,int high,Field field) {
        if(high<low||(long)high-low>640)throw new IllegalArgumentException("Invalid envelope height");
        this.x0=x0;this.z0=z0;this.low=low;this.high=high;
        cells=new boolean[(high-low+3)*AREA];
        for(int y=low-1;y<=high+1;y++)for(int z=z0-1;z<=z0+16;z++)for(int x=x0-1;x<=x0+16;x++)
            cells[index(x,y,z)]=field.inside(x,y,z);
    }
    /** Exact interval-based path: sample each of the 324 columns once.
     * Same cells and skin semantics as the general voxel predicate. */
    public CaveEnvelope(int x0,int z0,int low,int high,MonumentalCavern.Field field) {
        if(high<low||(long)high-low>640)throw new IllegalArgumentException("Invalid envelope height");
        this.x0=x0;this.z0=z0;this.low=low;this.high=high;
        cells=new boolean[(high-low+3)*AREA];
        for(int z=z0-1;z<=z0+16;z++)for(int x=x0-1;x<=x0+16;x++){
            var c=field.column(x,z);
            if(!c.open())continue;
            int lo=Math.max(low-1,c.floor()+1),hi=Math.min(high+1,c.roof()-1);
            for(int y=lo;y<=hi;y++)cells[index(x,y,z)]=true;
        }
    }
    private int index(int x,int y,int z) {
        return (y-low+1)*AREA+(z-z0+1)*SIDE+x-x0+1;
    }
    /** Reinforce the outer side of a dry boundary without reducing the
     * interior volume used by the deterministic architecture forecast. */
    public boolean outerSkin(int x,int y,int z) {
        if(x<x0||x>x0+15||z<z0||z>z0+15||y<low||y>high)return false;
        int i=index(x,y,z);
        return !cells[i]&&(cells[i-1]||cells[i+1]||cells[i-SIDE]||cells[i+SIDE]||
            cells[i-AREA]||cells[i+AREA]);
    }
    public Zone zone(int x,int y,int z) {
        if(x<x0||x>x0+15||z<z0||z>z0+15||y<low||y>high)return Zone.OUTSIDE;
        int i=index(x,y,z);
        if(!cells[i])return Zone.OUTSIDE;
        return cells[i-1]&&cells[i+1]&&cells[i-SIDE]&&cells[i+SIDE]
            &&cells[i-AREA]&&cells[i+AREA]?Zone.INTERIOR:Zone.SKIN;
    }
}
