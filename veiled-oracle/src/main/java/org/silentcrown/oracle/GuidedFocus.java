package org.silentcrown.oracle;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
/** Explicit, creative-only guided relaxation. Not a hostile attack or a player-control mechanic. */
public final class GuidedFocus {
 private static final int END=1500;
 private static final int[] TIMES={0,220,460,700,940,1200};
 private static final String[] TEXT={
  "Exercice facultatif de relaxation. Vous pouvez arrêter à tout moment.",
  "Si vous le souhaitez, observez un point confortable, ou regardez ailleurs.",
  "Respirez naturellement, sans modifier votre rythme. Relâchez vos épaules si cela vous convient.",
  "Imaginez un lieu tranquille. Vous pouvez simplement remarquer les détails qui vous plaisent.",
  "Prenez ce moment de calme comme vous le souhaitez. Vous restez libre de bouger et de vous arrêter.",
  "Revenez à votre environnement. Bougez vos mains, regardez autour de vous. Fin de l'exercice."
 };
 private record Session(ServerLevel level,Vec3 origin,int start){}
 private static final Map<UUID,Session> active=new HashMap<>();
 private static final Map<UUID,Integer> confirm=new HashMap<>();
 public static void register(){ServerTickEvents.END_LEVEL_TICK.register(GuidedFocus::tick);}
 public static void toggle(ServerPlayer p){
  if(active.containsKey(p.getUUID())){stop(p,"Exercice arrêté.");return;}
  if(!p.isCreative()||!p.isAlive()||!p.getOffhandItem().is(OracleMod.LENS))return;
  if(!(p.level() instanceof ServerLevel level))return;
  boolean nearby=!level.getEntitiesOfClass(OracleEntity.class,p.getBoundingBox().inflate(9),e->e.isAlive()&&e.action()==GazeRules.IDLE&&e.getTarget()==null&&p.hasLineOfSight(e)).isEmpty();
  if(!nearby){p.sendOverlayMessage(Component.literal("Creative mode: stand near an idle Oracle to start."));return;}
  int now=p.tickCount;
  Integer previous=confirm.remove(p.getUUID());
  if(previous==null||now-previous>200||now<previous){
   confirm.put(p.getUUID(),now);
   p.sendOverlayMessage(Component.literal("Optional French relaxation audio (75 s). Right-click again to start. Move, remove lens or click again to stop."));
   return;
  }
  active.put(p.getUUID(),new Session(level,p.position(),now));
  cue(p,0);
 }
 private static void cue(ServerPlayer p,int n){
  p.sendOverlayMessage(Component.literal(TEXT[n]));
  var sound=OracleSounds.GUIDE[n];
  p.connection.send(new ClientboundSoundPacket(Holder.direct(sound),SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.65f,1f,p.getRandom().nextLong()));
 }
 private static void stop(ServerPlayer p,String text){
  active.remove(p.getUUID());confirm.remove(p.getUUID());
  for(var sound:OracleSounds.GUIDE)p.connection.send(new ClientboundStopSoundPacket(sound.location(),SoundSource.PLAYERS));
  p.sendOverlayMessage(Component.literal(text));
 }
 private static void tick(ServerLevel level){
  for(ServerPlayer p:level.players()){
   Session s=active.get(p.getUUID());if(s==null)continue;
   if(s.level()!=level||!p.isCreative()||!p.isAlive()||!p.getOffhandItem().is(OracleMod.LENS)||p.position().distanceToSqr(s.origin())>1.0){stop(p,"Exercice arrêté.");continue;}
   int elapsed=p.tickCount-s.start();
   if(elapsed<0||elapsed>=END){stop(p,"Exercice terminé.");continue;}
   for(int i=1;i<TIMES.length;i++)if(elapsed==TIMES[i])cue(p,i);
  }
  if(level.getGameTime()%100==0){active.entrySet().removeIf(e->e.getValue().level()==level&&level.players().stream().noneMatch(p->p.getUUID().equals(e.getKey())));if(confirm.size()>256)confirm.clear();}
 }
}