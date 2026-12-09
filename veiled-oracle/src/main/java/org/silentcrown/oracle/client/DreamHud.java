package org.silentcrown.oracle.client;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.silentcrown.oracle.OracleMod;
import org.silentcrown.oracle.GazeRules;
/** Optional, low-opacity game curse visualization. No camera, input, or post-processing changes. */
public final class DreamHud {
 public static void register(){HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR,OracleMod.id("dream_visual"),DreamHud::draw);}
 private static void draw(GuiGraphicsExtractor g,DeltaTracker delta){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.screen!=null||!p.isAlive()||!p.getOffhandItem().is(OracleMod.LENS))return;
  var dream=p.getEffect(OracleMod.DREAMBOUND);var daze=p.getEffect(OracleMod.DAZED);
  if(dream==null&&daze==null)return;
  int w=g.guiWidth(),h=g.guiHeight();
  float age=dream==null?0:Math.max(0,GazeRules.DREAM_TICKS-dream.getDuration());
  double amount=dream==null?.26:Math.min(1,age/24.0+.25)*Math.min(1,dream.getDuration()/20.0);
  // A bounded decorative spiral, kept translucent. Small wobble applies only to graphic.
  double time=(p.tickCount+delta.getGameTimeDeltaPartialTick(false))/20.0;
  double cx=w*.5+Math.sin(time*1.6)*w*.009*amount,cy=h*.5+Math.cos(time*1.3)*h*.009*amount;
  double radius=Math.min(w,h)*(.19+.54*amount);
  int alpha=(int)(70*amount),color=(alpha<<24)|0xA898C5;
  int thickness=Math.max(1,(int)(Math.min(w,h)*.006*amount));
  for(int arm=0;arm<2;arm++)for(int i=0;i<320;i++){
   double u=i/319.0,a=u*Math.PI*5+arm*Math.PI+time*.28;
   int x=(int)(cx+Math.cos(a)*radius*u),y=(int)(cy+Math.sin(a)*radius*u);
   if(x>=0&&x<w&&y>=0&&y<h)g.fill(x-thickness,y-thickness,x+thickness+1,y+thickness+1,color);
  }
  g.fill(0,0,w,h,((int)(20*amount)<<24)|0x35284E);
 }
}