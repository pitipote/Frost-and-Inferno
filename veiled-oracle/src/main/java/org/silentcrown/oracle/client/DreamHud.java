package org.silentcrown.oracle.client;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.silentcrown.oracle.OracleMod;
import static org.silentcrown.oracle.GazeRules.*;
/** Automatic fantasy spell art; no camera or mouse manipulation. */
public final class DreamHud {
 private static final Identifier RELEASE=OracleMod.id("textures/gui/release.png");
 private static final Identifier MIST=OracleMod.id("textures/gui/dream_mist.png");
 private static final Identifier STARS=OracleMod.id("textures/gui/dream_stars.png");
 private static final Identifier FRAME=OracleMod.id("textures/gui/dream_frame.png");
 public static void register(){HudElementRegistry.attachElementBefore(VanillaHudElements.HOTBAR,OracleMod.id("dream_visual"),DreamHud::draw);}
 private static Object lastPlayer;
 private static float smoothed=0;
 private static int lastTick=-1;
 private static int tint(double alpha){return ((int)Math.max(0,Math.min(255,alpha*255))<<24)|0xffffff;}
 private static void draw(GuiGraphicsExtractor g,DeltaTracker delta){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||!p.isAlive()){smoothed=0;lastPlayer=null;return;}
  if(mc.screen!=null)return;
  if(lastPlayer!=p){lastPlayer=p;smoothed=0;lastTick=p.tickCount;}
  var dream=p.getEffect(OracleMod.DREAMBOUND);var daze=p.getEffect(OracleMod.DAZED);
  var mark=p.getEffect(OracleMod.MARKED);
  var liberated=p.getEffect(OracleMod.LIBERATED);
  var puppet=p.getEffect(OracleMod.DREAM_PUPPET);
  if(dream==null&&daze==null&&mark==null&&liberated==null&&puppet==null&&smoothed<.005f)return;
  int w=g.guiWidth(),h=g.guiHeight();
  if(liberated!=null){
   double t=1-Math.min(1,liberated.getDuration()/36.0);
   double opacity=Math.sin(t*Math.PI)*.48;
   int size=(int)(Math.min(w,h)*(.8+.4*ease((float)t)*(mc.options.screenEffectScale().get())));
   g.blit(RenderPipelines.GUI_TEXTURED,RELEASE,(w-size)/2,(h-size)/2,0f,0f,size,size,256,256,256,256,tint(opacity));
  }
  float target=puppet!=null?.85f:dream!=null?.74f:(daze!=null?.22f+.07f*daze.getAmplifier():(mark!=null?.16f:0f));
  // Advance on game ticks, not the display frame rate.
  int dt=Math.max(0,Math.min(20,p.tickCount-lastTick));lastTick=p.tickCount;
  smoothed=smoothValue(smoothed,target,dt);
  double amount=smoothed*Math.max(0,Math.min(1,mc.options.screenEffectScale().get()));
  if(amount<.005)return;
  g.blit(RenderPipelines.GUI_TEXTURED,MIST,0,0,0f,0f,w,h,512,512,512,512,tint(amount));
  if(puppet!=null)g.blit(RenderPipelines.GUI_TEXTURED,FRAME,0,0,0f,0f,w,h,512,512,512,512,tint(.35*amount));
  if(mark!=null&&puppet==null)g.blit(RenderPipelines.GUI_TEXTURED,FRAME,0,0,0f,0f,w,h,512,512,512,512,tint(.18));

 }
}