import org.silentcrown.arena.ArenaPlan;
import static org.silentcrown.arena.Combat.*;
import java.util.*;
public class Checks{
 static int n;static void check(boolean b){n++;if(!b)throw new AssertionError("Check "+n);}
 public static void main(String[] args){
  var cells=ArenaPlan.create();Set<String> unique=new HashSet<>();int gates=0,top=0;
  for(var c:cells){check(ArenaPlan.radius(c.x(),c.z())<=1);check(c.y()>=0&&c.y()<=25);check(unique.add(c.x()+","+c.y()+","+c.z()));if(c.y()==25)top++;if(c.y()>0&&c.y()<=6&&ArenaPlan.gate(c.x(),c.z())&&ArenaPlan.radius(c.x(),c.z())>=.92)gates++;}
  check(gates==0&&top>100&&cells.size()>20000);check(unique.contains("0,0,0"));
  check(phase(1)==1&&phase(.65f)==2&&phase(.30f)==3);
  for(int p=1;p<=3;p++)for(int last=2;last<=8;last++)for(int roll=0;roll<100;roll++)for(double d:new double[]{2,8,20}){check(choose(p,d,last,roll)!=last);check(duration(choose(p,d,last,roll),p)>20);}
  check(arc(0,5,0,1,6,.26)&&!arc(0,-5,0,1,6,.26));check(lane(1,24,0,1,25,1.35)&&!lane(2,24,0,1,25,1.35));
  check(shock(6.5,0,32)&&!shock(6.5,1.1,32));check(circle(2,1,2.7)&&!circle(3,0,2.7));
  check(exposed(STAGGER,0)&&exposed(DUEL,52)&&!exposed(DUEL,50));check(duration(GUARD,1)==48&&duration(COUNTER,1)==38);
  check(recovery(1)==7&&recovery(2)==4&&recovery(3)==2);
  check(reaction(3,10,SWEEP,0,true)==CHARGE);
  for(int phase=1;phase<=3;phase++)for(int a=SWEEP;a<=COUNTER;a++){
   int clock=0,t=0,world=0;Set<Integer> visited=new HashSet<>();
   while(t<duration(a,phase)){world++;clock+=rate(a,phase);while(clock>=100&&t<duration(a,phase)){clock-=100;check(visited.add(++t));}}
   check(visited.size()==duration(a,phase));check(world==(duration(a,phase)*100+rate(a,phase)-1)/rate(a,phase));
  }
  System.out.println("Arena blocks: "+cells.size()+"; checks passed: "+n);
 }
}