import java.util.*;

/** Terrain-first cardinal bridge planning. Select a walkable grade profile before
 * building any geometry; reject a full design if its supports collide. No world writes.
 * A Fabric adapter still needs to supply real terrain, claims and block states. */
public final class AdaptiveBridgePlanner {
    record Frame(BridgeEngine.P origin,int dx,int dz) {
        Frame {if(Math.abs(dx)+Math.abs(dz)!=1)throw new IllegalArgumentException("non-cardinal frame");}
        BridgeEngine.P world(BridgeEngine.P p){return origin.add(dx*p.x()-dz*p.z(),p.y(),dz*p.x()+dx*p.z());}
        BridgeEngine.P local(BridgeEngine.P p){
            int x=p.x()-origin.x(),z=p.z()-origin.z();
            return new BridgeEngine.P(dx*x+dz*z,p.y()-origin.y(),-dz*x+dx*z);
        }
        BridgeEngine.B forward(){return dx==1?BridgeEngine.B.EAST_STAIR:dx==-1?BridgeEngine.B.WEST_STAIR:dz==1?BridgeEngine.B.SOUTH_STAIR:BridgeEngine.B.NORTH_STAIR;}
        BridgeEngine.B backward(){return dx==-1?BridgeEngine.B.EAST_STAIR:dx==1?BridgeEngine.B.WEST_STAIR:dz==-1?BridgeEngine.B.SOUTH_STAIR:BridgeEngine.B.NORTH_STAIR;}
        BridgeEngine.B worldBlock(BridgeEngine.B b){return b==BridgeEngine.B.EAST_STAIR?forward():b==BridgeEngine.B.WEST_STAIR?backward():b;}
        BridgeEngine.B localBlock(BridgeEngine.B b){
            if(b==forward())return BridgeEngine.B.EAST_STAIR;
            if(b==backward())return BridgeEngine.B.WEST_STAIR;
            if(b==BridgeEngine.B.EAST_STAIR||b==BridgeEngine.B.WEST_STAIR||b==BridgeEngine.B.NORTH_STAIR||b==BridgeEngine.B.SOUTH_STAIR)return BridgeEngine.B.OTHER;
            return b;
        }
    }
    record Request(String id,BridgeEngine.P from,BridgeEngine.P to,int width,int span,int maxDepth,int maxOffset) {
        Request {if(width<3||width%2==0||span<8||maxDepth<1||maxOffset<0||maxOffset>64)
            throw new IllegalArgumentException("invalid bridge dimensions");}
    }
    record Design(Frame frame,BridgeEngine.Design local) {
        Map<BridgeEngine.P,BridgeEngine.B> blocks(){
            Map<BridgeEngine.P,BridgeEngine.B> out=new HashMap<>();
            local.blocks().forEach((p,b)->out.put(frame.world(p),frame.worldBlock(b)));return Map.copyOf(out);
        }
        Set<BridgeEngine.P> clearance(){return transform(local.clearance());}
        Set<BridgeEngine.P> anchors(){return transform(local.anchors());}
        private Set<BridgeEngine.P> transform(Set<BridgeEngine.P> input){
            Set<BridgeEngine.P> out=new HashSet<>();input.forEach(p->out.add(frame.world(p)));return Set.copyOf(out);
        }
        List<String> audit(BridgeEngine.Terrain world){
            BridgeEngine.Terrain t=p->frame.localBlock(world.at(frame.world(p)));
            List<String> errors=new ArrayList<>(BridgeEngine.validate(local,t));errors.addAll(GeometryAudit.audit(local,t));
            return List.copyOf(errors);
        }
    }
    record State(int height,int lastStep) {}
    record Node(long cost, State prior) {}
    private static boolean replaceable(BridgeEngine.B b){return b==BridgeEngine.B.AIR||b==BridgeEngine.B.ROCK;}
    private static boolean corridor(BridgeEngine.Terrain t,Map<BridgeEngine.P,String> owners,int i,int y,int width){
        int half=width/2;
        for(int z=-half-1;z<=half+1;z++){
            for(int h=-3;h<3;h++){
                var p=new BridgeEngine.P(i,y+h,z);
                if(owners.containsKey(p))return false;
                var b=t.at(p);
                if(Math.abs(z)<=half&&h>=0){if(b!=BridgeEngine.B.AIR)return false;}
                else if(h<=0&&!replaceable(b))return false;
            }
        }
        return true;
    }
    /** Dynamic programming over grade and last vertical step. The first and last
     * two rows are level landings. No isolated peak, no larger-than-one-block step.
     * Bounded search deliberately fails if a straight horizontal corridor is impossible. */
    static List<Integer> profile(int rows,int target,int width,int maxOffset,BridgeEngine.Terrain t,Map<BridgeEngine.P,String> owners){
        if(rows<5||rows>4096||Math.abs((long)target)>rows-3)throw new IllegalArgumentException("invalid span/grade");
        List<Map<State,Node>> layers=new ArrayList<>();
        if(!corridor(t,owners,0,0,width))throw new IllegalArgumentException("blocked departure");
        layers.add(Map.of(new State(0,0),new Node(0,null)));
        for(int i=1;i<rows;i++){
            int ideal=(int)Math.round(target*i/(double)(rows-1));
            int low=ideal-maxOffset,high=ideal+maxOffset;
            if(i==1){low=high=0;}else if(i>=rows-2){low=high=target;}
            Map<State,Node> next=new LinkedHashMap<>();
            var previous=layers.get(i-1);
            // Stable iteration for deterministic seed results.
            List<State> states=new ArrayList<>(previous.keySet());
            states.sort(Comparator.comparingInt(State::height).thenComparingInt(State::lastStep));
            Map<Integer,Boolean> free=new HashMap<>();
            for(var prev:states)for(int delta=-1;delta<=1;delta++){
                int y=prev.height()+delta;
                if(y<low||y>high||prev.lastStep()==1&&delta==-1)continue;
                if(!free.computeIfAbsent(y,k->corridor(t,owners,layers.size(),k,width)))continue;
                var key=new State(y,delta);
                long cost=previous.get(prev).cost()+5L*Math.abs(y-ideal)+2L*Math.abs(delta);
                var existing=next.get(key);
                if(existing==null||cost<existing.cost())next.put(key,new Node(cost,prev));
            }
            if(next.isEmpty())throw new IllegalArgumentException("no clearance-compatible grade at row "+i);
            layers.add(next);
        }
        State state=new State(target,0);if(!layers.get(rows-1).containsKey(state))throw new IllegalArgumentException("no arrival landing");
        Integer[] grade=new Integer[rows];
        for(int i=rows-1;i>=0;i--){grade[i]=state.height();state=layers.get(i).get(state).prior();}
        return List.of(grade);
    }
    static Design plan(Request r,BridgeEngine.Terrain terrain,Map<BridgeEngine.P,String> owners){
        int x=r.to.x()-r.from.x(),z=r.to.z()-r.from.z();
        if(x!=0&&z!=0||x==0&&z==0)throw new IllegalArgumentException("only straight cardinal spans");
        Frame f=new Frame(r.from,Integer.signum(x),Integer.signum(z));
        BridgeEngine.Terrain t=p->f.localBlock(terrain.at(f.world(p)));
        Map<BridgeEngine.P,String> localOwners=new HashMap<>();owners.forEach((p,id)->localOwners.put(f.local(p),id));
        var grade=profile(Math.abs(x)+Math.abs(z)+1,r.to.y()-r.from.y(),r.width,r.maxOffset,t,localOwners);
        var plan=new BridgeEngine.Plan(r.id,new BridgeEngine.P(0,0,0),grade,r.width,r.span,r.maxDepth);
        var d=BridgeEngine.design(plan,t);
        // Existing engine independently validates every planned block and every claim.
        var patch=BridgeEngine.stage(d,t,localOwners);
        for(var a:d.anchors())if(localOwners.containsKey(a))throw new IllegalArgumentException("footing conflict "+f.world(a));
        var world=(BridgeEngine.Terrain)p->patch.getOrDefault(p,t.at(p));
        var problems=GeometryAudit.audit(d,world);
        if(!problems.isEmpty())throw new IllegalArgumentException(problems.get(0));
        return new Design(f,d);
    }
}
