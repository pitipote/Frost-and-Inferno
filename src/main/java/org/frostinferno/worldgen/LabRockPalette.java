package org.frostinferno.worldgen;

/** Natural stone blobs and veins, not alternating decorative stripes.
 * Deepslate dominates; the other minerals occupy coherent 3D deposits. */
final class LabRockPalette {
    enum Rock {
        DEEPSLATE(0x505159), TUFF(0x666a60), ANDESITE(0x858585),
        STONE(0x777777), BASALT(0x505057), BLACKSTONE(0x39343c), CALCITE(0xc0c1b9);
        final int rgb;
        Rock(int rgb){this.rgb=rgb;}
    }
    record Column(long seed,int x,int z,double province){
        Rock at(int y){
            double large=OrganicCaveDensity.noise(seed^0x4d494e4552414cL,x/43.0,y/27.0,z/43.0);
            double fine=OrganicCaveDensity.noise(seed^0x54554646L,x/13.0,y/11.0,z/13.0);
            double mineral=large+.32*fine;
            // Small volcanic intrusions are restricted to local provinces.
            if(province<-.26&&mineral<-.45)return mineral<-.63?Rock.BLACKSTONE:Rock.BASALT;
            // Tuff blobs typical of deep vanilla caves; occasional light
            // stone bodies, not manufactured blocks in the host geology.
            if(mineral>.31)return Rock.TUFF;
            if(province>.18&&mineral<-.29){
                if(mineral<-.69)return Rock.CALCITE;
                return mineral<-.46?Rock.ANDESITE:Rock.STONE;
            }
            return Rock.DEEPSLATE;
        }
    }
    static Column column(long seed,int x,int z){
        return new Column(seed,x,z,OrganicCaveDensity.noise(seed^0x50524f56494e43L,x/110.0,0,z/110.0));
    }
}
