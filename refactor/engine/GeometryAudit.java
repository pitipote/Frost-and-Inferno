import java.util.*;

/** Independent geometric invariants. Does not compare blocks to blueprint materials. */
public final class GeometryAudit {
    static boolean solid(BridgeEngine.B b){return b!=BridgeEngine.B.AIR && b!=BridgeEngine.B.OTHER;}
    static List<String> audit(BridgeEngine.Design d, BridgeEngine.Terrain w){
        var p=d.plan(); var errors=new ArrayList<String>();
        int n=p.grades().size(), half=p.width()/2;
        for(int i=0;i<n;i++)for(int s=-half;s<=half;s++){
            var floor=w.at(p.pos(i,-1,s));
            boolean east=i>0&&p.grades().get(i-1)<p.grades().get(i),west=i+1<n&&p.grades().get(i+1)<p.grades().get(i);
            if(floor!=(east?BridgeEngine.B.EAST_STAIR:west?BridgeEngine.B.WEST_STAIR:BridgeEngine.B.DECK))errors.add("lane floor or tread at "+p.pos(i,-1,s));
            for(int h=0;h<3;h++)if(w.at(p.pos(i,h,s))!=BridgeEngine.B.AIR)errors.add("clearance at "+p.pos(i,h,s));
            if(i>0){int low=Math.min(p.pos(i,0,s).y(),p.pos(i-1,0,s).y());
                var a=new BridgeEngine.P(p.start().x()+i-1,low-2,p.start().z()+s);
                var b=a.add(1,0,0);
                if(!solid(w.at(a))||!solid(w.at(b)))errors.add("disconnected underside at row "+i);
            }
        }
        int previous=-1;
        for(var pier:d.piers()){
            int top=p.pos(pier.row(),-4,0).y();int r=pier.radius();
            if(r<1||previous>=0&&pier.row()-previous>p.span())errors.add("pier spacing or radius");
            previous=pier.row();
            for(int a=-r;a<=r;a++)for(int s=-r;s<=r;s++){
                var foot=new BridgeEngine.P(p.start().x()+pier.row()+a,pier.bottom()-1,p.start().z()+s);
                if(w.at(foot)!=BridgeEngine.B.ROCK)errors.add("missing rock footing "+foot);
                for(int y=pier.bottom();y<=top;y++)if(!solid(w.at(new BridgeEngine.P(foot.x(),y,foot.z()))))errors.add("incomplete pier section at "+y+" row "+pier.row());
            }
        }
        // Every owned masonry block must have a face-connected path to a verified rock anchor.
        Set<BridgeEngine.P> remaining=new HashSet<>();
        for(var q:d.blocks().keySet())if(solid(w.at(q)))remaining.add(q);
        var queue=new ArrayDeque<BridgeEngine.P>();
        for(var q:d.anchors())if(w.at(q)==BridgeEngine.B.ROCK&&remaining.remove(q.add(0,1,0)))queue.add(q.add(0,1,0));
        int[][] dirs={{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
        while(!queue.isEmpty()){
            var q=queue.remove();for(var v:dirs){var a=q.add(v[0],v[1],v[2]);if(remaining.remove(a))queue.add(a);}
        }
        if(!remaining.isEmpty())errors.add("unanchored owned blocks: "+remaining.size());
        return errors;
    }
}
