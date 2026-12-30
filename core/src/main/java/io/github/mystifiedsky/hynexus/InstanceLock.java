package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;

/** The OS releases the lock on normal termination and on a crash. */
public final class InstanceLock implements Closeable {
    private final FileChannel channel;
    public InstanceLock(Path server) throws IOException {
        channel=FileChannel.open(server.resolve(".hynexus.lock"),StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,LinkOption.NOFOLLOW_LINKS);
        try {
            if (channel.tryLock()==null) throw new IOException("Instance is busy. Stop the server before deploying.");
        } catch (OverlappingFileLockException e) {
            close();
            throw new IOException("Instance is already running",e);
        } catch (IOException | RuntimeException e) {
            close();
            throw e;
        }
    }
    public void close() throws IOException {channel.close();}
}
