package org.silentcrown.oracle;
public final class GazeRules {
 private GazeRules(){}
 public static final int IDLE=0,GAZE=1,WAVE=2,STRIKE=3,RECOVER=4;
 public static final int LANCE=5,SEAL=6,DASH=7;
 public static final int LANCE_LOCK=20,LANCE_FIRE=34,SEAL_LOCK=14,SEAL_FIRE=38,DASH_FIRE=20;
 public static boolean beamHit(double along,double sideSquared,double length){return along>=0&&along<=length&&sideSquared<=.85*.85;}
 public static boolean sealHit(double horizontalSquared,double height){return horizontalSquared<=2.4*2.4&&Math.abs(height)<=2.2;}
 public static int chooseAttack(int last,double distance,boolean marked,int count){
  if(!marked&&last!=GAZE&&count%3==0)return GAZE;
  if(distance<5.5&&last!=DASH)return DASH;
  if(distance>12&&last!=LANCE)return LANCE;
  return last==SEAL?LANCE:SEAL;
 }
 public static final int THRESHOLD=30;
 public static final double LOCK_RADIUS=24,AGGRO_RADIUS=32;
 public static int exposure(int old,boolean looking){return looking?Math.min(THRESHOLD,old+1):0;}
 public static boolean looking(double dot,double distance,boolean visible){return visible&&distance<=LOCK_RADIUS&&distance>=.1&&dot>=.94;}
 public static final int DAZE_THRESHOLD=10,DREAM_TICKS=60;
 public static boolean active(int t){return t>=1&&t<=98;}
 public static boolean hit(int before,int after){return before<THRESHOLD&&after==THRESHOLD;}
 public static boolean ring(double d,int t){return t>=20&&t<=44&&Math.abs(d-(t-20)*.4)<.75;}
 public static final int CYCLE=100, RESTRAIN=32, MAX_LINK=900;
 public static boolean restrained(int age){return Math.floorMod(age,CYCLE)<RESTRAIN;}
 public static boolean pull(int age){return Math.floorMod(age,CYCLE)==8||Math.floorMod(age,CYCLE)==20;}
 public static boolean release(boolean sourceKilled,boolean appleEaten){return sourceKilled||appleEaten;}
 public static final int BURST_TICKS=140,MIN_DELAY=300,MAX_DELAY=600;
 public static int manifestation(int n){return Math.floorMod(n,5);}
 public static final int POSSESSION_TICKS=60,POSSESSION_COOLDOWN=400;
 public static final double POSSESSION_RADIUS=24;
 public static final int POSSESSION_WARNING=12,GLOBAL_RECOVERY=100;
 public static boolean puppetWindow(int age){return age>=POSSESSION_WARNING&&age<POSSESSION_TICKS;}
 public static boolean possessionRange(double distance,boolean visible){return visible&&distance<=POSSESSION_RADIUS&&distance>=0;}
 public static boolean possessionPull(int age){return age>=12&&age<POSSESSION_TICKS&&age%6==0;}
 public static int stackedSlow(int pressure,boolean restrained){return restrained?Math.min(6,4+Math.max(1,pressure)):Math.min(3,Math.max(1,pressure));}
 public static boolean stackedRestraint(int age,int pressure){return Math.floorMod(age,100)<Math.min(64,32+12*Math.max(0,pressure-1));}
 // 1 rune interaction, 2 hostile attack; otherwise ordinary movement.
 public static int puppetAction(int age){if(age<12||age>=POSSESSION_TICKS)return 0;return age%24==12?1:age%24==18?2:0;}
 public static double puppetSpeed(int pressure){return Math.min(.38,.22+.04*Math.max(0,pressure-1));}
 public static float smoothValue(float current,float target,int ticks){return target+(current-target)*(float)Math.pow(.82,Math.max(0,ticks));}
 public static double blendedMotion(double current,double desired){return current+(desired-current)*.35;}
 public static final int REMOTE_TICKS=200,REMOTE_RECOVERY=200,WARD_CHARGE=20,WARD_COOLDOWN=400;
 // 1 rune, 2 hostile attack, 3 jump, 4 hotbar selection, 5 bounded step.
 public static int remoteAction(int age){
  if(age<8||age>=REMOTE_TICKS-8)return 0;
  if(age==12||age==112)return 4;
  if(age==50||age==150)return 3;
  if(age==36||age==96||age==156)return 2;
  if(age==64||age==128||age==180)return 1;
  return age%4==0?5:0;
 }
 public static double provocationScore(int category,double distance,boolean alreadyAggro){
  return category*12-Math.max(0,distance)*1.5-(alreadyAggro?25:0);
 }
 public static float ease(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
}