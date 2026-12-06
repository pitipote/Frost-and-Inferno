package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;

public final class ReferenceAcropolisPreview {
    public static void main(String[] args)throws Exception{
        var field=ArchitectureLab.field();
        var plan=ReferenceAcropolis.plan(field);
        var city=plan.city();
        var blocks=city.geometry().blocks();
        Path out=Path.of("build/reference-acropolis");Files.createDirectories(out);
        PreviewExport.render(blocks,out.resolve("acropolis-overview.png"),"Reference acropolis - lab geometry");
        var reverse=new HashMap<Pos,StoneArchitecture.Stone>();
        blocks.forEach((p,m)->reverse.put(new Pos(-p.x(),p.y(),-p.z()),m));
        PreviewExport.render(reverse,out.resolve("acropolis-rear.png"),"Reverse view - same generated blocks");
        AbyssalView.export(field,city,out);
        if(!Walkability.audit(city,field).complete())throw new AssertionError("Acropolis inaccessible");
        System.out.println("REFERENCE_ACROPOLIS_PREVIEW_PASS");
    }
}
