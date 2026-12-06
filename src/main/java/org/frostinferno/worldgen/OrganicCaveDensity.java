package org.frostinferno.worldgen;

import java.util.*;

/** Lab-only volumetric cave field. Inspired by vanilla noise-cave density,
 * not a copy of Mojang's exact noise router. No explicit cones, repeating
 * cliff slots or artificial rock pillars outside protected city sites. */
final class OrganicCaveDensity {
    private OrganicCaveDensity(){}
    static long hash(long n){
        n=(n^(n>>>30))*0xbf58476d1ce4e5b9L;
        n=(n^(n>>>27))*0x94d049bb133111ebL;
        return n^(n>>>31);
    }
    static double smooth(double t){t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);}
    static double mix(double a,double b,double t){return a+(b-a)*t;}
    static double value(long seed,long x,long y,long z){
        return (hash(seed^hash(x*73428767L)^hash(y*131071L)^hash(z*912931L))>>>11)*0x1.0p-52-1;
    }
    static double noise(long seed,double x,double y,double z){
        long ix=(long)Math.floor(x),iy=(long)Math.floor(y),iz=(long)Math.floor(z);
        double tx=smooth(x-ix),ty=smooth(y-iy),tz=smooth(z-iz);
        double a=mix(mix(value(seed,ix,iy,iz),value(seed,ix+1,iy,iz),tx),
            mix(value(seed,ix,iy,iz+1),value(seed,ix+1,iy,iz+1),tx),tz);
        double b=mix(mix(value(seed,ix,iy+1,iz),value(seed,ix+1,iy+1,iz),tx),
            mix(value(seed,ix,iy+1,iz+1),value(seed,ix+1,iy+1,iz+1),tx),tz);
        return mix(a,b,ty);
    }
    static double protection(double x,double z){
        // Keep only the occupied royal core and two outer crown sites.
        // Transition continuously into the new volumetric field.
        double core=1-smooth((Math.max(Math.abs(x)/94,Math.abs(z-8)/87)-1)/.55);
        double west=1-smooth((Math.hypot((x+169)/34,(z+42)/40)-1)/.75);
        double east=1-smooth((Math.hypot((x-182)/34,(z-64)/40)-1)/.75);
        return Math.max(core,Math.max(west,east));
    }
    private static double legacyDistance(List<MonumentalCavern.Column> old,int y){
        double d=-80;
        for(var c:old)d=Math.max(d,Math.min(y-c.floor(),c.roof()-y));
        return Math.max(-1,Math.min(1,d/32));
    }
    static List<MonumentalCavern.Column> intervals(MonumentalCavern.Profile p,int x,int z,int min,int cap,
                                                  List<MonumentalCavern.Column> old){
        double dx=x-p.x(),dz=z-p.z(),keep=protection(dx,dz);
        if(keep>=.9999)return old;
        double nx=dx/p.rx(),nz=dz/p.rz();
        if(nx*nx+nz*nz>1.24*1.24)return old;
        long seed=p.seed();
        double warpX=36*noise(seed^0x57415250L,dx/130,0,dz/130);
        double warpZ=34*noise(seed^0x5741525aL,dx/120,0,dz/120);
        double horizontal=Math.pow((dx+warpX)/p.rx(),2)+Math.pow((dz+warpZ)/p.rz(),2);
        double boundary=nx*nx+nz*nz;
        int low=Math.max(min+10,p.y()-p.ry()-155),high=Math.min(cap,p.y()+p.ry()+55);
        if(high-low<12)return old;
        var spans=new ArrayList<MonumentalCavern.Column>();
        double previous=-1;int previousY=low,entry=Integer.MIN_VALUE;
        // Interpolate vertical density crossings at four-block sampling
        // resolution; the resulting air intervals have exact block bounds.
        for(int y=low;y<=high+4;y+=4){
            int yy=Math.min(y,high);
            double v=yy-p.y();
            double large=noise(seed^0x434845455345L,(dx+warpX)/108,v/96,(dz+warpZ)/108);
            double medium=noise(seed^0x4348414d424552L,dx/39,v/48,dz/39);
            double detail=noise(seed^0x46524143545552L,dx/13,v/17,dz/13);
            double micro=noise(seed^0x475241494eL,dx/5,v/7,dz/5);
            // Tall connected cheese lobes intersect. Vertically elongated
            // noise retains complex rock ribs whose cross-section changes
            // with height, rather than a floor heightmap or solid cylinder.
            double rib=noise(seed^0x524f434bL,dx/48,v/145,dz/43);
            double height=(v+45+24*medium)/(p.ry()+67.0);
            double cheese=.78-horizontal-height*height+.74*large+.29*medium+.105*detail+.033*micro
                -.78*smooth((rib-.12)/.57);
            // Spaghetti-like passages: intersection of two independent
            // noise bands. These can enter or leave a chamber at any height.
            double a=noise(seed^0x54554e4e454c31L,dx/56,v/40,dz/56);
            double b=noise(seed^0x54554e4e454c32L,dx/43,v/54,dz/43);
            double tunnel=.20-Math.max(Math.abs(a),Math.abs(b));
            tunnel-=Math.max(0,boundary-.80)*1.3+Math.max(0,Math.abs(height)-.78);
            double density=Math.max(cheese,tunnel);
            density-=Math.max(0,boundary-.91)*3.2;
            density=mix(density,legacyDistance(old,yy),keep);
            if(yy==low||yy==high)density=-1;
            if(previous<=0&&density>0){
                entry=(int)Math.floor(previousY+(yy-previousY)*(-previous)/(density-previous));
            }else if(previous>0&&density<=0&&entry!=Integer.MIN_VALUE){
                int exit=(int)Math.ceil(previousY+(yy-previousY)*previous/(previous-density));
                if(exit-entry>=7)spans.add(new MonumentalCavern.Column(entry,exit));
                entry=Integer.MIN_VALUE;
            }
            previous=density;previousY=yy;
            if(yy==high)break;
        }
        // Collapse tiny residual membranes; meaningful rock bridges stay.
        var joined=new ArrayList<MonumentalCavern.Column>();
        for(var c:spans){
            if(!joined.isEmpty()&&c.floor()-joined.getLast().roof()<5){
                var last=joined.removeLast();joined.add(new MonumentalCavern.Column(last.floor(),c.roof()));
            }else joined.add(c);
        }
        return List.copyOf(joined);
    }
}
