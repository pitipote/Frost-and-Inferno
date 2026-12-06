package org.frostinferno.worldgen;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Renders the exact block positions emitted by the generator (not a concept illustration). */
public final class PreviewExport {
    private static final Comparator<Pos> ORDER=Comparator.comparingInt(Pos::x).thenComparingInt(Pos::y).thenComparingInt(Pos::z);
    private static Map<Pos,Stone> blocks(MegacaveField.Cavern c) {
        Map<Pos,Stone> result=new HashMap<>();
        int cx=Math.floorDiv(c.x(),16),cz=Math.floorDiv(c.z(),16);
        for(int x=cx-8;x<=cx+8;x++)for(int z=cz-8;z<=cz+8;z++)
            CityBlueprint.piece(c,x,z).ifPresent(p->result.putAll(p.blocks()));
        return result;
    }
    private static int rgb(Stone s) {
        return switch(s) {
            case DEEPSLATE_BRICKS -> 0x51545b;
            case DEEPSLATE_TILES -> 0x383c46;
            case POLISHED_DEEPSLATE -> 0x777a84;
            case STONE_BRICKS -> 0x98989b;
            case CHISELED_STONE_BRICKS -> 0xb0aaa2;
            case COBBLED_DEEPSLATE -> 0x555962;
            case CRACKED_DEEPSLATE_BRICKS -> 0x494b51;
            case CRACKED_DEEPSLATE_TILES -> 0x30353e;
            case TUFF_BRICKS -> 0x6d7168;
            case POLISHED_TUFF -> 0x858980;
            case DEEPSLATE_BRICK_SLAB, DEEPSLATE_BRICK_STAIRS, DEEPSLATE_BRICK_WALL -> 0x555861;
            case POLISHED_BASALT -> 0x53545b;
            case CHISELED_TUFF -> 0x767b71;
            case ANVIL -> 0x36393b;
            case CAULDRON -> 0x43494b;
            case SOUL_LANTERN -> 0x5c9ca3;
            case LANTERN -> 0xd5a36a;
            case POLISHED_BLACKSTONE_BRICKS -> 0x34343b;
            case CHISELED_POLISHED_BLACKSTONE -> 0x49474e;
            case POLISHED_ANDESITE -> 0x909395;
            case CHISELED_TUFF_BRICKS -> 0x84887b;
            case SMOOTH_STONE -> 0xb0b0ab;
            case DEEPSLATE_TILE_SLAB, POLISHED_BLACKSTONE_BRICK_WALL -> 0x484951;
            case STONE_BRICK_SLAB, IRON_BARS -> 0x96999b;
        };
    }
    private record Face(Pos p,int axis,double depth) {}
    private record Projection(double scale,double ox,double oy) {
        int x(double x,double y,double z){return (int)Math.round(ox+(x-z)*scale);}
        int y(double x,double y,double z){return (int)Math.round(oy+((x+z)*0.46-y)*scale);}
    }
    static void render(Map<Pos,Stone> blocks,Path file,String label) throws Exception {
        if(blocks.isEmpty())throw new IllegalArgumentException("Empty preview");
        List<Face> faces=new ArrayList<>();
        double minU=Double.POSITIVE_INFINITY,maxU=Double.NEGATIVE_INFINITY,minV=minU,maxV=maxU;
        for(var p:blocks.keySet()) {
            double u=(double)p.x()-p.z(),v=((double)p.x()+p.z())*.46-p.y();
            minU=Math.min(minU,u-1);maxU=Math.max(maxU,u+1);
            minV=Math.min(minV,v-1);maxV=Math.max(maxV,v+1);
            double depth=p.x()+p.z()+p.y()*0.92;
            if(!blocks.containsKey(new Pos(p.x()+1,p.y(),p.z())))faces.add(new Face(p,0,depth+.5));
            if(!blocks.containsKey(new Pos(p.x(),p.y()+1,p.z())))faces.add(new Face(p,1,depth+.46));
            if(!blocks.containsKey(new Pos(p.x(),p.y(),p.z()+1)))faces.add(new Face(p,2,depth+.5));
        }
        faces.sort(Comparator.comparingDouble(Face::depth).thenComparing(Face::p,ORDER).thenComparingInt(Face::axis));
        int w=2400,h=1600;
        double scale=Math.min((w-170)/(maxU-minU),(h-240)/(maxV-minV));
        Projection proj=new Projection(scale,w/2.0-(minU+maxU)*scale/2,h/2.0-(minV+maxV)*scale/2+25);
        var img=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=img.createGraphics();
        g.setPaint(new java.awt.GradientPaint(0,0,new Color(28,36,49),0,h,new Color(8,13,20)));
        g.fillRect(0,0,w,h);
        double[][][] verts={{{1,0,0},{1,1,0},{1,1,1},{1,0,1}},
                            {{0,1,0},{0,1,1},{1,1,1},{1,1,0}},
                            {{0,0,1},{1,0,1},{1,1,1},{0,1,1}}};
        double[] shade={.73,1.10,.91};
        for(var f:faces) {
            int[] xx=new int[4],yy=new int[4];
            for(int i=0;i<4;i++){var v=verts[f.axis][i];xx[i]=proj.x(f.p.x()+v[0],f.p.y()+v[1],f.p.z()+v[2]);yy[i]=proj.y(f.p.x()+v[0],f.p.y()+v[1],f.p.z()+v[2]);}
            int color=rgb(blocks.get(f.p));double s=shade[f.axis]*(.94+((f.p.hashCode()&7)/100.0));
            g.setColor(new Color(Math.min(255,(int)((color>>16&255)*s)),Math.min(255,(int)((color>>8&255)*s)),Math.min(255,(int)((color&255)*s))));
            g.fillPolygon(xx,yy,4);g.drawPolygon(xx,yy,4);
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(226,230,238));g.setFont(new java.awt.Font("SansSerif",java.awt.Font.BOLD,36));g.drawString("FROST & INFERNO  /  CITY PROTOTYPE",60,72);
        g.setFont(new java.awt.Font("SansSerif",java.awt.Font.PLAIN,24));g.setColor(new Color(166,180,197));
        g.drawString(label+"  |  "+blocks.size()+" generated masonry blocks  |  model geometry, not an in-game screenshot",60,112);
        g.dispose();ImageIO.write(img,"png",file.toFile());
    }
    public static void main(String[] args) throws Exception {
        Path out=Path.of("build","previews");Files.createDirectories(out);
        int made=0;
        for(int i=0;i<12&&made<2;i++) {
            var c=new MegacaveField.Cavern(0,0,0,170,47,165,99L+i*31L);
            var all=blocks(c);if(all.isEmpty())continue;
            render(all,out.resolve("city-"+(++made)+".png"),"Geology sample "+c.seed());
            if(made==1) {
                Map<Pos,Stone> palace=new HashMap<>();
                all.forEach((p,s)->{if(Math.abs(p.x())<=24&&Math.abs(p.z())<=24)palace.put(p,s);});
                render(palace,out.resolve("palace.png"),"Central palace detail");
            }
        }
        if(made!=2)throw new IllegalStateException("Two model cities required");
        // Sample the three nearest naturally selected, model-buildable caverns in the fixed CI world seed.
        List<MegacaveField.Cavern> candidates=new ArrayList<>();
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)MegacaveField.candidate(42,x,z).ifPresent(candidates::add);
        candidates.sort(Comparator.comparingDouble(c->Math.hypot(c.x(),c.z())));
        int fixtures=0;
        for(var c:candidates) {
            List<String> fixture=new ArrayList<>();
            int cx=Math.floorDiv(c.x(),16),cz=Math.floorDiv(c.z(),16);
            List<String> probes=new ArrayList<>();
            for(int x=cx-1;x<=cx+1;x++)for(int z=cz-1;z<=cz+1;z++) {
                var piece=CityBlueprint.piece(c,x,z);if(piece.isEmpty())continue;
                var e=piece.get().blocks().entrySet().stream().max(Comparator.<Map.Entry<Pos,Stone>>comparingInt(a->a.getKey().y()).thenComparing(Map.Entry::getKey,ORDER));
                if(e.isEmpty())continue;
                var p=e.get().getKey();
                probes.add(p.x()+" "+p.y()+" "+p.z()+" minecraft:"+e.get().getValue().name().toLowerCase(Locale.ROOT));
            }
            if(probes.size()<3)continue;
            fixture.add((cx-1)*16+" "+(cz-1)*16+" "+((cx+1)*16+15)+" "+((cz+1)*16+15));
            fixture.addAll(probes);
            fixtures++;
            Files.write(out.resolve("world-probes-"+fixtures+".txt"),fixture);
            System.out.println("Real-world test fixture "+fixtures+": "+fixture.getFirst()+" ("+probes.size()+" chunk probes)");
            // Legacy single-fixture CI compatibility until the integration runner is updated.
            if(fixtures==1)Files.write(out.resolve("world-probes.txt"),fixture);
            if(fixtures==3)break;
        }
        if(fixtures<3)throw new IllegalStateException("Three independent CI fixtures required");
    }
}
