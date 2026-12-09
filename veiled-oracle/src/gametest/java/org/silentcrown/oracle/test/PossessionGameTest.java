package org.silentcrown.oracle.test;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.phys.Vec3;
import org.silentcrown.oracle.OracleMod;
import java.util.UUID;
public final class PossessionGameTest implements FabricClientGameTest{
 @Override public void runTest(ClientGameTestContext context){
  try(var world=context.worldBuilder().create()){
   context.waitTicks(60);
   var server=world.getServer();
   server.runCommand("gamemode survival @a");
   context.waitTicks(10);
   UUID[] target=new UUID[1];Vec3[] start=new Vec3[1];float[] hp=new float[1];
   server.runOnServer(s->{
    var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();
    p.getInventory().clearContent();p.getInventory().setItem(0,new ItemStack(Items.IRON_SWORD));p.getInventory().setSelectedSlot(0);
    var cow=EntityType.COW.create(l,EntitySpawnReason.TRIGGERED);
    if(cow==null)throw new AssertionError("Cannot create cow");
    start[0]=p.position();cow.setPos(p.getX()+4,p.getY(),p.getZ());cow.setNoAi(true);l.addFreshEntity(cow);target[0]=cow.getUUID();hp[0]=cow.getHealth();
    p.addEffect(new MobEffectInstance(OracleMod.DREAM_PUPPET,200,1,false,false,true));
   });
   context.waitTicks(70);
   server.runOnServer(s->{
    var p=s.getPlayerList().getPlayers().getFirst();var l=p.level();
    if(p.getInventory().getItem(0).is(Items.IRON_SWORD))throw new AssertionError("Sword still in inventory");
    if(l.getEntitiesOfClass(ItemEntity.class,p.getBoundingBox().inflate(12),i->i.getItem().is(Items.IRON_SWORD)).isEmpty())throw new AssertionError("Dropped sword missing");
    if(p.position().distanceTo(start[0])<.5)throw new AssertionError("No character movement");
    var entity=l.getEntity(target[0]);if(!(entity instanceof Animal cow)||cow.getHealth()>=hp[0])throw new AssertionError("No mob damage");
    System.out.println("POSSESSION_RUNTIME_PASS: item drop, movement and mob health verified");
   });
   context.waitTicks(150);
   server.runOnServer(s->{var p=s.getPlayerList().getPlayers().getFirst();if(p.hasEffect(OracleMod.DREAM_PUPPET))throw new AssertionError("Possession did not expire");System.out.println("POSSESSION_EXPIRY_PASS");});
  }
 }
}