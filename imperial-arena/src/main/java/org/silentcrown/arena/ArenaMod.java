package org.silentcrown.arena;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Blocks;
public final class ArenaMod implements ModInitializer {
 public static Identifier id(String path){return Identifier.fromNamespaceAndPath("imperial_arena",path);}
 public static final ResourceKey<EntityType<?>> KEY=ResourceKey.create(Registries.ENTITY_TYPE,id("aurelian"));
 public static final EntityType<Champion> BOSS=Registry.register(BuiltInRegistries.ENTITY_TYPE,KEY,EntityType.Builder.<Champion>of(Champion::new,MobCategory.MONSTER).sized(1.95f,3.8f).eyeHeight(3.3f).clientTrackingRange(16).build(KEY));
 private static Item item(String n){var k=ResourceKey.create(Registries.ITEM,id(n));return Registry.register(BuiltInRegistries.ITEM,k,new Item(new Item.Properties().setId(k).stacksTo(1)));}
 public static final Item SEAL=item("imperial_seal"),LAUREL=item("victors_laurel");
 public static final ResourceKey<Item> EGG_KEY=ResourceKey.create(Registries.ITEM,id("aurelian_spawn_egg"));
 public static final Item EGG=Registry.register(BuiltInRegistries.ITEM,EGG_KEY,new SpawnEggItem(new Item.Properties().setId(EGG_KEY).spawnEgg(BOSS)));
 @Override public void onInitialize(){
  ArenaSounds.init();ArenaBuilder.register();FabricDefaultAttributeRegistry.register(BOSS,Champion.attributes());
  CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(e->e.accept(EGG));
  CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(e->{e.accept(SEAL);e.accept(LAUREL);});
  UseBlockCallback.EVENT.register((p,w,h,hit)->{
   if(p.isSpectator()||!p.getItemInHand(h).is(SEAL)||!w.getBlockState(hit.getBlockPos()).is(Blocks.CHISELED_STONE_BRICKS))return InteractionResult.PASS;
   if(!(w instanceof ServerLevel l))return InteractionResult.SUCCESS;
   if(!l.getEntitiesOfClass(Champion.class,p.getBoundingBox().inflate(96),x->x.isAlive()).isEmpty()){p.sendOverlayMessage(Component.literal("The champion already stands."));return InteractionResult.SUCCESS;}
   var boss=BOSS.create(l,EntitySpawnReason.TRIGGERED);if(boss==null)return InteractionResult.SUCCESS;
   var pos=hit.getBlockPos().above();boss.setPos(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
   if(l.noCollision(boss)&&l.addFreshEntity(boss)){if(!p.isCreative())p.getItemInHand(h).shrink(1);p.sendSystemMessage(Component.literal("AURELIAN — THE LAST IMPERATOR"));}
   return InteractionResult.SUCCESS;
  });
 }
}