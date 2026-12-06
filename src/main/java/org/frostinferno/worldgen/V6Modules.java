package org.frostinferno.worldgen;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.InflaterInputStream;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;
import static org.frostinferno.worldgen.StoneArchitecture.Stone.*;

/** Authentic V6 building voxel crops, remapped to the stable stone palette.
 * Rotations preserve the source exterior; entrances and stairways are adapted
 * inside the module. All placement and geological checks remain external. */
public final class V6Modules {
    private V6Modules(){}
    public record Building(int id,String name,int width,int height,int depth,byte[] cells){
        public Building{cells=cells.clone();}
        @Override public byte[] cells(){return cells.clone();}
        int at(int x,int y,int z){return cells[(y*depth+z)*width+x]&255;}
    }
    public record Design(Map<Pos,Stone> blocks,Pos entrance,List<Pos> landings){
        public Design{blocks=Map.copyOf(blocks);landings=List.copyOf(landings);}
    }
    private static final List<Building> ALL=load();
    public static List<Building> all(){return ALL;}
    private static List<Building> load(){
        var result=new ArrayList<Building>();
        try(var in=V6Modules.class.getResourceAsStream("/frostinferno/v6-buildings.txt")){
            if(in==null)throw new IOException("Missing V6 source modules");
            try(var reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){
                for(String line;(line=reader.readLine())!=null;){
                    if(line.isBlank()||line.startsWith("#"))continue;
                    var fields=line.split("\\|",3);var parts=fields[2].split(":",2);var dims=parts[0].split(",");
                    int w=Integer.parseInt(dims[0]),h=Integer.parseInt(dims[1]),d=Integer.parseInt(dims[2]);
                    if(w<9||w>32||d<9||d>32||h<8||h>64)throw new IOException("Invalid module size");
                    int size=w*h*d;
                    byte[] data;
                    try(var zipped=new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(parts[1])))){
                        data=zipped.readNBytes(size+1);
                    }
                    if(data.length!=size)throw new IOException("Invalid V6 module length");
                    for(byte b:data)if(b<0||b>Stone.values().length)throw new IOException("Invalid V6 palette");
                    result.add(new Building(Integer.parseInt(fields[0]),fields[1],w,h,d,data));
                }
            }
        }catch(IOException|RuntimeException e){throw new ExceptionInInitializerError(e);}
        if(result.size()!=19)throw new ExceptionInInitializerError("Unexpected V6 module inventory");
        return List.copyOf(result);
    }
    public static int width(Building b,int rotation){return (rotation&1)==0?b.width:b.depth;}
    public static int depth(Building b,int rotation){return (rotation&1)==0?b.depth:b.width;}
    private static Pos rotate(Building b,int rotation,int x,int y,int z){
        return switch(Math.floorMod(rotation,4)){
            case 0->new Pos(x,y,z);
            case 1->new Pos(b.depth-1-z,y,x);
            case 2->new Pos(b.width-1-x,y,b.depth-1-z);
            default->new Pos(z,y,b.width-1-x);
        };
    }
    private static final class Editor{
        final Building b;final Map<Pos,Stone> local=new HashMap<>();
        final List<Pos> landings=new ArrayList<>();
        Editor(Building building){b=building;}
        void set(int x,int y,int z,Stone material){
            if(x<0||x>=b.width||z<0||z>=b.depth||y<0||y>=b.height)throw new IllegalArgumentException("Module edit outside crop");
            local.put(new Pos(x,y,z),material);
        }
        void clear(int x,int y,int z){local.remove(new Pos(x,y,z));}
        void tread(int x,int y,int z){
            set(x,y,z,POLISHED_DEEPSLATE);
            for(int dy=1;dy<=3;dy++)if(y+dy<b.height)clear(x,y+dy,z);
        }
        void run(){
            var full=new ArrayList<Integer>();
            for(int y=0;y<b.height;y++){
                int solid=0;
                for(int z=0;z<b.depth;z++)for(int x=0;x<b.width;x++){
                    int value=b.at(x,y,z);
                    if(value!=0){set(x,y,z,Stone.values()[value-1]);solid++;}
                }
                if(solid>=b.width*b.depth*0.78)full.add(y);
            }
            // Source facade is kept except for four narrow ground portals.
            for(int side:new int[]{0,b.width-1})for(int z=b.depth/2-1;z<=b.depth/2+1;z++)
                for(int y=1;y<=4;y++)clear(side,y,z);
            for(int side:new int[]{0,b.depth-1})for(int x=b.width/2-1;x<=b.width/2+1;x++)
                for(int y=1;y<=4;y++)clear(x,y,side);
            // Keep a continuous central ground aisle, including the front
            // door. Full floor plates are part of the actual V6 source.
            for(int z=0;z<b.depth;z++)for(int y=1;y<=3;y++)clear(b.width/2,y,z);
            for(int x=0;x<b.width;x++)for(int y=1;y<=3;y++)clear(x,y,b.depth/2);
            landings.add(new Pos(b.width/2,0,b.depth/2));
            if(full.size()<2)return;
            // Collapse adjacent cornice/roof layers into single floor datums.
            var floors=new ArrayList<Integer>();
            floors.add(0);
            for(int y:full)if(y>=floors.getLast()+5)floors.add(y);
            // Last solid plate is the roof base, not an interior storey.
            for(int i=1;i<floors.size()-1;i++){
                int base=floors.get(i-1),top=floors.get(i),rise=top-base,first=(rise+1)/2;
                if(rise>16||first+3>=b.depth-1)break;
                for(int k=0;k<=first;k++)for(int x=2;x<=3;x++)tread(x,base+k,2+k);
                for(int x=2;x<=6;x++)tread(x,base+first,2+first);
                for(int k=0;k<=rise-first;k++)for(int x=5;x<=6;x++)tread(x,base+first+k,2+first-k);
                landings.add(new Pos(5,top,2+first-(rise-first)));
            }
        }
    }
    public static Design generate(Building b,int x,int y,int z,int rotation){
        var e=new Editor(b);e.run();
        var out=new HashMap<Pos,Stone>();
        e.local.forEach((p,m)->{var q=rotate(b,rotation,p.x(),p.y(),p.z());out.put(new Pos(x+q.x(),y+q.y(),z+q.z()),m);});
        var landings=new ArrayList<Pos>();
        for(var p:e.landings){var q=rotate(b,rotation,p.x(),p.y(),p.z());landings.add(new Pos(x+q.x(),y+q.y(),z+q.z()));}
        var entrance=rotate(b,rotation,b.width/2,0,0);
        return new Design(out,new Pos(x+entrance.x(),y,z+entrance.z()),landings);
    }
}
