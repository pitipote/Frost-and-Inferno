package org.frostinferno.worldgen;

import java.util.Objects;

/** Immutable bounded survey data. Missing, unsafe or protected positions stay BLOCKED.
 * Capturing is synchronous; subsequent planning may safely read the byte array off-thread.
 */
public final class TerrainSnapshot implements CaveSurvey.Terrain {
    private final CaveSurvey.Bounds bounds;
    private final int width,depth;
    private final byte[] cells;
    private TerrainSnapshot(CaveSurvey.Bounds bounds,byte[] cells) {
        this.bounds=bounds;
        this.width=bounds.maxX()-bounds.minX()+1;
        this.depth=bounds.maxZ()-bounds.minZ()+1;
        this.cells=cells;
    }
    public static TerrainSnapshot capture(CaveSurvey.Bounds b,CaveSurvey.Terrain reader) {
        Objects.requireNonNull(b);Objects.requireNonNull(reader);
        int width=b.maxX()-b.minX()+1,depth=b.maxZ()-b.minZ()+1,height=b.maxY()-b.minY()+1;
        long volume=(long)width*depth*height;
        if(volume>16_000_000L)throw new IllegalArgumentException("Snapshot exceeds 16 million cells");
        byte[] cells=new byte[(int)volume];
        int i=0;
        for(int y=b.minY();y<=b.maxY();y++)
            for(int z=b.minZ();z<=b.maxZ();z++)
                for(int x=b.minX();x<=b.maxX();x++) {
                    var m=reader.at(x,y,z);
                    cells[i++]=(byte)(m==CaveSurvey.Material.AIR?1:m==CaveSurvey.Material.ROCK?2:0);
                }
        return new TerrainSnapshot(b,cells);
    }
    public CaveSurvey.Bounds bounds(){return bounds;}
    @Override public CaveSurvey.Material at(int x,int y,int z) {
        if(!bounds.contains(x,y,z))return CaveSurvey.Material.BLOCKED;
        int idx=((y-bounds.minY())*depth+(z-bounds.minZ()))*width+(x-bounds.minX());
        return switch(cells[idx]) {
            case 1->CaveSurvey.Material.AIR;
            case 2->CaveSurvey.Material.ROCK;
            default->CaveSurvey.Material.BLOCKED;
        };
    }
}
