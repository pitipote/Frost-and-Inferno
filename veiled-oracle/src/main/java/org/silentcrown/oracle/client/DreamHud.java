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
 private static int tint(double alpha){return ((int)Math.max(0,Math.min(255,alpha*255))<<24)|0xffffff;}
 private static void draw(GuiGraphicsExtractor g,DeltaTracker delta){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.screen!=null||!p.isAlive())return;
  var dream=p.getEffect(OracleMod.DREAMBOUND);var daze=p.getEffect(OracleMod.DAZED);
  var mark=p.getEffect(OracleMod.MARKED);
  var liberated=p.getEffect(OracleMod.LIBERATED);
  if(dream==null&&daze==null&&mark==null&&liberated==null)return;
  int w=g.guiWidth(),h=g.guiHeight();
  if(liberated!=null){
   double t=1-Math.min(1,liberated.getDuration()/36.0);
   double opacity=Math.sin(t*Math.PI)*.8;
   int size=(int)(Math.min(w,h)*(.65+.9*ease((float)t)));
   g.blit(RenderPipelines.GUI_TEXTURED,RELEASE,(w-size)/2,(h-size)/2,0f,0f,size,size,256,256,256,256,tint(opacity));
  }
  if(dream==null&&daze==null&&mark==null)return;
  double age=dream==null?0:Math.max(0,BURST_TICKS-dream.getDuration());
  double amount=dream==null?(daze==null?.12:.20+.12*daze.getAmplifier()):Math.min(1,dream.getDuration()/18.0)*(.55+.45*ease((float)(age/20)));
  // Default-on spell animation. Reduced-motion mode retains static artwork.
  double motion=mc.options.screenEffectScale().get();
  double time=(p.tickCount+delta.getGameTimeDeltaPartialTick(false))/20.0;
  int dx=(int)(Math.sin(time*.6)*w*.015*motion),dy=(int)(Math.cos(time*.5)*h*.015*motion);
  g.fill(0,0,w,h,((int)(amount*50)<<24)|0x40335E);
  g.blit(RenderPipelines.GUI_TEXTURED,MIST,0,0,0f,0f,w,h,512,512,512,512,tint(amount));
  if(dream==null&&daze==null){
   g.blit(RenderPipelines.GUI_TEXTURED,FRAME,0,0,0f,0f,w,h,512,512,512,512,tint(.30));return;
  }
  if(dream!=null){
   int pad=Math.max(2,Math.min(w,h)/25);
   g.blit(RenderPipelines.GUI_TEXTURED,STARS,-pad+dx,-pad+dy,0f,0f,w+2*pad,h+2*pad,512,512,512,512,tint(amount*.82));
   g.blit(RenderPipelines.GUI_TEXTURED,FRAME,0,0,0f,0f,w,h,512,512,512,512,tint(amount*.85));
  }
 }
}