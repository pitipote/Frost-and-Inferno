package org.silentcrown.arena.client;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import org.silentcrown.arena.*;
public final class ChampionRenderer extends MobRenderer<Champion,ChampionState,ChampionModel>{
 public ChampionRenderer(EntityRendererProvider.Context c){super(c,new ChampionModel(c.bakeLayer(ArenaClient.LAYER)),.95f);}
 @Override public ChampionState createRenderState(){return new ChampionState();}
 @Override public Identifier getTextureLocation(ChampionState s){return ArenaMod.id("textures/entity/aurelian_"+Math.max(1,s.phase)+".png");}
 @Override public void extractRenderState(Champion e,ChampionState s,float p){super.extractRenderState(e,s,p);s.action=e.action();s.phase=e.stage();s.elapsed=Math.min(Combat.duration(s.action,s.phase),e.elapsed()+p*Combat.rate(s.action,s.phase)/100f);}
}