package org.silentcrown.oracle;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.SpawnEggItem;
public final class OracleMod implements ModInitializer {
 public static Identifier id(String path){return Identifier.fromNamespaceAndPath("veiled_oracle",path);}
 public static final ResourceKey<EntityType<?>> KEY=ResourceKey.create(Registries.ENTITY_TYPE,id("oracle"));
 public static final EntityType<OracleEntity> ORACLE=Registry.register(BuiltInRegistries.ENTITY_TYPE,KEY,EntityType.Builder.<OracleEntity>of(OracleEntity::new,MobCategory.MONSTER).sized(1.05f,1.65f).eyeHeight(1.42f).clientTrackingRange(16).build(KEY));
 public static final ResourceKey<Item> EGG_KEY=ResourceKey.create(Registries.ITEM,id("oracle_spawn_egg"));
 public static final Item EGG=Registry.register(BuiltInRegistries.ITEM,EGG_KEY,new SpawnEggItem(new Item.Properties().setId(EGG_KEY).spawnEgg(ORACLE)));
 public static final ResourceKey<Item> LENS_KEY=ResourceKey.create(Registries.ITEM,id("contemplation_lens"));
 public static final Item LENS=Registry.register(BuiltInRegistries.ITEM,LENS_KEY,new QuietLens(new Item.Properties().setId(LENS_KEY).stacksTo(1)));
 public static final ResourceKey<Block> RUNE_KEY=ResourceKey.create(Registries.BLOCK,id("puppet_rune"));
 public static final Block PUPPET_RUNE=Registry.register(BuiltInRegistries.BLOCK,RUNE_KEY,new Block(BlockBehaviour.Properties.of().setId(RUNE_KEY).strength(.4f).lightLevel(state->7)));
 public static final ResourceKey<Item> RUNE_ITEM_KEY=ResourceKey.create(Registries.ITEM,id("puppet_rune"));
 public static final Item RUNE_ITEM=Registry.register(BuiltInRegistries.ITEM,RUNE_ITEM_KEY,new BlockItem(PUPPET_RUNE,new Item.Properties().setId(RUNE_ITEM_KEY)));
 public static final Holder<MobEffect> POSSESSED=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("possessed"),new DreamboundEffect());
 public static final Holder<MobEffect> RUNIC_SNARE=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("runic_snare"),new DreamboundEffect());
 public static final Holder<MobEffect> ECHO_VEIL=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("echo_veil"),new DreamboundEffect());
 public static final Holder<MobEffect> DREAM_PUPPET=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("dream_puppet"),new DreamboundEffect());
 public static final Holder<MobEffect> DREAMBOUND=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("dreambound"),new DreamboundEffect());
 public static final Holder<MobEffect> MARKED=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("wraith_mark"),new DreamboundEffect());
 public static final Holder<MobEffect> LIBERATED=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("liberated"),new DreamboundEffect());
 public static final Holder<MobEffect> DAZED=Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,id("dazed"),new DreamboundEffect());
 @Override public void onInitialize(){
 OracleSounds.init();
 DreamTether.register();
 RemotePuppet.register();
 DreamEffects.register();
 ServerTickEvents.END_LEVEL_TICK.register(level->{
  for(var player:level.players()){
   if(player.tickCount%10!=0||!player.isAlive()||player.isCreative()||player.isSpectator())continue;
   if(!player.hasEffect(DAZED)&&!player.hasEffect(DREAMBOUND))continue;
   var nausea=player.getEffect(MobEffects.NAUSEA);
   if(nausea==null||nausea.getDuration()<=25)player.addEffect(new MobEffectInstance(MobEffects.NAUSEA,35,0,false,false,false));
  }
 });
 FabricDefaultAttributeRegistry.register(ORACLE,OracleEntity.attributes());
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(e->e.accept(EGG));
 CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(e->{e.accept(LENS);e.accept(RUNE_ITEM);});
 }
}