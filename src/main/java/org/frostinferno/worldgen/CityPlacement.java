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
    public static boolean excavatableRock(BlockState s) {
        return s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.GRANITE)
            ||s.is(Blocks.DIORITE)||s.is(Blocks.ANDESITE)||s.is(Blocks.TUFF)||s.is(Blocks.CALCITE)||livingGeologyRock(s);
    }
    /** Actual V4 strata, excluding bedrock, ores and constructed masonry. */
    public static boolean livingGeologyRock(BlockState s){
        return s.is(Blocks.BASALT)||s.is(Blocks.SMOOTH_BASALT)||s.is(Blocks.BLACKSTONE)
            ||s.is(Blocks.OBSIDIAN)||s.is(Blocks.DRIPSTONE_BLOCK);
    }
    public static boolean naturalRock(BlockState s) {
        return s.is(Blocks.STONE)||s.is(Blocks.DEEPSLATE)||s.is(Blocks.GRANITE)
            ||s.is(Blocks.DIORITE)||s.is(Blocks.ANDESITE)||s.is(Blocks.TUFF)||s.is(Blocks.CALCITE)||livingGeologyRock(s)||s.is(Blocks.RAW_IRON_BLOCK)||s.is(Blocks.RAW_COPPER_BLOCK)
            ||s.is(Blocks.COAL_ORE)||s.is(Blocks.DEEPSLATE_COAL_ORE)
            ||s.is(Blocks.IRON_ORE)||s.is(Blocks.DEEPSLATE_IRON_ORE)
            ||s.is(Blocks.COPPER_ORE)||s.is(Blocks.DEEPSLATE_COPPER_ORE)
            ||s.is(Blocks.GOLD_ORE)||s.is(Blocks.DEEPSLATE_GOLD_ORE)
            ||s.is(Blocks.REDSTONE_ORE)||s.is(Blocks.DEEPSLATE_REDSTONE_ORE)
            ||s.is(Blocks.LAPIS_ORE)||s.is(Blocks.DEEPSLATE_LAPIS_ORE)
            ||s.is(Blocks.DIAMOND_ORE)||s.is(Blocks.DEEPSLATE_DIAMOND_ORE)
            ||s.is(Blocks.EMERALD_ORE)||s.is(Blocks.DEEPSLATE_EMERALD_ORE);
    }
    static BlockState material(StoneArchitecture.Stone stone) {
        return switch(stone) {
            case DEEPSLATE_BRICKS -> Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            case DEEPSLATE_TILES -> Blocks.DEEPSLATE_TILES.defaultBlockState();
            case POLISHED_DEEPSLATE -> Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            case STONE_BRICKS -> Blocks.STONE_BRICKS.defaultBlockState();
            case CHISELED_STONE_BRICKS -> Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            case COBBLED_DEEPSLATE -> Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case CRACKED_DEEPSLATE_BRICKS -> Blocks.CRACKED_DEEPSLATE_BRICKS.defaultBlockState();
            case CRACKED_DEEPSLATE_TILES -> Blocks.CRACKED_DEEPSLATE_TILES.defaultBlockState();
            case TUFF_BRICKS -> Blocks.TUFF_BRICKS.defaultBlockState();
            case POLISHED_TUFF -> Blocks.POLISHED_TUFF.defaultBlockState();
            case DEEPSLATE_BRICK_SLAB -> Blocks.DEEPSLATE_BRICK_SLAB.defaultBlockState();
            case DEEPSLATE_BRICK_STAIRS -> Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
            case DEEPSLATE_BRICK_WALL -> Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState();
            case POLISHED_BASALT -> Blocks.POLISHED_BASALT.defaultBlockState();
            case CHISELED_TUFF -> Blocks.CHISELED_TUFF.defaultBlockState();
            case ANVIL -> Blocks.ANVIL.defaultBlockState();
            case CAULDRON -> Blocks.CAULDRON.defaultBlockState();
            case SOUL_LANTERN -> Blocks.SOUL_LANTERN.defaultBlockState();
            case LANTERN -> Blocks.LANTERN.defaultBlockState();
            case POLISHED_BLACKSTONE_BRICKS -> Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            case CHISELED_POLISHED_BLACKSTONE -> Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
            case POLISHED_ANDESITE -> Blocks.POLISHED_ANDESITE.defaultBlockState();
            case CHISELED_TUFF_BRICKS -> Blocks.CHISELED_TUFF_BRICKS.defaultBlockState();
            case SMOOTH_STONE -> Blocks.SMOOTH_STONE.defaultBlockState();
            case DEEPSLATE_TILE_SLAB -> Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
            case POLISHED_BLACKSTONE_BRICK_WALL -> Blocks.POLISHED_BLACKSTONE_BRICK_WALL.defaultBlockState();
            case STONE_BRICK_SLAB -> Blocks.STONE_BRICK_SLAB.defaultBlockState();
            case IRON_BARS -> Blocks.IRON_BARS.defaultBlockState();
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
    private static boolean reject(ChunkAccess c,String reason,StoneArchitecture.Pos p) {
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            org.slf4j.LoggerFactory.getLogger("frostinferno").info("FROST_CITY_REJECT chunk {} reason={} at={} actual={}",c.getPos(),reason,p,valid(c,p)?c.getBlockState(position(p)):"outside bounds");
        return false;
    }
    public static boolean place(ChunkAccess c,MegacaveField.Cavern cave,java.util.function.Predicate<BlockPos> protectedAt) {
        if(Boolean.getBoolean("frostinferno.disableCities"))return false;
        int cx=Math.floorDiv(c.getPos().getMinBlockX(),16),cz=Math.floorDiv(c.getPos().getMinBlockZ(),16);
        // All city geometry is within the central 120-block radius.
        if(Math.abs((long)cx*16+8-cave.x())>128||Math.abs((long)cz*16+8-cave.z())>128)return false;
        var found=CityBlueprint.piece(cave,cx,cz);
        if(found.isEmpty())return false;
        var piece=found.get();
        var extensions=new java.util.HashSet<StoneArchitecture.Pos>();
        for(var p:piece.anchors()) {
            boolean supported=false;
            for(int d=0;d<=12;d++) {
                var q=new StoneArchitecture.Pos(p.x(),p.y()-d,p.z());
                if(!valid(c,q)||protectedAt.test(position(q)))return reject(c,"foundation outside safe bounds or intersects vanilla structure",q);
                BlockState s=c.getBlockState(position(q));
                if(naturalRock(s)&&s.getFluidState().isEmpty()) {supported=true;break;}
                if(!s.isAir()||!s.getFluidState().isEmpty()||piece.clearance().contains(q))
                    return reject(c,"foundation blocked",q);
                extensions.add(q);
            }
            if(!supported)return reject(c,"foundation lacks rock",p);
        }
        for(var p:piece.clearance())if(protectedAt.test(position(p))||!dryAir(c,p))return reject(c,"clearance blocked or protected",p);
        for(var p:piece.blocks().keySet())if(protectedAt.test(position(p))||!dryAir(c,p))return reject(c,"masonry blocked or protected",p);
        for(var p:extensions)c.setBlockState(position(p),Blocks.POLISHED_DEEPSLATE.defaultBlockState(),0);
        for(var e:piece.blocks().entrySet())c.setBlockState(position(e.getKey()),material(e.getValue()),0);
        return !piece.blocks().isEmpty();
    }
}
