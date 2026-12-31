package io.github.mystifiedsky.hynexus;

import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;

public final class ModInstaller {
    private ModInstaller() {}

    public static Path directory(Path root, String relative) throws IOException {
        Path base=root.toRealPath();
        Path folder=base.resolve(relative).normalize();
        if (relative.isBlank() || Path.of(relative).isAbsolute() || folder.equals(base)
                || !folder.startsWith(base) || !folder.toRealPath().equals(folder))
            throw new IOException("Choose a server directory inside the project without links");
        return folder;
    }

    public static Path install(Path server, Path jar, String expectedId, boolean backup) throws IOException {
        if (!Files.isRegularFile(jar,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Gradle did not produce a mod JAR");
        Path mods=server.resolve("mods");
        if (!Files.exists(mods)) Files.createDirectory(mods);
        if (!Files.isDirectory(mods,LinkOption.NOFOLLOW_LINKS) || !mods.toRealPath().equals(mods))
            throw new IOException("Unsafe mods directory");
        try (var lock=new InstanceLock(server)) {
            Path staged=Files.createTempFile(mods,"hynexus-",".tmp");
            try {
                Files.copy(jar,staged,StandardCopyOption.REPLACE_EXISTING);
                var plugin=PluginManifest.fromJar(staged,true);
                if (!expectedId.isBlank() && !plugin.id().equalsIgnoreCase(expectedId))
                    throw new IOException("Expected "+expectedId+" but Gradle built "+plugin.id());
                Path target=null;
                try (var files=Files.list(mods)) {
                    for (var file:files.filter(f -> f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")).toList()) {
                        if (!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))
                            throw new IOException("Unsupported mod path "+file.getFileName());
                        PluginManifest old;
                        try { old=PluginManifest.fromJar(file,false); }
                        catch (IOException ex) { throw new IOException("Cannot inspect "+file.getFileName()+". Check its manifest.",ex); }
                        if (old==null || !old.id().equalsIgnoreCase(plugin.id())) continue;
                        if (target!=null) throw new IOException("Multiple copies of "+plugin.id()+" in mods. Keep only one.");
                        target=file;
                    }
                }
                if (target==null) {
                    target=mods.resolve(jar.getFileName());
                    if (Files.exists(target,LinkOption.NOFOLLOW_LINKS))
                        throw new IOException("Another mod already uses "+target.getFileName());
                } else {
                    if (Files.mismatch(target,staged)==-1) return target;
                    if (backup) {
                        Path backups=server.resolve(".hynexus-mod-backups");
                        if (!Files.exists(backups)) Files.createDirectory(backups);
                        if (!backups.toRealPath().equals(backups)) throw new IOException("Unsafe mod backup directory");
                        Path copy=Files.createTempFile(backups,"previous-",".tmp");
                        try {
                            Files.copy(target,copy,StandardCopyOption.REPLACE_EXISTING);
                            Files.move(copy,backups.resolve(target.getFileName()+".bak"),
                                    StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                        } finally { Files.deleteIfExists(copy); }
                    }
                }
                return Files.move(staged,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            } finally { Files.deleteIfExists(staged); }
        }
    }
}
