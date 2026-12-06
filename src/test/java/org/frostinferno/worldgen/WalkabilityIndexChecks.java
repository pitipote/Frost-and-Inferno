package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

public final class WalkabilityIndexChecks {
    public static void main(String[] args) {
        var rng=new SplittableRandom(72631);
        for(int i=0;i<100;i++){
            int ox=rng.nextInt(-29000000,29000000),oz=rng.nextInt(-29000000,29000000),oy=rng.nextInt(-1024,900);
            int w=rng.nextInt(7,22),d=rng.nextInt(7,22);
            var b=new HashMap<Pos,Stone>();
            var blocked=new HashSet<Pos>();
            for(int x=0;x<w;x++)for(int z=0;z<d;z++){
                int y=oy+(x/3)%4;
                if(rng.nextInt(12)!=0)b.put(new Pos(ox+x,y,oz+z),Stone.STONE_BRICKS);
                if(rng.nextInt(8)==0)b.put(new Pos(ox+x,y+1,oz+z),Stone.DEEPSLATE_BRICKS);
                if(rng.nextInt(12)==0)b.put(new Pos(ox+x,y+2,oz+z),Stone.DEEPSLATE_TILES);
                if(rng.nextInt(9)==0)blocked.add(new Pos(ox+x,y+3,oz+z));
                if(rng.nextInt(4)==0)b.put(new Pos(ox+x,y+7,oz+z),Stone.STONE_BRICKS);
            }
            var root=new Pos(ox,oy,oz);
            b.put(root,Stone.STONE_BRICKS);
            CaveSurvey.Terrain t=(x,y,z)->blocked.contains(new Pos(x,y,z))?CaveSurvey.Material.BLOCKED:CaveSurvey.Material.AIR;
            var expected=Walkability.reachableSparse(b,t,root);
            var actual=Walkability.reachableDense(b,t,root);
            if(!expected.equals(actual))throw new AssertionError("Indexed audit differs from reference graph "+i);
        }
        var p=MonumentalPalace.generate(new MonumentalPalace.Spec(-1300,-500,700,108,74,200,42));
        CaveSurvey.Terrain air=(x,y,z)->CaveSurvey.Material.AIR;
        long start=System.nanoTime();
        var reference=Walkability.reachableSparse(p.masonry(),air,p.entrance());
        long old=(System.nanoTime()-start)/1000000;start=System.nanoTime();
        var indexed=Walkability.reachableDense(p.masonry(),air,p.entrance());
        long fresh=(System.nanoTime()-start)/1000000;
        if(!reference.equals(indexed)||!indexed.containsAll(p.landings()))throw new AssertionError("Indexed palace graph mismatch");
        System.out.println("WALKABILITY_INDEX_PASS randomized=100 palaceBlocks="+p.masonry().size()+" floors="+indexed.size()+" sparseMs="+old+" indexedMs="+fresh);
    }
}
