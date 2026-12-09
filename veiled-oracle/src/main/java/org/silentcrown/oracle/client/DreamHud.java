package org.silentcrown.oracle.client;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.silentcrown.oracle.OracleMod;
/** Optional fantasy curse art. The camera, controls and settings remain unchanged. */
public final class DreamHud {
 private static final Identifier MIST=OracleMod.id("textures/gui/dream_mist.png");
 public static void register(){HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR,OracleMod.id("dream_visual"),DreamHud::draw);}
 private static void draw(GuiGraphicsExtractor g,DeltaTracker delta){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.screen!=null||!p.isAlive()||!p.getOffhandItem().is(OracleMod.LENS))return;
  var dream=p.getEffect(OracleMod.DREAMBOUND);var daze=p.getEffect(OracleMod.DAZED);
  if(dream==null&&daze==null)return;
  int w=g.guiWidth(),h=g.guiHeight();
  double amount=dream==null?.25+.13*daze.getAmplifier():Math.min(1,dream.getDuration()/20.0);
  int alpha=(int)(amount*180);int tint=(alpha<<24)|0xffffff;
  g.blit(RenderPipelines.GUI_TEXTURED,MIST,0,0,0f,0f,w,h,512,512,512,512,tint);
 }
}