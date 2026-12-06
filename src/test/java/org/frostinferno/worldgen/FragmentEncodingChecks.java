package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class FragmentEncodingChecks {
    public static void main(String[] args){
        var rng=new SplittableRandom(42);
        for(int i=0;i<100;i++){
            var chunk=new SeededKingdom.ChunkKey(rng.nextInt(-1800000,1800000),rng.nextInt(-1800000,1800000));
            int low=rng.nextInt(-2048,1024);
            var expected=new HashMap<Pos,StoneArchitecture.Stone>();
            for(int j=0;j<2048;j++){
                var p=new Pos(chunk.x()*16+rng.nextInt(16),low+rng.nextInt(4096),chunk.z()*16+rng.nextInt(16));
                expected.put(p,StoneArchitecture.Stone.values()[rng.nextInt(StoneArchitecture.Stone.values().length)]);
            }
            int[] packed=expected.entrySet().stream().mapToInt(e->FragmentEncoding.masonry(chunk,low,e.getKey(),e.getValue())).sorted().toArray();
            if(!FragmentEncoding.masonry(chunk,low,packed).equals(expected))throw new AssertionError("Masonry codec changed coordinates");
            if(!FragmentEncoding.positions(chunk,low,FragmentEncoding.positions(chunk,low,expected.keySet())).equals(expected.keySet()))
                throw new AssertionError("Mask codec changed coordinates");
            try{FragmentEncoding.masonry(chunk,low,new int[]{packed[0],packed[0]});throw new AssertionError("Duplicate accepted");}
            catch(IllegalArgumentException expectedError){}
            try{FragmentEncoding.position(chunk,low,new Pos(chunk.x()*16,low+4096,chunk.z()*16));throw new AssertionError("Overflow accepted");}
            catch(IllegalArgumentException expectedError){}
        }
        System.out.println("FRAGMENT_ENCODING_PASS 100 randomized chunk maps, negative coordinates, 4096-block vertical extent");
    }
}
