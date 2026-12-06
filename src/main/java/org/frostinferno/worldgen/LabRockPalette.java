package org.frostinferno.worldgen;

/** Coherent lithology: mineral strata fold through the mountain and
 * fracture zones cut across them. No independent random block confetti.
 * Pure Java so diagnostic renders use the exact same material selector. */
final class LabRockPalette {
    enum Rock {
        DEEPSLATE(0x505159), COBBLED_DEEPSLATE(0x53545c),
        TUFF(0x666a60), BASALT(0x505057), SMOOTH_BASALT(0x494950),
        ANDESITE(0x858585), STONE(0x777777);
        final int rgb;
        Rock(int rgb){this.rgb=rgb;}
    }
    private static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    private static double value(long seed,int x,int z){
        return ((hash(seed^x*73428767L^z*912931L)>>>40)&0xffffff)/8388608.0-1;
    }
    private static double smooth(double t){return t*t*(3-2*t);}
    private static double noise(long seed,int x,int z,int scale){
        int a=Math.floorDiv(x,scale),b=Math.floorDiv(z,scale);
        double u=smooth(Math.floorMod(x,scale)/(double)scale);
        double v=smooth(Math.floorMod(z,scale)/(double)scale);
        double p=value(seed,a,b)*(1-u)+value(seed,a+1,b)*u;
        double q=value(seed,a,b+1)*(1-u)+value(seed,a+1,b+1)*u;
        return p*(1-v)+q*v;
    }
    record Column(long seed,int x,int z,double fold,double fracture,double province){
        Rock at(int y){
            double h=y+fold;
            double band=h-44*Math.floor(h/44);
            // Narrow folded tuff and andesite horizons, separated by
            // broad dark deepslate beds. Dark basalt intrusions are local.
            long n=hash(seed^x*73428767L^y*131071L^z*912931L);
            double edge=((n>>>57)&7)*.14;
            if(fracture>.55&&province<.25)return band<19?Rock.BASALT:Rock.SMOOTH_BASALT;
            if(band<6+edge)return Rock.TUFF;
            if(band>31&&band<35+edge&&province>.05)return Rock.ANDESITE;
            if(band>39&&province>.48)return Rock.STONE;
            if(fracture>.10&&band>11&&band<23)return Rock.COBBLED_DEEPSLATE;
            return Rock.DEEPSLATE;
        }
    }
    static Column column(long seed,int x,int z){
        double fold=22*noise(seed^0x42454453L,x,z,85)+7*noise(seed^0x464f4c44L,x,z,23)+x*.065+z*.035;
        double fracture=noise(seed^0x4641554c54L,x,z,31)+.35*noise(seed^0x425245414bL,x,z,9);
        return new Column(seed,x,z,fold,fracture,noise(seed^0x4d494e4552414cL,x,z,110));
    }
}
