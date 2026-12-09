import static org.silentcrown.oracle.GazeRules.*;
public class GazeChecks {
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  check(looking(1,8,true));check(!looking(.8,8,true));check(!looking(1,13,true));check(!looking(1,8,false));
  for(int x=0;x<=THRESHOLD;x++){check(exposure(x,true)==Math.min(THRESHOLD,x+1));check(exposure(x,false)==Math.max(0,x-3));}
  int v=0,hits=0;for(int t=0;t<70;t++){int next=exposure(v,true);if(hit(v,next))hits++;v=next;}check(hits==1);
  for(int i=0;i<20;i++)v=exposure(v,false);check(v==0);
  for(int t=0;t<100;t++){check(active(t)==(t>=12&&t<=98));check(ring(0,t)==(t==20||t==21));}
  check(DAZE_THRESHOLD<THRESHOLD);check(DREAM_TICKS==60);
  for(int i=0;i<300;i++){check(restrained(i)==(i%100<32));check(pull(i)==(i%100==8||i%100==20));}
  check(release(false,true,3,20));check(release(true,false,3,20));check(release(true,true,21,20));check(release(true,true,3,900));check(!release(true,true,3,200));
  System.out.println("Gaze combat checks passed: "+n);
 }
}