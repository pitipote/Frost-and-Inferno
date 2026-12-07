package org.frostinferno.worldgen;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Diagnostic perspective view of real planned block coordinates and host rock.
 * Exact voxel traversal, simple distance fog; no generated imagery or shaders.
 * Partial blocks are represented by their occupied voxel in this preview. */
final class AbyssalView {
    private static final Stone[] PALETTE=Stone.values();
    private record Vec(double x,double y,double z){
        Vec add(Vec v){return new Vec(x+v.x,y+v.y,z+v.z);}
        Vec scale(double k){return new Vec(x*k,y*k,z*k);}
        Vec sub(Vec v){return add(v.scale(-1));}
        Vec cross(Vec v){return new Vec(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x);}
        Vec unit(){return scale(1/Math.sqrt(x*x+y*y+z*z));}
    }
    private record Hit(double distance,int type,int face,int x,int y,int z){}
    private final MonumentalCavern.Field field;
    private final int x0,y0,z0,nx,ny,nz,w,d;
    private final int[] floors,roofs;
    private final byte[][] sections;
    private AbyssalView(MonumentalCavern.Field field,CityBlueprint.SurveyedCity city){
        this.field=field;var p=field.profile();
        x0=p.x()-(int)Math.ceil(p.rx()*1.14)-4;
        z0=p.z()-(int)Math.ceil(p.rz()*1.14)-4;y0=p.y()-p.ry()-165;
        nx=(2*(p.x()-x0)+16)/16;nz=(2*(p.z()-z0)+16)/16;ny=(2*(p.y()-y0)+16)/16;
        w=nx*16;d=nz*16;floors=new int[w*d];roofs=new int[w*d];
        Arrays.fill(floors,Integer.MIN_VALUE);
        sections=new byte[nx*ny*nz][];
        city.geometry().blocks().forEach((q,m)->put(q,(byte)(m.ordinal()+1)));
        for(var q:city.rockWorks().excavations())put(q,(byte)-1);
        for(var q:city.rockWorks().retainedShell())put(q,(byte)-2);
        for(var q:city.geometry().anchors())if(!city.geometry().blocks().containsKey(q))put(q,(byte)-2);
    }
    private AbyssalView(Map<Pos,Stone> blocks){
        field=null;x0=-64;y0=-16;z0=-80;nx=8;ny=11;nz=9;
        w=nx*16;d=nz*16;floors=new int[w*d];roofs=new int[w*d];
        sections=new byte[nx*ny*nz][];
        blocks.forEach((q,m)->put(q,(byte)(m.ordinal()+1)));
    }
    static void exportTemplateStudy(ReferenceAcropolis.Design design,Path out)throws Exception{
        var scene=new AbyssalView(design.blocks());
        scene.render(new Camera(new Vec(.5,2.62,-41.5),new Vec(.5,13,-51.5),0),out.resolve("royal-nave.png"));
        scene.render(new Camera(new Vec(.5,18.62,-50.5),new Vec(12.5,20,-42.5),0),out.resolve("royal-gallery.png"));
        scene.render(new Camera(new Vec(.5,2.62,29.5),new Vec(.5,22,-37.5),0),out.resolve("central-street.png"));
        scene.render(new Camera(new Vec(57,52,48),new Vec(0,40,-20),0),out.resolve("capital-silhouette.png"));
    }
    static void exportStreetStudy(StreetFirstCapital.Design design,Path out)throws Exception{
        var scene=new AbyssalView(design.blocks());
        scene.render(new Camera(new Vec(.5,2.62,41.5),new Vec(.5,17,-40),0),out.resolve("street-entrance.png"));
        scene.render(new Camera(new Vec(.5,2.62,8.5),new Vec(.5,10,-45),0),out.resolve("street-middle.png"));
        scene.render(new Camera(new Vec(.5,2.62,-15.5),new Vec(-25,7,-15.5),0),out.resolve("cross-street.png"));
        var palace=design.lots().getLast();
        scene.render(new Camera(new Vec(.5,2.62,palace.z1()-2.5),new Vec(.5,6,palace.z0()+4),0),out.resolve("palace-hall.png"));
    }
    private int section(int x,int y,int z){return ((x>>4)*nz+(z>>4))*ny+(y>>4);}
    private static int local(int x,int y,int z){return (y&15)*256+(z&15)*16+(x&15);}
    private void put(Pos q,byte v){
        int x=q.x()-x0,y=q.y()-y0,z=q.z()-z0;
        if(x<0||x>=w||z<0||z>=d||y<0||y>=ny*16)return;
        int k=section(x,y,z);
        if(sections[k]==null)sections[k]=new byte[4096];
        sections[k][local(x,y,z)]=v;
    }
    private int cell(int x,int y,int z){
        int ix=x-x0,iy=y-y0,iz=z-z0;
        if(ix<0||ix>=w||iz<0||iz>=d||iy<0||iy>=ny*16)return field==null?-1:0;
        var section=sections[section(ix,iy,iz)];
        if(section!=null){
            int m=section[local(ix,iy,iz)];
            if(m==-1)return -1;
            if(m==-2)return 0;
            if(m>0)return m;
        }
        if(field==null)return y<0?0:-1;
        int k=iz*w+ix;
        // In the small region where geological columns have multiple air
        // intervals, use the same exact skin predicate as the native planner.
        if(floors[k]==Integer.MAX_VALUE)return field.at(x,y,z)==CaveSurvey.Material.AIR?-1:0;
        if(floors[k]==Integer.MIN_VALUE){
            if(field.intervals(x,z).size()>1||
               field.intervals(x+1,z).size()>1||field.intervals(x-1,z).size()>1||
               field.intervals(x,z+1).size()>1||field.intervals(x,z-1).size()>1){
                floors[k]=Integer.MAX_VALUE;
                return field.at(x,y,z)==CaveSurvey.Material.AIR?-1:0;
            }
            var c=field.column(x,z);
            int lo=c.floor()+2,hi=c.roof()-2;
            if(!c.open()){lo=1;hi=0;}
            else for(var n:java.util.List.of(field.column(x+1,z),field.column(x-1,z),
                     field.column(x,z+1),field.column(x,z-1))){
                if(!n.open()){lo=1;hi=0;break;}
                lo=Math.max(lo,n.floor()+1);hi=Math.min(hi,n.roof()-1);
            }
            floors[k]=lo;roofs[k]=hi;
        }
        return y>=floors[k]&&y<=roofs[k]?-1:0;
    }
    private Hit ray(Vec o,Vec v,double limit){
        int x=(int)Math.floor(o.x),y=(int)Math.floor(o.y),z=(int)Math.floor(o.z);
        int sx=v.x>=0?1:-1,sy=v.y>=0?1:-1,sz=v.z>=0?1:-1;
        double dx=v.x==0?Double.POSITIVE_INFINITY:Math.abs(1/v.x);
        double dy=v.y==0?Double.POSITIVE_INFINITY:Math.abs(1/v.y);
        double dz=v.z==0?Double.POSITIVE_INFINITY:Math.abs(1/v.z);
        double tx=v.x==0?dx:((sx>0?x+1:x)-o.x)/v.x;
        double ty=v.y==0?dy:((sy>0?y+1:y)-o.y)/v.y;
        double tz=v.z==0?dz:((sz>0?z+1:z)-o.z)/v.z;
        int face=1;double t=0;
        while(t<=limit){
            int c=cell(x,y,z);
            if(c>=0)return new Hit(t,c,face,x,y,z);
            if(tx<=ty&&tx<=tz){t=tx;tx+=dx;x+=sx;face=0;}
            else if(ty<=tz){t=ty;ty+=dy;y+=sy;face=1;}
            else{t=tz;tz+=dz;z+=sz;face=2;}
        }
        return new Hit(limit,-1,1,x,y,z);
    }
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::y).thenComparingInt(Pos::z);
    private record Camera(Vec eye,Vec target,double score){}
    private Camera camera(CityBlueprint.SurveyedCity city,int side){
        var p=field.profile();var royal=city.districts().getFirst().site();
        Vec target=new Vec(p.x()+.5,royal.y()+royal.clearance()*.40,p.z()+.5);
        var reachable=Walkability.reachableCity(city,field).stream()
            .filter(q->Math.floorMod(q.x(),9)==0&&Math.floorMod(q.z(),9)==0)
            .sorted(ORDER).toList();
        Camera best=null;
        for(var q:reachable){
            double distance=Math.hypot(q.x()-p.x(),q.z()-p.z());
            if(distance<90||distance>350||side*(q.x()-p.x())<20)continue;
            var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
            if(cell(q.x(),q.y()+2,q.z())>=0||cell(q.x(),q.y()+3,q.z())>=0)continue;
            var v=target.sub(eye).unit();var hit=ray(eye,v,500);
            if(hit.distance<32)continue;
            double near=Math.hypot(hit.x-p.x(),hit.z-p.z());
            double score=(hit.type>0&&near<120?600:0)+Math.min(hit.distance,240)
                -Math.abs(distance-210)*.35+Math.max(-80,Math.min(80,q.y()-royal.y()))*.3;
            if(best==null||score>best.score)best=new Camera(eye,target,score);
        }
        return best;
    }
    private static int rgb(int type){
        if(type<=0)return 0x777d84;
        return switch(PALETTE[type-1]){
            case DEEPSLATE_TILES,CRACKED_DEEPSLATE_TILES -> 0x494d58;
            case DEEPSLATE_BRICKS,CRACKED_DEEPSLATE_BRICKS -> 0x67696f;
            case STONE_BRICKS,CHISELED_STONE_BRICKS -> 0xb1aaa0;
            case POLISHED_TUFF,TUFF_BRICKS,CHISELED_TUFF -> 0x9b9f8c;
            case POLISHED_DEEPSLATE,POLISHED_BASALT -> 0x83858d;
            case SOUL_LANTERN -> 0x72b5c8;
            case LANTERN -> 0xd5a36a;
            case POLISHED_BLACKSTONE_BRICKS -> 0x34343b;
            case CHISELED_POLISHED_BLACKSTONE -> 0x49474e;
            case POLISHED_ANDESITE -> 0x909395;
            case CHISELED_TUFF_BRICKS -> 0x84887b;
            case SMOOTH_STONE -> 0xb0b0ab;
            case DEEPSLATE_TILE_SLAB, POLISHED_BLACKSTONE_BRICK_WALL -> 0x484951;
            case STONE_BRICK_SLAB, IRON_BARS -> 0x96999b;
            default -> 0x5c6068;
        };
    }
    private static int blend(int color,double shade,double fog){
        int bg=0x202c3b;
        int r=(int)Math.max(0,Math.min(255,((color>>16&255)*shade)*(1-fog)+(bg>>16&255)*fog));
        int g=(int)Math.max(0,Math.min(255,((color>>8&255)*shade)*(1-fog)+(bg>>8&255)*fog));
        int b=(int)Math.max(0,Math.min(255,(color&255)*shade*(1-fog)+(bg&255)*fog));
        return r<<16|g<<8|b;
    }
    private void render(Camera c,Path file)throws Exception{
        int width=1280,height=720;
        var forward=c.target.sub(c.eye).unit();
        var right=forward.cross(new Vec(0,1,0)).unit();var up=right.cross(forward).unit();
        double scale=Math.tan(Math.toRadians(68)/2),aspect=width/(double)height;
        var image=new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<height;y++)for(int x=0;x<width;x++){
            double u=(2*(x+.5)/width-1)*scale*aspect,v=(1-2*(y+.5)/height)*scale;
            var hit=ray(c.eye,forward.add(right.scale(u)).add(up.scale(v)).unit(),640);
            double shade=hit.face==1?1.02:hit.face==0?.79:.65;
            long h=(hit.x*73428767L)^(hit.y*131071L)^(hit.z*912931L);
            shade*=.90+(h&15)*.01;
            double fog=1-Math.exp(-hit.distance/250.0);
            int color=hit.type==0&&field!=null?LabRockPalette.column(field.profile().seed(),hit.x,hit.z).at(hit.y).rgb:rgb(hit.type);
            image.setRGB(x,y,blend(color,shade,hit.type<0?1:fog));
        }
        var g=image.createGraphics();g.setColor(new Color(10,15,20,180));g.fillRect(0,height-50,width,50);
        g.setColor(Color.WHITE);g.setFont(new Font("SansSerif",Font.PLAIN,16));
        g.drawString("ACTUAL VOXEL PLAN  |  camera "+(int)c.eye.x+", "+(int)c.eye.y+", "+(int)c.eye.z+
            "  |  diagnostic fog, partial blocks shown as voxels",16,height-18);
        g.dispose();ImageIO.write(image,"png",file.toFile());
    }
    // Inspect ordinary monumental districts as well as the palace.
    // Select actual reachable eye positions near the district, and score
    // unobstructed views towards its upper facade, not an invented camera.
    private Camera districtCamera(CityBlueprint.SurveyedCity city,CityPlanner.Site site){
        var target=new Vec(site.x()+.5,site.y()+site.clearance()*.40,site.z()+.5);
        var reachable=Walkability.reachableCity(city,field).stream()
            .filter(q->Math.floorMod(q.x(),5)==0&&Math.floorMod(q.z(),5)==0)
            .sorted(ORDER).toList();
        Camera best=null;
        for(var q:reachable){
            double distance=Math.hypot(q.x()-site.x(),q.z()-site.z());
            if(distance<site.radius()+5||distance>site.radius()+100||Math.abs(q.y()-site.y())>45)continue;
            var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
            if(cell(q.x(),q.y()+2,q.z())>=0||cell(q.x(),q.y()+3,q.z())>=0)continue;
            var hit=ray(eye,target.sub(eye).unit(),300);
            if(hit.type<=0||Math.hypot(hit.x-site.x(),hit.z-site.z())>site.radius()+5||hit.distance<12)continue;
            double score=100-Math.abs(distance-site.radius()-30)-Math.abs(q.y()-site.y())*.4;
            if(best==null||score>best.score)best=new Camera(eye,target,score);
        }
        return best;
    }
    /** Uninhabited field views isolate geology and use actual generated
     * air/rock occupancy and the same palette as ArchitectureLab.place. */
    static void exportGeology(MonumentalCavern.Field field,Path out)throws Exception{
        var empty=new CityBlueprint.SurveyedCity(java.util.List.of(),java.util.List.of(),
            new CityBlueprint.Piece(Map.of(),Set.of(),Set.of()));
        var scene=new AbyssalView(field,empty);var p=field.profile();
        int n=0;
        for(int[] direction:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            Camera best=null;
            for(int radius:new int[]{105,140,175,210})for(int offset:new int[]{-100,-50,0,50,100})
                for(int height:new int[]{-210,-160,-110,-65}){
                    var eye=new Vec(p.x()+direction[0]*radius-direction[1]*offset+.5,p.y()+height+.5,
                        p.z()+direction[1]*radius+direction[0]*offset+.5);
                    if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                    var target=new Vec(p.x()-direction[0]*55,p.y()-40,p.z()-direction[1]*55);
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                    double score=0;int distant=0,near=0;
                    for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.19)).add(up.scale(v*.16)).unit(),450);
                        if(hit.distance<12)near++;
                        if(hit.distance>75)distant++;
                        score+=Math.min(220,hit.distance)/35;
                    }
                    if(near>4||distant<10)continue;
                    score+=distant*2-near*12;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
            if(best!=null)scene.render(best,out.resolve("geology-"+(n++)+".png"));
        }
        // Separate low-angle cameras are mandatory: the overview search
        // otherwise favors high positions and hides the abyss itself.
        int lowViews=0;
        for(int side:new int[]{-1,1}){
            Camera best=null;
            for(int x:new int[]{96,112,128,144,160,192})for(int z=-120;z<=140;z+=20)
                for(int down:new int[]{150,185,220,250}){
                    var eye=new Vec(p.x()+side*x+.5,p.y()-down+.5,p.z()+z+.5);
                    if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                    var target=new Vec(p.x()+side*30,p.y()-76,p.z()+z*.2);
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                    int close=0,middle=0,far=0;
                    for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.19)).add(up.scale(v*.16)).unit(),450);
                        if(hit.distance<9)close++;
                        else if(hit.distance<95)middle++;
                        else far++;
                    }
                    if(close>5||middle<5||far<5)continue;
                    double score=Math.min(middle,far)*3+down*.05-close*10;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
            if(best!=null){
                scene.render(best,out.resolve("geology-low-"+(side<0?"west":"east")+".png"));
                lowViews++;
            }
        }
        if(n<2||lowViews<1)throw new AssertionError("Insufficient open geological vistas: "+n+" low="+lowViews);
        // Inspect local formations from open air near their actual tips.
        // These are closeups of the same field used by the chunk generator,
        // not an independently drawn illustration.
        for(boolean hanging:new boolean[]{true,false}){
            Camera best=null;
            for(int x=-280;x<=280;x+=7)for(int z=-230;z<=230;z+=7){
                if(OrganicCaveDensity.protection(x,z)>.1)continue;
                for(var span:field.intervals(x,z)){
                    if(span.roof()-span.floor()<36)continue;
                    int surface=hanging?span.roof()-2:span.floor()+2;
                    int tooth=CaveTeeth.height(p.seed(),x,z,surface,hanging);
                    if(tooth<6)continue;
                    int tip=surface;
                    for(int i=0;i<30;i++){
                        if(field.at(x,tip,z)==CaveSurvey.Material.AIR)break;
                        tip+=hanging?-1:1;
                    }
                    if(field.at(x,tip,z)!=CaveSurvey.Material.AIR)continue;
                    var target=new Vec(x+.5,tip+(hanging?.75:-.75),z+.5);
                    for(int[] d:new int[][]{{12,0},{-12,0},{0,12},{0,-12},{12,12},{-12,-12}}){
                        var eye=new Vec(x+d[0]+.5,tip+(hanging?-9:9),z+d[1]+.5);
                        if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                        var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                        int near=0,medium=0,far=0;
                        for(int u=-2;u<=2;u++)for(int v=-2;v<=2;v++){
                            var hit=scene.ray(eye,f.add(right.scale(u*.19)).add(up.scale(v*.16)).unit(),100);
                            if(hit.distance<5)near++;
                            else if(hit.distance<30)medium++;
                            else far++;
                        }
                        if(near>2||medium<5||far<2)continue;
                        double score=tooth*3+Math.min(medium,far)*2-near*10;
                        if(best==null||score>best.score)best=new Camera(eye,target,score);
                    }
                }
            }
            if(best!=null)scene.render(best,out.resolve(hanging?"geology-stalactite-close.png":"geology-stalagmite-close.png"));
        }
        int cliffs=0,maxRelief=0;
        for(int x=-240;x<=240;x+=4)for(int z=-180;z<=180;z+=4){
            int a=field.floor(x,z),b=field.floor(x+8,z),c=field.floor(x,z+8);
            if(a==Integer.MAX_VALUE||b==Integer.MAX_VALUE||c==Integer.MAX_VALUE)continue;
            int rise=Math.max(Math.abs(a-b),Math.abs(a-c));
            if(rise>=32)cliffs++;
            maxRelief=Math.max(maxRelief,rise);
        }
        System.out.println("LAB_GORGE_RELIEF steepEightBlockSections="+cliffs+" maxRise="+maxRelief+" lowViews="+lowViews);
        if(cliffs<20)throw new AssertionError("Insufficient steep natural cliff sections");
        var counts=new EnumMap<LabRockPalette.Rock,Integer>(LabRockPalette.Rock.class);
        int multi=0,three=0,organicSamples=0;
        for(int x=-320;x<=320;x+=4)for(int z=-280;z<=280;z+=4){
            var intervals=field.intervals(x,z);
            if(intervals.size()>1)multi++;
            if(OrganicCaveDensity.protection(x,z)<.01){
                organicSamples++;
                if(intervals.size()>=3)three++;
                for(int i=1;i<intervals.size();i++){
                    var a=intervals.get(i-1);var b=intervals.get(i);
                    if(a.roof()>=b.floor())throw new AssertionError("Overlapping density intervals");
                    int yy=(a.roof()+b.floor())/2;
                    if(field.at(x,yy,z)==CaveSurvey.Material.AIR)
                        throw new AssertionError("Missing residual rock between chambers");
                }
            }
            var palette=LabRockPalette.column(p.seed(),x,z);
            for(var c:field.intervals(x,z))for(int y:new int[]{c.floor(),c.roof()}){
                counts.merge(palette.at(y),1,Integer::sum);
            }
        }
        if(counts.size()!=LabRockPalette.Rock.values().length||multi==0)
            throw new AssertionError("Geological diversity missing: "+counts+" multi="+multi);
        if(three<10)throw new AssertionError("Volumetric field still too simple: "+three);
        System.out.println("LAB_ORGANIC_DENSITY_PASS samples="+organicSamples+" threeOrMoreIntervals="+three);
        System.out.println("LAB_GEOLOGY_PASS views="+n+" materials="+counts+" multiIntervalColumns="+multi);
    }
    static void export(MonumentalCavern.Field field,CityBlueprint.SurveyedCity city,Path out)throws Exception{
        var scene=new AbyssalView(field,city);
        for(int side:new int[]{-1,1}){
            var camera=scene.camera(city,side);
            if(camera==null)continue;
            scene.render(camera,out.resolve("player-view-"+(side<0?"west":"east")+".png"));
            System.out.println("ABYSSAL_PLAYER_VIEW eye="+camera.eye+" target="+camera.target+" score="+camera.score);
        }
        // The reference is a street framed by monumental facades, not a
        // distant view of a palace. Render that exact reachable perspective.
        var royal=city.districts().getFirst().site();
        var profile=field.profile();
        var walking=Walkability.reachableCity(city,field);
        int streetLength=royal.z()-profile.z();
        int n=0;
        for(int z:new int[]{royal.z(),royal.z()-streetLength/3,royal.z()-streetLength*2/3}){
            var q=new Pos(royal.x(),royal.y(),z);
            if(!walking.contains(q))continue;
            var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
            var target=new Vec(profile.x()+.5,q.y()+Math.max(14,royal.clearance()*.16),profile.z()-streetLength*.5);
            scene.render(new Camera(eye,target,0),out.resolve("capital-street-"+(n++)+".png"));
        }
        // Inspect both flanks from actual reachable positions on the
        // central rock and the outer streets. Aim down the ravine, not
        // back towards the royal palace in every picture.
        for(int side:new int[]{-1,1}){
            var target=new Vec(profile.x()+side*(side<0?169:182),royal.y()-15,profile.z()+(side<0?-42:64));
            Camera best=null;
            for(var q:walking){
                if(Math.floorMod(q.x(),5)!=0||Math.floorMod(q.z(),5)!=0||
                   side*(q.x()-profile.x())<45||side*(q.x()-profile.x())>105)continue;
                var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
                if(scene.cell(q.x(),q.y()+2,q.z())>=0||scene.cell(q.x(),q.y()+3,q.z())>=0)continue;
                var hit=scene.ray(eye,target.sub(eye).unit(),400);
                if(hit.distance<35)continue;
                double score=Math.min(hit.distance,180)-Math.abs(q.z()-target.z)*.3+
                    (hit.type>0?60:0);
                if(best==null||score>best.score)best=new Camera(eye,target,score);
            }
            if(best!=null)scene.render(best,out.resolve("flank-"+(side<0?"west":"east")+".png"));
        }
        // Explicit spectator views across the abyss, including below
        // the summit. Score the actual visible architecture AND rock
        // silhouette over a small grid of rays; no invented geometry.
        for(int side:new int[]{-1,1}){
            Camera best=null;
            for(int x:new int[]{100,135,170,205})for(int z:new int[]{-120,-60,80,130,180})
                for(int down:new int[]{20,45,75,105}){
                    var eye=new Vec(profile.x()+side*x+.5,royal.y()-down+.5,profile.z()+z+.5);
                    if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                    var target=new Vec(profile.x()+.5,royal.y()+10,profile.z()+.5);
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();
                    var up=right.cross(f).unit();
                    int architecture=0,rock=0,near=0;
                    for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.15)).add(up.scale(v*.14)).unit(),440);
                        if(hit.distance<12)near++;
                        else if(hit.type>0)architecture++;
                        else if(hit.type==0)rock++;
                    }
                    if(architecture<4||rock<5||near>2)continue;
                    double score=architecture*3+Math.min(rock,15)+down*.13-near*8;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
            if(best!=null)scene.render(best,out.resolve("spectator-abyss-"+(side<0?"west":"east")+".png"));
        }
        // Inspect the actual small side neighborhoods, not only the
        // main acropolis. Spectator viewpoints include the exposed rock.
        // Interior cameras must stand on actual reachable floors, with a
        // roof and a view of nearby functional furniture, not a cutaway.
        // V25: choose views for the architecture of the room itself,
        // not only by the presence of a piece of furniture. Sample
        // actual reachable floors, measure the ceiling, and rank a
        // long view with visible roof ribs and side-wall masonry.
        record InteriorView(Pos floor,Camera camera,int ceiling,int span){}
        var views=new ArrayList<InteriorView>();
        for(var q:walking.stream().sorted(ORDER).toList()){
            if(Math.floorMod(q.x(),4)!=0||Math.floorMod(q.z(),4)!=0)continue;
            int ceiling=0;
            for(int h=4;h<=24;h++)if(scene.cell(q.x(),q.y()+h,q.z())>=0){ceiling=h;break;}
            if(ceiling<5||scene.cell(q.x(),q.y()+ceiling,q.z())<=0)continue;
            var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
            if(scene.cell(q.x(),q.y()+2,q.z())>=0)continue;
            Camera best=null;int bestSpan=0;
            for(int angle=0;angle<4;angle++){
                double a=angle*Math.PI/2;
                var forward=new Vec(Math.cos(a),0,Math.sin(a));
                var cross=forward.cross(new Vec(0,1,0)).unit();
                var left=scene.ray(eye,cross,30);var rightHit=scene.ray(eye,cross.scale(-1),30);
                if(left.type<=0||rightHit.type<=0||left.distance<1.6||rightHit.distance<1.6)continue;
                int span=(int)Math.round(left.distance+rightHit.distance);
                if(span>32)continue;
                var centerHit=scene.ray(eye,forward,42);
                if(centerHit.distance<6||centerHit.type<=0)continue;
                var target=eye.add(forward.scale(14)).add(new Vec(0,Math.min(3,ceiling*.14),0));
                var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();
                var up=right.cross(f).unit();
                int masonry=0,detail=0,upper=0,close=0,rock=0;
                for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                    var hit=scene.ray(eye,f.add(right.scale(u*.19)).add(up.scale(v*.22)).unit(),40);
                    if(hit.distance<1.5)close++;
                    if(hit.type==0)rock++;
                    if(hit.type<=0)continue;
                    masonry++;
                    var m=PALETTE[hit.type-1];
                    if(m!=Stone.DEEPSLATE_BRICKS&&m!=Stone.DEEPSLATE_TILES)detail++;
                    if(v>=1&&hit.y>q.y()+3)upper++;
                }
                if(masonry<20||close>4||upper<4||rock>6)continue;
                double score=masonry+detail*2+upper*2+Math.min(centerHit.distance,24)-close*9;
                if(best==null||score>best.score){best=new Camera(eye,target,score);bestSpan=span;}
            }
            if(best!=null)views.add(new InteriorView(q,best,ceiling,bestSpan));
        }
        var usedArchitectureRooms=new ArrayList<Pos>();
        for(String kind:new String[]{"grand","hall","corridor","compact"}){
            int count=0;
            var candidates=views.stream().filter(v->switch(kind){
                case "grand" -> v.ceiling>=13&&v.span>=9;
                case "hall" -> v.ceiling>=8&&v.span>=9;
                case "corridor" -> v.span<=8&&v.ceiling>=6;
                default -> v.ceiling<=10&&v.span<=12;
            }).sorted(Comparator.comparingDouble((InteriorView v)->v.camera.score).reversed()).toList();
            for(var v:candidates){
                if(count>=3)break;
                if(usedArchitectureRooms.stream().anyMatch(q->Math.abs(q.y()-v.floor.y())<7&&
                    Math.hypot(q.x()-v.floor.x(),q.z()-v.floor.z())<12))continue;
                scene.render(v.camera,out.resolve("v25-"+kind+"-"+(++count)+".png"));
                usedArchitectureRooms.add(v.floor);
                System.out.println("V25_INTERIOR_VIEW type="+kind+" floor="+v.floor+" ceiling="+v.ceiling+" span="+v.span);
            }
            System.out.println("V25_INTERIOR_VIEWS type="+kind+" count="+count+" candidates="+candidates.size());
        }
        var objects=city.geometry().blocks().entrySet().stream().filter(e->
            e.getValue()==Stone.ANVIL||e.getValue()==Stone.CAULDRON||
            e.getValue()==Stone.LANTERN||e.getValue()==Stone.SOUL_LANTERN)
            .map(Map.Entry::getKey).sorted(ORDER).toList();
        var usedRooms=new HashSet<String>();
        int interiorViews=0;
        for(boolean central:new boolean[]{true,false}){
            int countRooms=0;
            for(var object:objects){
                boolean core=Math.abs(object.x()-profile.x())<95&&Math.abs(object.z()-profile.z())<85;
                if(core!=central)continue;
                String key=Math.floorDiv(object.x(),16)+":"+Math.floorDiv(object.y(),7)+":"+Math.floorDiv(object.z(),16);
                if(usedRooms.contains(key))continue;
                Camera best=null;
                for(int dx=-10;dx<=10;dx++)for(int dz=-10;dz<=10;dz++)for(int dy=-3;dy<=0;dy++){
                    var q=new Pos(object.x()+dx,object.y()+dy,object.z()+dz);
                    if(!walking.contains(q))continue;
                    double dist=Math.hypot(dx,dz);
                    if(dist<4||dist>12||scene.cell(q.x(),q.y()+2,q.z())>=0)continue;
                    boolean roof=false;
                    for(int h=5;h<=10;h++)if(scene.cell(q.x(),q.y()+h,q.z())>0){roof=true;break;}
                    if(!roof)continue;
                    var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
                    var target=new Vec(object.x()+.5,object.y()+1.3,object.z()+.5);
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                    int detailed=0,near=0,room=0;
                    for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.19)).add(up.scale(v*.16)).unit(),30);
                        if(hit.distance<2)near++;
                        else if(hit.type>0){
                            room++;
                            var material=PALETTE[hit.type-1];
                            if(material!=Stone.DEEPSLATE_BRICKS&&material!=Stone.DEEPSLATE_TILES)detailed++;
                        }
                    }
                    if(near>3||room<12||detailed<4)continue;
                    double score=detailed*3+dist-near*12;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
                if(best!=null){
                    scene.render(best,out.resolve((central?"royal-interior-":"cliff-interior-")+countRooms+".png"));
                    usedRooms.add(key);interiorViews++;
                    if(++countRooms>=6)break;
                }
            }
            System.out.println("LAB_INTERIOR_VIEWS central="+central+" count="+countRooms);
        }
        // V22: inspect the actual final placed civic geometry, identified
        // by its inlaid emblem. Never substitute an isolated ideal model.
        var civicViews=EnumSet.noneOf(CivicCore.Use.class);
        var civicPlaced=EnumSet.noneOf(CivicCore.Use.class);
        for(var district:city.districts()){
            var site=district.site();
            var identified=CivicCore.identify(city.geometry().blocks(),site);
            if(identified.isEmpty())continue;
            var use=identified.get();civicPlaced.add(use);
            if(civicViews.contains(use))continue;
            boolean outdoors=use==CivicCore.Use.ARENA||use==CivicCore.Use.FOUNTAIN_SQUARE;
            Camera best=null;
            for(var q:walking){
                if(q.y()<site.y()||q.y()>site.y()+4||Math.floorMod(q.x(),2)!=0||Math.floorMod(q.z(),2)!=0||
                   Math.hypot(q.x()-site.x(),q.z()-site.z())>site.radius()-3)continue;
                if(scene.cell(q.x(),q.y()+2,q.z())>=0||scene.cell(q.x(),q.y()+3,q.z())>=0)continue;
                boolean roof=false;
                for(int h=5;h<=20;h++)if(scene.cell(q.x(),q.y()+h,q.z())>0){roof=true;break;}
                if(!outdoors&&!roof)continue;
                var eye=new Vec(q.x()+.5,q.y()+2.62,q.z()+.5);
                for(int angle=0;angle<8;angle++){
                    double a=angle*Math.PI/4;
                    var target=eye.add(new Vec(Math.cos(a)*10,outdoors?3:1.2,Math.sin(a)*10));
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();
                    var up=right.cross(f).unit();
                    int close=0,architecture=0,detail=0,light=0;
                    for(int u=-2;u<=2;u++)for(int v=-1;v<=1;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.23)).add(up.scale(v*.24)).unit(),30);
                        if(hit.distance<2.8){close++;continue;}
                        if(hit.type<=0||Math.hypot(hit.x-site.x(),hit.z-site.z())>site.radius()+3)continue;
                        architecture++;
                        var m=PALETTE[hit.type-1];
                        if(m!=Stone.DEEPSLATE_BRICKS&&m!=Stone.DEEPSLATE_TILES)detail++;
                        if(m==Stone.LANTERN||m==Stone.SOUL_LANTERN||m==Stone.CAULDRON||m==Stone.ANVIL)light++;
                    }
                    if(close>4||architecture<6)continue;
                    double score=architecture*2+detail*2+light*5-close*10;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
            }
            if(best!=null){
                scene.render(best,out.resolve("civic-"+use.name().toLowerCase(Locale.ROOT)+".png"));
                civicViews.add(use);
                System.out.println("V22_CIVIC_VIEW_PASS type="+use+" site="+site+" camera="+best.eye);
            }
        }
        System.out.println("V22_CIVIC_PREVIEWS placed="+civicPlaced+" rendered="+civicViews);
        // Inspect the placed gladiator sculptures, with genuine host rock
        // and cave background. These are actual plan voxels, not concept art.
        int gladiators=0;
        for(var c:AncientRelics.monumentCenters(city.geometry().blocks())){
            Camera best=null;
            var target=new Vec(c.x()+.5,c.y()+31.5,c.z()+.5);
            for(int radius:new int[]{50,65,85,110})for(int angle=0;angle<16;angle++)
                for(int dy:new int[]{12,24,36}){
                    double a=angle*Math.PI/8;
                    var eye=new Vec(c.x()+Math.cos(a)*radius,c.y()+dy+.5,c.z()+Math.sin(a)*radius);
                    if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                    var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                    int seen=0,near=0,upper=0,lower=0;
                    for(int u=-3;u<=3;u++)for(int v=-4;v<=4;v++){
                        var hit=scene.ray(eye,f.add(right.scale(u*.09)).add(up.scale(v*.13)).unit(),180);
                        if(hit.distance<10)near++;
                        else if(hit.type>0&&Math.hypot(hit.x-c.x(),hit.z-c.z())<19&&hit.y>=c.y()&&hit.y<=c.y()+63){
                            seen++;if(hit.y>=c.y()+35)upper++;if(hit.y<=c.y()+15)lower++;
                        }
                    }
                    if(near>2||seen<8||upper<2||lower<2)continue;
                    double score=seen*3+Math.min(upper,lower)*4-near*12-Math.abs(radius-65)*.05;
                    if(best==null||score>best.score)best=new Camera(eye,target,score);
                }
            if(best!=null)scene.render(best,out.resolve("gladiator-"+(++gladiators)+".png"));
        }
        long lights=city.geometry().blocks().values().stream().filter(m->m==Stone.LANTERN||m==Stone.SOUL_LANTERN).count();
        if(lights!=0)throw new AssertionError("Abandoned city has active generated lanterns: "+lights);
        System.out.println("V24_DARK_CITY_AUDIT lanterns="+lights+" monumentCenters="+AncientRelics.monumentCenters(city.geometry().blocks()).size()+" gladiatorViews="+gladiators);
        int hangingViews=0;
        for(var district:city.districts()){
            if(district.kind()!=CityPlanner.Kind.CLIFF_HOMES&&!(district.kind()==CityPlanner.Kind.TOWER&&district.site().cliff()))continue;
            var site=district.site();
            var target=new Vec(site.x()+.5,site.y()+site.clearance()*.40,site.z()+.5);
            Camera best=null;
            for(int radius:new int[]{22,34,48,65})for(int angle=0;angle<16;angle++)for(int dy:new int[]{-18,-7,4,15}){
                double a=angle*Math.PI/8;
                var eye=new Vec(site.x()+Math.cos(a)*radius,site.y()+dy+.5,site.z()+Math.sin(a)*radius);
                if(scene.cell((int)Math.floor(eye.x),(int)Math.floor(eye.y),(int)Math.floor(eye.z))>=0)continue;
                var f=target.sub(eye).unit();var right=f.cross(new Vec(0,1,0)).unit();var up=right.cross(f).unit();
                int masonry=0,rock=0,near=0;
                for(int u=-3;u<=3;u++)for(int v=-2;v<=2;v++){
                    var hit=scene.ray(eye,f.add(right.scale(u*.15)).add(up.scale(v*.14)).unit(),180);
                    if(hit.distance<8)near++;
                    else if(hit.type>0&&Math.hypot(hit.x-site.x(),hit.z-site.z())<25)masonry++;
                    else if(hit.type==0)rock++;
                }
                if(masonry<3||rock<4||near>3)continue;
                double score=masonry*4+Math.min(rock,15)-near*10;
                if(best==null||score>best.score)best=new Camera(eye,target,score);
            }
            if(best!=null){
                scene.render(best,out.resolve((district.kind()==CityPlanner.Kind.TOWER?"embedded-tower-":"hanging-quarter-")+site.id()+".png"));
                if(++hangingViews>=16)break;
            }
        }
        System.out.println("HANGING_QUARTER_VIEWS count="+hangingViews);
        int count=0;
        var districts=city.districts().stream().filter(d->d.kind()!=CityPlanner.Kind.PALACE&&d.site().radius()>=24)
            .sorted(Comparator.comparingInt((CityPlanner.District d)->d.site().radius()).reversed()).toList();
        for(var district:districts){
            var view=scene.districtCamera(city,district.site());
            if(view==null)continue;
            scene.render(view,out.resolve("district-perspective-"+district.site().id()+".png"));
            if(++count>=3)break;
        }
    }
}
