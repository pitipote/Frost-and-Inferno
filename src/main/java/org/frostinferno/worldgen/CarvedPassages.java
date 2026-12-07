package org.frostinferno.worldgen;

import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Dress the actual exposed geological faces of connected passages.
 * No corridor is bored through an unrelated building. A lining replaces
 * existing solid rock, so its masonry never narrows the original lane. */
final class CarvedPassages {
    private CarvedPassages(){}
    record Section(Pos floor,int dx,int dz,int left,int right,int roof){}
    static Pos p(Pos a,int x,int y,int z){return new Pos(a.x()+x,a.y()+y,a.z()+z);}
    static Pos cross(Section s,int u,int y,int v){return p(s.floor,-s.dz*u+s.dx*v,y,s.dx*u+s.dz*v);}
    static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::z).thenComparingInt(Pos::y);
    static CityBlueprint.SurveyedCity enrich(CityBlueprint.SurveyedCity old,MonumentalCavern.Field t){
        var prior=Walkability.reachableCity(old,t);
        var blocks=new HashMap<>(old.geometry().blocks());
        var clear=new HashSet<>(old.geometry().clearance());
        var cuts=new HashSet<>(old.rockWorks().excavations());
        var replace=new HashSet<>(old.rockWorks().replacements());
        var shell=old.rockWorks().retainedShell();
        var anchors=old.geometry().anchors();
        class Survey{
            boolean rock(Pos q){
                return !blocks.containsKey(q)&&!cuts.contains(q)&&
                    t.at(q.x(),q.y(),q.z())==CaveSurvey.Material.ROCK;
            }
            boolean air(Pos q){
                return !blocks.containsKey(q)&&!shell.contains(q)&&
                    (cuts.contains(q)||t.at(q.x(),q.y(),q.z())==CaveSurvey.Material.AIR);
            }
            boolean dressable(Pos q){
                return rock(q)&&!anchors.contains(q)&&!shell.contains(q)&&!clear.contains(q);
            }
            int side(Pos q,int dx,int dz){
                for(int u=1;u<=6;u++){
                    Pos a=p(q,dx*u,2,dz*u);
                    if(rock(a)&&rock(p(a,0,-1,0))&&rock(p(a,0,1,0)))return u;
                    if(!air(a))return 0;
                }
                return 0;
            }
            Section section(Pos q,int dx,int dz){
                if(GrandCauseway.reservedApproach(old,q))return null;
                int left=side(q,dz,-dx),right=side(q,-dz,dx);
                if(left==0||right==0||left+right<3||left+right>11)return null;
                int roof=0;
                for(int h=3;h<=10;h++){
                    if(rock(p(q,0,h,0))){roof=h;break;}
                    if(!air(p(q,0,h,0)))break;
                }
                return roof==0?null:new Section(q,dx,dz,left,right,roof);
            }
            Section next(Section s,int direction){
                for(int y:new int[]{0,1,-1}){
                    var q=p(s.floor,s.dx*direction,y,s.dz*direction);
                    if(!prior.contains(q))continue;
                    var n=section(q,s.dx,s.dz);
                    if(n!=null&&Math.abs(n.left-s.left)<=1&&Math.abs(n.right-s.right)<=1&&
                        Math.abs(n.roof-s.roof)<=2)return n;
                }
                return null;
            }
        }
        var survey=new Survey();
        var seen=new HashSet<Pos>();var groups=new ArrayList<List<Section>>();
        for(var q:prior.stream().sorted(ORDER).toList()){
            if(seen.contains(q))continue;
            for(int[] d:new int[][]{{1,0},{0,1}}){
                var s=survey.section(q,d[0],d[1]);
                if(s==null)continue;
                var run=new ArrayList<Section>();run.add(s);
                for(int sign:new int[]{-1,1}){
                    var cur=s;
                    for(int i=0;i<100;i++){
                        var n=survey.next(cur,sign);
                        if(n==null||seen.contains(n.floor)||run.stream().anyMatch(a->a.floor.equals(n.floor)))break;
                        if(sign<0)run.addFirst(n);else run.add(n);
                        cur=n;
                    }
                }
                if(run.size()<5)continue;
                groups.add(run);for(var a:run)seen.add(a.floor);break;
            }
        }
        groups.sort(Comparator.comparingInt((List<Section> a)->a.size()).reversed().thenComparing(a->a.getFirst().floor,ORDER));
        int installed=0,wallCells=0,roofCells=0,niches=0,steps=0;
        var painted=new HashSet<Pos>();
        for(var run:groups){
            if(installed>=60)break;
            var masonry=new HashMap<Pos,Stone>();var nicheCuts=new HashSet<Pos>();
            int walls=0,roofs=0,recess=0,stairs=0;
            for(int i=0;i<run.size();i++){
                var s=run.get(i);boolean rib=i==0||i==run.size()-1||i%6==0;
                for(int side:new int[]{-1,1}){
                    int w=side<0?s.left:s.right;
                    for(int h=1;h<=s.roof;h++){
                        Pos q=cross(s,side*w,h,0);
                        if(!survey.dressable(q))continue;
                        // Only the exposed face is dressed; the native
                        // rock behind it remains the load-bearing body.
                        if(!survey.air(cross(s,side*(w-1),h,0)))continue;
                        if(!rib&&i%6==3&&h==3&&s.roof>=5&&w>=2){
                            var back=cross(s,side*(w+1),h,0);
                            var deep=cross(s,side*(w+2),h,0);
                            if(survey.dressable(back)&&survey.rock(deep)){
                                nicheCuts.add(q);masonry.put(back,CHISELED_POLISHED_BLACKSTONE);recess++;continue;
                            }
                        }
                        Stone mat=h==1?POLISHED_BLACKSTONE_BRICKS:
                            h==2?rib?CHISELED_TUFF_BRICKS:POLISHED_DEEPSLATE:
                            h>=s.roof-1?POLISHED_DEEPSLATE:
                            rib?POLISHED_BASALT:DEEPSLATE_BRICKS;
                        masonry.put(q,mat);walls++;
                    }
                }
                for(int u=-s.left+1;u<s.right;u++){
                    for(int h=3;h<=s.roof+2;h++){
                        var q=cross(s,u,h,0);
                        if(!survey.dressable(q))continue;
                        if(!survey.air(cross(s,u,h-1,0)))break;
                        masonry.put(q,rib?POLISHED_DEEPSLATE:
                            u==0&&i%6==3?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES);
                        roofs++;break;
                    }
                }
                if(i>0&&run.get(i-1).floor.y()!=s.floor.y())stairs++;
            }
            if(walls<run.size()*2||roofs<run.size())continue;
            // Each accepted section is an atomic surface treatment,
            // never a scatter of individually placed unsupported blocks.
            if(masonry.keySet().stream().anyMatch(painted::contains)||
                nicheCuts.stream().anyMatch(painted::contains)||
                !Collections.disjoint(masonry.keySet(),nicheCuts))continue;
            for(var e:masonry.entrySet()){blocks.put(e.getKey(),e.getValue());replace.add(e.getKey());}
            cuts.addAll(nicheCuts);clear.removeAll(nicheCuts);
            painted.addAll(masonry.keySet());painted.addAll(nicheCuts);
            for(int i=0;i<run.size();i++){
                var s=run.get(i);
                boolean step=i>0&&run.get(i-1).floor.y()!=s.floor.y()||
                    i+1<run.size()&&run.get(i+1).floor.y()!=s.floor.y();
                if(blocks.get(s.floor)!=null&&blocks.get(s.floor).fullCube())
                    blocks.put(s.floor,step?POLISHED_DEEPSLATE:i%6==0?CHISELED_TUFF_BRICKS:DEEPSLATE_TILES);
                for(int side:new int[]{-1,1}){
                    var q=cross(s,side*((side<0?s.left:s.right)-1),0,0);
                    if(prior.contains(q)&&blocks.containsKey(q)&&blocks.get(q).fullCube())
                        blocks.put(q,POLISHED_BLACKSTONE_BRICKS);
                }
            }
            installed++;wallCells+=walls;roofCells+=roofs;niches+=recess;steps+=stairs;
            System.out.println("V30_CARVED_PASSAGE start="+run.getFirst().floor+" end="+run.getLast().floor+
                " length="+run.size()+" wall="+walls+" roof="+roofs+" recesses="+recess);
        }
        if(installed==0){System.out.println("V30_PASSAGES sections=0");return old;}
        var result=new CityBlueprint.SurveyedCity(old.districts(),old.routes(),new CityBlueprint.Piece(blocks,clear,anchors),
            new CityBlueprint.RockWorks(cuts,replace,shell));
        if(!Walkability.reachableCity(result,t).containsAll(prior)||!Walkability.audit(result,t).complete()){
            System.out.println("V30_PASSAGES_ROLLBACK");return old;
        }
        System.out.println("V30_PASSAGES sections="+installed+" walls="+wallCells+" roofs="+roofCells+" niches="+niches+" steps="+steps);
        return result;
    }
}
