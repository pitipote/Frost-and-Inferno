package org.silentcrown.arena;
import java.util.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
/** Explicit creative construction, full collision preflight; place in batches. */
public final class ArenaBuilder {
 private static final Map<ServerLevel,Job> jobs=new HashMap<>();
 private record Job(ServerPlayer owner,BlockPos origin,List<ArenaPlan.Cell> cells,int[] cursor){}
 public static void register(){
  ServerLifecycleEvents.SERVER_STOPPING.register(s->jobs.clear());
  CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(Commands.literal("imperial_arena").executes(ctx->{
   ServerPlayer p=ctx.getSource().getPlayerOrException();
   if(!p.isCreative()){p.sendSystemMessage(Component.literal("Arena construction requires Creative mode."));return 0;}
   ServerLevel l=p.level();if(jobs.containsKey(l)){p.sendSystemMessage(Component.literal("An arena is already being built."));return 0;}
   BlockPos origin=p.blockPosition().above();
   var cells=ArenaPlan.create();jobs.put(l,new Job(p,origin,cells,new int[]{0,0}));
   p.sendSystemMessage(Component.literal("Checking a 97 × 81 × 26 block volume above your feet. Use a flat open area."));return 1;
  })));
  ServerTickEvents.END_LEVEL_TICK.register(ArenaBuilder::tick);
 }
 private static BlockState material(int n){return switch(n){
  case ArenaPlan.SAND->Blocks.SANDSTONE.defaultBlockState();case ArenaPlan.FLOOR->Blocks.SMOOTH_SANDSTONE.defaultBlockState();
  case ArenaPlan.TRIM->Blocks.CUT_SANDSTONE.defaultBlockState();case ArenaPlan.COLUMN->Blocks.QUARTZ_PILLAR.defaultBlockState();
  case ArenaPlan.ALTAR->Blocks.CHISELED_STONE_BRICKS.defaultBlockState();case ArenaPlan.LAMP->Blocks.SEA_LANTERN.defaultBlockState();
  default->Blocks.STONE_BRICKS.defaultBlockState();};}
 private static void tick(ServerLevel l){
  Job j=jobs.get(l);if(j==null)return;
  // Validate the entire interior too, preventing buried or obstructed arenas.
  int total=97*81*26;
  if(j.cursor[0]<total){
   for(int k=0;k<2000&&j.cursor[0]<total;k++){
    int i=j.cursor[0]++,x=i%97-48,z=(i/97)%81-40,y=i/(97*81);
    if(ArenaPlan.radius(x,z)>1)continue;
    BlockPos b=j.origin.offset(x,y,z);
    if(!l.getBlockState(b).isAir()){
     j.owner.sendSystemMessage(Component.literal("Arena cancelled before placement: occupied block at "+b.toShortString()));jobs.remove(l);return;
    }
   }
   if(j.cursor[0]>=total)j.owner.sendSystemMessage(Component.literal("Clear volume confirmed. Raising the amphitheatre..."));
   return;
  }
  for(int k=0;k<1200&&j.cursor[1]<j.cells.size();k++){
   var c=j.cells.get(j.cursor[1]++);BlockPos b=j.origin.offset(c.x(),c.y(),c.z());
   if(l.getBlockState(b).isAir())l.setBlock(b,material(c.material()),2);
  }
  if(j.cursor[1]>=j.cells.size()){
   jobs.remove(l);
   if(j.owner.level()==l)j.owner.connection.teleport(j.origin.getX()+.5,j.origin.getY()+1,j.origin.getZ()+.5,j.owner.getYRot(),j.owner.getXRot());
   j.owner.sendSystemMessage(Component.literal("Amphitheatre built: "+j.cells.size()+" blocks planned. Right-click the central altar with an Imperial Seal to fight."));
  }
 }
}