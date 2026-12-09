package org.silentcrown.sentinel;
/** Shared pure combat rules. Timings are server ticks (20/s). */
public final class SovereignCombat {
 private SovereignCombat(){}
 public static final int IDLE=0, AWAKEN=1, CLEAVE=2, QUake=3, JUDGMENT=4, CROWNFALL=5, TRANSITION=6, ECLIPSE=7, CROSS=8, BEAM=9, PRISON=10;
 public static int duration(int a,int phase){return switch(a){case AWAKEN->90;case CLEAVE->42;case QUake->64;case JUDGMENT->50;case CROWNFALL->68;case TRANSITION->66;case ECLIPSE->76;case CROSS->54;case BEAM->94;case PRISON->88;default->1;};}
 public static int phase(float fraction){return fraction<=.30f?3:fraction<=.65f?2:1;}
 public static int recovery(int phase){return phase==3?5:phase==2?8:12;}
 public static boolean cleaveImpact(int t){return t==22;}
 public static boolean judgmentImpact(int t){return t==30;}
 public static boolean crownImpact(int t){return t==34;}
 public static boolean crossImpact(int t){return t==18||t==36;}
 public static double quakeRadius(int t){return (t-24)*.48;}
 public static boolean quakeActive(int t){return t>=24&&t<=54;}
 public static boolean eclipseImpact(int t){return t==34||t==57;}
 public static boolean insideArc(double dx,double dz,double fx,double fz,double radius,double minCos){
  double d=Math.hypot(dx,dz);return d<=radius&&(d<.01||(dx*fx+dz*fz)/d>=minCos);
 }
 public static boolean insideLane(double dx,double dz,double fx,double fz){double forward=dx*fx+dz*fz,side=Math.abs(dx*fz-dz*fx);return forward>=0&&forward<=17&&side<=1.65;}
 public static boolean insideRing(double d,double r,double tolerance){return Math.abs(d-r)<=tolerance;}
 public static int choose(int phase,double distance,int previous,int roll){
  int[] pool=distance>12?(phase==1?new int[]{BEAM,PRISON,JUDGMENT}:new int[]{BEAM,PRISON,CROWNFALL,ECLIPSE,BEAM})
  :distance>5?(phase==1?new int[]{BEAM,PRISON,JUDGMENT,QUake}:new int[]{BEAM,PRISON,CROWNFALL,ECLIPSE,QUake})
  :(phase==1?new int[]{CLEAVE,BEAM,PRISON,QUake}:phase==2?new int[]{CLEAVE,CROSS,PRISON,BEAM,QUake}:new int[]{CROSS,PRISON,BEAM,ECLIPSE,CROWNFALL});
  int i=Math.floorMod(roll,pool.length);for(int k=0;k<pool.length;k++){int candidate=pool[(i+k)%pool.length];if(candidate!=previous)return candidate;}return pool[i];
 }
 public static final int BEAM_LOCK=44,BEAM_FIRE=64,BEAM_END=75,PRISON_LOCK=20,PRISON_FIRE=34,PRISON_RELEASE=65;
 public static double beamRadius(int phase){return phase==3?1.55:1.25;}
 public static boolean beamActive(int t){return t>=BEAM_FIRE&&t<=BEAM_END;}
 public static boolean withinBeam(double x,double y,double z,double dx,double dy,double dz,double length,double radius){
  double dot=x*dx+y*dy+z*dz;if(dot<0||dot>length)return false;
  double a=x-dx*dot,b=y-dy*dot,c=z-dz*dot;return a*a+b*b+c*c<=radius*radius;
 }
 public static float beamDamage(int phase){return phase==3?44:phase==2?40:36;}
 public static float smooth(float v){v=Math.max(0,Math.min(1,v));return v*v*(3-2*v);}
}