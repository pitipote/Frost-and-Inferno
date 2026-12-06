package org.frostinferno.worldgen;

import java.io.*;
import java.util.*;
import java.util.zip.InflaterInputStream;
import java.nio.charset.StandardCharsets;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Original V6 central palace crown, actual source bounds X291..349,
 * Y281..318 and Z187..237. Stone palette conversion only. */
public final class V6RoyalCrown {
    private V6RoyalCrown(){}
    public static final int WIDTH=59,HEIGHT=38,DEPTH=51;
    private static final byte[] SOURCE=load();
    private static byte[] load(){
        try(var in=V6RoyalCrown.class.getResourceAsStream("/frostinferno/v6-crown.txt")){
            if(in==null)throw new IOException("Missing royal crown");
            var text=new String(in.readAllBytes(),StandardCharsets.UTF_8).trim();
            byte[] data;
            try(var z=new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))){
                data=z.readNBytes(WIDTH*HEIGHT*DEPTH+1);
            }
            if(data.length!=WIDTH*HEIGHT*DEPTH)throw new IOException("Invalid crown extent");
            int count=0;for(byte b:data){
                if(b<0||b>Stone.values().length)throw new IOException("Invalid crown material");
                if(b!=0)count++;
            }
            if(count!=8831)throw new IOException("Wrong V6 crown voxel count");
            return data;
        }catch(IOException|RuntimeException e){throw new ExceptionInInitializerError(e);}
    }
    public static Map<Pos,Stone> geometry(int centerX,int baseY,int centerZ){
        var b=new HashMap<Pos,Stone>();
        for(int y=0;y<HEIGHT;y++)for(int z=0;z<DEPTH;z++)for(int x=0;x<WIDTH;x++){
            int v=SOURCE[(y*DEPTH+z)*WIDTH+x]&255;
            if(v!=0)b.put(new Pos(centerX+x-WIDTH/2,baseY+y,centerZ+z-DEPTH/2),Stone.values()[v-1]);
        }
        return Map.copyOf(b);
    }
}
