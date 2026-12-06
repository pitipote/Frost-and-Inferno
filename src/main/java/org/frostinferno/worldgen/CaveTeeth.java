package org.frostinferno.worldgen;

/** Small features only: the V11 density field remains the large-scale
 * terrain. Jittered sites cluster in humid-looking natural rock pockets.
 * Each tooth is attached to its own existing ceiling or floor. */
final class CaveTeeth {
    private CaveTeeth(){}
    static int height(long seed,int x,int z,int y,boolean hanging){
        long salt=seed^(hanging?0x5354414c414354L:0x5354414c41474dL);
        int size=hanging?13:16;
        int gx=Math.floorDiv(x,size),gz=Math.floorDiv(z,size);
        double region=OrganicCaveDensity.noise(salt,x/48.0,y/65.0,z/48.0);
        int best=0;
        for(int i=gx-1;i<=gx+1;i++)for(int j=gz-1;j<=gz+1;j++){
            long h=OrganicCaveDensity.hash(salt^OrganicCaveDensity.hash(i*73428767L)^OrganicCaveDensity.hash(j*912931L));
            if((h&15)> (region>.2?12:region>-.15?7:2))continue;
            double cx=i*size+1+Math.floorMod(h>>>8,size-2);
            double cz=j*size+1+Math.floorMod(h>>>16,size-2);
            int length=3+(int)((h>>>24)&7);
            if((h&7)==0)length+=hanging?11:7;
            double rx=1.8+((h>>>32)&3)*.8,rz=1.6+((h>>>36)&3)*.8;
            if((h&7)==0){rx+=1.4;rz+=1.1;}
            double u=x-cx,v=z-cz;
            double d=Math.hypot((u+.22*v)/rx,(v-.13*u)/rz);
            if(d>=1)continue;
            double rag=.8+.24*OrganicCaveDensity.noise(salt^h,x/3.0,y/9.0,z/3.0);
            best=Math.max(best,(int)Math.round(length*Math.pow(1-d,.85)*rag));
        }
        return best;
    }
}
