import java.util.*;

/** World-space route assembly. Supplied endpoints are the first and last new
 * walking rows. Existing approaches must extend three rows beyond each end. */
public final class NetworkPlanner {
    record Route(List<BridgeEngine.P> waypoints, Map<BridgeEngine.P,BridgeEngine.B> blocks,
                 Set<BridgeEngine.P> air, Set<BridgeEngine.P> feet, List<Integer> spans) {}
    static int dx(BridgeEngine.P a,BridgeEngine.P b){return Integer.compare(b.x(),a.x());}
    static int dz(BridgeEngine.P a,BridgeEngine.P b){return Integer.compare(b.z(),a.z());}
    static void approach(BridgeEngine.Terrain t,BridgeEngine.P a,BridgeEngine.P b,int half){
        int x=dx(a,b),z=dz(a,b);
        for(int i=1;i<=3;i++)for(int s=-half;s<=half;s++){
            var p=a.add(-i*x-z*s,0,-i*z+x*s);
            var floor=t.at(p.add(0,-1,0));
            if(floor!=BridgeEngine.B.DECK&&floor!=BridgeEngine.B.ROCK)throw new IllegalArgumentException("missing approach "+p);
            for(int h=0;h<3;h++)if(t.at(p.add(0,h,0))!=BridgeEngine.B.AIR)throw new IllegalArgumentException("blocked approach "+p);
        }
    }
    static Route plan(AdaptiveBridgePlanner.Request r,BridgeEngine.Terrain t,Map<BridgeEngine.P,String> owners){
        var a=r.from();var b=r.to();var choices=new ArrayList<List<BridgeEngine.P>>();
        int y=a.y()+(b.y()-a.y())/2;
        if(a.x()==b.x()||a.z()==b.z()){
            choices.add(List.of(a,b));
            int x=dx(a,b),z=dz(a,b);
            for(int shift:new int[]{16,-16,24,-24,36,-36}){
                var p=a.add(x*18,0,z*18);var q=b.add(-x*18,0,-z*18);
                if(dx(p,q)==x&&dz(p,q)==z)choices.add(List.of(a,p,p.add(-z*shift,0,x*shift),q.add(-z*shift,0,x*shift),q,b));
            }
        }else{
            choices.add(List.of(a,new BridgeEngine.P(b.x(),y,a.z()),b));
            choices.add(List.of(a,new BridgeEngine.P(a.x(),y,b.z()),b));
        }
        String reason="no route";
        for(var path:choices)try{return assemble(r,t,owners,path);}catch(IllegalArgumentException ex){reason=ex.getMessage();}
        throw new IllegalArgumentException(reason);
    }
    private static Route assemble(AdaptiveBridgePlanner.Request r,BridgeEngine.Terrain t,Map<BridgeEngine.P,String> owners,List<BridgeEngine.P> path){
        int n=path.size(),half=r.width()/2,R=Math.max(4,half+1);
        approach(t,path.get(0),path.get(1),half);approach(t,path.get(n-1),path.get(n-2),half);
        var solids=new HashMap<BridgeEngine.P,BridgeEngine.B>();var clear=new HashSet<BridgeEngine.P>();
        var feet=new HashSet<BridgeEngine.P>();var spans=new ArrayList<Integer>();
        for(int i=1;i<n;i++){
            var a=path.get(i-1);var b=path.get(i);int x=dx(a,b),z=dz(a,b);
            if(i>1)a=a.add(x*(R+1),0,z*(R+1));
            if(i<n-1)b=b.add(-x*(R+1),0,-z*(R+1));
            if(dx(a,b)!=x||dz(a,b)!=z)throw new IllegalArgumentException("short turn");
            AdaptiveBridgePlanner.Design d=null;int previous=-1;
            for(int span=Math.min(4096,r.span());span>=8;span--){
                int intervals=(Math.abs(b.x()-a.x())+Math.abs(b.z()-a.z())+span-1)/span;
                if(previous==intervals)continue;
                previous=intervals;
                try{
                    d=AdaptiveBridgePlanner.plan(new AdaptiveBridgePlanner.Request(r.id(),a,b,r.width(),span,r.maxDepth(),r.maxOffset()),t,owners);
                    spans.add(span);break;
                }catch(IllegalArgumentException ex){if(ex.getMessage().contains("grade at row"))break;}
            }
            if(d==null)throw new IllegalArgumentException("no supported leg");
            for(var e:d.blocks().entrySet())if(solids.putIfAbsent(e.getKey(),e.getValue())!=null)throw new IllegalArgumentException("leg collision");
            clear.addAll(d.clearance());feet.addAll(d.anchors());
        }
        for(int i=1;i<n-1;i++){
            var c=path.get(i);var prev=path.get(i-1);var next=path.get(i+1);
            for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
                var p=c.add(x,0,z);
                boolean rim=Math.max(Math.abs(x),Math.abs(z))==R;
                boolean exit=false;
                for(var q:List.of(prev,next))if(x*dx(c,q)+z*dz(c,q)==R&&Math.abs(z*dx(c,q)-x*dz(c,q))<=half)exit=true;
                for(int h=1;h<=3;h++)solids.putIfAbsent(p.add(0,-h,0),BridgeEngine.B.DECK);
                if(rim&&!exit)solids.put(p,BridgeEngine.B.RAIL);
                else for(int h=0;h<3;h++)clear.add(p.add(0,h,0));
            }
        }
        for(var p:clear)if(owners.containsKey(p)||t.at(p)!=BridgeEngine.B.AIR||solids.containsKey(p))throw new IllegalArgumentException("blocked lane");
        for(var p:solids.keySet())if(owners.containsKey(p)||feet.contains(p)||t.at(p)!=BridgeEngine.B.AIR&&t.at(p)!=BridgeEngine.B.ROCK)throw new IllegalArgumentException("collision");
        return new Route(List.copyOf(path),Map.copyOf(solids),Set.copyOf(clear),Set.copyOf(feet),List.copyOf(spans));
    }
}
