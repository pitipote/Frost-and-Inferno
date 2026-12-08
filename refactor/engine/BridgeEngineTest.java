import java.util.*;
import static java.util.Map.entry;
public class BridgeEngineTest {
    static int checks;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
    static void rejected(Runnable action,String label){try{action.run();throw new AssertionError(label);}catch(IllegalArgumentException expected){checks++;}}
    public static void main(String[] args){
        BridgeEngine.Terrain terrain=p->p.y()<=-80?BridgeEngine.B.ROCK:BridgeEngine.B.AIR;
        for(int n:new int[]{19,47,83})for(int slope:new int[]{0,1,-1}){
            List<Integer> g=new ArrayList<>();for(int i=0;i<n;i++)g.add(slope*(i/5));
            var p=new BridgeEngine.Plan("bridge",new BridgeEngine.P(0,0,0),g,5,24,120);
            var d=BridgeEngine.design(p,terrain);var blocks=BridgeEngine.stage(d,terrain,Map.of());
            check(BridgeEngine.validate(d,q->blocks.getOrDefault(q,terrain.at(q))).isEmpty(),"clean bridge");
            check(d.piers().size()==(n-2)/24+2,"sparse piers");
            for(var pier:d.piers())check(pier.radius()>=2,"broad pier");
            List<Map.Entry<BridgeEngine.P,BridgeEngine.B>> mutations=new ArrayList<>();
            mutations.add(entry(p.pos(n/2,-1,2),BridgeEngine.B.AIR)); // shoulder hole
            mutations.add(entry(p.pos(0,-1,0),BridgeEngine.B.AIR)); // approach deck gap
            mutations.add(entry(p.pos(n/2,1,0),BridgeEngine.B.OTHER)); // headroom
            mutations.add(entry(d.anchors().iterator().next(),BridgeEngine.B.AIR)); // footing
            for(var type:new BridgeEngine.B[]{BridgeEngine.B.PIER,BridgeEngine.B.ARCH}){
                var q=blocks.entrySet().stream().filter(e->e.getValue()==type).findFirst().orElseThrow().getKey();mutations.add(entry(q,BridgeEngine.B.AIR));
            }
            if(slope!=0){var q=blocks.entrySet().stream().filter(e->e.getValue()==BridgeEngine.B.EAST_STAIR||e.getValue()==BridgeEngine.B.WEST_STAIR).findFirst().orElseThrow().getKey();mutations.add(entry(q,slope>0?BridgeEngine.B.WEST_STAIR:BridgeEngine.B.EAST_STAIR));}
            for(var mutation:mutations)check(!BridgeEngine.validate(d,q->q.equals(mutation.getKey())?mutation.getValue():blocks.getOrDefault(q,terrain.at(q))).isEmpty(),"detect mutation "+mutation);
            check(!BridgeEngine.validate(d,q->q.x()>=3&&q.x()<=9&&q.y()==p.pos(q.x(),-1,0).y()?BridgeEngine.B.AIR:blocks.getOrDefault(q,terrain.at(q))).isEmpty(),"seven missing rows");
            rejected(()->BridgeEngine.stage(d,terrain,Map.of(p.pos(2,-1,0),"other")),"overlap");
            rejected(()->BridgeEngine.stage(d,q->q.equals(p.pos(2,1,0))?BridgeEngine.B.OTHER:terrain.at(q),Map.of()),"obstruction");
        }
        rejected(()->BridgeEngine.design(new BridgeEngine.Plan("unanchored",new BridgeEngine.P(0,0,0),Collections.nCopies(20,0),3,24,30),q->BridgeEngine.B.AIR),"missing rock");
        System.out.println("PASS "+checks+" checks across 9 bridge designs");
    }
}
