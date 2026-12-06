package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Optional ornamental pass over finished geometry. No changes to the
 * load-bearing full-block footprint, no vegetation, no cuts into geology.
 * Partial blocks are added only outside every reserved walking volume. */
public final class AgedStoneDetail {
    private AgedStoneDetail(){}
    private static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;return n^(n>>>31);
    }
    private static long rank(Pos p,long seed){
        return hash(seed^p.x()*73428767L^p.y()*131071L^p.z()*912931L);
    }
    private static Pos at(Pos p,int dx,int dy,int dz){return new Pos(p.x()+dx,p.y()+dy,p.z()+dz);}
    private static boolean full(Map<Pos,Stone> blocks,Pos q){
        var m=blocks.get(q);return m!=null&&m.fullCube();
    }
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::y).thenComparingInt(Pos::z);
    private record Ornament(Pos q,Stone material){}
    public static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity base,CaveSurvey.Terrain terrain,long seed){
        var original=base.geometry().blocks();
        var blocks=new HashMap<>(original);
        var reached=Walkability.reachableCity(base,terrain);
        var clear=base.geometry().clearance();
        var anchors=base.geometry().anchors();
        var works=base.rockWorks();
        var ornaments=new ArrayList<Ornament>();
        int weathered=0;
        for(var e:original.entrySet()){
            var p=e.getKey();var m=e.getValue();
            long h=rank(p,seed);
            // Coherent patches of age, not uniformly random texture noise.
            var patch=new Pos(Math.floorDiv(p.x(),9),Math.floorDiv(p.y(),7),Math.floorDiv(p.z(),9));
            long age=rank(patch,seed^0x414745L);
            boolean exterior=(h&3)==0&&(!original.containsKey(at(p,1,0,0))||!original.containsKey(at(p,-1,0,0))
                ||!original.containsKey(at(p,0,0,1))||!original.containsKey(at(p,0,0,-1)));
            if(exterior){
                Stone next=m;
                if((age&7)<=2){
                    if(m==DEEPSLATE_BRICKS)next=CRACKED_DEEPSLATE_BRICKS;
                    if(m==DEEPSLATE_TILES)next=CRACKED_DEEPSLATE_TILES;
                }
                if((age&15)==7){
                    if(m==STONE_BRICKS)next=TUFF_BRICKS;
                    if(m==POLISHED_DEEPSLATE)next=POLISHED_TUFF;
                }
                // Continuous basalt pilasters and carved mineral medallions.
                if(m==POLISHED_DEEPSLATE&&(rank(new Pos(p.x(),0,p.z()),seed^0x434f4c554d4eL)&15)==3)next=POLISHED_BASALT;
                if(m==CHISELED_STONE_BRICKS&&(age&7)==5)next=CHISELED_TUFF;
                if(next!=m){blocks.put(p,next);weathered++;}
            }
            if((h&15)!=0||!m.fullCube())continue;
            // Roof finials: isolated wall posts or low stone caps above
            // exposed masonry. Keep neighboring columns free of wall joins.
            var above=at(p,0,1,0);
            if(!original.containsKey(above)&&!original.containsKey(at(above,0,1,0))
                &&!original.containsKey(at(above,1,0,0))&&!original.containsKey(at(above,-1,0,0))
                &&!original.containsKey(at(above,0,0,1))&&!original.containsKey(at(above,0,0,-1))
                &&(m==POLISHED_DEEPSLATE||m==CHISELED_STONE_BRICKS||m==DEEPSLATE_TILES)){
                Stone cap=(h&64)==0?DEEPSLATE_BRICK_SLAB:DEEPSLATE_BRICK_WALL;
                // Restrict functional metal objects to carved plinths or
                // isolated polished stone pedestals, never random floor tiles.
                if(m==CHISELED_STONE_BRICKS){
                    if((h&0x300)==0)cap=ANVIL;
                    else if((h&0x300)==0x100)cap=CAULDRON;
                    else if((h&0x700)==0x200)cap=SOUL_LANTERN;
                }else if(m==POLISHED_DEEPSLATE&&(h&0x700)==0x300)cap=SOUL_LANTERN;
                ornaments.add(new Ornament(above,cap));
            }
            // Default north-facing stair bracket under an exposed stone
            // projection. It is decorative, never counted as a walking tread.
            var below=at(p,0,-1,0);
            if(m==POLISHED_DEEPSLATE&&full(original,at(below,0,0,1))&&!original.containsKey(below)
                &&!original.containsKey(at(below,0,0,-1)))
                ornaments.add(new Ornament(below,DEEPSLATE_BRICK_STAIRS));
        }
        ornaments.sort(Comparator.comparing(Ornament::q,ORDER).thenComparingInt(o->o.material.ordinal()));
        int detail=0,metal=0,lights=0;
        for(var o:ornaments){
            var q=o.q();
            if(detail>=12000)break;
            if(blocks.containsKey(q)||clear.contains(q)||anchors.contains(q)||works.excavations().contains(q)
                ||works.retainedShell().contains(q)||terrain.at(q.x(),q.y(),q.z())!=CaveSurvey.Material.AIR)continue;
            boolean walk=false;
            for(int dy=1;dy<=3;dy++)if(reached.contains(at(q,0,-dy,0))){walk=true;break;}
            if(walk)continue;
            if(o.material==DEEPSLATE_BRICK_WALL){
                if(blocks.containsKey(at(q,1,0,0))||blocks.containsKey(at(q,-1,0,0))
                    ||blocks.containsKey(at(q,0,0,1))||blocks.containsKey(at(q,0,0,-1)))continue;
            }else if(blocks.get(at(q,1,0,0))==DEEPSLATE_BRICK_WALL||blocks.get(at(q,-1,0,0))==DEEPSLATE_BRICK_WALL
                ||blocks.get(at(q,0,0,1))==DEEPSLATE_BRICK_WALL||blocks.get(at(q,0,0,-1))==DEEPSLATE_BRICK_WALL)continue;
            boolean vessel=o.material==ANVIL||o.material==CAULDRON;
            boolean light=o.material==SOUL_LANTERN;
            if(vessel||light){
                // Full masonry support is mandatory for falling anvils and
                // standing lanterns. Bound salvage and light per kingdom.
                if(!full(blocks,at(q,0,-1,0)))continue;
                if(vessel&&metal>=96||light&&lights>=96)continue;
                if(vessel)metal++;else lights++;
            }
            blocks.put(q,o.material);detail++;
        }
        var result=new CityBlueprint.SurveyedCity(base.districts(),base.routes(),
            new CityBlueprint.Piece(blocks,clear,anchors),works);
        if(!Walkability.audit(result,terrain).complete())return base;
        if(Boolean.getBoolean("frostinferno.worldgenDebug"))
            System.out.println("FROST_STONE_DETAIL weathered="+weathered+" shaped="+detail+" metal="+metal+" lights="+lights);
        return result;
    }
}
