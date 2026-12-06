package org.frostinferno.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import java.util.*;

/** A normal Minecraft structure start with deterministic, adaptive local pieces. */
public final class NativeKingdomStructure extends Structure {
    public static final MapCodec<NativeKingdomStructure> CODEC=simpleCodec(NativeKingdomStructure::new);
    public NativeKingdomStructure(StructureSettings settings){super(settings);}
    public static boolean enabled(){
        return Boolean.getBoolean("frostinferno.nativeCities")&&!Boolean.getBoolean("frostinferno.disableCities")
            &&!Boolean.getBoolean("frostinferno.disableMegacaves");
    }
    @Override public StructureType<?> type(){return NativeKingdomTypes.STRUCTURE;}
    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        if(!enabled()||!(context.chunkGenerator() instanceof NoiseBasedChunkGenerator generator))return Optional.empty();
        if(NativeMonumentalPlan.enabled())return monumental(context,generator);
        var candidate=MegacaveField.candidateAt(context.seed(),context.chunkPos().getMinBlockX(),context.chunkPos().getMinBlockZ());
        if(candidate.isEmpty())return Optional.empty();
        var c=candidate.get();
        if(Math.floorDiv(c.x(),16)*16!=context.chunkPos().getMinBlockX()
            ||Math.floorDiv(c.z(),16)*16!=context.chunkPos().getMinBlockZ())return Optional.empty();
        var h=context.heightAccessor();
        var state=generator.createState(context.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET),
            context.randomState(),context.seed());
        var reservations=VanillaReservations.predict(context.registryAccess(),state,context.structureTemplateManager(),
            generator,context.randomState(),context.seed(),c,h);
        var plan=SeededKingdom.plan(c,h.getMinY(),h.getMinY()+h.getHeight()-1,
            (x,z)->generator.getBaseHeight(x,z,Heightmap.Types.OCEAN_FLOOR_WG,h,context.randomState()),reservations);
        if(plan.isEmpty()) {
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_NATIVE_EMPTY cave {},{}",c.x(),c.z());
            return Optional.empty();
        }
        var result=plan.get();
        if(Boolean.getBoolean("frostinferno.exportSeededPlan"))SeededCityPlacement.export(result);
        var palace=result.city().districts().getFirst().site();
        return Optional.of(new GenerationStub(new BlockPos(palace.x(),palace.y(),palace.z()),builder->{
            var keys=new ArrayList<>(result.fragments().keySet());
            keys.sort(Comparator.comparingInt(SeededKingdom.ChunkKey::x).thenComparingInt(SeededKingdom.ChunkKey::z));
            for(var key:keys)builder.addPiece(new NativeKingdomPiece(key,result.fragments().get(key)));
            if(Boolean.getBoolean("frostinferno.worldgenDebug"))
                org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_NATIVE_START cave {},{} districts={} blocks={} pieces={}",
                    c.x(),c.z(),result.city().districts().size(),result.city().geometry().blocks().size(),keys.size());
        }));
    }
    private Optional<GenerationStub> monumental(GenerationContext context,NoiseBasedChunkGenerator generator){
        var h=context.heightAccessor();
        int x=context.chunkPos().getMinBlockX(),z=context.chunkPos().getMinBlockZ();
        var profile=MonumentalCavern.candidate(context.seed(),x,z,h.getMinY(),h.getHeight());
        if(profile.isEmpty()||!MonumentalCavern.hasKingdom(profile.get()))return Optional.empty();
        var key=new SeededKingdom.ChunkKey(Math.floorDiv(x,16),Math.floorDiv(z,16));
        var sector=KingdomSectors.owner(profile.get().cavern(),key);
        if(!sector.start().equals(key)||Math.abs(sector.offsetX())>2||Math.abs(sector.offsetZ())>2)return Optional.empty();
        var result=NativeMonumentalPlan.plan(context,generator,profile.get());
        if(result.isEmpty())return Optional.empty();
        var pieces=result.get().sectors().get(sector);
        if(pieces==null||pieces.isEmpty())return Optional.empty();
        var keys=new ArrayList<>(pieces.keySet());
        keys.sort(Comparator.comparingInt(SeededKingdom.ChunkKey::x).thenComparingInt(SeededKingdom.ChunkKey::z));
        // A sector can own only air reservations or retained rock at the
        // edge of a bridge or excavated district. It still needs a start.
        var pivot=keys.stream().flatMap(k->KingdomSectors.positions(pieces.get(k)))
            .min(Comparator.comparingInt(StoneArchitecture.Pos::x).thenComparingInt(StoneArchitecture.Pos::y).thenComparingInt(StoneArchitecture.Pos::z));
        if(pivot.isEmpty())return Optional.empty();
        var p=pivot.get();
        return Optional.of(new GenerationStub(new BlockPos(p.x(),p.y(),p.z()),builder->{
            for(var k:keys)builder.addPiece(new NativeKingdomPiece(k,pieces.get(k)));
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_MONUMENTAL_SECTOR cave {},{} start {},{} pieces={}",
                profile.get().x(),profile.get().z(),key.x(),key.z(),keys.size());
        }));
    }

}
