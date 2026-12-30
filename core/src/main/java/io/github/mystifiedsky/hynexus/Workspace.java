package io.github.mystifiedsky.hynexus;

import java.nio.file.*;
import java.io.*;
import java.util.*;
import java.util.jar.JarFile;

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
        try (JarFile archive = new JarFile(jar.toFile())) {
            if (archive.getEntry("manifest.json") == null) throw new IOException("Missing manifest.json");
        }
        Path mods = prepare();
        Path tmp = Files.createTempFile(mods,"stage-",".tmp");
        try {
            Files.copy(jar,tmp,StandardCopyOption.REPLACE_EXISTING);
            return Files.move(tmp,mods.resolve("development.jar"),StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } finally { Files.deleteIfExists(tmp); }
    }

    public List<String> arguments(int port) {
        if (port < 1024 || port > 65535) throw new IllegalArgumentException("Invalid port");
        return List.of("-jar", game.server().toString(),"--assets",game.assets().toString(),
                "--bind","127.0.0.1:"+port,"--auth-mode","offline","--disable-sentry");
    }
}
