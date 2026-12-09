import static org.silentcrown.sentinel.SovereignCombat.*;
public class SovereignCombatChecks {
 static int count;static void check(boolean b){count++;if(!b)throw new AssertionError("check "+count);}
 public static void main(String[] args){
  check(phase(1)==1);check(phase(.65f)==2);check(phase(.30f)==3);
  check(insideArc(0,5,0,1,6,.45));check(!insideArc(0,-5,0,1,6,.45));check(!insideArc(0,7,0,1,6,.45));
  check(insideLane(1,12,0,1));check(!insideLane(2,12,0,1));check(!insideLane(0,-1,0,1));
  check(insideRing(8.5,8,.85));check(!insideRing(9,8,.85));
  for(int phase=1;phase<=3;phase++)for(int previous=0;previous<=10;previous++)for(int i=0;i<30;i++)for(double d:new double[]{2,6,13}){
   int a=choose(phase,d,previous,i);check(a!=previous);check(a>=CLEAVE&&a<=PRISON&&a!=TRANSITION);check(phase!=1||a!=CROSS&&a!=ECLIPSE);
  }
  for(int t=0;t<100;t++){check(cleaveImpact(t)==(t==22));check(judgmentImpact(t)==(t==30));check(crownImpact(t)==(t==34));check(crossImpact(t)==(t==18||t==36));check(eclipseImpact(t)==(t==34||t==57));}
  check(quakeRadius(54)>14);check(!quakeActive(23));check(!quakeActive(55));check(duration(CROWNFALL,3)>34);check(duration(ECLIPSE,3)>57);
  check(withinBeam(0,0,20,0,0,1,34,1.25));
  check(!withinBeam(2,0,20,0,0,1,34,1.25));
  check(!withinBeam(0,0,35,0,0,1,34,1.25));
  check(!withinBeam(0,0,-1,0,0,1,34,1.25));
  check(withinBeam(0,1,12,0,0,1,34,1.25));
  check(!withinBeam(0,2,12,0,0,1,34,1.25));
  check(BEAM_LOCK<BEAM_FIRE&&BEAM_FIRE<BEAM_END&&BEAM_END<duration(BEAM,3));
  check(PRISON_LOCK<PRISON_FIRE&&PRISON_FIRE<PRISON_RELEASE&&PRISON_RELEASE<duration(PRISON,3));
  check(beamDamage(3)>beamDamage(1));
  for(int t=0;t<100;t++)check(beamActive(t)==(t>=64&&t<=75));
  System.out.println("Sovereign combat checks passed: "+count);
 }
}