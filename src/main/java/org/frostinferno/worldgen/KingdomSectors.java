package org.frostinferno.worldgen;

import java.util.*;

/** Shared deterministic city plan, multiple native starts. Vanilla structure
 * references search eight chunks from a start. A sector is at most 15x15
 * chunks and owned by its center, leaving one chunk of reference margin.
 * Sectors change storage ownership only; not a single architectural block
 * or street is altered at their boundaries.
 */
public final class KingdomSectors {
    public static final int RADIUS=7,SIDE=15;
    private KingdomSectors(){}
    public record Sector(int offsetX,int offsetZ,SeededKingdom.ChunkKey start) {}
    public static Sector owner(MegacaveField.Cavern cave,SeededKingdom.ChunkKey fragment) {
        int cx=Math.floorDiv(cave.x(),16),cz=Math.floorDiv(cave.z(),16);
        int sx=Math.floorDiv(fragment.x()-cx+RADIUS,SIDE);
        int sz=Math.floorDiv(fragment.z()-cz+RADIUS,SIDE);
        return new Sector(sx,sz,new SeededKingdom.ChunkKey(cx+sx*SIDE,cz+sz*SIDE));
    }
    static java.util.stream.Stream<StoneArchitecture.Pos> positions(SeededKingdom.Fragment f){
        return java.util.stream.Stream.of(f.geometry().blocks().keySet(),f.geometry().clearance(),
            f.geometry().anchors(),f.rockWorks().excavations(),f.rockWorks().replacements(),
            f.rockWorks().retainedShell()).flatMap(Collection::stream);
    }
    public static Map<Sector,Map<SeededKingdom.ChunkKey,SeededKingdom.Fragment>> split(SeededKingdom.Plan plan) {
        Map<Sector,Map<SeededKingdom.ChunkKey,SeededKingdom.Fragment>> result=new HashMap<>();
        for(var e:plan.fragments().entrySet()) {
            var key=e.getKey();var sector=owner(plan.cave(),key);
            if(Math.abs((long)key.x()-sector.start().x())>RADIUS||
               Math.abs((long)key.z()-sector.start().z())>RADIUS)
                throw new IllegalStateException("Fragment outside native reference radius");
            result.computeIfAbsent(sector,s->new HashMap<>()).put(key,e.getValue());
        }
        var immutable=new HashMap<Sector,Map<SeededKingdom.ChunkKey,SeededKingdom.Fragment>>();
        result.forEach((s,p)->immutable.put(s,Map.copyOf(p)));
        return Map.copyOf(immutable);
    }
    /** Enumerate candidate native starts whose owned square intersects a
     * rectangular chunk range. Order is independent of exploration. */
    public static List<Sector> covering(MegacaveField.Cavern cave,int minCX,int minCZ,int maxCX,int maxCZ) {
        if(minCX>maxCX||minCZ>maxCZ||(long)maxCX-minCX>256||(long)maxCZ-minCZ>256)
            throw new IllegalArgumentException("Invalid monumental sector extent");
        var first=owner(cave,new SeededKingdom.ChunkKey(minCX,minCZ));
        var last=owner(cave,new SeededKingdom.ChunkKey(maxCX,maxCZ));
        int cx=Math.floorDiv(cave.x(),16),cz=Math.floorDiv(cave.z(),16);
        List<Sector> sectors=new ArrayList<>();
        for(int x=first.offsetX();x<=last.offsetX();x++)for(int z=first.offsetZ();z<=last.offsetZ();z++)
            sectors.add(new Sector(x,z,new SeededKingdom.ChunkKey(cx+x*SIDE,cz+z*SIDE)));
        return List.copyOf(sectors);
    }
}
