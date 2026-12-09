package org.silentcrown.sentinel;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;
public final class SentinelMod implements ModInitializer {
 public static Identifier id(String path){return Identifier.fromNamespaceAndPath("stone_sentinel",path);}
 public static final ResourceKey<EntityType<?>> ENTITY_KEY=ResourceKey.create(Registries.ENTITY_TYPE,id("buried_sentinel"));
 public static final EntityType<SentinelEntity> SENTINEL=Registry.register(BuiltInRegistries.ENTITY_TYPE,ENTITY_KEY,EntityType.Builder.<SentinelEntity>of(SentinelEntity::new,MobCategory.MONSTER).sized(1.7f,2.45f).eyeHeight(2.05f).clientTrackingRange(10).build(ENTITY_KEY));
 public static final ResourceKey<Item> KEY_ID=ResourceKey.create(Registries.ITEM,id("ancient_key"));
 public static final Item ANCIENT_KEY=Registry.register(BuiltInRegistries.ITEM,KEY_ID,new Item(new Item.Properties().setId(KEY_ID)));
 public static final ResourceKey<Item> EGG_ID=ResourceKey.create(Registries.ITEM,id("buried_sentinel_spawn_egg"));
 public static final Item EGG=Registry.register(BuiltInRegistries.ITEM,EGG_ID,new SpawnEggItem(new Item.Properties().setId(EGG_ID).spawnEgg(SENTINEL)));
 public static final ResourceKey<EntityType<?>> BOSS_KEY=ResourceKey.create(Registries.ENTITY_TYPE,id("crownless_sovereign"));
 public static final EntityType<SovereignEntity> BOSS=Registry.register(BuiltInRegistries.ENTITY_TYPE,BOSS_KEY,EntityType.Builder.<SovereignEntity>of(SovereignEntity::new,MobCategory.MONSTER).sized(2.6f,4.6f).eyeHeight(3.75f).clientTrackingRange(16).build(BOSS_KEY));
 public static final ResourceKey<Item> HEART_ID=ResourceKey.create(Registries.ITEM,id("crownheart"));
 public static final Item HEART=Registry.register(BuiltInRegistries.ITEM,HEART_ID,new CrownheartItem(new Item.Properties().setId(HEART_ID).stacksTo(1)));
 public static final ResourceKey<Item> BOSS_EGG_ID=ResourceKey.create(Registries.ITEM,id("sovereign_spawn_egg"));
 public static final Item BOSS_EGG=Registry.register(BuiltInRegistries.ITEM,BOSS_EGG_ID,new SpawnEggItem(new Item.Properties().setId(BOSS_EGG_ID).spawnEgg(BOSS)));
 @Override public void onInitialize(){
 SovereignSounds.init();
 FabricDefaultAttributeRegistry.register(BOSS,SovereignEntity.attributes());
 CrownRitual.register();
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries->entries.accept(BOSS_EGG));
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries->entries.accept(HEART));
 FabricDefaultAttributeRegistry.register(SENTINEL,SentinelEntity.attributes());
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries->entries.accept(EGG));
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries->entries.accept(ANCIENT_KEY));
 }
}