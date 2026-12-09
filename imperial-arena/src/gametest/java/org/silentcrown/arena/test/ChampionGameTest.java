package org.silentcrown.arena.test;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.entity.EntitySpawnReason;
import org.silentcrown.arena.*;
import java.util.UUID;
public final class ChampionGameTest implements FabricClientGameTest{
 @Override public void runTest(ClientGameTestContext context){
  try(var world=context.worldBuilder().create()){
   context.waitTicks(60);var server=world.getServer();UUID[] id=new UUID[1];
   server.runCommand("gamemode creative @a");context.waitTicks(10);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();var b=ArenaMod.BOSS.create(l,EntitySpawnReason.TRIGGERED);if(b==null)throw new AssertionError("Boss creation failed");b.setPos(p.getX()+5,p.getY(),p.getZ());if(!l.addFreshEntity(b))throw new AssertionError("Boss spawn failed");id[0]=b.getUUID();});
   context.waitTicks(100);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||!b.isAlive()||b.action()==Combat.INTRO)throw new AssertionError("Boss awakening failed");b.setHealth(200);});
   context.waitTicks(85);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||b.stage()!=2)throw new AssertionError("Phase two failed");b.setHealth(95);});
   context.waitTicks(85);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||b.stage()!=3)throw new AssertionError("Phase three failed");System.out.println("AURELIAN_RUNTIME_PASS: awakening and both phase transitions");});
   server.runCommand("effect give @a minecraft:resistance 30 4 true");
   server.runCommand("gamemode survival @a");
   server.runCommand("effect give @a minecraft:saturation 30 4 true");
   context.waitTicks(10);
   int[] initial=new int[1];
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var b=(Champion)p.level().getEntity(id[0]);b.setPos(p.getX()+4,p.getY(),p.getZ());b.setTarget(p);initial[0]=b.tickCount;});
   context.waitTicks(18);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var b=(Champion)p.level().getEntity(id[0]);if(b.action()==Combat.IDLE||b.action()==Combat.TRANSITION)throw new AssertionError("No timely attack after target acquired");System.out.println("AURELIAN_REACTION_PASS: action="+b.action()+" timeline="+b.elapsed()+" world ticks="+(b.tickCount-initial[0]));});
  }
 }
}