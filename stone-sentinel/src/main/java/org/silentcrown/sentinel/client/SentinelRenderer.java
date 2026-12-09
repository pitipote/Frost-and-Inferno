package org.silentcrown.sentinel.client;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import org.silentcrown.sentinel.SentinelEntity;
import org.silentcrown.sentinel.SentinelMod;
public final class SentinelRenderer extends MobRenderer<SentinelEntity,SentinelState,SentinelModel>{
 public SentinelRenderer(EntityRendererProvider.Context ctx){super(ctx,new SentinelModel(ctx.bakeLayer(SentinelClient.LAYER)),.75f);}
 @Override public SentinelState createRenderState(){return new SentinelState();}
 @Override public Identifier getTextureLocation(SentinelState state){return SentinelMod.id("textures/entity/buried_sentinel.png");}
 @Override public void extractRenderState(SentinelEntity e,SentinelState s,float p){super.extractRenderState(e,s,p);s.action=e.action();s.elapsed=e.elapsed()+p;}
}