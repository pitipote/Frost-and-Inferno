import java.util.*;
import java.nio.file.*;
public class AdaptiveBridgePlannerTest {
    static int checks;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
    static void reject(Runnable r){try{r.run();throw new AssertionError("accepted impossible design");}catch(IllegalArgumentException ex){checks++;}}
    public static void main(String[] args)throws Exception{
        for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            var origin=new BridgeEngine.P(100,-450,250);
            var frame=new AdaptiveBridgePlanner.Frame(origin,dir[0],dir[1]);
            var end=frame.world(new BridgeEngine.P(60,8,0));
            BridgeEngine.Terrain terrain=p->{
                var a=frame.local(p);
                // uneven floor and a rock shelf above the nominal walking profile
                if(a.y()<=-75+Math.floorDiv(a.x(),17)*3)return BridgeEngine.B.ROCK;
                if(a.x()>=26&&a.x()<=30&&a.y()>=4&&a.y()<=7&&Math.abs(a.z())<=2)return BridgeEngine.B.ROCK;
                return BridgeEngine.B.AIR;
            };
            var req=new AdaptiveBridgePlanner.Request("oriented",origin,end,5,24,120,7);
            var d=AdaptiveBridgePlanner.plan(req,terrain,Map.of());
            check(d.local().plan().grades().get(28)!=4,"profile bends around shelf");
            check(d.local().plan().grades().get(0)==0&&d.local().plan().grades().get(60)==8,"exact anchors");
            check(d.local().plan().grades().equals(AdaptiveBridgePlanner.plan(req,terrain,Map.of()).local().plan().grades()),"deterministic route");
            var reg=new StructureRegistry();var txn=reg.stage(d,terrain);
            check(reg.claims().isEmpty(),"source immutable");
            check(txn.patch().values().contains(frame.forward()),"rotated stair state");
            var world=(BridgeEngine.Terrain)p->txn.patch().getOrDefault(p,terrain.at(p));
            check(d.audit(world).isEmpty(),"independent rotated audit");
            var p=txn.patch().entrySet().stream().filter(e->e.getValue()==frame.forward()).findFirst().orElseThrow().getKey();
            check(!d.audit(q->q.equals(p)?frame.backward():world.at(q)).isEmpty(),"wrong stair orientation caught");
            var path=Files.createTempFile("world-claims-",".tsv");
            try{txn.registry().save(path);check(StructureRegistry.load(path).claims().equals(txn.registry().claims()),"world-space persistence");}
            finally{Files.delete(path);}
            reject(()->txn.registry().stage(d,terrain));
            reject(()->AdaptiveBridgePlanner.plan(req,terrain,Map.of(origin,"palace")));
            reject(()->AdaptiveBridgePlanner.plan(req,q->frame.local(q).x()==20?BridgeEngine.B.OTHER:terrain.at(q),Map.of()));
        }
        System.out.println("PASS "+checks+" adaptive cardinal routing, staging and mutation checks");
    }
}
