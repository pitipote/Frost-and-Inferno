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
        if(NativeMonumentalPlan.enabled()){
            var key=new SeededKingdom.ChunkKey(x,z);
            return MonumentalCavern.candidate(state.getLevelSeed(),x*16,z*16,-1024,2048)
                .filter(MonumentalCavern::hasKingdom)
                .map(MonumentalCavern.Profile::cavern)
                .map(c->KingdomSectors.owner(c,key))
                .filter(s->s.start().equals(key)&&Math.abs(s.offsetX())<=2&&Math.abs(s.offsetZ())<=2).isPresent();
        }
        return MegacaveField.candidateAt(state.getLevelSeed(),x*16,z*16)
            .filter(c->Math.floorDiv(c.x(),16)==x&&Math.floorDiv(c.z(),16)==z).isPresent();
    }
    @Override public StructurePlacementType<?> type(){return NativeKingdomTypes.PLACEMENT;}
}
