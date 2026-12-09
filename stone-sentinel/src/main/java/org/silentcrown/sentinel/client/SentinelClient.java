package org.silentcrown.sentinel.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.silentcrown.sentinel.SentinelMod;
public final class SentinelClient implements ClientModInitializer {
 public static final ModelLayerLocation LAYER=new ModelLayerLocation(SentinelMod.id("buried_sentinel"),"main");
 @Override public void onInitializeClient(){ModelLayerRegistry.registerModelLayer(LAYER,SentinelModel::geometry);EntityRenderers.register(SentinelMod.SENTINEL,SentinelRenderer::new);}
}