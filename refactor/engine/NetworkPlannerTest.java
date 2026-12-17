import java.util.*;
public class NetworkPlannerTest{
 static void require(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  var a=new BridgeEngine.P(0,0,0);var b=a.add(80,0,0);
  var req=new AdaptiveBridgePlanner.Request("road",a,b,3,24,90,6);
  BridgeEngine.Terrain base=p->p.y()<=-40||p.y()==-1&&(p.x()<0||p.x()>80)?BridgeEngine.B.ROCK:BridgeEngine.B.AIR;
  var straight=NetworkPlanner.plan(req,base,Map.of());require(straight.waypoints().size()==2);
  var retry=NetworkPlanner.plan(req,p->p.equals(a.add(20,-19,0))?BridgeEngine.B.OTHER:base.at(p),Map.of());
  require(retry.spans().get(0)<20);
  try{NetworkPlanner.plan(req,p->p.y()<=-40?BridgeEngine.B.ROCK:BridgeEngine.B.AIR,Map.of());throw new AssertionError();}catch(IllegalArgumentException ok){}
  var route=NetworkPlanner.plan(req,p->p.x()==40&&Math.abs(p.z())<8?BridgeEngine.B.OTHER:base.at(p),Map.of());
  require(route.waypoints().size()==6);
  Set<BridgeEngine.P> seen=new HashSet<>();var q=new ArrayDeque<BridgeEngine.P>();q.add(a);seen.add(a);
  while(!q.isEmpty()){
   var p=q.remove();
   for(var v:List.of(p.add(1,0,0),p.add(-1,0,0),p.add(0,0,1),p.add(0,0,-1)))
    if(route.air().contains(v)&&route.blocks().containsKey(v.add(0,-1,0))&&seen.add(v))q.add(v);
  }
  require(seen.contains(b));System.out.println("PASS support retries, missing approach rejection, straight and bypass traversal "+route.waypoints());
 }
}
