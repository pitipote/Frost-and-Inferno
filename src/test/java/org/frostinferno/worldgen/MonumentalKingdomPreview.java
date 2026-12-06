package org.frostinferno.worldgen;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

/** Audits the actual architectural block plan against its analytical cave
 * geometry. This is not yet a Minecraft save-world integration test. */
public final class MonumentalKingdomPreview {
    public static void main(String[] args)throws Exception{
        Path out=Path.of("build/seeded-results/monumental-city");
        Files.createDirectories(out);
        var nominal=new MonumentalCavern.Profile(0,-470,0,370,151,340,42);
        if(!MonumentalCavern.fitDepth(nominal,-1024,1023,(x,z)->-160).orElseThrow().equals(nominal))
            throw new AssertionError("Adequate terrain changed cavern depth");
        var lowered=MonumentalCavern.fitDepth(nominal,-1024,1023,(x,z)->-620).orElseThrow();
        if(lowered.y()!=-775||lowered.x()!=nominal.x()||lowered.rx()!=nominal.rx())
            throw new AssertionError("Cavern did not adapt its depth");
        if(MonumentalCavern.fitDepth(nominal,-1024,1023,(x,z)->-950).isPresent())
            throw new AssertionError("Cavern accepted insufficient rock");
        System.out.println("MONUMENTAL_DEPTH_PASS nominal="+nominal.y()+" lowered="+lowered.y());
        var check=new MonumentalCavern.Field(nominal,-1024,1023,(x,z)->-160,(x,y,z)->false);
        var random=new SplittableRandom(709);
        for(int i=0;i<200000;i++){
            int x=random.nextInt(-440,441),z=random.nextInt(-410,411),y=random.nextInt(-680,-159);
            boolean old=check.inside(x,y,z)&&check.inside(x,y+1,z)&&check.inside(x,y-1,z)
                &&check.inside(x+1,y,z)&&check.inside(x-1,y,z)&&check.inside(x,y,z+1)&&check.inside(x,y,z-1);
            if((check.at(x,y,z)==CaveSurvey.Material.AIR)!=old)
                throw new AssertionError("Cached skin differs from original at "+x+","+y+","+z);
        }
        System.out.println("MONUMENTAL_INTERVAL_PASS samples=200000");
        boolean success=true;
        for(int i=0;i<3;i++){
            int min=-1024,max=1023;
            var p=switch(i){
                case 0->new MonumentalCavern.Profile(0,-470,0,400,170,325,42);
                case 1->new MonumentalCavern.Profile(-1024,-470,2048,560,240,470,77);
                default->new MonumentalCavern.Profile(1024,-470,-2048,300,135,270,112);
            };
            var terrain=new MonumentalCavern.Field(p,min,max,(x,z)->-160,(x,y,z)->false);
            int layered=0,connected=0;
            if(p.ry()>=170){
                // Probe actual undercuts, including each internal boundary.
                for(var m:terrain.promontories()){
                    int mx=p.x()+(int)Math.round(m.x()),mz=p.z()+(int)Math.round(m.z());
                    for(int dx=-80;dx<=80;dx+=4)for(int dz=-80;dz<=80;dz+=4){
                        int x=mx+dx,z=mz+dz;
                        var spans=terrain.intervals(x,z);
                        if(spans.size()!=2)continue;
                        var lower=spans.getFirst();var upper=spans.getLast();
                        int mid=(lower.floor()+lower.roof())/2;
                        if(terrain.at(x,mid,z)!=CaveSurvey.Material.AIR)continue;
                        layered++;
                        int selected=terrain.floorNear(x,z,lower.floor()+2,8,4);
                        if(selected!=Integer.MAX_VALUE){
                            if(selected>=upper.floor()||terrain.at(x,selected,z)!=CaveSurvey.Material.AIR||
                                terrain.at(x,selected-1,z)!=CaveSurvey.Material.ROCK)
                                throw new AssertionError("Altitude-aware floor selected the wrong geological layer");
                        }
                        var envelope=new CaveEnvelope(Math.floorDiv(x,16)*16,Math.floorDiv(z,16)*16,
                            p.y()-p.ry()-64,p.y()+p.ry()+64,terrain);
                        for(int y=lower.floor()-1;y<=upper.roof()+1;y++){
                            boolean exact=terrain.at(x,y,z)==CaveSurvey.Material.AIR;
                            if((envelope.zone(x,y,z)==CaveEnvelope.Zone.INTERIOR)!=exact)
                                throw new AssertionError("Layered cave carver disagrees with terrain forecast");
                        }
                        // A low opening meeting the upper chamber at a
                        // neighboring column gives a lateral connection.
                        for(int[] dxy:new int[][]{{4,0},{-4,0},{0,4},{0,-4}})
                            if(terrain.intervals(x+dxy[0],z+dxy[1]).size()==1&&
                                terrain.at(x+dxy[0],mid,z+dxy[1])==CaveSurvey.Material.AIR)connected++;
                    }
                }
                if(layered==0)throw new AssertionError("No genuine layered rock overhang");
                System.out.println("ABYSSAL_OVERHANG_PASS layeredColumns="+layered+" lateralConnectionSamples="+connected);
            }
            long start=System.nanoTime();
            var result=MonumentalKingdom.plan(terrain);
            System.out.println("MONUMENTAL_PLANNER_TIME ms="+(System.nanoTime()-start)/1000000);
            if(result.isEmpty()){System.out.println("MONUMENTAL_CITY_EMPTY "+i);success=false;continue;}
            var plan=result.get();var city=plan.city();
            long lowerDistricts=city.districts().stream().filter(district->{
                var site=district.site();var spans=terrain.intervals(site.x(),site.z());
                return spans.size()==2&&site.y()<spans.getLast().floor()&&site.y()>spans.getFirst().floor();
            }).count();
            System.out.println("ABYSSAL_LOWER_DISTRICT_COUNT "+i+" count="+lowerDistricts);
            var sectors=KingdomSectors.split(plan);
            var reachable=Walkability.audit(city,terrain);
            int bad=0;
            for(var pos:city.geometry().blocks().keySet()){
                var expected=city.rockWorks().replacements().contains(pos)?CaveSurvey.Material.ROCK:CaveSurvey.Material.AIR;
                if(terrain.at(pos.x(),pos.y(),pos.z())!=expected)bad++;
            }
            for(var pos:city.rockWorks().excavations())if(terrain.at(pos.x(),pos.y(),pos.z())!=CaveSurvey.Material.ROCK)bad++;
            for(var pos:city.rockWorks().retainedShell())if(terrain.at(pos.x(),pos.y(),pos.z())!=CaveSurvey.Material.ROCK)bad++;
            for(var pos:city.geometry().clearance())if(terrain.at(pos.x(),pos.y(),pos.z())!=CaveSurvey.Material.AIR)bad++;
            for(var pos:city.geometry().anchors())if(terrain.at(pos.x(),pos.y(),pos.z())!=CaveSurvey.Material.ROCK)bad++;
            var blocks=city.geometry().blocks();
            int low=blocks.keySet().stream().mapToInt(Pos::y).min().orElseThrow(),high=blocks.keySet().stream().mapToInt(Pos::y).max().orElseThrow();
            int xmin=blocks.keySet().stream().mapToInt(Pos::x).min().orElseThrow(),xmax=blocks.keySet().stream().mapToInt(Pos::x).max().orElseThrow();
            int zmin=blocks.keySet().stream().mapToInt(Pos::z).min().orElseThrow(),zmax=blocks.keySet().stream().mapToInt(Pos::z).max().orElseThrow();
            String report="MONUMENTAL_CITY "+i+" cavern="+(p.rx()*2)+"x"+(p.ry()*2)+"x"+(p.rz()*2)
                +" city="+(xmax-xmin+1)+"x"+(high-low+1)+"x"+(zmax-zmin+1)+" masonry="+blocks.size()
                +" districts="+city.districts().size()+" routes="+city.routes().size()+" sectors="+sectors.size()
                +" cliffDistricts="+city.districts().stream().filter(d->d.kind()==CityPlanner.Kind.CLIFF_HOMES).count()+" excavations="+city.rockWorks().excavations().size()
                +" reachable="+reachable.reachableDistricts()+"/"+reachable.totalDistricts()+" invalidCells="+bad;
            System.out.println(report);Files.writeString(out.resolve("city-"+i+".txt"),report);
            long ensembles=city.districts().stream().filter(d->d.kind()!=CityPlanner.Kind.PALACE&&
                d.site().radius()>=24&&d.site().clearance()>=44).count();
            long smallResidential=city.districts().stream().filter(d->d.kind()==CityPlanner.Kind.RESIDENCES&&
                d.site().radius()<12&&d.site().clearance()>=20).count();
            String composition="MONUMENTAL_COMPOSITION "+i+" ensembles="+ensembles+" smallResidential="+smallResidential;
            System.out.println(composition);Files.writeString(out.resolve("city-"+i+"-composition.txt"),composition);
            if(i==1&&ensembles<3)throw new AssertionError("City still lacks multiple substantial architectural ensembles");
            if(smallResidential>8)throw new AssertionError("Detached village-scale infill has returned");

            var palette=new EnumMap<StoneArchitecture.Stone,Integer>(StoneArchitecture.Stone.class);
            for(var material:blocks.values())palette.merge(material,1,Integer::sum);
            for(var material:StoneArchitecture.Stone.values())if(i==1&&material.ordinal()<=StoneArchitecture.Stone.DEEPSLATE_BRICK_WALL.ordinal()&&!palette.containsKey(material))
                throw new AssertionError("Missing architectural palette material "+material);
            int metal=0,lights=0;
            for(var e:blocks.entrySet())if(e.getValue()==StoneArchitecture.Stone.ANVIL||e.getValue()==StoneArchitecture.Stone.CAULDRON||(e.getValue()==StoneArchitecture.Stone.SOUL_LANTERN||e.getValue()==StoneArchitecture.Stone.LANTERN)){
                var q=e.getKey();var support=blocks.get(new Pos(q.x(),q.y()-1,q.z()));
                if(support==null||!support.fullCube())throw new AssertionError("Unsupported ornament "+q);
                if(e.getValue()==StoneArchitecture.Stone.SOUL_LANTERN||e.getValue()==StoneArchitecture.Stone.LANTERN)lights++;else metal++;
            }
            if(metal>96||lights>96)throw new AssertionError("Excessive metal salvage or lighting");
            System.out.println("MONUMENTAL_ORNAMENTS metal="+metal+" lights="+lights);
            System.out.println("MONUMENTAL_STONE_PALETTE "+palette);
            Files.writeString(out.resolve("city-"+i+"-palette.txt"),palette.toString());
            PreviewExport.render(blocks,out.resolve("city-"+i+".png"),"Adaptive monumental city prototype "+i+" - "+city.districts().size()+" districts");
            // Actual analytical floor geometry, with every masonry column
            // highlighted in contrasting stone. Orthographic, not invented art.
            int w=2*p.rx()+1,h=2*p.rz()+1;
            var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
            var occupied=new HashSet<Long>();
            for(var q:blocks.keySet())occupied.add(((long)q.x()<<32)^(q.z()&0xffffffffL));
            for(int dz=0;dz<h;dz++)for(int dx=0;dx<w;dx++){
                int x=p.x()-p.rx()+dx,z=p.z()-p.rz()+dz;
                var c=terrain.column(x,z);int color=0x141920;
                if(c.open()){
                    int shade=Math.max(32,Math.min(190,85+(c.floor()-p.y()+p.ry())*2/3));
                    color=new Color(shade,shade,Math.min(255,shade+10)).getRGB();
                }
                if(occupied.contains(((long)x<<32)^(z&0xffffffffL)))color=0xc9bb9a;
                img.setRGB(dx,dz,color);
            }
            ImageIO.write(img,"png",out.resolve("city-"+i+"-geological-plan.png").toFile());
            // Exact vertical slices through the palace and surrounding abyss.
            // Unlike an isolated architecture render, these show the rock floor,
            // ceiling, pillars, built floors and open drops on one block scale.
            int lowest=Integer.MAX_VALUE,highest=Integer.MIN_VALUE,steep=0;
            for(int z=p.z()-p.rz();z<=p.z()+p.rz();z+=8)
                for(int x=p.x()-p.rx();x<=p.x()+p.rx();x+=8){
                    var c=terrain.column(x,z);if(!c.open())continue;
                    lowest=Math.min(lowest,c.floor());highest=Math.max(highest,c.floor());
                    var n=terrain.column(x+16,z);
                    if(n.open()&&Math.abs(n.floor()-c.floor())>=32)steep++;
                }
            System.out.println("MONUMENTAL_RELIEF "+i+" floorRange="+(highest-lowest)+" steep16BlockSections="+steep);
            if(highest-lowest<(i==2?70:100)||steep==0)success=false;
            for(int axis=0;axis<2;axis++){
                int radius=axis==0?p.rx():p.rz(),extent=p.ry()+64;
                int sw=2*radius+1,sh=2*extent+1;
                var slice=new BufferedImage(sw*2,sh*2,BufferedImage.TYPE_INT_RGB);
                for(int j=0;j<sh;j++)for(int k=0;k<sw;k++){
                    int x=p.x()+(axis==0?k-radius:0),z=p.z()+(axis==1?k-radius:0),y=p.y()+extent-j;
                    var q=new Pos(x,y,z);
                    boolean air=terrain.at(x,y,z)==CaveSurvey.Material.AIR||city.rockWorks().excavations().contains(q);
                    int rgb=blocks.containsKey(q)?0xc5b49b:air?0x182a3a:0x57595e;
                    for(int dy=0;dy<2;dy++)for(int dx=0;dx<2;dx++)slice.setRGB(k*2+dx,j*2+dy,rgb);
                }
                ImageIO.write(slice,"png",out.resolve("city-"+i+"-vertical-section-"+axis+".png").toFile());
            }
            if(i==1)AbyssalView.export(terrain,city,out);
            if(!reachable.complete()||bad!=0||city.districts().size()<8||blocks.size()<100000||sectors.size()<2)success=false;
        }
        if(!success)throw new AssertionError("Monumental city prototype has not reached minimum integration quality");
    }
}
