package org.frostinferno.worldgen;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Protects native fragment positions against later decorations, including
 * features centered in neighboring chunks. All protection is confined to
 * worldgen; nothing intercepts ordinary player or server block changes. */
public final class NativeDecorationGuard {
    private NativeDecorationGuard(){}
    private static final ThreadLocal<Context> ACTIVE=new ThreadLocal<>();
    private record Protection(Map<Pos,BlockState> exact,Set<Pos> air,Set<Pos> rock,
        List<BoundingBox> vanilla,List<NativeKingdomPiece> pieces){}
    private static final class Context {
        final WorldGenLevel level;
        final StructureManager structures;
        final MegacaveField.Cavern cave;
        final MonumentalCavern.Field deepField;
        final SeededKingdom.SurfaceCaps caps;
        final int cx,cz,minY,maxY;
        final Map<SeededKingdom.ChunkKey,Protection> cache=new HashMap<>();
        Context(WorldGenLevel l,ChunkAccess chunk,StructureManager s,MegacaveField.Cavern cave,MonumentalCavern.Profile profile,SeededKingdom.SurfaceCaps caps){
            level=l;structures=s;this.cave=cave;
            cx=Math.floorDiv(chunk.getPos().getMinBlockX(),16);cz=Math.floorDiv(chunk.getPos().getMinBlockZ(),16);
            minY=chunk.getMinY();maxY=minY+chunk.getHeight()-1;
            this.caps=caps;
            deepField=profile==null?null:new MonumentalCavern.Field(profile,minY,maxY,caps::cap,(x,y,z)->false);
        }
        Protection forChunk(SeededKingdom.ChunkKey key) {
            return cache.computeIfAbsent(key,k->{
                var pos=new ChunkPos(k.x(),k.z());
                var exact=new HashMap<Pos,BlockState>();
                var air=new HashSet<Pos>();var rock=new HashSet<Pos>();
                var boxes=new ArrayList<BoundingBox>();var pieces=new ArrayList<NativeKingdomPiece>();
                for(var start:structures.startsForStructure(pos,s->true)) {
                    if(!start.isValid())continue;
                    if(start.getStructure() instanceof NativeKingdomStructure) {
                        for(var piece:start.getPieces())if(piece instanceof NativeKingdomPiece p&&p.owner().equals(k)) {
                            pieces.add(p);var f=p.fragment();
                            f.geometry().blocks().forEach((q,m)->exact.put(q,CityPlacement.material(m)));
                            f.rockWorks().excavations().forEach(q->exact.put(q,Blocks.CAVE_AIR.defaultBlockState()));
                            air.addAll(f.geometry().clearance());
                            rock.addAll(f.geometry().anchors());rock.addAll(f.rockWorks().retainedShell());
                        }
                    }else for(var piece:start.getPieces())boxes.add(piece.getBoundingBox());
                }
                return new Protection(exact,air,rock,boxes,pieces);
            });
        }
    }
    public static void begin(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,ChunkGenerator generator) {
        ACTIVE.remove();
        if((NativeKingdomStructure.enabled()||MonumentalCavern.enabled())&&level instanceof WorldGenRegion region
                &&region.getLevel().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)){
            int x=chunk.getPos().getMinBlockX(),z=chunk.getPos().getMinBlockZ();
            long seed=region.getLevel().getSeed();
            var profile=MonumentalCavern.enabled()?MonumentalCavern.candidate(seed,x,z,chunk.getMinY(),chunk.getHeight()):
                Optional.<MonumentalCavern.Profile>empty();
            if(MonumentalCavern.enabled()&&profile.isEmpty())return;
            var candidate=profile.isPresent()?profile.map(MonumentalCavern.Profile::cavern):MegacaveField.candidateAt(seed,x,z);
            if(candidate.isEmpty()||!(generator instanceof NoiseBasedChunkGenerator noise))return;
            var cave=candidate.get();
            if(Math.abs((long)x+8-cave.x())>cave.rx()*1.16+32||
               Math.abs((long)z+8-cave.z())>cave.rz()*1.16+32)return;
            var caps=WorldgenSurfaceCache.caps(noise,region.getLevel().getChunkSource().randomState(),chunk);
            if(profile.isPresent()){
                profile=MonumentalCavern.fitDepth(profile.get(),chunk.getMinY(),chunk.getMinY()+chunk.getHeight()-1,caps::cap);
                if(profile.isEmpty())return;
                cave=profile.get().cavern();
            }
            ACTIVE.set(new Context(level,chunk,structures,cave,profile.orElse(null),caps));
        }
    }
    private static boolean protectedVanilla(Protection protection,BlockPos p) {
        for(var b:protection.vanilla)
            if(p.getX()>=b.minX()-3&&p.getX()<=b.maxX()+3&&p.getY()>=b.minY()-3&&p.getY()<=b.maxY()+3
                &&p.getZ()>=b.minZ()-3&&p.getZ()<=b.maxZ()+3)return true;
        return false;
    }
    public static boolean permitsActive(BlockPos p,BlockState state){
        var ctx=ACTIVE.get();
        return ctx==null||!(ctx.level instanceof WorldGenRegion region)||permits(region,p,state);
    }
    public static boolean permits(WorldGenRegion region,BlockPos p,BlockState state) {
        var ctx=ACTIVE.get();
        if(ctx==null||ctx.level!=region)return true;
        // Only consult structure references in the normal writable generation
        // neighborhood; leave out-of-range handling to Minecraft itself.
        var c=ctx.cave;
        int cx=Math.floorDiv(p.getX(),16),cz=Math.floorDiv(p.getZ(),16);
        if(Math.abs(cx-ctx.cx)>1||Math.abs(cz-ctx.cz)>1)return true;
        if(Math.abs((long)p.getX()-c.x())>c.rx()*1.16+4||Math.abs((long)p.getZ()-c.z())>c.rz()*1.16+4
                ||Math.abs((long)p.getY()-c.y())>(ctx.deepField!=null?c.ry()+68:c.ry()*1.16+4))return true;
        var q=new Pos(p.getX(),p.getY(),p.getZ());
        var protection=ctx.forChunk(SeededKingdom.key(q));
        if(protectedVanilla(protection,p))return true;
        var exact=protection.exact.get(q);
        if(exact!=null)return exact.equals(state);
        if(protection.air.contains(q))return state.isAir();
        if(protection.rock.contains(q))return CityPlacement.naturalRock(state)&&state.getFluidState().isEmpty();
        // Vanilla springs and falling sediment must not refill the dry
        // cavern or undermine its inner/outer hydraulic skin. Preserve
        // features in vanilla structure volumes and outside the envelope.
        boolean unstable=!state.getFluidState().isEmpty()||state.is(Blocks.GRAVEL)||state.is(Blocks.SAND)||state.is(Blocks.RED_SAND);
        if(unstable){
            for(int[] d:new int[][]{{0,0,0},{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}){
                int x=p.getX()+d[0],y=p.getY()+d[1],z=p.getZ()+d[2];
                if(ctx.deepField!=null?ctx.deepField.inside(x,y,z):
                        ctx.caps.inside(c,x,y,z,ctx.minY,ctx.maxY))return false;
            }
        }
        return true;
    }
    public static void finish(WorldGenLevel level,ChunkAccess chunk) {
        var ctx=ACTIVE.get();
        try {
            if(ctx==null||ctx.level!=level)return;
            var key=new SeededKingdom.ChunkKey(Math.floorDiv(chunk.getPos().getMinBlockX(),16),
                Math.floorDiv(chunk.getPos().getMinBlockZ(),16));
            // Only the owning chunk may commit a fragment. Neighbor features
            // are constrained by permits(), never repaired via foreign writes.
            var protection=ctx.forChunk(key);
            for(var p:protection.pieces)p.stabilize(level,ctx.structures,q->false);
        }finally{ACTIVE.remove();}
    }
}
