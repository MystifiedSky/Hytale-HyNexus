package io.github.mystifiedsky.hynexus;

import org.gradle.api.*;
import org.gradle.api.tasks.Exec;
import org.gradle.jvm.tasks.Jar;
import java.io.*;

public final class HyNexusPlugin implements Plugin<Project> {
    public void apply(Project project) {
        project.getPluginManager().apply("java");
        var game = Installation.discover();
        var model = new Workspace(project.getProjectDir().toPath(),
                project.getProviders().gradleProperty("instance").getOrElse("local"), game);
        project.getDependencies().add("compileOnly", project.files(game.server().toFile()));
        var jar = project.getTasks().named("jar", Jar.class).flatMap(Jar::getArchiveFile);
        var deploy = project.getTasks().register("deployHytale", task -> {
            task.setGroup("HyNexus");
            task.dependsOn("build");
            task.getInputs().file(jar);
            task.doLast(t -> {
                try { t.getLogger().lifecycle("Deployed {}",model.deploy(jar.get().getAsFile().toPath())); }
                catch (IOException e) { throw new java.io.UncheckedIOException(e); }
            });
        });
        project.getTasks().register("runHytale", Exec.class, task -> {
            task.setGroup("HyNexus");
            task.dependsOn(deploy);
            task.workingDir(model.directory().toFile());
            task.executable(new File(System.getProperty("java.home"), "bin/java"));
            task.args(model.arguments(Integer.parseInt(project.getProviders().gradleProperty("port").getOrElse("5520"))));
            task.setStandardInput(System.in);
        });
    }
}

