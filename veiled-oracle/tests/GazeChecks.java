import static org.silentcrown.oracle.GazeRules.*;
public class GazeChecks {
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  check(looking(1,8,true));check(!looking(.8,8,true));check(looking(1,13,true));check(looking(1,24,true));check(!looking(1,24.01,true));check(!looking(1,20,false));check(AGGRO_RADIUS==32);check(!looking(1,8,false));
  for(int x=0;x<=THRESHOLD;x++){check(exposure(x,true)==Math.min(THRESHOLD,x+1));check(exposure(x,false)==0);}
  int v=0,hits=0;for(int t=0;t<70;t++){int next=exposure(v,true);if(hit(v,next))hits++;v=next;}check(hits==1);
  for(int i=0;i<20;i++)v=exposure(v,false);check(v==0);
  for(int t=0;t<100;t++){check(active(t)==(t>=1&&t<=98));check(ring(0,t)==(t==20||t==21));}
  check(DAZE_THRESHOLD<THRESHOLD);check(DREAM_TICKS==60);
  for(int i=0;i<300;i++){check(restrained(i)==(i%100<32));check(pull(i)==(i%100==8||i%100==20));}
  check(!release(false,false));check(release(true,false));check(release(false,true));check(release(true,true));check(THRESHOLD==30);check(BURST_TICKS==140);
  check(MIN_DELAY==300&&MAX_DELAY==600);for(int i=0;i<30;i++)check(manifestation(i)==i%5);
  check(POSSESSION_TICKS==60&&POSSESSION_COOLDOWN==400);check(possessionRange(7,true));check(possessionRange(7.01,true));check(possessionRange(24,true));check(!possessionRange(24.01,true));check(!possessionRange(2,false));for(int i=0;i<80;i++)check(possessionPull(i)==(i>=12&&i<60&&i%6==0));
  for(int n=1;n<40;n++){check(stackedSlow(n,true)<=6);check(stackedSlow(n,false)<=3);int rest=0;for(int t=0;t<100;t++)if(stackedRestraint(t,n))rest++;check(rest>=32&&rest<=64);}
  for(int t=0;t<80;t++){int action=puppetAction(t);check(action>=0&&action<=2);if(t<12||t>=60)check(action==0);}
  check(puppetAction(12)==1);check(puppetAction(18)==2);check(puppetAction(36)==1);check(puppetAction(42)==2);
  for(int n=0;n<40;n++)check(puppetSpeed(n)>=.22&&puppetSpeed(n)<=.38);
  check(smoothValue(0,1,0)==0);check(smoothValue(1,0,0)==1);
  for(int t=1;t<100;t++){check(smoothValue(0,1,t)>=smoothValue(0,1,t-1));check(smoothValue(1,0,t)<=smoothValue(1,0,t-1));}
  check(blendedMotion(0,.3)>0&&blendedMotion(0,.3)<.3);
  // Every scheduled local action must execute in its own possession window.
  for(int phase=0;phase<100;phase++){
   int mine=0,attack=0,steps=0;
   for(int t=0;t<POSSESSION_TICKS;t++)if(puppetWindow(t)){
    int a=puppetAction(t);if(a==1)mine++;else if(a==2)attack++;else steps++;
   }
   check(mine==2&&attack==2&&steps==44);
  }
  check(!puppetWindow(11)&&puppetWindow(12)&&puppetWindow(59)&&!puppetWindow(60));
  int[] counts=new int[6];for(int t=-10;t<220;t++){int action=remoteAction(t);check(action>=0&&action<=5);if(t<8||t>=192)check(action==0);counts[action]++;}
  check(REMOTE_TICKS==200&&REMOTE_RECOVERY==200);
  check(counts[1]==3&&counts[2]==3&&counts[3]==2&&counts[4]==2&&counts[5]>30);
  check(beamHit(0,0,24)&&beamHit(24,.5,24)&&!beamHit(24.01,0,24)&&!beamHit(4,.73,24));
  check(sealHit(5.76,2.2)&&!sealHit(5.77,0)&&!sealHit(0,2.21));
  check(chooseAttack(IDLE,15,false,0)==GAZE);
  for(int last:new int[]{GAZE,LANCE,SEAL,DASH})for(int count=0;count<30;count++)for(double dist:new double[]{2,7,14,24}){
   int a=chooseAttack(last,dist,true,count);check(a==LANCE||a==SEAL||a==DASH);check(a!=last);
  }
  check(provocationScore(4,5,false)>provocationScore(1,1,false));
  check(provocationScore(4,5,true)<provocationScore(4,5,false));
  check(provocationScore(3,3,false)>provocationScore(3,8,false));
  check(WARD_CHARGE==20&&WARD_COOLDOWN>=REMOTE_TICKS+REMOTE_RECOVERY);
  System.out.println("Gaze combat checks passed: "+n);
 }
}