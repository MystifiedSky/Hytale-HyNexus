package io.github.mystifiedsky.hynexus;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Detect a full JDK without launching any candidate executables. */
public record JdkFinder(Path executable, String version, String source) {
    private static final boolean WINDOWS=java.io.File.separatorChar=='\\';
    private static final String JAVA=WINDOWS?"java.exe":"java";

    public Path home() { return executable.getParent().getParent(); }

    public static JdkFinder inspect(Path path,String source) {
        if (path==null || !path.isAbsolute()) return null;
        try {
            Path java=path.normalize();
            if (Files.isDirectory(java)) java=java.resolve("bin").resolve(JAVA);
            if (!java.getFileName().toString().equalsIgnoreCase(JAVA)) return null;
            java=java.toRealPath();
            Path bin=java.getParent();
            if (bin==null || bin.getParent()==null || !bin.endsWith("bin") ||
                    !Files.isRegularFile(java) || !Files.isExecutable(java) ||
                    !Files.isRegularFile(bin.resolve(WINDOWS?"javac.exe":"javac"))) return null;
            var props=new Properties();
            try (var in=Files.newInputStream(bin.getParent().resolve("release"))) { props.load(in); }
            String version=props.getProperty("JAVA_VERSION","").replace("\"","");
            if (Runtime.Version.parse(version).feature()<25) return null;
            return new JdkFinder(java,version,source);
        } catch (IOException | IllegalArgumentException | SecurityException ignored) { return null; }
    }

    public static JdkFinder resolve(String manual,String project,List<String> registered) {
        if (!manual.isBlank()) return check(manual,"Manual");
        var match=check(project,"Project SDK");
        if (match!=null) return match;
        match=check(System.getenv("JAVA_HOME"),"JAVA_HOME");
        if (match!=null) return match;
        for (String home:registered) {
            match=check(home,"IntelliJ SDK");
            if (match!=null) return match;
        }
        for (String dir:System.getenv().getOrDefault("PATH","").split(java.io.File.pathSeparator)) {
            if (dir.isBlank()) continue;
            match=check(dir+java.io.File.separator+JAVA,"PATH");
            if (match!=null) return match;
        }
        var roots=new ArrayList<Path>();
        roots.add(Path.of(System.getProperty("user.home"),".jdks"));
        if (WINDOWS) {
            var base=Path.of(System.getenv().getOrDefault("ProgramFiles","C:\\Program Files"));
            for (String name:List.of("Java","Eclipse Adoptium","Microsoft","Amazon Corretto","Zulu"))
                roots.add(base.resolve(name));
        } else {
            roots.add(Path.of("/usr/lib/jvm"));
            roots.add(Path.of("/Library/Java/JavaVirtualMachines"));
            roots.add(Path.of(System.getProperty("user.home"),"Library/Java/JavaVirtualMachines"));
        }
        for (Path root:roots) {
            try (var children=Files.list(root)) {
                for (var child:children.sorted(Comparator.reverseOrder()).toList()) {
                    match=inspect(child.toString().endsWith(".jdk")?child.resolve("Contents/Home"):child,"Installed JDK");
                    if (match!=null) return match;
                }
            } catch (IOException | java.io.UncheckedIOException | SecurityException ignored) { }
        }
        return null;
    }

    private static JdkFinder check(String path,String source) {
        if (path==null || path.isBlank()) return null;
        try { return inspect(Path.of(path.strip()),source); }
        catch (InvalidPathException ignored) { return null; }
    }
}
