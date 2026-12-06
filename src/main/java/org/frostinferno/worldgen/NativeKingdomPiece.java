package org.frostinferno.worldgen;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Chunk-owned piece saved in vanilla StructureStart NBT. It does not depend on
 * a process-global cache or a survey journal after the structure start is saved. */
public final class NativeKingdomPiece extends StructurePiece {
    private static final int VERSION=2;
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::y).thenComparingInt(Pos::z);
    private final SeededKingdom.Fragment fragment;
    private final SeededKingdom.ChunkKey chunk;
    private static Set<Pos> positions(SeededKingdom.Fragment f){
        var all=new HashSet<>(f.geometry().blocks().keySet());
        all.addAll(f.geometry().clearance());all.addAll(f.geometry().anchors());
        all.addAll(f.rockWorks().excavations());all.addAll(f.rockWorks().replacements());all.addAll(f.rockWorks().retainedShell());
        return all;
    }
    private static BoundingBox box(SeededKingdom.ChunkKey key,SeededKingdom.Fragment f) {
        var all=positions(f);
        if(all.isEmpty()||all.stream().anyMatch(p->!SeededKingdom.key(p).equals(key)))throw new IllegalArgumentException("Invalid fragment ownership");
        int lo=all.stream().mapToInt(Pos::y).min().orElseThrow(),hi=all.stream().mapToInt(Pos::y).max().orElseThrow();
        return new BoundingBox(key.x()*16,lo,key.z()*16,key.x()*16+15,hi,key.z()*16+15);
    }
    public NativeKingdomPiece(SeededKingdom.ChunkKey key,SeededKingdom.Fragment fragment) {
        super(NativeKingdomTypes.PIECE,0,box(key,fragment));
        this.fragment=fragment;chunk=key;
    }
    public NativeKingdomPiece(StructurePieceSerializationContext context,CompoundTag tag) {
        super(NativeKingdomTypes.PIECE,tag);
        int version=tag.getIntOr("Version",0);
        if(version!=1&&version!=VERSION)throw new IllegalArgumentException("Unsupported native fragment version");
        chunk=new SeededKingdom.ChunkKey(tag.getIntOr("ChunkX",0),tag.getIntOr("ChunkZ",0));
        int base=getBoundingBox().minY();
        if(version==VERSION){
            var masonry=FragmentEncoding.masonry(chunk,base,tag.getIntArray("Masonry").orElseThrow());
            java.util.function.Function<String,Set<Pos>> read=name->FragmentEncoding.positions(chunk,base,tag.getIntArray(name).orElseThrow());
            fragment=new SeededKingdom.Fragment(new CityBlueprint.Piece(masonry,read.apply("Clear"),read.apply("Anchors")),
                new CityBlueprint.RockWorks(read.apply("Cuts"),read.apply("Replaced"),read.apply("Shell")));
        }else {
            Map<Pos,StoneArchitecture.Stone> masonry=new HashMap<>();
            int[] values=tag.getIntArray("Masonry").orElseThrow();
            if(values.length%4!=0||values.length>262144)throw new IllegalArgumentException("Invalid native masonry data");
            for(int k=0;k<values.length;k+=4){
                var p=new Pos(values[k],values[k+1],values[k+2]);int m=values[k+3];
                if(m<0||m>=StoneArchitecture.Stone.values().length||
                    masonry.put(p,StoneArchitecture.Stone.values()[m])!=null)throw new IllegalArgumentException("Invalid native masonry");
            }
            fragment=new SeededKingdom.Fragment(new CityBlueprint.Piece(masonry,decode(tag,"Clear"),decode(tag,"Anchors")),
                new CityBlueprint.RockWorks(decode(tag,"Cuts"),decode(tag,"Replaced"),decode(tag,"Shell")));
        }
        var expected=box(chunk,fragment);var actual=getBoundingBox();
        if(expected.minX()!=actual.minX()||expected.maxX()!=actual.maxX()||expected.minZ()!=actual.minZ()
            ||expected.maxZ()!=actual.maxZ()||expected.minY()!=actual.minY()||expected.maxY()!=actual.maxY())
            throw new IllegalArgumentException("Native piece bounding box mismatch");
    }
    private static int[] encode(Set<Pos> positions) {
        int[] out=new int[positions.size()*3];int i=0;
        for(var p:positions.stream().sorted(ORDER).toList()){out[i++]=p.x();out[i++]=p.y();out[i++]=p.z();}
        return out;
    }
    private static Set<Pos> decode(CompoundTag tag,String name) {
        int[] a=tag.getIntArray(name).orElseThrow();
        if(a.length%3!=0||a.length>196608)throw new IllegalArgumentException("Invalid native fragment array");
        var result=new HashSet<Pos>();
        for(int i=0;i<a.length;i+=3)if(!result.add(new Pos(a[i],a[i+1],a[i+2])))throw new IllegalArgumentException("Duplicate fragment coordinate");
        return result;
    }
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag) {
        tag.putInt("Version",VERSION);tag.putInt("ChunkX",chunk.x());tag.putInt("ChunkZ",chunk.z());
        int base=getBoundingBox().minY();
        var b=fragment.geometry().blocks();
        int[] masonry=b.entrySet().stream().mapToInt(e->FragmentEncoding.masonry(chunk,base,e.getKey(),e.getValue())).sorted().toArray();
        tag.putIntArray("Masonry",masonry);
        tag.putIntArray("Clear",FragmentEncoding.positions(chunk,base,fragment.geometry().clearance()));
        tag.putIntArray("Anchors",FragmentEncoding.positions(chunk,base,fragment.geometry().anchors()));
        tag.putIntArray("Cuts",FragmentEncoding.positions(chunk,base,fragment.rockWorks().excavations()));
        tag.putIntArray("Replaced",FragmentEncoding.positions(chunk,base,fragment.rockWorks().replacements()));
        tag.putIntArray("Shell",FragmentEncoding.positions(chunk,base,fragment.rockWorks().retainedShell()));
    }
    SeededKingdom.ChunkKey owner(){return chunk;}
    SeededKingdom.Fragment fragment(){return fragment;}
    @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
            RandomSource random,BoundingBox clip,ChunkPos current,BlockPos pivot) {
        if(current.getMinBlockX()!=chunk.x()*16||current.getMinBlockZ()!=chunk.z()*16)return;
        // Already registered structure pieces must remain loadable even if a
        // new structure-generation option is disabled on a subsequent session.
        stabilize(level,structures,p->!clip.isInside(p));
    }
    void stabilize(WorldGenLevel level,StructureManager structures,java.util.function.Predicate<BlockPos> extraProtection) {
        var current=new ChunkPos(chunk.x(),chunk.z());
        var target=level.getChunk(chunk.x(),chunk.z());
        var protectedBoxes=new ArrayList<BoundingBox>();
        var starts=new ArrayList<>(structures.startsForStructure(current,s->!(s instanceof NativeKingdomStructure)));
        starts.addAll(target.getAllStarts().values());
        for(var start:starts)if(start.isValid()&&!(start.getStructure() instanceof NativeKingdomStructure))
            for(var p:start.getPieces())protectedBoxes.add(p.getBoundingBox());
        SeededCityPlacement.placeFragment(target,fragment,p->{
            if(extraProtection.test(p))return true;
            for(var b:protectedBoxes)if(p.getX()>=b.minX()-3&&p.getX()<=b.maxX()+3&&p.getY()>=b.minY()-3&&p.getY()<=b.maxY()+3
                    &&p.getZ()>=b.minZ()-3&&p.getZ()<=b.maxZ()+3) {
                if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                    org.slf4j.LoggerFactory.getLogger("frostinferno").warn("FROST_NATIVE_COLLISION pos={} vanillaBox={}",p,b);
                return true;
            }
            return false;
        },chunk.x()*16,chunk.z()*16);
    }
}
