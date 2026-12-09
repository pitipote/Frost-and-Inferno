package org.silentcrown.oracle;
public final class GazeRules {
 private GazeRules(){}
 public static final int IDLE=0,GAZE=1,WAVE=2,STRIKE=3,RECOVER=4;
 public static final int THRESHOLD=40;
 public static int exposure(int old,boolean looking){return looking?Math.min(THRESHOLD,old+1):Math.max(0,old-3);}
 public static boolean looking(double dot,double distance,boolean visible){return visible&&distance<=12&&distance>=.1&&dot>=.965;}
 public static final int DAZE_THRESHOLD=16,DREAM_TICKS=160;
 public static boolean active(int t){return t>=15&&t<=70;}
 public static boolean hit(int before,int after){return before<THRESHOLD&&after==THRESHOLD;}
 public static boolean ring(double d,int t){return t>=20&&t<=44&&Math.abs(d-(t-20)*.4)<.75;}
 public static float ease(float x){x=Math.max(0,Math.min(1,x));return x*x*(3-2*x);}
}