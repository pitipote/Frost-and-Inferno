import java.util.*;
import java.nio.file.*;
public class EngineRegressionTest {
    static int checks;
    static void check(boolean b,String label){if(!b)throw new AssertionError(label);checks++;}
    static void rejected(Runnable action){try{action.run();throw new AssertionError("accepted conflict");}catch(IllegalArgumentException expected){checks++;}}
    public static void main(String[] args)throws Exception{
        BridgeEngine.Terrain terrain=p->p.y()<=-85+Math.floorDiv(p.x(),20)*2?BridgeEngine.B.ROCK:BridgeEngine.B.AIR;
        List<Integer> g=new ArrayList<>();for(int i=0;i<70;i++)g.add(i/7);
        var p=new BridgeEngine.Plan("alpha",new BridgeEngine.P(0,0,0),g,5,24,130);
        var d=BridgeEngine.design(p,terrain);var reg=new StructureRegistry();var txn=reg.stage(d,terrain);
        check(reg.claims().isEmpty(),"no mutation of source registry");
        check(txn.registry().claims().size()==d.blocks().size()+d.clearance().size()+d.anchors().size(),"all roles reserved");
        var world=(BridgeEngine.Terrain)q->txn.patch().getOrDefault(q,terrain.at(q));
        check(GeometryAudit.audit(d,world).isEmpty(),"independent audit on sloped terrain");
        var pier=d.piers().get(1);int middle=(pier.bottom()+p.pos(pier.row(),-4,0).y())/2;
        check(!GeometryAudit.audit(d,q->q.y()==middle&&(q.x()!=p.start().x()+pier.row()||q.z()!=p.start().z())?BridgeEngine.B.AIR:world.at(q)).isEmpty(),"one-block shaft mutation");
        check(!GeometryAudit.audit(d,q->q.x()>=20&&q.x()<=26&&q.y()==p.pos(q.x(),-1,0).y()?BridgeEngine.B.AIR:world.at(q)).isEmpty(),"missing deck rows mutation");
        check(!GeometryAudit.audit(d,q->q.equals(p.pos(22,1,1))?BridgeEngine.B.OTHER:world.at(q)).isEmpty(),"blocked lane mutation");
        var temp=Files.createTempFile("fi-registry-",".tsv");
        try{txn.registry().save(temp);var loaded=StructureRegistry.load(temp);
            check(loaded.claims().equals(txn.registry().claims()),"registry roundtrip");
            var overlap=BridgeEngine.design(new BridgeEngine.Plan("beta",new BridgeEngine.P(0,0,1),g,5,24,130),terrain);
            rejected(()->loaded.stage(overlap,terrain));
            var separate=BridgeEngine.design(new BridgeEngine.Plan("gamma",new BridgeEngine.P(0,0,20),g,5,24,130),terrain);
            var next=loaded.stage(separate,terrain);
            check(next.registry().claims().size()==loaded.claims().size()+separate.blocks().size()+separate.clearance().size()+separate.anchors().size(),"non-overlapping claims preserved");
        }finally{Files.deleteIfExists(temp);}
        System.out.println("PASS "+checks+" independent geometry and persistent registry checks");
    }
}
