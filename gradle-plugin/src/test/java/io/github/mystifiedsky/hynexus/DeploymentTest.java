package io.github.mystifiedsky.hynexus;

import org.gradle.testkit.runner.GradleRunner;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import java.util.*;
import java.nio.file.*;
import java.util.jar.*;
import static org.junit.Assert.*;

public class DeploymentTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test public void deploysOnlyAfterSuccessfulBuild() throws Exception {
        var dir = folder.newFolder("project").toPath();
        var home = folder.newFolder("fixture").toPath();
        Files.createDirectory(home.resolve("Server"));
        for (String name : List.of("Server/HytaleServer.jar","Assets.zip"))
            try (var ignored = new JarOutputStream(Files.newOutputStream(home.resolve(name)))) {}
        Files.writeString(dir.resolve("settings.gradle"),"rootProject.name='fixture'");
        Files.writeString(dir.resolve("build.gradle"),"plugins { id 'io.github.mystifiedsky.hynexus' }");
        Files.createDirectories(dir.resolve("src/main/resources"));
        Files.writeString(dir.resolve("src/main/resources/manifest.json"),"""
                {"Group":"example","Name":"Demo","Version":"1.0.0","Main":"Demo"}
                """);
        Files.createDirectories(dir.resolve("src/main/java"));
        Files.writeString(dir.resolve("src/main/java/Demo.java"),"public class Demo {}");
        var env = new HashMap<>(System.getenv());
        env.put("HYTALE_HOME",home.toString());
        var runner = GradleRunner.create().withPluginClasspath().withEnvironment(env)
                .withProjectDir(dir.toFile()).withArguments("deployHytale","-Pinstance=demo","--offline");
        runner.build();
        runner.withArguments("prepareHytaleBootstrap","-Pinstance=demo","--offline").build();
        try (var dirs = Files.list(dir.resolve(".hynexus/servers/demo"))) {
            var stage = dirs.filter(d -> d.getFileName().toString().startsWith("bootstrap-")).findFirst().orElseThrow();
            assertEquals(-1, Files.mismatch(home.resolve("Server/HytaleServer.jar"),stage.resolve("HytaleServer.jar")));
            assertFalse(Files.exists(stage.resolve("Assets.zip")));
        }
        runner.withArguments("deployHytale","-Pinstance=demo","--offline");
        var target = dir.resolve(".hynexus/servers/demo/mods/development.jar");
        byte[] deployed = Files.readAllBytes(target);
        try (var lease=new InstanceLock(target.getParent().getParent())) {
            assertTrue(runner.buildAndFail().getOutput().contains("Instance is busy"));
        }
        var duplicate=Files.copy(target,target.resolveSibling("other.jar"));
        assertTrue(runner.buildAndFail().getOutput().contains("Duplicate plugin"));
        Files.delete(duplicate);
        var manifest=dir.resolve("src/main/resources/manifest.json");
        String original=Files.readString(manifest);
        Files.writeString(manifest,"{}");
        assertTrue(runner.buildAndFail().getOutput().contains("Missing manifest field"));
        Files.writeString(manifest,original);
        assertArrayEquals(deployed,Files.readAllBytes(target));
        Files.createDirectories(dir.resolve("src/main/java"));
        Files.writeString(dir.resolve("src/main/java/Broken.java"),"invalid source");
        var result = runner.buildAndFail();
        assertNull(result.task(":deployHytale"));
        assertArrayEquals(deployed,Files.readAllBytes(target));
    }

    @Test public void generatesManifestAndRegistersRuns() throws Exception {
        var dir=folder.newFolder("model").toPath();
        var game=folder.newFolder("installation").toPath();
        Files.createDirectory(game.resolve("Server"));
        for (String name:List.of("Server/HytaleServer.jar","Assets.zip"))
            try (var ignored=new JarOutputStream(Files.newOutputStream(game.resolve(name)))) {}
        Files.writeString(dir.resolve("settings.gradle"),"rootProject.name='Sample'");
        Files.writeString(dir.resolve("build.gradle"),"""
                plugins { id 'io.github.mystifiedsky.hynexus' }
                group = 'demo'
                version = '2.0.0'
                hytale {
                    manifest {
                        main('Sample')
                        author { name('Test') }
                        dependency('Demo','API','*')
                    }
                    runs { create('alternate') { port=29560 } }
                }
                """);
        var env=new HashMap<>(System.getenv());
        env.put("HYTALE_HOME",game.toString());
        var runner=GradleRunner.create().withPluginClasspath().withEnvironment(env).withProjectDir(dir.toFile());
        assertTrue(runner.withArguments("--offline","tasks","processResources").build().getOutput().contains("runAlternate"));
        var manifest=Files.readString(dir.resolve("build/resources/main/manifest.json"));
        assertEquals("demo:Sample",PluginManifest.parse(manifest).id());
        assertTrue(manifest.contains("Demo:API"));
        assertTrue(manifest.contains("Test"));
    }

    @Test public void rejectsTraversalAndExistingProjects() throws Exception {
        var dir = folder.newFolder().toPath();
        assertThrows(IllegalArgumentException.class,() -> new Workspace(dir,"../world",new Installation(dir)));
        assertThrows(FileAlreadyExistsException.class,() -> Scaffold.create(dir,"Orbit"));
        assertThrows(IllegalArgumentException.class,() -> Scaffold.create(dir,"../Other"));
        assertThrows(java.io.IOException.class,() -> new Workspace(dir,"local",new Installation(dir)).prepare());
    }
}
