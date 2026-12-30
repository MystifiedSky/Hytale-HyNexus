package io.github.mystifiedsky.hynexus;

import java.nio.file.*;
import java.util.*;
import java.io.*;
import java.util.zip.*;

public record Installation(Path home) {
    public Path server() { return home.resolve("Server/HytaleServer.jar"); }
    public Path assets() { return home.resolve("Assets.zip"); }

    public static Installation discover() {
        Path user = Path.of(System.getProperty("user.home"));
        String override = System.getenv("HYTALE_HOME");
        List<Path> candidates = new ArrayList<>();
        if (override != null && !override.isBlank()) candidates.add(Path.of(override));
        else for (Path base : List.of(
                Path.of(System.getenv().getOrDefault("APPDATA", user.resolve("AppData/Roaming").toString())),
                user.resolve("Library/Application Support"), user.resolve(".local/share"),
                user.resolve(".var/app/com.hypixel.HytaleLauncher/data"))) {
            candidates.add(base.resolve("Hytale/install/release/package/game/latest"));
        }
        return candidates.stream().map(p -> new Installation(p.toAbsolutePath().normalize()))
                .filter(i -> Files.isRegularFile(i.server()) && Files.isRegularFile(i.assets()))
                .findFirst().orElseThrow(() -> new IllegalStateException(
                        "Set HYTALE_HOME to the directory containing Server/HytaleServer.jar and Assets.zip"));
    }

    public List<String> search(boolean api, String query) throws IOException {
        String needle = query.toLowerCase(Locale.ROOT);
        try (ZipFile archive = new ZipFile((api ? server() : assets()).toFile())) {
            return archive.stream().filter(e -> !e.isDirectory()).map(ZipEntry::getName)
                    .filter(n -> !api || (n.startsWith("com/hypixel/hytale/") && n.endsWith(".class")))
                    .filter(n -> n.toLowerCase(Locale.ROOT).contains(needle))
                    .limit(100).toList();
        }
    }
}
