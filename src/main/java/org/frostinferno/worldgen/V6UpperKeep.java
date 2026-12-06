package org.frostinferno.worldgen;

import java.io.*;
import java.util.*;
import java.util.zip.InflaterInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Original V6 upper central keep, X288..352, Y249..280, Z181..243. */
public final class V6UpperKeep {
    private V6UpperKeep(){}
    public static final int WIDTH=65,HEIGHT=32,DEPTH=63;
    private static final byte[] SOURCE=load();
    private static byte[] load(){
        try(var in=V6UpperKeep.class.getResourceAsStream("/frostinferno/v6-upper-keep.txt")){
            if(in==null)throw new IOException("Missing source upper keep");
            var text=new String(in.readAllBytes(),StandardCharsets.UTF_8).trim();
            byte[] data;
            try(var z=new InflaterInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(text)))){
                data=z.readNBytes(WIDTH*HEIGHT*DEPTH+1);
            }
            if(data.length!=WIDTH*HEIGHT*DEPTH)throw new IOException("Wrong upper keep extent");
            if(!HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).equals(
                "0dfc7be0ba7cf98c288a70b2f18290d65c16866363870c27d62144058108e8ac"))
                throw new IOException("Upper keep source fingerprint mismatch");
            return data;
        }catch(Exception e){throw new ExceptionInInitializerError(e);}
    }
    public static Map<Pos,Stone> geometry(int centerX,int baseY,int centerZ){
        var b=new HashMap<Pos,Stone>();
        for(int y=0;y<HEIGHT;y++)for(int z=0;z<DEPTH;z++)for(int x=0;x<WIDTH;x++){
            int v=SOURCE[(y*DEPTH+z)*WIDTH+x]&255;
            if(v!=0)b.put(new Pos(centerX+x-WIDTH/2,baseY+y,centerZ+z-DEPTH/2),Stone.values()[v-1]);
        }
        if(b.size()!=26602)throw new IllegalStateException("Upper keep count");
        return Map.copyOf(b);
    }
}
