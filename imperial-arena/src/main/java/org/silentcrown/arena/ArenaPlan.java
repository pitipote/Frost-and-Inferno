package org.silentcrown.arena;
import java.util.*;
/** Pure integer-block geometry, no Minecraft dependencies. */
public final class ArenaPlan {
 public static final int RX=48,RZ=40,HEIGHT=25;
 public static final int SAND=1,FLOOR=2,ASHLAR=3,TRIM=4,COLUMN=5,ALTAR=6,LAMP=7,STAIR_N=8,STAIR_S=9,STAIR_E=10,STAIR_W=11;
 public record Cell(int x,int y,int z,int material){}
 public static double radius(int x,int z){return Math.hypot(x/(double)RX,z/(double)RZ);}
 public static boolean gate(int x,int z){return (Math.abs(x)<=3&&Math.abs(z)>=28)||(Math.abs(z)<=3&&Math.abs(x)>=34);}
 public static List<Cell> create(){
  List<Cell> out=new ArrayList<>();
  for(int x=-RX;x<=RX;x++)for(int z=-RZ;z<=RZ;z++){
   double rad=radius(x,z);if(rad>1)continue;
   boolean gate=gate(x,z);
   double angle=Math.atan2(z/(double)RZ,x/(double)RX);
   // Thirty-six arch bays, repeating pilasters and three stacked arcade levels.
   double bay=Math.abs(Math.IEEEremainder(angle,Math.PI*2/36))/(Math.PI/36);
   boolean pier=bay>.69;
   int floor=(x==0&&z==0)?ALTAR:rad<.68?((x*x+z*z<49&&Math.floorMod(x+z,2)==0)?FLOOR:SAND):FLOOR;
   out.add(new Cell(x,0,z,floor));
   for(int y=1;y<=HEIGHT;y++){
    int mat=0;
    if(rad>=.69&&rad<.92&&!gate){
     int terrace=1+(int)((rad-.69)*41);
     if(y<=terrace)mat=y==terrace?TRIM:ASHLAR;
     // Radial stair aisles interrupt the terraced seating.
     if(Math.abs(Math.IEEEremainder(angle,Math.PI/4))<.035&&y==terrace)mat=TRIM;
    }
    if(rad>=.92){
     int local=(y-1)%8;
     boolean cornice=local==0||local==7||y==25;
     boolean archOpening=local>=1&&local<=5&&bay<(.70-Math.max(0,local-3)*.18);
     if(cornice||!archOpening)mat=cornice?TRIM:pier?COLUMN:ASHLAR;
     // Deep cardinal entry tunnels through the entire outer shell.
     if(gate&&y<=6)mat=0;
     if(rad>=.975&&pier&&y%8==6&&!gate)mat=LAMP;
    }
    if(rad>=.66&&rad<.69&&y<=2&&!gate)mat=y==2?TRIM:ASHLAR;
    // Raised imperial box at the north side.
    if(z<-26&&z>-34&&Math.abs(x)<=6&&y<=5&&!gate)mat=y==5?TRIM:ASHLAR;
    if(mat!=0)out.add(new Cell(x,y,z,mat));
   }
  }
  return out;
 }
}