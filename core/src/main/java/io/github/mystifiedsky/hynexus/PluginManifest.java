package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;

public record PluginManifest(String group,String name,String main,String version) {
    public static PluginManifest parse(String text) throws IOException {
        try {
            var doc=AssetDocument.read(text,false);
            if (doc.parts().size()!=doc.count()) throw new IOException("Manifest too large");
            var fields=new HashMap<String,String>();
            for (var part:doc.parts()) if (part.depth()==1 && Set.of("Group","Name","Main","Version").contains(part.label())) {
                String raw=doc.value(part);
                if (!part.scalar() || !raw.matches("\"[^\"\\\\]{1,255}\"") || raw.substring(1,raw.length()-1).isBlank() ||
                        fields.put(part.label(),raw.substring(1,raw.length()-1))!=null)
                    throw new IOException("Invalid or duplicate manifest field "+part.label());
            }
            for (String field:List.of("Group","Name","Version"))
                if (!fields.containsKey(field)) throw new IOException("Missing manifest field "+field);
            return new PluginManifest(fields.get("Group"),fields.get("Name"),fields.get("Main"),fields.get("Version"));
        } catch (IllegalArgumentException e) { throw new IOException("Invalid manifest JSON",e); }
    }
    public static PluginManifest fromJar(Path path,boolean requireClass) throws IOException {
        try (var jar=new JarFile(path.toFile())) {
            var entry=jar.getJarEntry("manifest.json");
            if (entry==null) {
                if (requireClass) throw new IOException("Missing manifest.json");
                return null;
            }
            try (var stream=jar.getInputStream(entry)) {
                byte[] bytes=stream.readNBytes(1024*1024+1);
                if (bytes.length>1024*1024) throw new IOException("Manifest too large");
                var manifest=parse(new String(bytes,StandardCharsets.UTF_8));
                if (requireClass) {
                    if (manifest.main==null || !manifest.main.matches("[\\w$]+(?:\\.[\\w$]+)*"))
                        throw new IOException("Missing or invalid plugin main class");
                    var main=jar.getJarEntry(manifest.main.replace('.','/')+".class");
                    if (main==null) throw new IOException("Main class missing from jar");
                    try (var in=new DataInputStream(jar.getInputStream(main))) {
                        if (in.readInt()!=0xcafebabe) throw new IOException("Invalid main class");
                    }
                }
                return manifest;
            }
        }
    }
    public String id() {return group+":"+name;}
}
