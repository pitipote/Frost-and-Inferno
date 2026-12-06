package org.frostinferno.worldgen;

import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import java.util.*;

/** Version 2 chunk-local coordinates: x/z use eight bits together, y is
 * relative to the piece bounding box. The remaining high bits encode material.
 * No global coordinate truncation, including negative chunks. */
public final class FragmentEncoding {
    private FragmentEncoding(){}
    public static final int POSITION_BITS=20, POSITION_MASK=(1<<POSITION_BITS)-1;
    public static final int MAX_POSITIONS=256*4096;
    public static int position(SeededKingdom.ChunkKey chunk,int minY,Pos p){
        if(!SeededKingdom.key(p).equals(chunk))throw new IllegalArgumentException("Foreign fragment coordinate");
        long dy=(long)p.y()-minY;
        if(dy<0||dy>=4096)throw new IllegalArgumentException("Fragment height out of range");
        return ((int)dy<<8)|(Math.floorMod(p.z(),16)<<4)|Math.floorMod(p.x(),16);
    }
    public static Pos decode(SeededKingdom.ChunkKey chunk,int minY,int v){
        if(v<0||v>POSITION_MASK)throw new IllegalArgumentException("Invalid fragment coordinate");
        return new Pos(Math.addExact(Math.multiplyExact(chunk.x(),16),v&15),
            Math.addExact(minY,v>>>8),Math.addExact(Math.multiplyExact(chunk.z(),16),(v>>>4)&15));
    }
    public static int masonry(SeededKingdom.ChunkKey chunk,int minY,Pos p,StoneArchitecture.Stone material){
        return position(chunk,minY,p)|(material.ordinal()<<POSITION_BITS);
    }
    public static Map<Pos,StoneArchitecture.Stone> masonry(SeededKingdom.ChunkKey chunk,int minY,int[] data){
        if(data.length>MAX_POSITIONS)throw new IllegalArgumentException("Oversized masonry array");
        var result=new HashMap<Pos,StoneArchitecture.Stone>();
        var materials=StoneArchitecture.Stone.values();
        for(int v:data){
            int m=v>>>POSITION_BITS;
            if(m>=materials.length||result.put(decode(chunk,minY,v&POSITION_MASK),materials[m])!=null)
                throw new IllegalArgumentException("Invalid masonry data");
        }
        return result;
    }
    public static int[] positions(SeededKingdom.ChunkKey chunk,int minY,Set<Pos> points){
        return points.stream().mapToInt(p->position(chunk,minY,p)).sorted().toArray();
    }
    public static Set<Pos> positions(SeededKingdom.ChunkKey chunk,int minY,int[] data){
        if(data.length>MAX_POSITIONS)throw new IllegalArgumentException("Oversized coordinate array");
        var result=new HashSet<Pos>();
        for(int v:data)if(!result.add(decode(chunk,minY,v)))throw new IllegalArgumentException("Duplicate fragment coordinate");
        return result;
    }
}
