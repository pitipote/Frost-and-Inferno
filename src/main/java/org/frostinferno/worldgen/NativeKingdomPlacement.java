package org.frostinferno.worldgen;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import java.util.Optional;

/** Native structure-set placement preserving the existing rare cavern seed grid. */
public final class NativeKingdomPlacement extends StructurePlacement {
    public static final MapCodec<NativeKingdomPlacement> CODEC=MapCodec.unit(new NativeKingdomPlacement());
    public NativeKingdomPlacement() {super(Vec3i.ZERO,FrequencyReductionMethod.DEFAULT,1.0F,0,Optional.empty());}
    @Override protected boolean isPlacementChunk(ChunkGeneratorStructureState state,int x,int z) {
        if(!NativeKingdomStructure.enabled())return false;
        return MegacaveField.candidateAt(state.getLevelSeed(),x*16,z*16)
            .filter(c->Math.floorDiv(c.x(),16)==x&&Math.floorDiv(c.z(),16)==z).isPresent();
    }
    @Override public StructurePlacementType<?> type(){return NativeKingdomTypes.PLACEMENT;}
}
