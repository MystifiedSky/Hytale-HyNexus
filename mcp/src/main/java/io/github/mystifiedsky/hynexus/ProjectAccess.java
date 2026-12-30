package io.github.mystifiedsky.hynexus;

import com.google.gson.JsonObject;
import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Explicit per-process grants. Tool clients cannot select a different root, command or task. */
final class ProjectAccess {
    private static final Map<String,String> READ=Map.ofEntries(
        Map.entry("get_project_info","Read build type, project name and available source languages under the configured project."),
        Map.entry("get_plugin_manifest","Read the plugin ID, main class and version from the fixed project manifest."),
        Map.entry("validate_manifest","Check manifest identity and existence of Java or Kotlin entry source."),
        Map.entry("find_plugin_main_class","Locate the declared plugin class under standard main source folders."),
        Map.entry("list_project_assets","List up to 200 project-relative asset paths in main resources."),
        Map.entry("list_run_configurations","List project .run configuration filenames."),
        Map.entry("list_server_instances","List named local development instance directories."),
        Map.entry("identify_build_artifact","List plugin JAR names under build/libs with a valid plugin manifest."),
        Map.entry("get_build_status","Read the status of the last HyNexus MCP invocation in this process."));
    private final Path root;
    private final Map<String,String> tools=new TreeMap<>(READ);
    private String grant,last="idle";

    ProjectAccess(String[] args) throws IOException {
        if ((args.length!=2 && args.length!=3) || !args[0].equals("--project"))
            throw new IllegalArgumentException("Usage: --project <trusted directory> [--allow-build-once | --allow-deploy-once]");
        root=Path.of(args[1]).toRealPath();
        if (!Files.isDirectory(root) || root.getParent()==null ||
                !regular("settings.gradle") && !regular("settings.gradle.kts"))
            throw new IOException("Select a Gradle project root");
        if (args.length==3) {
            grant=switch (args[2]) {
                case "--allow-build-once" -> "build_project";
                case "--allow-deploy-once" -> "deploy_plugin";
                default -> throw new IllegalArgumentException("Unknown permission");
            };
            tools.put(grant,"Use the single startup grant to run the trusted project's Gradle wrapper offline for "+
                    (grant.equals("build_project")?"build.":"deployHytale to the local instance.")+
                    " Executes project code. No parameters. Logs stay private.");
        }
    }

    private Path safe(String relative) throws IOException {
        Path path=root;
        if (!root.equals(root.toRealPath())) throw new IOException();
        for (Path component:Path.of(relative)) {
            if (component.toString().equals("..")) throw new IOException();
            path=path.resolve(component);
            if (!path.startsWith(root) || Files.isSymbolicLink(path) ||
                    Files.exists(path,LinkOption.NOFOLLOW_LINKS) && !path.equals(path.toRealPath()))
                throw new IOException("Unsafe path");
        }
        return path;
    }
    private boolean regular(String name) throws IOException {
        return Files.isRegularFile(safe(name),LinkOption.NOFOLLOW_LINKS);
    }
    private PluginManifest manifest() throws IOException {
        var path=safe("src/main/resources/manifest.json");
        if (!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS) || Files.size(path)>1024*1024) throw new IOException();
        var data=PluginManifest.parse(Files.readString(path));
        if (!data.id().matches("[A-Za-z0-9_ .-]{1,100}:[A-Za-z0-9_ .-]{1,100}") ||
                !data.version().matches("[A-Za-z0-9_+.-]{1,80}") || data.main()==null ||
                !data.main().matches("[A-Za-z_$][\\w$]*(?:\\.[A-Za-z_$][\\w$]*)*")) throw new IOException("Invalid project manifest");
        return data;
    }
    private String mainSource(PluginManifest manifest) throws IOException {
        String stem=manifest.main().replace('.','/');
        for (String path:List.of("src/main/java/"+stem+".java","src/main/kotlin/"+stem+".kt"))
            if (regular(path)) return path;
        return "";
    }
    private List<String> list(String dir,String pattern,int depth,boolean folders,boolean jars) throws IOException {
        Path base=safe(dir);
        if (!Files.isDirectory(base)) return List.of();
        var result=new ArrayList<String>();
        try (var paths=Files.walk(base,depth)) {
            var it=paths.limit(20000).iterator();
            while (it.hasNext() && result.size()<200) {
                var file=it.next();
                if (file.equals(base) || Files.isSymbolicLink(file) || !file.equals(file.toRealPath())) continue;
                var name=file.getFileName().toString();
                if (!name.matches(pattern) || folders!=Files.isDirectory(file,LinkOption.NOFOLLOW_LINKS)) continue;
                if (!folders && !Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)) continue;
                if (jars) {
                    try {PluginManifest.fromJar(file,true);}
                    catch (IOException ignored) {continue;}
                }
                String rel=root.relativize(file).toString().replace('\\','/');
                if (Catalog.allowed(rel)) result.add(rel);
            }
        }
        Collections.sort(result);
        return result;
    }
    boolean has(String name) {return tools.containsKey(name);}
    void describe(List<Object> list) {
        tools.forEach((name,description) -> {
            boolean write=name.equals("build_project") || name.equals("deploy_plugin");
            list.add(Map.of("name",name,"description",description,
                    "annotations",Map.of("readOnlyHint",!write,"destructiveHint",write,"openWorldHint",write),
                    "inputSchema",Map.of("type","object","additionalProperties",false,"properties",Map.of()),
                    "outputSchema",Map.of("type","object","additionalProperties",true)));
        });
    }
    Map<String,?> call(String name,JsonObject args) throws IOException {
        if (args!=null && !args.isEmpty()) throw new IllegalArgumentException();
        return switch (name) {
            case "get_project_info" -> Map.of("project",root.getFileName().toString(),
                    "build",regular("build.gradle.kts")?"Gradle Kotlin DSL":regular("build.gradle")?"Gradle Groovy DSL":"Gradle",
                    "java",Files.isDirectory(safe("src/main/java")),"kotlin",Files.isDirectory(safe("src/main/kotlin")));
            case "get_plugin_manifest" -> {
                var info=manifest();
                yield Map.of("id",info.id(),"version",info.version(),"main",info.main());
            }
            case "validate_manifest" -> {
                try {
                    String path=mainSource(manifest());
                    yield Map.of("valid",!path.isEmpty(),"diagnostic",path.isEmpty()?"Entry source not found":"Identity and entry source present");
                } catch (IOException e) {yield Map.of("valid",false,"diagnostic","Missing or invalid plugin manifest");}
            }
            case "find_plugin_main_class" -> Map.of("path",mainSource(manifest()));
            case "list_project_assets" -> Map.of("paths",list("src/main/resources","(?i).+\\.(ui|json|png|ogg|lang|blockymodel|blockyanim)",16,false,false));
            case "list_run_configurations" -> Map.of("paths",list(".run",".+\\.run\\.xml",1,false,false));
            case "list_server_instances" -> Map.of("paths",list(".hynexus/servers","[a-zA-Z][a-zA-Z0-9_-]{0,39}",1,true,false));
            case "identify_build_artifact" -> Map.of("paths",list("build/libs",".+\\.jar",1,false,true));
            case "get_build_status" -> Map.of("status",last);
            case "build_project","deploy_plugin" -> execute(name);
            default -> throw new IllegalArgumentException();
        };
    }

    private void audit(String action,String status) throws IOException {
        Path dir=safe(".hynexus");
        Files.createDirectories(dir);
        Files.writeString(safe(".hynexus/mcp-audit.log"),Instant.now()+" "+action+" "+status+"\n",
                StandardOpenOption.CREATE,StandardOpenOption.APPEND,LinkOption.NOFOLLOW_LINKS);
    }
    private Map<String,?> execute(String name) throws IOException {
        if (!name.equals(grant)) throw new IllegalArgumentException("Grant exhausted");
        grant=null;
        String task=name.equals("build_project")?"build":"deployHytale";
        boolean windows=System.getProperty("os.name").startsWith("Windows");
        if (!regular(windows?"gradlew.bat":"gradlew") || !regular("gradle/wrapper/gradle-wrapper.jar")) throw new IOException();
        List<String> cmd=new ArrayList<>();
        if (windows) {
            String system=Objects.requireNonNull(System.getenv("SystemRoot"));
            cmd.addAll(List.of(Path.of(system,"System32","cmd.exe").toString(),"/d","/c",".\\gradlew.bat"));
        } else cmd.add("./gradlew");
        cmd.addAll(List.of("--offline","--no-daemon","--console=plain",task));
        if (task.equals("deployHytale")) cmd.add("-Pinstance=local");
        audit(name,"started");
        last="failed";
        try {
            var builder=new ProcessBuilder(cmd).directory(root.toFile())
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD);
            var process=builder.start();
            process.getOutputStream().close();
            try {
                if (process.waitFor(180,TimeUnit.SECONDS)) last=process.exitValue()==0?"succeeded":"failed";
                else last="timeout";
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                last="interrupted";
            } finally {
                if (process.isAlive()) {
                    process.descendants().forEach(ProcessHandle::destroy);
                    process.destroy();
                }
            }
        } finally {audit(name,last);}
        return Map.of("task",task,"status",last);
    }
}
