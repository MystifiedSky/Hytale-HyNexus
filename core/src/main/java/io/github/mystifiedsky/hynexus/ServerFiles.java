package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.jar.*;
import java.util.zip.*;

/** Immutable installation copies with a single atomically replaced pointer per development instance. */
public final class ServerFiles {
    private final Workspace workspace;
    public ServerFiles(Workspace workspace) {this.workspace=workspace;}

    public Installation selected() throws IOException {
        Path folder=workspace.root().toRealPath().resolve(".hynexus/servers").resolve(workspace.instance());
        Path pointer=folder.resolve(".hynexus-version");
        if (!Files.exists(pointer,LinkOption.NOFOLLOW_LINKS)) return workspace.game();
        requireReal(pointer);
        if (Files.size(pointer)>64) throw new IOException("Invalid installation pointer");
        String id=Files.readString(pointer).strip();
        if (!id.matches("release-[0-9a-f-]{36}")) throw new IOException("Invalid installation pointer");
        var selected=new Installation(folder.resolve(id));
        requireReal(selected.assets());
        requireReal(selected.server());
        return selected;
    }

    private static void requireReal(Path file) throws IOException {
        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS) || !file.toRealPath().equals(file.toAbsolutePath().normalize()))
            throw new IOException("Missing or unsafe installation file");
    }

    public static String version(Installation install) throws IOException {
        try (var jar=new JarFile(install.server().toFile()); var assets=new ZipFile(install.assets().toFile())) {
            if (assets.size()==0 || jar.getEntry("com/hypixel/hytale/Main.class")==null || jar.getManifest()==null)
                throw new IOException("Incomplete Hytale installation");
            String version=jar.getManifest().getMainAttributes().getValue("Implementation-Version");
            if (version==null || !version.matches("[A-Za-z0-9_.+-]{1,90}")) throw new IOException("Unknown server version");
            return version;
        }
    }

    public String plan() throws IOException {
        var active=selected();
        var incoming=workspace.game();
        String a=version(active),b=version(incoming);
        return (active.equals(incoming)?"Following launcher":"Pinned")+" "+a+" | Local source "+b+
                " | Import bytes "+(Files.size(incoming.assets())+Files.size(incoming.server()));
    }

    public Path backup() throws IOException {
        Path server=workspace.prepare().getParent();
        try (var lock=new InstanceLock(server)) {return backup(server);}
    }
    private Path backup(Path server) throws IOException {
        Path target=server.resolve("snapshots");
        try { Files.createDirectory(target); } catch (FileAlreadyExistsException existing) { }
        if (!target.toRealPath().equals(target)) throw new IOException("Unsafe backup directory");
        Path temp=Files.createTempFile(target,"pending-",".tmp");
        try {
            try (var output=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                Files.walkFileTree(server,new SimpleFileVisitor<>() {
                    @Override public FileVisitResult preVisitDirectory(Path dir,BasicFileAttributes attrs) throws IOException {
                        if (!dir.toRealPath().equals(dir)) throw new IOException("Linked directory in server");
                        if (dir.getParent().equals(server) && (dir.equals(target) ||
                                dir.getFileName().toString().matches("(?:release-|bootstrap-|pending-).*|logs|telemetry")))
                            return FileVisitResult.SKIP_SUBTREE;
                        return FileVisitResult.CONTINUE;
                    }
                    @Override public FileVisitResult visitFile(Path file,BasicFileAttributes attrs) throws IOException {
                        if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException();
                        if (!attrs.isRegularFile() || !file.toRealPath().equals(file)) throw new IOException("Linked or unsupported server file");
                        String name=file.getFileName().toString().toLowerCase(Locale.ROOT);
                        if (Set.of("auth.enc","auth.key",".hynexus.lock","runtime-agent.jar","reload.jar").contains(name))
                            return FileVisitResult.CONTINUE;
                        output.putNextEntry(new ZipEntry(server.relativize(file).toString().replace('\\','/')));
                        Files.copy(file,output);
                        output.closeEntry();
                        return FileVisitResult.CONTINUE;
                    }
                });
            }
            try (var check=new ZipFile(temp.toFile())) {
                if (check.size()==0) throw new IOException("No development data to back up");
            }
            return Files.move(temp,target.resolve("backup-"+System.currentTimeMillis()+"-"+UUID.randomUUID()+".zip"),
                    StandardCopyOption.ATOMIC_MOVE);
        } finally {Files.deleteIfExists(temp);}
    }

    private static void copyChecked(Path source,Path dest) throws IOException {
        var before=Files.readAttributes(source,BasicFileAttributes.class);
        Files.copy(source,dest);
        if (Files.mismatch(source,dest)!=-1 || !before.lastModifiedTime().equals(Files.getLastModifiedTime(source)))
            throw new IOException("Source changed during import");
    }

    public String install() throws IOException {
        Path server=workspace.prepare().getParent();
        try (var lock=new InstanceLock(server)) {
            Installation incoming=workspace.game();
            String version=version(incoming);
            long bytes=Files.size(incoming.server())+Files.size(incoming.assets());
            if (Files.getFileStore(server).getUsableSpace()<bytes+128L*1024*1024)
                throw new IOException("Insufficient disk space");
            if (Files.exists(server.resolve("universe")) || Files.exists(server.resolve("config.json")) ||
                    Files.exists(server.resolve("mods/development.jar")) || Files.exists(server.resolve(".hynexus-version")))
                backup(server);
            Path stage=Files.createTempDirectory(server,"pending-");
            Path pointer=Files.createTempFile(server,"pointer-",".tmp");
            var copy=new Installation(stage);
            try {
                Files.createDirectory(copy.server().getParent());
                copyChecked(incoming.server(),copy.server());
                copyChecked(incoming.assets(),copy.assets());
                if (!version.equals(version(copy)) || Files.mismatch(incoming.server(),copy.server())!=-1)
                    throw new IOException("Server and asset versions changed during import");
                String id="release-"+UUID.randomUUID();
                Files.writeString(pointer,id);
                Files.move(stage,server.resolve(id),StandardCopyOption.ATOMIC_MOVE);
                Files.move(pointer,server.resolve(".hynexus-version"),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                return version;
            } finally {
                Files.deleteIfExists(pointer);
                if (Files.isDirectory(stage,LinkOption.NOFOLLOW_LINKS)) {
                    Files.deleteIfExists(copy.assets());
                    Files.deleteIfExists(copy.server());
                    Files.deleteIfExists(copy.server().getParent());
                    Files.deleteIfExists(stage);
                }
            }
        }
    }
}
