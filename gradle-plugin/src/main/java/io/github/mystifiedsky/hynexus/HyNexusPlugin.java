package io.github.mystifiedsky.hynexus;

import org.gradle.api.*;
import org.gradle.api.tasks.Exec;
import org.gradle.jvm.tasks.Jar;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.jar.JarFile;

public final class HyNexusPlugin implements Plugin<Project> {
    public void apply(Project project) {
        project.getPluginManager().apply("java");
        var source = new Workspace(project.getProjectDir().toPath(),
                project.getProviders().gradleProperty("instance").getOrElse("local"), Installation.discover());
        var releases = new ServerFiles(source);
        Installation game;
        try {game=releases.selected();} catch (IOException e) {throw new UncheckedIOException(e);}
        var model = new Workspace(source.root(),source.instance(),game);
        for (var taskName : java.util.List.of("planHytaleUpdate","installHytaleServer","backupHytaleServer")) {
            project.getTasks().register(taskName,task -> {
                task.setGroup("HyNexus");
                task.doLast(t -> {
                    try {
                        String message=switch(taskName) {
                            case "planHytaleUpdate" -> releases.plan();
                            case "installHytaleServer" -> "Installed private release "+releases.install()+". Restart Gradle sync before launch.";
                            default -> "Private backup "+releases.backup().getFileName();
                        };
                        t.getLogger().lifecycle(message);
                    } catch (IOException e) {throw new UncheckedIOException(e);}
                });
            });
        }
        project.getDependencies().add("compileOnly", project.files(game.server().toFile()));
        var jar = project.getTasks().named("jar", Jar.class).flatMap(Jar::getArchiveFile);
        project.getTasks().register("hytaleInfo", task -> {
            task.setGroup("HyNexus");
            task.setDescription("Show server version, asset archive size and selected instance");
            task.doLast(t -> {
                try (var archive = new JarFile(game.server().toFile())) {
                    var attrs = archive.getManifest().getMainAttributes();
                    t.getLogger().lifecycle("Hytale {} ({}) | {} asset bytes | instance {}",
                            attrs.getValue("Implementation-Version"), attrs.getValue("Implementation-Patchline"),
                            Files.size(game.assets()), model.instance());
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        });
        project.getTasks().register("prepareHytaleBootstrap", task -> {
            task.setGroup("HyNexus");
            task.setDescription("Stage the official installer in a new private directory without touching live worlds");
            task.doLast(t -> {
                try {
                    var root = model.prepare().getParent();
                    var stage = Files.createTempDirectory(root,"bootstrap-");
                    Files.copy(game.server(),stage.resolve("HytaleServer.jar"));
                    t.getLogger().lifecycle("From a private terminal in {} run java -jar HytaleServer.jar --bootstrap",stage);
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        });
        project.getTasks().register("stageHytaleReload", task -> {
            task.setGroup("HyNexus");
            task.setDescription("Build and stage a candidate for method-body reload");
            task.dependsOn("build");
            task.getInputs().file(jar);
            task.doLast(t -> {
                try {
                    var folder = model.prepare().getParent();
                    var temp = Files.createTempFile(folder,"reload-",".tmp");
                    try {
                        Files.copy(jar.get().getAsFile().toPath(),temp,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.move(temp,folder.resolve("reload.jar"),java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    } finally { Files.deleteIfExists(temp); }
                } catch (IOException e) { throw new UncheckedIOException(e); }
            });
        });
        var deploy = project.getTasks().register("deployHytale", task -> {
            task.setGroup("HyNexus");
            task.dependsOn("build");
            task.getInputs().file(jar);
            task.doLast(t -> {
                try { t.getLogger().lifecycle("Deployed {}",model.deploy(jar.get().getAsFile().toPath())); }
                catch (IOException e) { throw new UncheckedIOException(e); }
            });
        });
        project.getTasks().register("runHytale", Exec.class, task -> {
            task.setGroup("HyNexus");
            task.dependsOn(deploy);
            task.workingDir(model.directory().toFile());
            task.executable(new File(System.getProperty("java.home"), "bin/java"));
            var runtime=model.directory().resolve("runtime-agent.jar");
            task.doFirst(t -> {
                try (var stream=HyNexusPlugin.class.getResourceAsStream("/hynexus-agent.jar");
                     var ignored=new InstanceLock(model.prepare().getParent())) {
                    if (stream==null) throw new IOException("Missing runtime agent");
                    var tmp=Files.createTempFile(model.directory(),"runtime-",".tmp");
                    try {
                        Files.copy(stream,tmp,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                        Files.move(tmp,runtime,java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                                java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                    } finally {Files.deleteIfExists(tmp);}
                } catch (IOException ex) {throw new UncheckedIOException(ex);}
            });
            task.args("-javaagent:"+runtime+"=lock");
            task.args(model.arguments(Integer.parseInt(project.getProviders().gradleProperty("port").getOrElse("5520"))));
            task.setStandardInput(System.in);
        });
    }
}

