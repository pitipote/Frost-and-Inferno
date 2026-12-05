package org.frostinferno.worldgen;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.Objects;

/** Per-save, fail-closed construction guard. A durable claim precedes any
 * world writes. After a crash a claimed region is never rebuilt automatically:
 * this prevents duplicate construction but is not crash-atomic world saving.
 */
public final class CityBuildLedger {
    public enum Status { UNCLAIMED, CLAIMED, BUILT, SKIPPED }
    private final Path directory;
    public CityBuildLedger(Path worldRoot) {
        directory=Objects.requireNonNull(worldRoot).resolve("frostinferno").resolve("city-ledger-v1");
    }
    private Path file(int x,int z) {return directory.resolve(x+"_"+z+".state");}
    public Status status(int x,int z) throws IOException {
        Path p=file(x,z);
        try {
            byte[] data=Files.readAllBytes(p);
            if(data.length!=1)throw new IOException("Malformed city ledger entry "+p);
            return switch(data[0]) {
                case 1->Status.CLAIMED;case 2->Status.BUILT;case 3->Status.SKIPPED;
                default->throw new IOException("Unknown city ledger entry "+p);
            };
        }catch(NoSuchFileException e){return Status.UNCLAIMED;}
    }
    public boolean claim(int x,int z) throws IOException {
        Files.createDirectories(directory);
        try(var channel=FileChannel.open(file(x,z),StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)) {
            channel.write(ByteBuffer.wrap(new byte[]{1}));channel.force(true);
            return true;
        }catch(FileAlreadyExistsException e){return false;}
    }
    public void complete(int x,int z,boolean built) throws IOException {
        if(status(x,z)!=Status.CLAIMED)throw new IOException("No active city claim");
        Path target=file(x,z);
        Path temp=Files.createTempFile(directory,"city-",".tmp");
        try {
            try(var channel=FileChannel.open(temp,StandardOpenOption.WRITE)) {
                channel.write(ByteBuffer.wrap(new byte[]{(byte)(built?2:3)}));channel.force(true);
            }
            Files.move(temp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(temp);}
    }
}
