package org.silentcrown.oracle.client;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRenderers;
import org.silentcrown.oracle.OracleMod;
public final class OracleClient implements ClientModInitializer {
 public static final ModelLayerLocation LAYER=new ModelLayerLocation(OracleMod.id("oracle"),"main");
 @Override public void onInitializeClient(){ModelLayerRegistry.registerModelLayer(LAYER,OracleModel::geometry);EntityRenderers.register(OracleMod.ORACLE,OracleRenderer::new);DreamHud.register();}
}