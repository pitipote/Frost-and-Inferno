package org.frostinferno.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

/** Isolated visual playtest of the actual survival architecture algorithm.
 * No normal terrain, no neighboring world loads, and no artificial village.
 * Fixed profile makes successive builds directly comparable. */
public final class ArchitectureLab {
    private ArchitectureLab(){}
    static final MonumentalCavern.Profile PROFILE=new MonumentalCavern.Profile(0,-470,0,400,170,325,42);
    static MonumentalCavern.Field field(){
        return new MonumentalCavern.Field(PROFILE,-1024,1023,(x,z)->-160,(x,y,z)->false,true);
    }
    static SeededKingdom.Plan city(MonumentalCavern.Field field){
        return MonumentalKingdom.referenceLowerCity(ReferenceAcropolis.plan(field),field);
    }
    private static final class Plan {
        static final SeededKingdom.Plan CITY=city(field());
    }
    public static boolean matches(ChunkGenerator generator,LevelHeightAccessor height){
        return generator instanceof FlatLevelSource&&height.getMinY()==-1024&&height.getHeight()==2048;
    }
    public static void register(){
        ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{
            var world=server.overworld();
            if(!matches(world.getChunkSource().getGenerator(),world))return;
            var player=handler.player;
            if(!player.addTag("frostinferno_lab_arrived"))return;
            var site=Plan.CITY.city().districts().getFirst().site();
            player.teleportTo(site.x()+.5,site.y()+1.0,site.z()+.5);
        });
    }
    // Architecture-only is the default for this special flat-world lab.
    // The full cave field and city plan are unchanged. Restore physical
    // geology for comparison with -Dfrostinferno.labShowRock=true.
    public static boolean showRock(){return Boolean.getBoolean("frostinferno.labShowRock");}
    private static BlockState material(LabRockPalette.Rock rock){
        return switch(rock){
            case DEEPSLATE -> Blocks.DEEPSLATE.defaultBlockState();
            case TUFF -> Blocks.TUFF.defaultBlockState();
            case BASALT -> Blocks.BASALT.defaultBlockState();
            case ANDESITE -> Blocks.ANDESITE.defaultBlockState();
            case STONE -> Blocks.STONE.defaultBlockState();
            case BLACKSTONE -> Blocks.BLACKSTONE.defaultBlockState();
            case CALCITE -> Blocks.CALCITE.defaultBlockState();
        };
    }
    private static BlockState rockAt(int x,int y,int z){
        return material(LabRockPalette.column(PROFILE.seed(),x,z).at(y));
    }
    /** The outer solid body is bounded independently of the inner cave,
     * so all natural rock and excavated chambers remain genuine blocks,
     * and every distant chunk is genuinely empty. */
    public static void place(ChunkAccess chunk){
        int x0=chunk.getPos().getMinBlockX(),z0=chunk.getPos().getMinBlockZ();
        if(x0>PROFILE.rx()*1.25||x0+15<-PROFILE.rx()*1.25||
           z0>PROFILE.rz()*1.25||z0+15<-PROFILE.rz()*1.25)return;
        var field=field();
        var pos=new BlockPos.MutableBlockPos();
        var air=Blocks.AIR.defaultBlockState();
        if(showRock())for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            double rho=Math.hypot(x/(PROFILE.rx()*1.22),z/(PROFILE.rz()*1.22));
            var spans=field.intervals(x,z);
            if(rho>=1&&spans.isEmpty())continue;
            int extent=(int)Math.round((PROFILE.ry()+58)*Math.sqrt(Math.max(0,1-rho*rho)));
            int low=PROFILE.y()-extent,high=PROFILE.y()+extent;
            for(var c:spans){
                low=Math.min(low,c.floor()-18);high=Math.max(high,c.roof()+18);
            }
            var palette=LabRockPalette.column(PROFILE.seed(),x,z);
            for(int y=low;y<=high;y++){
                if(field.at(x,y,z)==CaveSurvey.Material.ROCK)
                    chunk.setBlockState(pos.set(x,y,z),material(palette.at(y)),0);
            }
        }
        var fragment=Plan.CITY.fragments().get(new SeededKingdom.ChunkKey(Math.floorDiv(x0,16),Math.floorDiv(z0,16)));
        if(fragment==null)return;
        // Exact same chunk fragments as the survival architecture, including
        // excavation, preserved rock shells, and supported furnishings.
        if(showRock())for(var p:fragment.geometry().anchors())chunk.setBlockState(pos.set(p.x(),p.y(),p.z()),rockAt(p.x(),p.y(),p.z()),0);
        if(showRock())for(var p:fragment.rockWorks().retainedShell())chunk.setBlockState(pos.set(p.x(),p.y(),p.z()),rockAt(p.x(),p.y(),p.z()),0);
        for(var p:fragment.rockWorks().excavations())chunk.setBlockState(pos.set(p.x(),p.y(),p.z()),air,0);
        for(var p:fragment.geometry().clearance())chunk.setBlockState(pos.set(p.x(),p.y(),p.z()),air,0);
        fragment.geometry().blocks().forEach((p,m)->chunk.setBlockState(pos.set(p.x(),p.y(),p.z()),CityPlacement.material(m),0));
    }
}
