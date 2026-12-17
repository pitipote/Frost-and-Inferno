import java.util.*;

/** Standalone bridge prototype. Minecraft adapter is deliberately separate. */
public final class BridgeEngine {
    record P(int x,int y,int z) { P add(int a,int b,int c){return new P(x+a,y+b,z+c);} }
    enum B { AIR, ROCK, DECK, EAST_STAIR, WEST_STAIR, NORTH_STAIR, SOUTH_STAIR, PIER, ARCH, RAIL, OTHER }
    interface Terrain { B at(P p); }
    record Plan(String id,P start,List<Integer> grades,int width,int span,int maxDepth) {
        Plan { grades=List.copyOf(grades); if(id.isBlank()||grades.size()<5||width<3||width%2==0||span<8||maxDepth<1||grades.get(0)!=0) throw new IllegalArgumentException("invalid plan");
            for(int i=1;i<grades.size();i++) if(Math.abs(grades.get(i)-grades.get(i-1))>1) throw new IllegalArgumentException("grade"); }
        P pos(int i,int h,int side){return start.add(i,grades.get(i)+h,side);}
    }
    record Pier(int row,int bottom,int radius) {}
    record Design(Plan plan,Map<P,B> blocks,Set<P> clearance,List<Pier> piers,Set<P> anchors) {}
    static void put(Map<P,B> m,P p,B b){m.putIfAbsent(p,b);}
    static Design design(Plan p,Terrain t){
        Map<P,B> m=new HashMap<>(); Set<P> clear=new HashSet<>(),anchors=new HashSet<>(); List<Pier> piers=new ArrayList<>();
        int n=p.grades.size(), half=p.width/2;
        for(int i=0;i<n;i++){
            boolean east=i>0&&p.grades.get(i-1)<p.grades.get(i), west=i+1<n&&p.grades.get(i+1)<p.grades.get(i);
            if(east&&west)throw new IllegalArgumentException("stair peak needs landing");
            for(int s=-half;s<=half;s++){
                put(m,p.pos(i,-1,s),east?B.EAST_STAIR:west?B.WEST_STAIR:B.DECK);
                put(m,p.pos(i,-2,s),B.DECK); put(m,p.pos(i,-3,s),B.DECK);
                for(int h=0;h<3;h++)clear.add(p.pos(i,h,s));
            }
            for(int s:new int[]{-half-1,half+1}){put(m,p.pos(i,-1,s),B.DECK);put(m,p.pos(i,0,s),B.RAIL);}
        }
        // Spread piers across the entire span. A complete stone footprint must meet rock.
        int intervals=(n-1+p.span-1)/p.span;
        for(int j=0;j<=intervals;j++){
            int i=(int)Math.round(j*(n-1.0)/intervals),top=p.pos(i,-4,0).y;
            int radius=1,bottom=Integer.MIN_VALUE;
            for(int y=top;y>=top-p.maxDepth;y--){
                int r=top-y>=60?3:top-y>=25?2:1; boolean grounded=true;
                for(int a=-r;a<=r;a++)for(int s=-r;s<=r;s++)if(t.at(new P(p.start.x+i+a,y-1,p.start.z+s))!=B.ROCK)grounded=false;
                if(grounded){radius=r;bottom=y;break;}
            }
            if(bottom==Integer.MIN_VALUE)throw new IllegalArgumentException("no rock footing at row "+i);
            piers.add(new Pier(i,bottom,radius));
            for(int a=-radius;a<=radius;a++)for(int s=-radius;s<=radius;s++){
                P foot=new P(p.start.x+i+a,bottom-1,p.start.z+s);anchors.add(foot);
                for(int y=bottom;y<=top;y++)put(m,new P(foot.x,y,foot.z),B.PIER);
            }
            // Tie the cap to every local deck row without intruding above the underside.
            for(int a=-radius;a<=radius;a++)if(i+a>=0&&i+a<n)
                for(int s=-radius;s<=radius;s++)for(int y=top;y<=p.pos(i+a,-3,s).y;y++)put(m,new P(p.start.x+i+a,y,p.start.z+s),B.PIER);
        }
        for(int j=1;j<piers.size();j++){
            int a=piers.get(j-1).row,b=piers.get(j).row;
            for(int i=a;i<=b;i++){
                double f=(i-a)/(double)(b-a);int depth=3+(int)Math.round((b-a)*0.45*Math.abs(2*f-1));
                // Solid spandrel above the stepped arch, three blocks thick across the span.
                for(int s=-1;s<=1;s++)for(int h=-3;h>=-depth;h--)put(m,p.pos(i,h,s),B.ARCH);
            }
        }
        if(!Collections.disjoint(m.keySet(),clear))throw new IllegalArgumentException("self collision");
        return new Design(p,Map.copyOf(m),Set.copyOf(clear),List.copyOf(piers),Set.copyOf(anchors));
    }
    static List<String> validate(Design d,Terrain world){
        List<String> errors=new ArrayList<>();
        for(var e:d.blocks.entrySet())if(world.at(e.getKey())!=e.getValue())errors.add("missing or changed "+e.getValue()+" at "+e.getKey());
        for(P q:d.clearance)if(world.at(q)!=B.AIR)errors.add("blocked clearance "+q);
        for(P q:d.anchors)if(world.at(q)!=B.ROCK)errors.add("lost footing "+q);
        return errors;
    }
    /** Stage against a snapshot. Failure leaves input map and ownership unchanged. */
    static Map<P,B> stage(Design d,Terrain base,Map<P,String> owners){
        for(P q:d.clearance)if(base.at(q)!=B.AIR||owners.containsKey(q))throw new IllegalArgumentException("clearance conflict "+q);
        for(P q:d.blocks.keySet())if((base.at(q)!=B.AIR&&base.at(q)!=B.ROCK)||owners.containsKey(q))throw new IllegalArgumentException("ownership conflict "+q);
        Map<P,B> patch=d.blocks;
        Terrain overlay=q->patch.getOrDefault(q,base.at(q));
        if(!validate(d,overlay).isEmpty())throw new IllegalArgumentException("invalid staged bridge");
        return patch;
    }
}
