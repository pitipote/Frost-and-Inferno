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
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();var b=ArenaMod.BOSS.create(l,EntitySpawnReason.TRIGGERED);if(b==null)throw new AssertionError("Boss creation failed");b.setPos(p.getX()+5,p.getY(),p.getZ());if(!l.addFreshEntity(b))throw new AssertionError("Boss spawn failed");id[0]=b.getUUID();});
   context.waitTicks(100);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||!b.isAlive()||b.action()==Combat.INTRO)throw new AssertionError("Boss awakening failed");b.setHealth(200);});
   context.waitTicks(85);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||b.stage()!=2)throw new AssertionError("Phase two failed");b.setHealth(95);});
   context.waitTicks(85);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();var x=p.level().getEntity(id[0]);if(!(x instanceof Champion b)||b.stage()!=3)throw new AssertionError("Phase three failed");System.out.println("AURELIAN_RUNTIME_PASS: awakening and both phase transitions");});
  }
 }
}