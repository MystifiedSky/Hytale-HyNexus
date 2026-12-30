package io.github.mystifiedsky.hynexus;

import java.nio.file.*;
import java.io.*;
import java.util.*;


public record Workspace(Path root, String instance, Installation game) {
    public Workspace {
        if (!instance.matches("[a-zA-Z][a-zA-Z0-9_-]{0,39}")) throw new IllegalArgumentException("Invalid instance name");
    }
    public Path directory() { return root.resolve(".hynexus/servers").resolve(instance); }

    public Path prepare() throws IOException {
        Path base = root.toRealPath();
        Path install = game.home().toRealPath();
        if (base.startsWith(install)) throw new IOException("Use a project outside the game installation");
        Path path = base;
        for (String part : List.of(".hynexus","servers",instance,"mods")) {
            path = path.resolve(part);
            try { Files.createDirectory(path); } catch (FileAlreadyExistsException exists) { }
            if (!Files.isDirectory(path) || !path.toRealPath().equals(path) || path.startsWith(install))
                throw new IOException("Unsafe server directory");
        }
        return path;
    }

    public Path deploy(Path jar) throws IOException {
        Path mods = prepare();
        try (var ignored=new InstanceLock(mods.getParent())) {
            Path tmp = Files.createTempFile(mods,"stage-",".tmp");
            try {
                Files.copy(jar,tmp,StandardCopyOption.REPLACE_EXISTING);
                var manifest=PluginManifest.fromJar(tmp,true);
                Path target=mods.resolve("development.jar");
                try (var siblings=Files.list(mods)) {
                    for (Path existing:siblings.filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)
                            .endsWith(".jar") && !p.equals(target)).toList()) {
                        if (!Files.isRegularFile(existing,LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsupported mod path");
                        var other=PluginManifest.fromJar(existing,false);
                        if (other!=null && manifest.id().equalsIgnoreCase(other.id()))
                            throw new IOException("Duplicate plugin "+manifest.id()+" in "+existing.getFileName());
                    }
                }
                return Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            } finally { Files.deleteIfExists(tmp); }
        }
    }

    public List<String> arguments(int port) {
        if (port < 1024 || port > 65535) throw new IllegalArgumentException("Invalid port");
        return List.of("-jar", game.server().toString(),"--assets",game.assets().toString(),
                "--bind","127.0.0.1:"+port,"--auth-mode","offline","--disable-sentry");
    }
}
