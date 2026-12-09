import static org.silentcrown.oracle.GazeRules.*;
public class GazeChecks {
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  check(looking(1,8,true));check(!looking(.8,8,true));check(!looking(1,13,true));check(!looking(1,8,false));
  for(int x=0;x<=THRESHOLD;x++){check(exposure(x,true)==Math.min(THRESHOLD,x+1));check(exposure(x,false)==Math.max(0,x-3));}
  int v=0,hits=0;for(int t=0;t<70;t++){int next=exposure(v,true);if(hit(v,next))hits++;v=next;}check(hits==1);
  for(int i=0;i<14;i++)v=exposure(v,false);check(v==0);
  for(int t=0;t<100;t++){check(active(t)==(t>=15&&t<=70));check(ring(0,t)==(t==20||t==21));}
  check(DAZE_THRESHOLD<THRESHOLD);check(DREAM_TICKS==160);
  System.out.println("Gaze combat checks passed: "+n);
 }
}