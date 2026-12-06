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
        final int cx,cz,minY,maxY;
        final Map<SeededKingdom.ChunkKey,Protection> cache=new HashMap<>();
        Context(WorldGenLevel l,ChunkAccess chunk,StructureManager s,MegacaveField.Cavern cave){
            level=l;structures=s;this.cave=cave;
            cx=Math.floorDiv(chunk.getPos().getMinBlockX(),16);cz=Math.floorDiv(chunk.getPos().getMinBlockZ(),16);
            minY=chunk.getMinY();maxY=minY+chunk.getHeight()-1;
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
    public static void begin(WorldGenLevel level,ChunkAccess chunk,StructureManager structures) {
        ACTIVE.remove();
        if(NativeKingdomStructure.enabled()&&level instanceof WorldGenRegion region
                &&region.getLevel().dimension().equals(net.minecraft.world.level.Level.OVERWORLD))
            MegacaveField.candidateAt(region.getLevel().getSeed(),chunk.getPos().getMinBlockX(),chunk.getPos().getMinBlockZ())
                .filter(c->Math.abs((long)chunk.getPos().getMinBlockX()+8-c.x())<=c.rx()*1.16+32
                    &&Math.abs((long)chunk.getPos().getMinBlockZ()+8-c.z())<=c.rz()*1.16+32)
                .ifPresent(c->ACTIVE.set(new Context(level,chunk,structures,c)));
    }
    private static boolean protectedVanilla(Protection protection,BlockPos p) {
        for(var b:protection.vanilla)
            if(p.getX()>=b.minX()-3&&p.getX()<=b.maxX()+3&&p.getY()>=b.minY()-3&&p.getY()<=b.maxY()+3
                &&p.getZ()>=b.minZ()-3&&p.getZ()<=b.maxZ()+3)return true;
        return false;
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
                ||Math.abs((long)p.getY()-c.y())>c.ry()*1.16+4)return true;
        var q=new Pos(p.getX(),p.getY(),p.getZ());
        var protection=ctx.forChunk(SeededKingdom.key(q));
        if(protectedVanilla(protection,p))return true;
        var exact=protection.exact.get(q);
        if(exact!=null)return exact.equals(state);
        if(protection.air.contains(q))return state.isAir();
        if(protection.rock.contains(q))return CityPlacement.naturalRock(state)&&state.getFluidState().isEmpty();
        // Vanilla springs and fluid-bearing features must not refill the dry
        // megacave. Do not prohibit fluids outside its deterministic envelope.
        if(!state.getFluidState().isEmpty()&&MegacaveField.shouldCarve(c,p.getX(),p.getY(),p.getZ(),
                320,ctx.minY,ctx.maxY))return false;
        return true;
    }
    public static void finish(WorldGenLevel level,ChunkAccess chunk) {
        var ctx=ACTIVE.get();
        try {
            if(ctx==null||ctx.level!=level)return;
            var key=new SeededKingdom.ChunkKey(Math.floorDiv(chunk.getPos().getMinBlockX(),16),
                Math.floorDiv(chunk.getPos().getMinBlockZ(),16));
            // Vanilla features may write into the immediate neighbor chunks,
            // including bulk ore writes that do not call WorldGenRegion.setBlock.
            // Revalidate native pieces within this same writable worldgen region.
            // No saved/full chunks or distant chunks are requested.
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++) {
                var neighbor=new SeededKingdom.ChunkKey(key.x()+dx,key.z()+dz);
                if(Math.abs(neighbor.x()-Math.floorDiv(ctx.cave.x(),16))>7||
                   Math.abs(neighbor.z()-Math.floorDiv(ctx.cave.z(),16))>7)continue;
                var protection=ctx.forChunk(neighbor);
                for(var p:protection.pieces)p.stabilize(level,ctx.structures,q->false);
            }
        }finally{ACTIVE.remove();}
    }
}
