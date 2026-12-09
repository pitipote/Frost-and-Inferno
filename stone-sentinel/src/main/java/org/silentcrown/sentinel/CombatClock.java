package org.silentcrown.sentinel;
public final class CombatClock {
 public static final int IDLE=0,EMERGE=1,SWIPE=2,SLAM=3;
 public static boolean strikes(int a,int t){return a==SWIPE&&t==13 || a==SLAM&&t==25;}
 public static boolean finished(int a,int t){return a==EMERGE&&t>=40 || a==SWIPE&&t>=24 || a==SLAM&&t>=42;}
 public static int chooseAttack(double d,boolean slam){return slam&&d<=16?SLAM:d<=6.25?SWIPE:IDLE;}
 public static float smooth(float v){v=Math.max(0,Math.min(1,v));return v*v*(3-2*v);}
}