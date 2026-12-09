package org.silentcrown.arena;
public final class Combat {
 public static final int IDLE=0,INTRO=1,SWEEP=2,THRUST=3,RAIN=4,QUAKE=5,DUEL=6,TRANSITION=7,CHARGE=8,GUARD=9,STAGGER=10,COUNTER=11;
 public static int phase(float health){return health>.65f?1:health>.30f?2:3;}
 public static int duration(int a,int p){return switch(a){case INTRO->85;case TRANSITION->65;case SWEEP->43;case THRUST->48;case RAIN->70;case QUAKE->64;case DUEL->66;case CHARGE->50;case GUARD->48;case STAGGER->42;case COUNTER->38;default->1;};}
 public static boolean exposed(int action,int elapsed){return action==STAGGER||action==QUAKE&&elapsed>=50||action==THRUST&&elapsed>=32||action==DUEL&&elapsed>=52||action==CHARGE&&elapsed>=36;}
 public static int recovery(int p){return p==1?7:p==2?4:2;}
 // Integer fixed-point animation clock: every event tick is visited, even at accelerated rates.
 public static int rate(int a,int p){return a==INTRO||a==TRANSITION?100:a==STAGGER?150:p==1?135:p==2?160:185;}
 public static int lockTick(int a){return switch(a){case SWEEP->12;case THRUST->18;case CHARGE->10;case DUEL->8;case COUNTER->4;case GUARD->8;default->0;};}
 public static int reaction(int phase,double distance,int last,int roll,boolean retreating){if(distance>7&&distance<=24&&retreating&&last!=CHARGE)return CHARGE; if(distance>6&&last==SWEEP)return THRUST;return choose(phase,distance,last,roll);}
 public static int choose(int phase,double d,int last,int roll){
  int[] pool=d<5.8?(phase==1?new int[]{SWEEP,THRUST,QUAKE}:new int[]{DUEL,SWEEP,QUAKE,CHARGE}):d>12?new int[]{RAIN,THRUST,CHARGE}:new int[]{THRUST,RAIN,CHARGE};
  for(int i=0;i<pool.length;i++){int a=pool[Math.floorMod(roll+i,pool.length)];if(a!=last)return a;}return THRUST;
 }
 public static boolean arc(double x,double z,double fx,double fz,double radius,double dot){double d=Math.hypot(x,z);return d<=radius&&(d<.01||(x*fx+z*fz)/d>=dot);}
 public static boolean lane(double x,double z,double fx,double fz,double len,double width){double a=x*fx+z*fz;return a>=0&&a<=len&&Math.abs(x*fz-z*fx)<=width;}
 public static boolean circle(double x,double z,double radius){return x*x+z*z<=radius*radius;}
 public static double ring(int tick){return Math.max(0,(tick-22)*.65);}
 public static boolean shock(double d,double y,int tick){return tick>=22&&tick<=49&&Math.abs(d-ring(tick))<=.95&&y<.85&&y> -1.5;}
 public static float scale(int p){return p==1?1:p==2?1.15f:1.32f;}
 public static float smooth(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
}