import java.util.*;
import java.nio.file.*;
import java.io.IOException;

/** Immutable registry of structure claims, including clearance and natural footings. */
public final class StructureRegistry {
    enum Role { MASONRY, CLEARANCE, FOOTING }
    record Claim(String owner,Role role) {}
    record Transaction(StructureRegistry registry,Map<BridgeEngine.P,BridgeEngine.B> patch) {}
    private final Map<BridgeEngine.P,Claim> claims;
    StructureRegistry(){this(Map.of());}
    private StructureRegistry(Map<BridgeEngine.P,Claim> c){claims=Map.copyOf(c);}
    Map<BridgeEngine.P,Claim> claims(){return claims;}
    Transaction stage(BridgeEngine.Design d,BridgeEngine.Terrain terrain){
        String id=d.plan().id();if(!id.matches("[A-Za-z0-9_.-]+"))throw new IllegalArgumentException("invalid owner id");
        if(claims.values().stream().anyMatch(c->c.owner.equals(id)))throw new IllegalArgumentException("duplicate structure id");
        var owners=new HashMap<BridgeEngine.P,String>();claims.forEach((p,c)->owners.put(p,c.owner));
        var patch=BridgeEngine.stage(d,terrain,owners);
        var overlay=(BridgeEngine.Terrain)q->patch.getOrDefault(q,terrain.at(q));
        var issues=GeometryAudit.audit(d,overlay);if(!issues.isEmpty())throw new IllegalArgumentException(issues.get(0));
        var next=new HashMap<>(claims);
        reserve(next,d.blocks().keySet(),id,Role.MASONRY);
        reserve(next,d.clearance(),id,Role.CLEARANCE);
        reserve(next,d.anchors(),id,Role.FOOTING);
        return new Transaction(new StructureRegistry(next),patch);
    }
    /** Re-check and reserve the oriented design against the world snapshot. */
    Transaction stage(AdaptiveBridgePlanner.Design d,BridgeEngine.Terrain terrain){
        String id=d.local().plan().id();if(!id.matches("[A-Za-z0-9_.-]+"))throw new IllegalArgumentException("invalid owner id");
        if(claims.values().stream().anyMatch(c->c.owner.equals(id)))throw new IllegalArgumentException("duplicate structure id");
        var owners=new HashMap<BridgeEngine.P,String>();claims.forEach((p,c)->owners.put(d.frame().local(p),c.owner));
        var t=(BridgeEngine.Terrain)p->d.frame().localBlock(terrain.at(d.frame().world(p)));
        BridgeEngine.stage(d.local(),t,owners);
        var patch=d.blocks();
        var overlay=(BridgeEngine.Terrain)q->patch.getOrDefault(q,terrain.at(q));
        var issues=d.audit(overlay);if(!issues.isEmpty())throw new IllegalArgumentException(issues.get(0));
        var next=new HashMap<>(claims);
        reserve(next,patch.keySet(),id,Role.MASONRY);
        reserve(next,d.clearance(),id,Role.CLEARANCE);
        reserve(next,d.anchors(),id,Role.FOOTING);
        return new Transaction(new StructureRegistry(next),patch);
    }
    private static void reserve(Map<BridgeEngine.P,Claim> m,Set<BridgeEngine.P> ps,String id,Role role){
        for(var p:ps)if(m.putIfAbsent(p,new Claim(id,role))!=null)throw new IllegalArgumentException("claim conflict "+p);
    }
    void save(Path path)throws IOException{
        var rows=new ArrayList<String>();claims.forEach((p,c)->rows.add(p.x()+"\t"+p.y()+"\t"+p.z()+"\t"+c.owner+"\t"+c.role));
        Collections.sort(rows);rows.add(0,"FROST-INFERNO-CLAIMS-1");
        Path target=path.toAbsolutePath(),temp=Files.createTempFile(target.getParent(),"claims-",".tmp");
        try{Files.write(temp,rows);Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(temp);}
    }
    static StructureRegistry load(Path path)throws IOException{
        var rows=Files.readAllLines(path);if(rows.isEmpty()||!rows.get(0).equals("FROST-INFERNO-CLAIMS-1"))throw new IOException("invalid registry schema");
        var m=new HashMap<BridgeEngine.P,Claim>();
        for(int i=1;i<rows.size();i++){
            var a=rows.get(i).split("\t",-1);if(a.length!=5||!a[3].matches("[A-Za-z0-9_.-]+"))throw new IOException("invalid claim row "+i);
            var p=new BridgeEngine.P(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
            if(m.putIfAbsent(p,new Claim(a[3],Role.valueOf(a[4])))!=null)throw new IOException("duplicate claim "+p);
        }
        return new StructureRegistry(m);
    }
}
