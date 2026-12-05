package org.frostinferno.worldgen;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

/** Register the codecs before data-pack structure registries are loaded. */
public final class NativeKingdomTypes {
    private NativeKingdomTypes(){}
    public static final StructureType<NativeKingdomStructure> STRUCTURE=()->NativeKingdomStructure.CODEC;
    public static final StructurePlacementType<NativeKingdomPlacement> PLACEMENT=()->NativeKingdomPlacement.CODEC;
    public static final StructurePieceType PIECE=NativeKingdomPiece::new;
    public static void register() {
        Registry.register(BuiltInRegistries.STRUCTURE_TYPE,Identifier.fromNamespaceAndPath("frostinferno","silent_crown"),STRUCTURE);
        Registry.register(BuiltInRegistries.STRUCTURE_PLACEMENT,Identifier.fromNamespaceAndPath("frostinferno","cavern_grid"),PLACEMENT);
        Registry.register(BuiltInRegistries.STRUCTURE_PIECE,Identifier.fromNamespaceAndPath("frostinferno","kingdom_fragment"),PIECE);
    }
}
