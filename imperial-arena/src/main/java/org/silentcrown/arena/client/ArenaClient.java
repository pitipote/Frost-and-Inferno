package org.silentcrown.arena.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.silentcrown.arena.ArenaMod;
public final class ArenaClient implements ClientModInitializer{
 public static final ModelLayerLocation LAYER=new ModelLayerLocation(ArenaMod.id("aurelian"),"main");
 @Override public void onInitializeClient(){ModelLayerRegistry.registerModelLayer(LAYER,ChampionModel::geometry);EntityRenderers.register(ArenaMod.BOSS,ChampionRenderer::new);}
}