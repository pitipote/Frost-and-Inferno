package org.silentcrown.oracle.client;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import org.silentcrown.oracle.*;
public final class OracleRenderer extends MobRenderer<OracleEntity,OracleState,OracleModel>{
 public OracleRenderer(EntityRendererProvider.Context ctx){super(ctx,new OracleModel(ctx.bakeLayer(OracleClient.LAYER)),.32f);}
 @Override public OracleState createRenderState(){return new OracleState();}
 @Override public Identifier getTextureLocation(OracleState state){return OracleMod.id("textures/entity/oracle.png");}
 @Override public void extractRenderState(OracleEntity e,OracleState s,float p){super.extractRenderState(e,s,p);s.action=e.action();s.intensity=e.intensity();s.elapsed=e.elapsed()+p;}
}