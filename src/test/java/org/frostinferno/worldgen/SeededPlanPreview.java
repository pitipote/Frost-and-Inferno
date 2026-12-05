package org.frostinferno.worldgen;

import java.nio.file.*;
import java.util.*;
import static org.frostinferno.worldgen.StoneArchitecture.Pos;
import static org.frostinferno.worldgen.StoneArchitecture.Stone;

/** Render exactly the exported deterministic worldgen masonry, not an illustration. */
public final class SeededPlanPreview {
    public static void main(String[] args)throws Exception {
        Path input=Path.of("build/seeded-results");
        if(!Files.isDirectory(input))return;
        try(var stream=Files.walk(input)) {
            for(var file:stream.filter(p->p.getFileName().toString().endsWith(".tsv")).sorted().toList()) {
                var blocks=new HashMap<Pos,Stone>();
                for(String line:Files.readAllLines(file)) {
                    if(line.startsWith("#"))continue;
                    var row=line.split("\\t");
                    if(row.length!=4||!row[3].startsWith("minecraft:")||row[3].equals("minecraft:cave_air"))continue;
                    var p=new Pos(Integer.parseInt(row[0]),Integer.parseInt(row[1]),Integer.parseInt(row[2]));
                    blocks.put(p,Stone.valueOf(row[3].substring(10).toUpperCase(Locale.ROOT)));
                }
                if(!blocks.isEmpty())PreviewExport.render(blocks,file.resolveSibling(file.getFileName().toString().replace(".tsv",".png")),
                    "Seeded predicted kingdom "+file.getFileName()+" - "+blocks.size()+" masonry blocks");
            }
        }
    }
}
