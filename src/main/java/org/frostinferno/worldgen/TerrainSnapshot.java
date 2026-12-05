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
    public static final byte BLOCKED=0,AIR=1,PLAIN_ROCK=2,NON_EXCAVATABLE_ROCK=3;
    @FunctionalInterface interface CellReader {byte at(int x,int y,int z);}
    public static TerrainSnapshot capture(CaveSurvey.Bounds b,CaveSurvey.Terrain reader) {
        Objects.requireNonNull(reader);
        return captureCells(b,(x,y,z)->{
            var m=reader.at(x,y,z);
            return m==CaveSurvey.Material.AIR?AIR:m==CaveSurvey.Material.ROCK?PLAIN_ROCK:BLOCKED;
        });
    }
    static TerrainSnapshot captureCells(CaveSurvey.Bounds b,CellReader reader) {
        var builder=new Builder(b);
        while(!builder.complete())builder.step(reader,262144);
        return builder.finish();
    }
    /** Bounded incremental capture. Only the owning server thread may advance
     * it. Published snapshots are immutable and may be planned off-thread. */
    static final class Builder {
        private final CaveSurvey.Bounds bounds;
        private final int width,depth,area,height;
        private byte[] data;
        private int cursor;
        Builder(CaveSurvey.Bounds b) {
            bounds=Objects.requireNonNull(b);
            width=b.maxX()-b.minX()+1;depth=b.maxZ()-b.minZ()+1;area=width*depth;
            height=b.maxY()-b.minY()+1;
            long volume=(long)area*height;
            if(volume>16_000_000L)throw new IllegalArgumentException("Snapshot exceeds 16 million cells");
            data=new byte[(int)volume];
        }
        boolean complete(){return data!=null&&cursor==data.length;}
        int captured(){return cursor;}
        int total(){if(data==null)throw new IllegalStateException("Finished");return data.length;}
        int step(CellReader reader,int maximumCells) {
            Objects.requireNonNull(reader);
            if(data==null||maximumCells<1||maximumCells>1_000_000)throw new IllegalArgumentException("Invalid capture step");
            int start=cursor,stop=Math.min(data.length,cursor+maximumCells);
            for(;cursor<stop;cursor++) {
                int column=cursor/height,localY=cursor%height;
                int y=bounds.minY()+localY;
                int z=bounds.minZ()+column/width;
                int x=bounds.minX()+column%width;
                byte m=reader.at(x,y,z);
                if(m<0||m>3)throw new IllegalArgumentException("Invalid snapshot cell");
                data[localY*area+column]=m;
            }
            return cursor-start;
        }
        TerrainSnapshot finish() {
            if(!complete())throw new IllegalStateException("Snapshot incomplete");
            var snapshot=new TerrainSnapshot(bounds,data);
            data=null;
            return snapshot;
        }
    }
    public record Counts(int air,int rock,int blocked) {}
    public Counts counts() {
        int a=0,r=0,b=0;
        for(byte v:cells){if(v==1)a++;else if(v==2||v==3)r++;else b++;}
        return new Counts(a,r,b);
    }
    /** Explicit diagnostic export for disposable CI worlds, never automatic in normal play. */
    public void write(java.nio.file.Path file) throws java.io.IOException {
        java.nio.file.Files.createDirectories(file.toAbsolutePath().getParent());
        try(var out=new java.io.DataOutputStream(new java.util.zip.GZIPOutputStream(java.nio.file.Files.newOutputStream(file)))) {
            out.writeInt(0x46534E32);
            out.writeInt(bounds.minX());out.writeInt(bounds.minY());out.writeInt(bounds.minZ());
            out.writeInt(bounds.maxX());out.writeInt(bounds.maxY());out.writeInt(bounds.maxZ());
            out.writeInt(cells.length);out.write(cells);
        }
    }
    public static TerrainSnapshot read(java.nio.file.Path file) throws java.io.IOException {
        try(var in=new java.io.DataInputStream(new java.util.zip.GZIPInputStream(java.nio.file.Files.newInputStream(file)))) {
            int magic=in.readInt();
            if(magic!=0x46534E31&&magic!=0x46534E32)throw new java.io.IOException("Unknown snapshot format");
            var b=new CaveSurvey.Bounds(in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt());
            long expected=(long)(b.maxX()-b.minX()+1)*(b.maxY()-b.minY()+1)*(b.maxZ()-b.minZ()+1);
            int size=in.readInt();
            if(expected!=size||size>16_000_000||size<1)throw new java.io.IOException("Invalid snapshot dimensions");
            byte[] data=in.readNBytes(size);
            if(data.length!=size||in.read()!=-1)throw new java.io.IOException("Incomplete or oversized snapshot");
            for(byte v:data)if(v<0||v>(magic==0x46534E31?2:3))throw new java.io.IOException("Invalid cell");
            // Old diagnostic captures did not distinguish ores from plain rock.
            // Preserve their support semantics, but never authorize new excavation.
            if(magic==0x46534E31)for(int i=0;i<data.length;i++)
                if(data[i]==PLAIN_ROCK)data[i]=NON_EXCAVATABLE_ROCK;
            return new TerrainSnapshot(b,data);
        }
    }
    public CaveSurvey.Bounds bounds(){return bounds;}
    public boolean excavatable(int x,int y,int z) {
        if(!bounds.contains(x,y,z))return false;
        int idx=((y-bounds.minY())*depth+(z-bounds.minZ()))*width+(x-bounds.minX());
        return cells[idx]==PLAIN_ROCK;
    }
    @Override public CaveSurvey.Material at(int x,int y,int z) {
        if(!bounds.contains(x,y,z))return CaveSurvey.Material.BLOCKED;
        int idx=((y-bounds.minY())*depth+(z-bounds.minZ()))*width+(x-bounds.minX());
        return switch(cells[idx]) {
            case 1->CaveSurvey.Material.AIR;
            case 2,3->CaveSurvey.Material.ROCK;
            default->CaveSurvey.Material.BLOCKED;
        };
    }
}
