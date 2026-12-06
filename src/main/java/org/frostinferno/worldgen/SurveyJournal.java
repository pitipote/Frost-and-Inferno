package org.frostinferno.worldgen;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/** Durable checkpoint of observed generation masks. Only raw provenance is
 * saved: plans and snapshots must always be recomputed from live terrain.
 * Invalid or version-mismatched data fails closed. */
public final class SurveyJournal {
    private static final int MAGIC=0x46534A31, MAX_CHUNKS=361, MAX_HEIGHT=4096;
    public record Entry(int x,int z,int minY,int height,BitSet protection) {
        public Entry {
            Objects.requireNonNull(protection);
            if(height<1||height>MAX_HEIGHT||protection.length()>height*256)
                throw new IllegalArgumentException("Invalid generation mask");
            protection=(BitSet)protection.clone();
        }
        @Override public BitSet protection(){return (BitSet)protection.clone();}
    }
    public record Checkpoint(MegacaveField.Cavern cave,List<Entry> entries) {
        public Checkpoint {
            Objects.requireNonNull(cave);entries=List.copyOf(entries);
            int radius=MegacaveField.isAbyssal(cave)?9:7;
            if(entries.isEmpty()||entries.size()>(2*radius+1)*(2*radius+1))throw new IllegalArgumentException("Invalid mask count");
            Set<Long> keys=new HashSet<>();
            int cx=Math.floorDiv(cave.x(),16),cz=Math.floorDiv(cave.z(),16);
            for(var e:entries) {
                if(Math.abs((long)e.x()-cx)>radius||Math.abs((long)e.z()-cz)>radius
                    ||!keys.add(((long)e.x()<<32)|(e.z()&0xffffffffL)))
                    throw new IllegalArgumentException("Duplicate or foreign chunk");
            }
        }
    }
    private final Path directory;
    public SurveyJournal(Path worldRoot){directory=worldRoot.resolve("frostinferno").resolve("pending-surveys-v1");}
    private Path file(int x,int z){return directory.resolve(x+"_"+z+".bin.gz");}
    public void write(Checkpoint checkpoint) throws IOException {
        var c=checkpoint.cave();
        Files.createDirectories(directory);
        var temp=Files.createTempFile(directory,"survey-",".tmp");
        try {
            try(var out=new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(temp)))) {
                out.writeInt(MAGIC);out.writeInt(c.x());out.writeInt(c.y());out.writeInt(c.z());
                out.writeInt(c.rx());out.writeInt(c.ry());out.writeInt(c.rz());out.writeLong(c.seed());
                out.writeInt(checkpoint.entries().size());
                for(var e:checkpoint.entries()) {
                    out.writeInt(e.x());out.writeInt(e.z());out.writeInt(e.minY());out.writeInt(e.height());
                    byte[] bits=e.protection().toByteArray();out.writeInt(bits.length);out.write(bits);
                }
            }
            try(var channel=java.nio.channels.FileChannel.open(temp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(temp,file(c.x(),c.z()),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
    }
    public Checkpoint read(Path path) throws IOException {
        try(var in=new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))) {
            if(in.readInt()!=MAGIC)throw new IOException("Unknown survey journal format");
            var cave=new MegacaveField.Cavern(in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readInt(),in.readLong());
            if(!path.getFileName().equals(file(cave.x(),cave.z()).getFileName()))throw new IOException("Mismatched cavern identity");
            int count=in.readInt();if(count<1||count>MAX_CHUNKS)throw new IOException("Invalid survey chunk count");
            List<Entry> entries=new ArrayList<>();
            for(int i=0;i<count;i++) {
                int x=in.readInt(),z=in.readInt(),min=in.readInt(),height=in.readInt(),length=in.readInt();
                if(height<1||height>MAX_HEIGHT||length<0||length>height*32)throw new IOException("Invalid protection data");
                byte[] bits=in.readNBytes(length);if(bits.length!=length)throw new EOFException("Incomplete protection data");
                entries.add(new Entry(x,z,min,height,BitSet.valueOf(bits)));
            }
            if(in.read()!=-1)throw new IOException("Trailing journal data");
            return new Checkpoint(cave,entries);
        }catch(IllegalArgumentException e){throw new IOException("Malformed survey journal",e);}
    }
    public List<Path> files() throws IOException {
        if(!Files.isDirectory(directory))return List.of();
        try(var s=Files.list(directory)){return s.filter(p->p.getFileName().toString().matches("-?[0-9]+_-?[0-9]+\\.bin\\.gz")).sorted().limit(64).toList();}
    }
    public void remove(int x,int z)throws IOException{Files.deleteIfExists(file(x,z));}
}
