package org.frostinferno.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.frostinferno.worldgen.MegacaveField;
import org.frostinferno.worldgen.MonumentalCavern;
import org.frostinferno.worldgen.CaveEnvelope;
import org.frostinferno.worldgen.CityPlacement;
import org.frostinferno.worldgen.CitySurveyCoordinator;
import org.frostinferno.worldgen.SeededCityPlacement;
import org.frostinferno.worldgen.WorldgenSurfaceCache;
import org.frostinferno.worldgen.NativeKingdomStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Experimental chunk-local carving pass after vanilla carvers, before decoration.
 * No neighbor chunk loads, world saves, renderer hooks or replacement of noise settings.
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class MegacaveCarverMixin {
    @Inject(method="applyCarvers", at=@At("TAIL"))
    private void frostinferno$carve(WorldGenRegion region,long seed,RandomState random,
            BiomeManager biomes,StructureManager structures,ChunkAccess chunk,CallbackInfo ci) {
        if(!region.getLevel().dimension().equals(Level.OVERWORLD)) return;
        if(chunk.isUpgrading() || chunk.isOldNoiseGeneration()) return;
        if(Boolean.getBoolean("frostinferno.disableMegacaves")) return;
        int x0=chunk.getPos().getMinBlockX(), z0=chunk.getPos().getMinBlockZ();
        var monumental=MonumentalCavern.enabled()?MonumentalCavern.candidate(seed,x0,z0,chunk.getMinY(),chunk.getHeight()):
            java.util.Optional.<MonumentalCavern.Profile>empty();
        if(MonumentalCavern.enabled()&&monumental.isEmpty())return;
        var candidate=monumental.isPresent()?monumental.map(MonumentalCavern.Profile::cavern):MegacaveField.candidateAt(seed,x0,z0);
        if(candidate.isEmpty()) return;
        var cave=candidate.get();
        if(x0>cave.x()+cave.rx()*1.16 || x0+15<cave.x()-cave.rx()*1.16 ||
           z0>cave.z()+cave.rz()*1.16 || z0+15<cave.z()-cave.rz()*1.16) return;
        var caps=monumental.isPresent()||NativeKingdomStructure.enabled()||SeededCityPlacement.enabled()?
            WorldgenSurfaceCache.caps((NoiseBasedChunkGenerator)(Object)this,random,chunk):null;
        if(monumental.isPresent()){
            monumental=MonumentalCavern.fitDepth(monumental.get(),chunk.getMinY(),
                chunk.getMinY()+chunk.getHeight()-1,caps::cap);
            if(monumental.isEmpty())return;
            cave=monumental.get().cavern();
        }
        // References also include distant/surface structures. Only protect starts intersecting
        // this chunk's underground carving interval; unrelated surface villages are harmless.
        int min=chunk.getMinY(), max=min+chunk.getHeight()-1;
        int extent=monumental.isPresent()?cave.ry()+64:(int)Math.ceil(cave.ry()*1.16);
        int low=Math.max(min+8,cave.y()-extent);
        int high=Math.min(max-8,cave.y()+extent);
        // The bounding box of an entire mineshaft can span many empty chunks.
        // Protect each real structure piece (plus a two-block shell), not empty space
        // inside the aggregate bounding box. Keep the same mask for masonry placement.
        if(high<low)return;
        boolean seeded=SeededCityPlacement.enabled();
        boolean nativeCities=NativeKingdomStructure.enabled();
        boolean dry=monumental.isPresent()||nativeCities||seeded||CitySurveyCoordinator.enabled()&&Boolean.getBoolean("frostinferno.dryMegacaves");
        final var fittedCave=cave;
        var deepField=monumental.isPresent()?new MonumentalCavern.Field(monumental.get(),min,max,caps::cap,(x,y,z)->false):null;
        var envelope=!dry?null:deepField!=null?new CaveEnvelope(x0,z0,low,high,deepField):
            new CaveEnvelope(x0,z0,low,high,(x,y,z)->caps==null?
                MegacaveField.shouldCarve(fittedCave,x,y,z,320,min,max):
                caps.inside(fittedCave,x,y,z,min,max));
        boolean[] protectedBlocks=new boolean[16*16*chunk.getHeight()];
        boolean[] structureSkin=dry?new boolean[protectedBlocks.length]:null;
        int protectedCount=0;
        var starts=new java.util.ArrayList<>(structures.startsForStructure(chunk.getPos(),s->true));
        starts.addAll(chunk.getAllStarts().values());
        for(var start:starts) {
            if(!start.isValid()||start.getStructure() instanceof NativeKingdomStructure)continue;
            for(var piece:start.getPieces()) {
                var box=piece.getBoundingBox();
                int bx0=Math.max(x0,box.minX()-2),bx1=Math.min(x0+15,box.maxX()+2);
                int bz0=Math.max(z0,box.minZ()-2),bz1=Math.min(z0+15,box.maxZ()+2);
                int by0=Math.max(min,box.minY()-2),by1=Math.min(max,box.maxY()+2);
                for(int y=by0;y<=by1;y++)for(int x=bx0;x<=bx1;x++)for(int z=bz0;z<=bz1;z++) {
                    int idx=(y-min)*256+(z-z0)*16+x-x0;
                    if(!protectedBlocks[idx]) {protectedBlocks[idx]=true;protectedCount++;}
                }
                if(dry)for(int y=Math.max(min,box.minY()-3);y<=Math.min(max,box.maxY()+3);y++)
                    for(int x=Math.max(x0,box.minX()-3);x<=Math.min(x0+15,box.maxX()+3);x++)
                        for(int z=Math.max(z0,box.minZ()-3);z<=Math.min(z0+15,box.maxZ()+3);z++)
                            structureSkin[(y-min)*256+(z-z0)*16+x-x0]=true;
            }
        }
        final java.util.function.Predicate<BlockPos> protectedAt=p->{
            int x=p.getX()-x0,z=p.getZ()-z0,y=p.getY()-min;
            return x<0||x>=16||z<0||z>=16||y<0||y>=chunk.getHeight()
                ||protectedBlocks[y*256+z*16+x];
        };
        if(protectedCount>0&&Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_PROTECTED_VOLUME chunk {},{} blocks={}",x0,z0,protectedCount);
        var pos=new BlockPos.MutableBlockPos();
        var air=Blocks.CAVE_AIR.defaultBlockState();
        int carved=0,sealed=0,drained=0;
        for(int dx=0;dx<16;dx++) for(int dz=0;dz<16;dz++) {
            int x=x0+dx,z=z0+dz;
            int surface=chunk.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,dx,dz);
            for(int y=low;y<=Math.min(high,surface-24);y++) {
                pos.set(x,y,z);
                if(protectedAt.test(pos))continue;
                if(dry) {
                    var zone=envelope.zone(x,y,z);
                    boolean outer=(nativeCities||monumental.isPresent())&&zone==CaveEnvelope.Zone.OUTSIDE&&envelope.outerSkin(x,y,z);
                    if(zone==CaveEnvelope.Zone.OUTSIDE&&!outer)continue;
                    BlockState state=chunk.getBlockState(pos);
                    // Only natural, non-waterlogged water/lava in newly generated chunks.
                    // Preserve protected structures and the deterministic solid cavern skin.
                    boolean fluid=state.is(Blocks.WATER)||state.is(Blocks.LAVA);
                    boolean skin=outer||zone==CaveEnvelope.Zone.SKIN||y>=surface-24
                        ||structureSkin[(y-min)*256+dz*16+dx];
                    if(skin) {
                        if(state.isAir()||fluid||((nativeCities||monumental.isPresent())&&(state.is(Blocks.GRAVEL)||state.is(Blocks.SAND)||state.is(Blocks.RED_SAND)))) {
                            chunk.setBlockState(pos,(y<0?Blocks.DEEPSLATE:Blocks.STONE).defaultBlockState(),0);
                            sealed++;
                        }
                    } else if(fluid||(frostinferno$carvable(state)&&state.getFluidState().isEmpty())) {
                        chunk.setBlockState(pos,air,0);
                        carved++;
                        if(fluid)drained++;
                    }
                } else {
                    BlockState state=chunk.getBlockState(pos);
                    if(!frostinferno$carvable(state)||!state.getFluidState().isEmpty())continue;
                    if(MegacaveField.shouldCarve(cave,x,y,z,surface,min,max)) {
                        chunk.setBlockState(pos,air,0);carved++;
                    }
                }
            }
        }
        if(dry&&(sealed>0||drained>0)&&Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_DRY_CAVE chunk {},{} sealed={} drained={}",x0,z0,sealed,drained);
        boolean placed=false;
        if(nativeCities||monumental.isPresent()) {
            // Native StructurePiece.postProcess owns architecture, if selected.
            // A natural monumental cavern must never fall back to legacy masonry.
        } else if(seeded)
            placed=SeededCityPlacement.place(region.getLevel(),(NoiseBasedChunkGenerator)(Object)this,random,chunk,cave,
                p->protectedAt.test(p)||structureSkin[(p.getY()-min)*256+(p.getZ()-z0)*16+p.getX()-x0]);
        else if(CitySurveyCoordinator.enabled())
            CitySurveyCoordinator.record(region.getLevel(),cave,x0,z0,min,chunk.getHeight(),protectedBlocks);
        else placed=CityPlacement.place(chunk,cave,protectedAt);
        if(Boolean.getBoolean("frostinferno.worldgenDebug")&&(carved>0||placed))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_WORLDGEN chunk {},{} carved={} city={}",x0,z0,carved,placed);
    }
    @org.spongepowered.asm.mixin.Unique
    private static boolean frostinferno$carvable(BlockState s) {
        return CityPlacement.naturalRock(s)||s.is(Blocks.GRAVEL)||s.is(Blocks.DIRT)
            ||s.is(Blocks.MAGMA_BLOCK)||s.is(Blocks.CLAY)||s.is(Blocks.MOSS_BLOCK)
            ||s.is(Blocks.BLUE_ICE)||s.is(Blocks.PACKED_ICE);
    }
}
