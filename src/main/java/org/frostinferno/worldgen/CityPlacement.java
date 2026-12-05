package org.frostinferno.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

/** Applies one validated piece only to the chunk currently being generated.
 * A conflicting chunk is left unchanged; this is not a cross-chunk transaction.
 */
public final class CityPlacement {
    private CityPlacement() {}
    public static boolean naturalRock(BlockState s) {
        return s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.GRANITE)
            ||s.is(Blocks.DIORITE)||s.is(Blocks.ANDESITE)||s.is(Blocks.TUFF)||s.is(Blocks.CALCITE);
    }
    private static BlockState material(StoneArchitecture.Stone stone) {
        return switch(stone) {
            case DEEPSLATE_BRICKS -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            case DEEPSLATE_TILES -> Blocks.DEEPSLATE_TILES.defaultBlockState();
            case POLISHED_DEEPSLATE -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            case STONE_BRICKS -> Blocks.STONE_BRICKS.defaultBlockState();
            case CHISELED_STONE_BRICKS -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            case COBBLED_DEEPSLATE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        };
    }
    private static boolean valid(ChunkAccess c,StoneArchitecture.Pos p) {
        int x0=c.getPos().getMinBlockX(),z0=c.getPos().getMinBlockZ();
        return p.x()>=x0&&p.x()<x0+16&&p.z()>=z0&&p.z()<z0+16
            &&p.y()>=c.getMinY()+8&&p.y()<c.getMinY()+c.getHeight()-8
            &&p.y()<=c.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,p.x()-x0,p.z()-z0)-24;
    }
    private static BlockPos position(StoneArchitecture.Pos p) {return new BlockPos(p.x(),p.y(),p.z());}
    private static boolean dryAir(ChunkAccess c,StoneArchitecture.Pos p) {
        if(!valid(c,p))return false;
        BlockState s=c.getBlockState(position(p));return s.isAir()&&s.getFluidState().isEmpty();
    }
    public static boolean place(ChunkAccess c,MegacaveField.Cavern cave) {
        if(Boolean.getBoolean("frostinferno.disableCities"))return false;
        int cx=Math.floorDiv(c.getPos().getMinBlockX(),16),cz=Math.floorDiv(c.getPos().getMinBlockZ(),16);
        // All city geometry is within the central 120-block radius.
        if(Math.abs((long)cx*16+8-cave.x())>128||Math.abs((long)cz*16+8-cave.z())>128)return false;
        var found=CityBlueprint.piece(cave,cx,cz);
        if(found.isEmpty())return false;
        var piece=found.get();
        for(var p:piece.anchors()) {
            if(!valid(c,p))return false;
            BlockState s=c.getBlockState(position(p));if(!naturalRock(s)||!s.getFluidState().isEmpty())return false;
        }
        for(var p:piece.clearance())if(!dryAir(c,p))return false;
        for(var p:piece.blocks().keySet())if(!dryAir(c,p))return false;
        for(var e:piece.blocks().entrySet())c.setBlockState(position(e.getKey()),material(e.getValue()),0);
        return !piece.blocks().isEmpty();
    }
}
