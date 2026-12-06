package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** A substantial urban district assembled from actual V6 voxel modules.
 * Plot dimensions, module inventory, orientation and street frontage vary
 * with the available site. The axial streets always connect to the city. */
public final class V6Quarter {
    private V6Quarter(){}
    public record Design(Map<Pos,Stone> blocks,List<Pos> landings,List<Integer> sourceIds){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);sourceIds=List.copyOf(sourceIds);}
    }
    private record Plot(int x0,int x1,int z0,int z1){}
    private record Choice(V6Modules.Building b,int rotation,int area,long rank){}
    public static Optional<Design> generate(CityPlanner.Site s,long seed){
        if(s.radius()<28||s.radius()>60||s.clearance()<26||s.clearance()>64)
            return Optional.empty();
        int r=(int)Math.floor(s.radius()/Math.sqrt(2)),street=3;
        var rng=new SplittableRandom(seed^s.x()*73428767L^s.z()*912931L^s.y()*131071L);
        var masonry=new HashMap<Pos,Stone>();
        var landings=new ArrayList<Pos>();var used=new ArrayList<Integer>();
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            boolean avenue=Math.abs(x)<=street||Math.abs(z)<=street;
            masonry.put(new Pos(s.x()+x,s.y(),s.z()+z),
                avenue?((x+z)%7==0?CHISELED_STONE_BRICKS:DEEPSLATE_TILES):STONE_BRICKS);
        }
        List<Plot> plots=new ArrayList<>();
        // Vary the district grain. Large plots can subdivide along either
        // street axis, while some are reserved for a tall landmark.
        for(int ix=0;ix<2;ix++)for(int iz=0;iz<2;iz++){
            int x0=ix==0?-r+1:street+2,x1=ix==0?-street-2:r-1;
            int z0=iz==0?-r+1:street+2,z1=iz==0?-street-2:r-1;
            int width=x1-x0+1,depth=z1-z0+1;
            if(width>=31&&depth>=31){
                int cx=(x0+x1)/2,cz=(z0+z1)/2;
                if(rng.nextBoolean()){
                    plots.add(new Plot(x0,cx-1,z0,z1));plots.add(new Plot(cx+1,x1,z0,z1));
                }else{
                    plots.add(new Plot(x0,x1,z0,cz-1));plots.add(new Plot(x0,x1,cz+1,z1));
                }
            }else if(depth>=25&&width>=16&&rng.nextBoolean()){
                int z=(z0+z1)/2;
                plots.add(new Plot(x0,x1,z0,z-1));plots.add(new Plot(x0,x1,z+1,z1));
            }else plots.add(new Plot(x0,x1,z0,z1));
        }
        CaveSurvey.Terrain empty=(x,y,z)->y<s.y()?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
        for(var p:plots){
            int pw=p.x1-p.x0+1,pd=p.z1-p.z0+1;
            List<Choice> choices=new ArrayList<>();
            for(var b:V6Modules.all())for(int rot=0;rot<4;rot++){
                int w=V6Modules.width(b,rot),d=V6Modules.depth(b,rot);
                if(w>pw||d>pd||b.height()>=s.clearance()||used.contains(b.id()))continue;
                int score=w*d*2+b.height()*2;
                choices.add(new Choice(b,rot,score,rng.nextLong()));
            }
            choices.sort(Comparator.comparingInt(Choice::area).reversed().thenComparingLong(Choice::rank));
            // Select among the largest fitting structures, not always the
            // same maximum. If an imported staircase fails, try another.
            if(choices.size()>4)Collections.rotate(choices,-rng.nextInt(4));
            for(var c:choices){
                int w=V6Modules.width(c.b,c.rotation),d=V6Modules.depth(c.b,c.rotation);
                int ox=s.x()+p.x0+(pw-w)/2,oz=s.z()+p.z0+(pd-d)/2;
                var design=V6Modules.generate(c.b,ox,s.y(),oz,c.rotation);
                var reach=Walkability.reachable(design.blocks(),empty,design.entrance());
                if(!reach.containsAll(design.landings()))continue;
                masonry.putAll(design.blocks());
                landings.addAll(design.landings());used.add(c.b.id());break;
            }
        }
        if(used.size()<2)return Optional.empty();
        var center=new Pos(s.x(),s.y(),s.z());
        var reached=Walkability.reachable(masonry,empty,center);
        if(!reached.containsAll(landings))return Optional.empty();
        for(int dir:new int[]{-1,1})if(!reached.contains(new Pos(s.x()+dir*r,s.y(),s.z()))||
            !reached.contains(new Pos(s.x(),s.y(),s.z()+dir*r)))return Optional.empty();
        return Optional.of(new Design(masonry,landings,used));
    }
}
