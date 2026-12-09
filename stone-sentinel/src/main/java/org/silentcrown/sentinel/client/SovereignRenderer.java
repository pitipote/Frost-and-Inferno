package org.silentcrown.sentinel.client;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import org.silentcrown.sentinel.*;
public final class SovereignRenderer extends MobRenderer<SovereignEntity,SovereignState,SovereignModel>{
 public SovereignRenderer(EntityRendererProvider.Context ctx){super(ctx,new SovereignModel(ctx.bakeLayer(SentinelClient.BOSS_LAYER)),1.35f);}
 @Override public SovereignState createRenderState(){return new SovereignState();}
 @Override public Identifier getTextureLocation(SovereignState state){return SentinelMod.id("textures/entity/sovereign_"+Math.max(1,state.phase)+".png");}
 @Override public void extractRenderState(SovereignEntity e,SovereignState s,float p){super.extractRenderState(e,s,p);s.action=e.action();s.elapsed=e.elapsed()+p;s.phase=e.stage();}
}