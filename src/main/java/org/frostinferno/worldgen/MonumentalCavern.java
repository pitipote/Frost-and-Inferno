package org.frostinferno.worldgen;

import java.util.*;
import java.util.function.IntBinaryOperator;

/** Deep-world geological prototype. A column-based field keeps work bounded:
 * high caverns do not require a multi-hundred-million-cell terrain snapshot.
 * This is independent of vanilla chunk ownership and saved terrain.
 */
public final class MonumentalCavern {
    public static final int GRID=2048;
    private MonumentalCavern(){}
    /** Geological mode does not depend on city placement being enabled. */
    public static boolean enabled(){return Boolean.getBoolean("frostinferno.monumentalCities")&&!Boolean.getBoolean("frostinferno.disableMegacaves");}
    /** Leave most giant caverns entirely natural. Keep fixed throughout a save. */
    public static boolean hasKingdom(Profile p){
        int rarity=Math.max(1,Math.min(64,Integer.getInteger("frostinferno.kingdomRarity",3)));
        return Math.floorMod(hash(p.seed()^0x53494c454e58L),rarity)==0;
    }
    public record Profile(int x,int y,int z,int rx,int ry,int rz,long seed){
        public Profile {
            if(rx<280||rx>600||rz<260||rz>500||ry<115||ry>250)
                throw new IllegalArgumentException("Invalid monumental cavern profile");
        }
        public int shapeFamily(){return (int)Math.floorMod(hash(seed^0x53484150454cL),4);}
        public MegacaveField.Cavern cavern(){return new MegacaveField.Cavern(x,y,z,rx,ry,rz,seed);}
    }
    private static long hash(long a){
        a=(a^(a>>>30))*0xbf58476d1ce4e5b9L;a=(a^(a>>>27))*0x94d049bb133111ebL;return a^(a>>>31);
    }
    public static boolean supported(int minY,int height){return minY<=-768&&height>=1024;}
    /** Fixed horizontal rare grid, independent of chunk load order or terrain.
     * Its vertical band is derived from the dimension bounds, not vanilla Y=0.
     */
    public static Optional<Profile> candidate(long seed,int x,int z,int minY,int height){
        if(!supported(minY,height))return Optional.empty();
        int gx=Math.floorDiv(x,GRID),gz=Math.floorDiv(z,GRID);
        long s=hash(seed^0x5C19A27E8820L^hash(gx*0x9E3779B97F4A7C15L)^hash(gz*0xD1B54A32D192ED03L));
        var rng=new SplittableRandom(s);
        if(rng.nextInt(8)!=0)return Optional.empty();
        long xx=(long)gx*GRID+GRID/2+rng.nextInt(-200,201),zz=(long)gz*GRID+GRID/2+rng.nextInt(-200,201);
        if(xx<Integer.MIN_VALUE+1024L||xx>Integer.MAX_VALUE-1024L||zz<Integer.MIN_VALUE+1024L||zz>Integer.MAX_VALUE-1024L)return Optional.empty();
        int y=minY+Math.min(height/3,560)+rng.nextInt(-30,31);
        // Keep the rare grid and seed-dependent center unchanged, but give
        // caverns a broad correlated size distribution with distinct aspect ratios.
        int rx=rng.nextInt(400,601),ry=rng.nextInt(170,251),rz=rng.nextInt(325,501);
        int tier=(int)Math.floorMod(hash(s^0x53495a4546414dL),10);
        if(tier<3){rx=Math.max(280,rx*68/100);ry=Math.max(115,ry*67/100);rz=Math.max(260,rz*71/100);}
        else if(tier<6){rx=Math.max(330,rx*83/100);ry=Math.max(140,ry*84/100);rz=Math.max(280,rz*85/100);}
        return Optional.of(new Profile((int)xx,y,(int)zz,rx,ry,rz,s));
    }
    /** Lower the same rare cavern under the active terrain. The horizontal
     * grid, radii and seed never change. The central massif requires a
     * conservative roof budget; unsuitable shallow rock is rejected rather
     * than generating a city in the open sky or at the bedrock boundary.
     */
    public static Optional<Profile> fitDepth(Profile nominal,int minY,int maxY,IntBinaryOperator ceiling){
        int cap=Integer.MAX_VALUE;
        for(int dx:new int[]{-80,-40,0,40,80})for(int dz:new int[]{-56,-28,0,28,56})
            cap=Math.min(cap,ceiling.applyAsInt(nominal.x()+dx,nominal.z()+dz));
        int target=Math.min(nominal.y(),cap-nominal.ry()-4);
        int lowest=minY+nominal.ry()+24;
        if(target<lowest||target+nominal.ry()>maxY-8)return Optional.empty();
        return Optional.of(new Profile(nominal.x(),target,nominal.z(),nominal.rx(),nominal.ry(),nominal.rz(),nominal.seed()));
    }
    private static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    private static double lerp(double a,double b,double t){return a+(b-a)*t;}
    private static double value(long seed,long x,long z){return ((hash(seed^hash(x*0x9E3779B97F4A7C15L)^hash(z*0xD1B54A32D192ED03L))>>>11)*0x1.0p-53)*2-1;}
    private static double noise(long seed,double x,double z){
        long ix=(long)Math.floor(x),iz=(long)Math.floor(z);
        double tx=smooth(x-ix),tz=smooth(z-iz);
        return lerp(lerp(value(seed,ix,iz),value(seed,ix+1,iz),tx),
            lerp(value(seed,ix,iz+1),value(seed,ix+1,iz+1),tx),tz);
    }
    public record Column(int floor,int roof){public boolean open(){return roof-floor>=5;}}
    private record Shelf(double angle,double distance,double width,double length,int elevation,double ca,double sa){
        Shelf(double angle,double distance,double width,double length,int elevation){
            this(angle,distance,width,length,elevation,Math.cos(angle),Math.sin(angle));
        }
    }
    /** Narrow, rising side galleries, contained inside the existing dry
     * boundary. They create exploration approaches without opening an
     * uncontrolled connection to the surrounding aquifer. */
    record Gallery(double ca,double sa,double reach,double width,double phase){
        double center(double along){return 9*Math.sin(along/37+phase);}
    }
    // Independent rock spurs with broad roots and narrower irregular summits.
    record Promontory(double x,double z,double ca,double sa,double width,double length,int elevation){}
    public static final class Field implements CaveSurvey.Terrain {
        private final Profile p;
        private final boolean labRelief;
        private final int min,max;
        private final IntBinaryOperator ceiling;
        private final SeededKingdom.Reservation reservation;
        private final List<Shelf> shelves;
        private final List<Gallery> galleries;
        private final List<Promontory> promontories;
        private record ColumnKey(int x,int z){
            @Override public int hashCode(){return (int)hash(((long)x<<32)^(z&0xffffffffL));}
        }
        private static final class Sample {
            final Column raw,pocket;
            final int cap;
            Column interior;
            List<Column> lowerInterior,organic;
            Sample(Column raw,Column pocket,int cap){this.raw=raw;this.pocket=pocket;this.cap=cap;}
        }
        private final Map<ColumnKey,Sample> columns=new HashMap<>();
        private final double rotation,rotationCos,rotationSin;
        private int lastX,lastZ;
        private Sample lastSample;
        public Field(Profile profile,int minY,int maxY,IntBinaryOperator ceiling,SeededKingdom.Reservation reservation){
            this(profile,minY,maxY,ceiling,reservation,false);
        }
        Field(Profile profile,int minY,int maxY,IntBinaryOperator ceiling,SeededKingdom.Reservation reservation,boolean labRelief){
            p=profile;min=minY;max=maxY;this.ceiling=ceiling;this.reservation=reservation;this.labRelief=labRelief;
            var r=new SplittableRandom(p.seed()^0x75A385L);
            rotation=r.nextDouble(0,Math.PI*2);
            rotationCos=Math.cos(rotation);rotationSin=Math.sin(rotation);
            List<Shelf> list=new ArrayList<>();
            for(int i=0;i<6;i++)list.add(new Shelf(rotation+i*Math.PI/3+r.nextDouble(-0.2,0.2),
                r.nextDouble(135,180),r.nextDouble(43,65),r.nextDouble(85,125),r.nextInt(-98,-56)));
            // Outer shelf districts have a different elevation and footprint from the royal basin.
            if(p.ry()>=170)for(int i=0;i<7;i++)list.add(new Shelf(rotation+0.35+i*Math.PI*2/7+r.nextDouble(-0.18,0.18),
                r.nextDouble(250,Math.max(251,Math.min(p.rx(),p.rz())*0.86)),r.nextDouble(38,72),r.nextDouble(64,110),r.nextInt(-150,-91)));
            shelves=List.copyOf(list);
            var branches=new ArrayList<Gallery>();
            if(p.ry()>=170)for(int i=0;i<3;i++){
                double angle=rotation+i*Math.PI*2/3+r.nextDouble(-0.15,0.15);
                double ca=Math.cos(angle),sa=Math.sin(angle);
                double reach=1/Math.hypot(ca/p.rx(),sa/p.rz());
                branches.add(new Gallery(ca,sa,reach,r.nextDouble(9,15),r.nextDouble(0,6.28)));
            }
            galleries=List.copyOf(branches);
            var mountains=new ArrayList<Promontory>();
            // Separate streams preserve existing gallery locations and shelf variation.
            var mountainRandom=new SplittableRandom(p.seed()^0x50524f4d4f4eL);
            int count=p.ry()>=170?mountainRandom.nextInt(3,6):2;
            for(int i=0;i<count;i++){
                double angle=rotation+0.52+i*Math.PI*2/count+mountainRandom.nextDouble(-0.15,0.15);
                double ca=Math.cos(angle),sa=Math.sin(angle);
                double radius=1/Math.hypot(ca/p.rx(),sa/p.rz());
                double distance=Math.max(175,radius*mountainRandom.nextDouble(0.55,0.72));
                mountains.add(new Promontory(distance*ca,distance*sa,ca,sa,
                    mountainRandom.nextDouble(32,55),mountainRandom.nextDouble(43,75),
                    mountainRandom.nextInt(-63,-29)));
            }
            promontories=List.copyOf(mountains);
        }
        public Profile profile(){return p;}
        List<Gallery> galleries(){return galleries;}
        List<Promontory> promontories(){return promontories;}
        private Column bounded(double floor,double roof,int cap){
            return new Column(Math.max(min+9,(int)Math.floor(floor)),
                Math.min(Math.min(max-9,cap),(int)Math.ceil(roof)));
        }
        private Column gallery(double dx,double dz,int cap){
            for(var g:galleries){
                double along=dx*g.ca()+dz*g.sa(),across=-dx*g.sa()+dz*g.ca();
                double t=along/g.reach();
                if(t<0.68||t>1.105)continue;
                double distance=Math.abs(across-g.center(along));
                double width=g.width()*(0.78+0.22*Math.sin(along/21+g.phase()));
                if(distance>=width)continue;
                double end=smooth((1.105-t)/0.025);
                double section=Math.sqrt(Math.max(0,1-distance*distance/(width*width)));
                double floor=p.y()-p.ry()*0.43+(along-0.68*g.reach())*0.24;
                double height=(9+9*section)*end;
                if(height>=5)return bounded(floor,floor+height,cap);
            }
            return new Column(1,0);
        }
        private Column compute(int x,int z,int cap){
            double dx=(double)x-p.x(),dz=(double)z-p.z();
            if(Math.abs(dx)>p.rx()*1.14||Math.abs(dz)>p.rz()*1.14)return new Column(1,0);
            double broad=noise(p.seed(),dx/92,dz/92),fine=noise(p.seed()^38,dx/23,dz/23);
            double nx=dx/p.rx(),nz=dz/p.rz();
            double angle=Math.atan2(nz,nx);
            double family=switch(p.shapeFamily()){
                case 0->0.15*Math.sin(angle*3+rotation);
                case 1->0.18*Math.cos(angle*2+rotation)+0.08*Math.sin(angle*5-rotation);
                case 2->0.19*Math.sin(angle*4+rotation)+0.07*Math.cos(angle*7+rotation);
                default->0.14*Math.sin(angle*3+rotation)+0.12*Math.cos(angle*2-rotation);
            };
            // Warped lobes produce asymmetrical chambers and constrictions,
            // bounded by the existing sector/grid ownership envelope.
            double lobe=Math.max(-0.31,Math.min(0.28,family+0.13*broad+0.045*fine));
            double radius=nx*nx+nz*nz;
            var side=gallery(dx,dz,cap);
            if(radius>=1+lobe)return side;
            double section=Math.sqrt(Math.max(0,1-radius/(1+lobe)));
            double floor=p.y()-p.ry()*section+10*broad+5*fine;
            double roof=p.y()+p.ry()*section+17*broad+6*fine;
            double outerShape=smooth((Math.hypot(dx,dz)-130)/110);
            double fractured=noise(p.seed()^0x524f434b46414345L,dx/49,dz/49);
            floor+=outerShape*(10*fractured+5*noise(p.seed()^0x464c4f4f52L,dx/13,dz/13));
            roof+=outerShape*(18*fractured+8*noise(p.seed()^0x524f4f46L,dx/19,dz/19));
            // Broad basins and deeper valleys vary by seed, outside the palace precinct.
            if(p.ry()>=170){
                double outer=smooth((Math.hypot(dx,dz)-160)/120);
                double relief=noise(p.seed()^0x424153494eL,dx/145,dz/145);
                floor+=outer*(23*relief+9*fine);
                roof+=outer*12*relief;
                // Winding, branching deep trenches separate the elevated rock
                // masses. Sculpt the valley before restoring natural summits.
                double ca=rotationCos,sa=rotationSin;
                double along=dx*ca+dz*sa,across=-dx*sa+dz*ca;
                double winding=30*Math.sin(along/92.0)+14*noise(p.seed()^0x524156494e45L,along/75,0);
                double d1=Math.abs(across-winding);
                double d2=Math.abs(along-0.42*across-36*Math.sin(across/105.0));
                double trench=Math.max(1-smooth((d1-13)/31),0.70*(1-smooth((d2-10)/26)));
                double taper=smooth((Math.hypot(dx,dz)-120)/95)*smooth((section-0.23)/0.42);
                floor-=Math.min(49,p.ry()*0.22)*trench*taper;
                floor=Math.max(floor,p.y()-p.ry()-58);
            }
            // A broad, connected central rock mass. Irregular outline and
            // crown, steep escarpments, not a set of identical round pedestals.
            double mass=Math.hypot(dx/(142+9*broad),dz/(108+8*broad));
            double crown=p.y()-78+2.6*broad+1.6*fine;
            double massWeight=1-smooth((mass-0.79)/(p.ry()>=170?0.34:0.42));
            floor=Math.max(floor,lerp(floor,crown,massWeight));
            for(var shelf:shelves){
                double ca=shelf.ca(),sa=shelf.sa();
                double along=dx*ca+dz*sa-shelf.distance(),across=-dx*sa+dz*ca;
                double ell=Math.hypot(along/shelf.length(),across/shelf.width());
                double edge=1-smooth((ell-0.68)/(p.ry()>=170?0.29:0.37));
                double summit=p.y()+shelf.elevation()+3*broad+2*fine;
                floor=Math.max(floor,lerp(floor,summit,edge));
            }
            // High isolated natural spurs provide the silhouettes of cliff-top
            // citadels. A gently irregular crown is surrounded by steep sides.
            // Preserve a broad lower shoulder rather than a cylindrical pedestal.
            if(Math.hypot(dx,dz)>155){
                for(var m:promontories){
                    double x1=dx-m.x(),z1=dz-m.z();
                    if(Math.abs(x1)>100||Math.abs(z1)>100)continue;
                    double u=x1*m.ca()+z1*m.sa(),v=-x1*m.sa()+z1*m.ca();
                    double jagged=1+0.11*broad+0.09*fine;
                    double faceNoise=noise(p.seed()^0x53505552L,dx/11,dz/11);
                    double d=Math.hypot((u+4*faceNoise)/(m.length()*jagged),(v+5*fine)/(m.width()*jagged));
                    double root=0.36*(1-smooth((d-0.65)/0.70));
                    double summit=0.64*(1-smooth((d-0.55)/0.33));
                    double top=Math.min(roof-28,p.y()+m.elevation()+4*broad+3*fine);
                    double w=(root+summit)*smooth((Math.hypot(dx,dz)-155)/45);
                    floor=Math.max(floor,lerp(floor,top,w));
                }
            }
            // Irregular retaining escarpment along one side of the chamber.
            if(radius>0.42&&broad>0.25){
                double edge=smooth((radius-0.42)/0.37)*smooth((broad-0.25)/0.55);
                floor=Math.max(floor,lerp(floor,p.y()-37+8*fine,edge));
            }
            // Never omit an entire vertical column to simulate a pillar:
            // that creates perfectly vertical rock tubes. Sculpt split,
            // asymmetric floor-rooted spurs instead, with a separate ceiling
            // shoulder and an air gap between them.
            if(Math.hypot(dx,dz)>185&&section>.35){
                long gx=(long)Math.floor((dx+65)/130),gz=(long)Math.floor((dz+65)/130);
                double spur=0;
                for(long ax=gx-1;ax<=gx+1;ax++)for(long az=gz-1;az<=gz+1;az++){
                    if(Math.abs(dx-ax*130)>65||Math.abs(dz-az*130)>65)continue;
                    long h=hash(p.seed()^hash(ax)^hash(az*137));
                    if((h&7)!=0)continue;
                    double px=ax*130+((h>>>8)&31)-15,pz=az*130+((h>>>16)&31)-15;
                    double angle2=((h>>>32)&255)*Math.PI*2/256;
                    double u=(dx-px)*Math.cos(angle2)+(dz-pz)*Math.sin(angle2);
                    double v=-(dx-px)*Math.sin(angle2)+(dz-pz)*Math.cos(angle2);
                    double jag=1+.22*fine+.12*fractured;
                    double d=Math.hypot((u+6*fine)/(34*jag),(v+4*broad)/(19*jag));
                    double split=1-.36*smooth((7-Math.abs(v-4*Math.sin(u/9)))/7);
                    spur=Math.max(spur,(1-smooth(d))*split*Math.min(125,p.ry()*.62));
                }
                floor+=Math.min(spur*smooth((Math.hypot(dx,dz)-185)/35),Math.max(0,roof-floor-34));
            }
            // Sparse, irregularly spaced stalactites and stalagmites, rooted in
            // the enclosing rock. Keep the entire royal skyline free of hanging stone.
            // Single-valued roof/floor profiles preserve the cheap exact column query.
            if(Math.hypot(dx,dz)>180 && section>0.35){
                long sx=(long)Math.floor((dx+58)/116),sz=(long)Math.floor((dz+58)/116);
                double hanging=0,rising=0;
                // Inspect neighboring cells too, so a massive root is never
                // clipped by an arbitrary grid boundary. Bounds prune most.
                for(long ax=sx-1;ax<=sx+1;ax++)for(long az=sz-1;az<=sz+1;az++){
                    if(Math.abs(dx-ax*116)>82||Math.abs(dz-az*116)>82)continue;
                    long h=hash(p.seed()^0x5354414c414354L^hash(ax*131)^hash(az*173));
                    double px=ax*116+((h>>>8)&31)-15,pz=az*116+((h>>>16)&31)-15;
                    double d=Math.hypot(dx-px,dz-pz);
                    double width=(p.ry()>=170?29:17)+((h>>>24)&(p.ry()>=170?31:15))+4*fine;
                    if((h&3)!=0&&d<width){
                        double taper=Math.pow(Math.max(0,1-d/width),0.85+((h>>>48)&7)*0.10);
                        double drop=p.ry()>=170?Math.min(p.ry()*0.72,75+((h>>>32)&95)):38+((h>>>32)&63);
                        hanging=Math.max(hanging,drop*taper);
                    }
                    if((h&7)==0&&d<width*0.65){
                        double taper=Math.pow(1-d/(width*0.65),1.5);
                        rising=Math.max(rising,(32+((h>>>40)&31))*taper);
                    }
                }
                double fade=smooth((Math.hypot(dx,dz)-180)/35)*smooth((section-0.35)/0.15);
                roof-=Math.min(hanging*fade,Math.max(0,roof-floor-26));
                floor+=Math.min(rising*fade,Math.max(0,roof-floor-26));
            }
            // Reference Lab: separate the royal spine into stepped side
            // buttresses. Deep ravines frame its outer faces, rather than
            // leaving an enormous flat apron beneath the entire city.
            if(labRelief){
                double ax=Math.abs(dx),front=dz-20;
                double shoulder=smooth((ax-39)/17)*(dx>0?20:10);
                double outer=smooth((ax-88)/28)*smooth((144-ax)/22);
                double fore=smooth((front-40)/24)*smooth((120-front)/26);
                double rear=smooth((-front-69)/24)*smooth((135+front)/24);
                double edge=Math.max(outer,Math.max(fore,rear));
                floor-=shoulder*(1-smooth((ax-100)/38))*(1-smooth((Math.abs(front)-72)/45));
                floor-=edge*(35+12*fractured+7*fine);
                double hanging=0;
                for(int sign:new int[]{-1,1}){
                    double dist=Math.hypot((dx-sign*112)/35,(dz-56)/51);
                    hanging=Math.max(hanging,Math.pow(Math.max(0,1-dist),1.2)*80);
                }
                roof-=Math.min(hanging,Math.max(0,roof-floor-70));
                // Long, asymmetric rock buttresses along the chamber flanks.
                // Broad buried roots, narrow crowns, steep irregular slopes.
                // The inner royal precinct is deliberately left unchanged.
                if(ax>104){
                    for(int sign:new int[]{-1,1}){
                        if(dx*sign<0)continue;
                        double cx=sign*(sign<0?169:182),cz=sign<0?-42:64;
                        double u=dx-cx,v=dz-cz;
                        double jag=1+.09*broad+.07*fine;
                        double dist=Math.hypot((u+4*fine)/(50*jag),(v+5*fractured)/(75*jag));
                        double body=.30*(1-smooth((dist-.75)/.65))+.70*(1-smooth((dist-.48)/.31));
                        double summit=p.y()-(sign<0?95:108)+3*broad+2*fine;
                        floor=Math.max(floor,lerp(floor,Math.min(roof-65,summit),body*smooth((ax-104)/19)));
                        // A much taller side escarpment behind the inhabited
                        // spine creates the backdrop and sheltered ledges.
                        double ridge=Math.hypot((dx-sign*262)/69,(dz+(sign<0?5:35))/138);
                        double weight=1-smooth((ridge-.50)/.63);
                        double shoulderTop=Math.min(roof-24,p.y()-25+18*fractured+7*fine);
                        floor=Math.max(floor,lerp(floor,shoulderTop,weight));
                        // Hanging rock blades framing the ravine, rather
                        // than perfectly cylindrical ceiling-floor columns.
                        double blade=Math.hypot((dx-sign*216-9*fine)/32,(dz-cz+36)/53);
                        double drop=100*Math.pow(Math.max(0,1-blade),1.25);
                        roof-=Math.min(drop,Math.max(0,roof-floor-42));
                    }
                }
                // Deepen the visible abyss beyond the occupied crown.
                double cliffEdge=1-smooth((Math.abs(ax-109+6*fine)-7)/23);
                double frontal=1-smooth((Math.abs(front-85+7*fractured)-8)/32);
                double flank=smooth((ax-94)/22)*smooth((Math.abs(dz)-80)/75);
                double basinDrop=Math.max(cliffEdge,Math.max(frontal,flank*.8));
                double protectedCrown=(1-smooth((ax-86)/13))*(1-smooth((front-38)/20))*
                    (1-smooth((-front-69)/20));
                floor=Math.max(p.y()-255,floor-65*basinDrop*(1-protectedCrown));
                roof+=42*smooth((Math.hypot(dx,dz)-75)/70)*smooth((section-.18)/.5);
                // The two flanks must read as separate mountain silhouettes
                // across a deep void. Cut winding slots BETWEEN the crowns,
                // leaving the existing inhabited rock surfaces intact.
                if(ax>96){
                    double bend=9*Math.sin((dz+17)/38)+5*fractured;
                    double slot=dx<0?122+bend:130-bend;
                    double trench=1-smooth((Math.abs(ax-slot)-8)/15);
                    double end=1-smooth((Math.abs(dz-15)-100)/65);
                    floor-=trench*end*(64+12*broad+7*fine);
                    // Serrated cliff edges outside the occupied summit.
                    // Narrow bands of erosion are continuous down the rock
                    // face, rather than evenly spaced circular pillars.
                    double edgeDist=Math.abs(ax-(dx<0?212:228)+8*fine);
                    double erosion=(1-smooth((edgeDist-5)/18))*
                        (0.5+0.5*Math.sin(dz/19+2*fractured));
                    floor-=erosion*(34+12*fine);
                    // Stalactite curtains consist of overlapping irregular
                    // tapered blades, not identical cones.
                    for(int i=0;i<5;i++){
                        double cx=(dx<0?-1:1)*(119+i*33+8*Math.sin(i*2.7));
                        double cz=-115+i*57+(dx<0?17:-13);
                        double u=dx-cx+6*fine,v=dz-cz+9*fractured;
                        double d=Math.hypot(u/(18+3*(i%3)),v/(30+7*(i%2)));
                        double drop=(92+17*(i%3))*Math.pow(Math.max(0,1-d),.75);
                        roof-=Math.min(drop,Math.max(0,roof-floor-48));
                    }
                }
                // Let the mountain overlap the outer monumental wings.
                // These broad irregular rock shoulders have different
                // elevations, taper into the abyss, and climb across the
                // lowest storeys instead of stopping at a level plinth.
                // The inner crown datum and cross-city streets stay intact.
                if(ax>49&&ax<115){
                    double streetGap=smooth((Math.abs(front)-5)/10);
                    for(int i=0;i<3;i++){
                        double cx=(dx<0?-1:1)*(77+5*Math.sin(i*2.9)+(dx>0?3:-2));
                        double cz=-34+i*27+(dx<0?4:-5);
                        double u=dx-cx+4*fine,v=front-cz+3*fractured;
                        double shoulderAngle=.25*Math.sin(i*2.1+(dx<0?1:0));
                        double a=u*Math.cos(shoulderAngle)+v*Math.sin(shoulderAngle);
                        double b=-u*Math.sin(shoulderAngle)+v*Math.cos(shoulderAngle);
                        double shape=Math.hypot(a/(25+3*(i%2)),b/(19+5*(i%2)));
                        double weight=(1-smooth((shape-.28)/.85))*streetGap*
                            smooth((ax-49)/12);
                        double summit=p.y()-(dx<0?63:74)+8*Math.sin(i*2.2)+5*fractured+3*fine;
                        floor=Math.max(floor,lerp(floor,Math.min(roof-34,summit),weight));
                    }
                }
                // Multi-scale ridges: broad folded escarpments with
                // smaller fractured edges and clustered hanging teeth.
                // Keep the entire occupied core and flank crowns stable.
                double radial=Math.hypot(dx,dz);
                double outerFade=smooth((radial-205)/65)*smooth((section-.22)/.35);
                double rib=noise(p.seed()^0x52494253L,dx/17,dz/47);
                double chips=noise(p.seed()^0x43484950L,dx/6,dz/8);
                double fold=noise(p.seed()^0x464f4c44L,dx/32,dz/70);
                floor+=outerFade*(17*rib+6*chips+10*fold);
                roof+=outerFade*(15*rib+6*chips+11*fold);
                // Deep transverse gorges carve the margins of the central
                // massif. Narrow transition widths make cliffs, not hills.
                // No changes to the crown on which the acropolis stands.
                // The long-axis warp breaks the silhouette into rock ribs.
                double gorgeAlong=dz+13*noise(p.seed()^0x474f524745L,dx/71,dz/91);
                double sideAxis=ax+9*noise(p.seed()^0x5343415250L,dx/24,dz/44);
                double slotCenter=(dx<0?124:136)+13*Math.sin(gorgeAlong/56);
                double innerSlot=1-smooth((Math.abs(sideAxis-slotCenter)-9)/9);
                double innerLength=1-smooth((Math.abs(gorgeAlong-5)-91)/54);
                double forwardSlot=1-smooth((Math.abs(gorgeAlong-106+11*Math.sin(dx/39))-12)/12);
                double rearSlot=1-smooth((Math.abs(gorgeAlong+127+9*Math.sin(dx/42))-10)/14);
                double widthFade=1-smooth((ax-125)/65);
                double gorge=Math.max(innerSlot*innerLength,Math.max(forwardSlot,rearSlot)*widthFade);
                double gorgeFade=smooth((section-.22)/.30);
                double channelBottom=p.y()-294+18*fractured+7*chips;
                floor=Math.min(floor,lerp(floor,channelBottom,gorge*gorgeFade));
                // Beyond the district crowns the far wall is a series of
                // overlapping sharp, oblique rock blades of unequal height.
                // Each is continuous with the natural floor and sidewall.
                double scarpFade=smooth((radial-255)/40)*smooth((section-.16)/.23);
                double ridge=1-Math.abs(noise(p.seed()^0x534c414253L,(dx+.32*dz)/31,(dz-.2*dx)/104));
                double crest=smooth((ridge-.56)/.32);
                double shelfTop=Math.min(roof-28,p.y()-28+28*fold+13*rib);
                floor=Math.max(floor,lerp(floor,shelfTop,crest*scarpFade*.78));
                // Jittered overlapping blades, not a row of identical cones.
                if(radial>150&&section>.32){
                    long gx=(long)Math.floor(dx/47),gz=(long)Math.floor(dz/55);
                    double teeth=0;
                    for(long ix=gx-1;ix<=gx+1;ix++)for(long iz=gz-1;iz<=gz+1;iz++){
                        long h=hash(p.seed()^0x5445455448L^hash(ix*73)^hash(iz*113));
                        if((h&3)==0)continue;
                        double cx=ix*47+((h>>>8)&31)+8,cz=iz*55+((h>>>16)&31)+10;
                        double u=dx-cx+3*chips,v=dz-cz+4*fine;
                        double a=((h>>>32)&255)*Math.PI/128;
                        double along=u*Math.cos(a)+v*Math.sin(a),across=-u*Math.sin(a)+v*Math.cos(a);
                        double q=Math.hypot(along/(19+((h>>>40)&15)),across/(8+((h>>>48)&7)));
                        double length=24+((h>>>24)&63);
                        teeth=Math.max(teeth,length*Math.pow(Math.max(0,1-q),.8));
                    }
                    roof-=Math.min(teeth*smooth((radial-150)/65),Math.max(0,roof-floor-55));
                }
            }
            var main=bounded(floor,roof,cap);
            if(!side.open())return main;
            if(!main.open())return side;
            // Where a narrow gallery intersects the chamber in plan view,
            // join both heights into one continuous opening. A tall rock
            // shelf becomes a cleft rather than sealing the gallery mouth.
            return new Column(Math.min(side.floor(),main.floor()),Math.max(side.roof(),main.roof()));
        }
        /** Undercut the flank of selected natural spurs. The lower vault
         * opens laterally into the surrounding valley, while a thick rock
         * beam separates its ceiling from the upper summit. Never disturb
         * the central palace massif or the outer hydraulic envelope. */
        private Column undercut(int x,int z,Column main,int cap){
            if(p.ry()<170||!main.open())return new Column(1,0);
            double dx=(double)x-p.x(),dz=(double)z-p.z();
            // Deep lateral bites under the central cliff shoulders:
            // connect to the ravine at their mouths while retaining a
            // minimum twenty-block rock cap below any inhabited summit.
            if(labRelief&&Math.abs(dx)>78&&Math.abs(dx)<145&&Math.abs(dz)<118){
                double n=noise(p.seed()^0x4c45444745L,dx/16,dz/29);
                double u=Math.abs(dx)-111+6*n;
                double v=dz-(dx<0?-34:51)+9*n;
                double q=Math.hypot(u/37,v/48);
                if(q<1){
                    double depth=Math.sqrt(1-q*q);
                    double center=p.y()-220+13*n;
                    var hollow=bounded(center-48*depth,Math.min(center+48*depth,main.floor()-20),cap);
                    if(hollow.open()&&hollow.roof()-hollow.floor()>16)return hollow;
                }
            }
            if(labRelief&&Math.abs(dx)>112&&Math.abs(dx)<245){
                // Off-centre lower chambers bite into flank rock. Thick
                // residual rock above is retained, making real overhangs.
                double cx=dx<0?-170:182,cz=dx<0?-42:64;
                double n=noise(p.seed()^0x5641554c54L,dx/17,dz/21);
                double u=dx-cx+(dx<0?-18:18)+5*n,v=dz-cz+10*n;
                double q=Math.hypot(u/48,v/57);
                if(q<1){
                    double section=Math.sqrt(1-q*q);
                    double center=p.y()-183+9*n;
                    double bottom=center-42*section,top=Math.min(center+42*section,main.floor()-15);
                    var hollow=bounded(bottom,top,cap);
                    if(hollow.open()&&hollow.roof()-hollow.floor()>12)return hollow;
                }
            }
            if(Math.hypot(dx,dz)<185)return new Column(1,0);
            for(var m:promontories){
                // Off-center hollow leaves most of the supporting root solid.
                double xx=dx-m.x()+m.sa()*m.width()*0.72;
                double zz=dz-m.z()-m.ca()*m.width()*0.72;
                if(Math.abs(xx)>105||Math.abs(zz)>105)continue;
                double u=xx*m.ca()+zz*m.sa(),v=-xx*m.sa()+zz*m.ca();
                double d=Math.hypot(u/(m.length()*0.88),v/(m.width()*0.88));
                if(d>=1)continue;
                double section=Math.sqrt(Math.max(0,1-d*d));
                double n=noise(p.seed()^0x554e444552L,dx/27,dz/27);
                double center=p.y()-p.ry()*0.60+7*n;
                double halfHeight=Math.min(36,p.ry()*0.15)*section;
                if(halfHeight<5)continue;
                // Limit the hollow to well within the original cavern radius.
                if(Math.hypot(dx/p.rx(),dz/p.rz())>0.85)continue;
                double roof=Math.min(center+halfHeight,main.roof()-12);
                var pocket=bounded(center-halfHeight,roof,cap);
                if(pocket.open()&&pocket.floor()<main.floor()-8)return pocket;
            }
            return new Column(1,0);
        }
        private Sample sample(int x,int z){
            if(lastSample!=null&&x==lastX&&z==lastZ)return lastSample;
            var sample=columns.computeIfAbsent(new ColumnKey(x,z),ignored->{
                int cap=ceiling.applyAsInt(x,z);
                var raw=compute(x,z,cap);
                var pocket=undercut(x,z,raw,cap);
                if(pocket.open()&&pocket.roof()>=raw.floor()+1){
                    raw=new Column(Math.min(raw.floor(),pocket.floor()),Math.max(raw.roof(),pocket.roof()));
                    pocket=new Column(1,0);
                }
                var result=new Sample(raw,pocket,cap);
                if(labRelief){
                    var original=raw.open()?(pocket.open()?List.of(pocket,raw):List.of(raw)):List.<Column>of();
                    result.organic=OrganicCaveDensity.intervals(p,x,z,min,cap,original);
                }
                return result;
            });
            lastX=x;lastZ=z;lastSample=sample;
            return sample;
        }
        public Column column(int x,int z){
            var s=sample(x,z);
            return s.organic==null?s.raw:s.organic.isEmpty()?new Column(1,0):s.organic.getLast();
        }
        public List<Column> intervals(int x,int z){
            var s=sample(x,z);
            if(s.organic!=null)return s.organic;
            if(!s.raw.open())return List.of();
            return s.pocket.open()?List.of(s.pocket,s.raw):List.of(s.raw);
        }
        private static boolean contains(Column c,int y){return c.open()&&y>c.floor()&&y<c.roof();}
        public boolean inside(int x,int y,int z){
            var s=sample(x,z);
            if(s.organic!=null){for(var c:s.organic)if(contains(c,y))return true;return false;}
            return contains(s.raw,y)||contains(s.pocket,y);
        }
        // Cache the exact inclusive interval of interior air after applying
        // the original six-neighbor skin test. This is equivalent for every
        // Y value, but avoids four hash lookups on every voxel query.
        private Column interior(Sample s,int x,int z){
            if(s.interior!=null)return s.interior;
            if(s.organic!=null){
                // Full multi-interval skin intersection, including caves
                // above/below each other. No heightmap approximation.
                var spans=new ArrayList<Column>();
                for(var raw:s.organic)if(raw.floor()+2<=raw.roof()-2)
                    spans.add(new Column(raw.floor()+2,raw.roof()-2));
                for(var n:List.of(sample(x+1,z),sample(x-1,z),sample(x,z+1),sample(x,z-1))){
                    var clipped=new ArrayList<Column>();
                    for(var a:spans)for(var b:n.organic){
                        int lo=Math.max(a.floor(),b.floor()+1),hi=Math.min(a.roof(),b.roof()-1);
                        if(lo<=hi)clipped.add(new Column(lo,hi));
                    }
                    spans=clipped;
                    if(spans.isEmpty())return s.interior=new Column(1,0);
                }
                if(spans.isEmpty())return s.interior=new Column(1,0);
                // Fine formations are added only after the approved
                // volumetric field has been intersected with its rock skin.
                // Keep all occupied crown sites exactly as in V11.
                var detailed=new ArrayList<Column>();
                double fade=1-OrganicCaveDensity.protection(x-p.x(),z-p.z());
                for(var span:spans){
                    int gap=span.roof()-span.floor();
                    if(gap<20||fade<.05){detailed.add(span);continue;}
                    int rise=CaveTeeth.height(p.seed(),x,z,span.floor(),false);
                    int drop=CaveTeeth.height(p.seed(),x,z,span.roof(),true);
                    rise=(int)Math.round(Math.min(rise,gap/5)*fade);
                    drop=(int)Math.round(Math.min(drop,gap/4)*fade);
                    detailed.add(new Column(span.floor()+rise,span.roof()-drop));
                }
                detailed.sort(Comparator.comparingInt(Column::floor));
                s.interior=detailed.removeLast();s.lowerInterior=List.copyOf(detailed);
                return s.interior;
            }
            var c=s.raw;
            if(!c.open())return s.interior=new Column(1,0);
            var neighbors=List.of(sample(x+1,z),sample(x-1,z),sample(x,z+1),sample(x,z-1));
            if(!s.pocket.open()&&neighbors.stream().noneMatch(n->n.pocket.open())){
                int lo=c.floor()+2,hi=c.roof()-2;
                for(var n:neighbors){
                    if(!n.raw.open())return s.interior=new Column(1,0);
                    lo=Math.max(lo,n.raw.floor()+1);hi=Math.min(hi,n.raw.roof()-1);
                }
                return s.interior=new Column(lo,hi);
            }
            // Exact intersection of inclusive interior intervals with every
            // cardinal neighbor's raw air. Handles layered openings without
            // falling back to voxel-by-voxel column queries.
            var spans=new ArrayList<Column>();
            for(var raw:List.of(s.pocket,s.raw))
                if(raw.open()&&raw.floor()+2<=raw.roof()-2)
                    spans.add(new Column(raw.floor()+2,raw.roof()-2));
            for(var n:neighbors){
                var clipped=new ArrayList<Column>();
                for(var span:spans)for(var raw:List.of(n.pocket,n.raw)){
                    if(!raw.open())continue;
                    int lo=Math.max(span.floor(),raw.floor()+1),hi=Math.min(span.roof(),raw.roof()-1);
                    if(lo<=hi)clipped.add(new Column(lo,hi));
                }
                spans=clipped;
                if(spans.isEmpty())return s.interior=new Column(1,0);
            }
            spans.sort(Comparator.comparingInt(Column::floor));
            s.interior=spans.removeLast();
            s.lowerInterior=List.copyOf(spans);
            return s.interior;
        }
        @Override public CaveSurvey.Material at(int x,int y,int z){
            if(y<min+8||y>max-8||reservation.blocked(x,y,z))return CaveSurvey.Material.BLOCKED;
            var s=sample(x,z);
            if(y>s.cap)return CaveSurvey.Material.BLOCKED;
            var c=interior(s,x,z);
            if(y>=c.floor()&&y<=c.roof())return CaveSurvey.Material.AIR;
            if(s.lowerInterior!=null)for(var span:s.lowerInterior)
                if(y>=span.floor()&&y<=span.roof())return CaveSurvey.Material.AIR;
            return CaveSurvey.Material.ROCK;
        }
        /** Exact inclusive air spans, after the rock skin and formations.
         * Raw geological intervals are not valid attachment coordinates. */
        List<Column> airIntervals(int x,int z){
            var s=sample(x,z);var upper=interior(s,x,z);
            var spans=new ArrayList<Column>();
            if(s.lowerInterior!=null)spans.addAll(s.lowerInterior);
            if(upper.floor()<=upper.roof())spans.add(upper);
            return List.copyOf(spans);
        }
        public int floor(int x,int z){
            var c=interior(sample(x,z),x,z);
            return c.floor()<=c.roof()?c.floor():Integer.MAX_VALUE;
        }
        /** Find a floor on a particular vertical level, never accidentally
         * snapping a lower district up onto the mountain's summit. */
        int floorNear(int x,int z,int datum,int tolerance,int headroom){
            var s=sample(x,z);
            var upper=interior(s,x,z);
            int best=Integer.MAX_VALUE,distance=tolerance+1;
            if(upper.roof()-upper.floor()>=headroom){
                int d=Math.abs(upper.floor()-datum);
                if(d<distance){best=upper.floor();distance=d;}
            }
            if(s.lowerInterior!=null)for(var c:s.lowerInterior){
                int d=Math.abs(c.floor()-datum);
                if(c.roof()-c.floor()>=headroom&&d<distance){best=c.floor();distance=d;}
            }
            return best;
        }
    }
}
