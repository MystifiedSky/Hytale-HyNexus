package io.github.mystifiedsky.hynexus;

import java.nio.file.*;
import java.io.*;

public final class Scaffold {
    public static void main(String[] args) throws IOException {
        if (args.length < 2 || args.length > 3 || args.length == 3 && !args[2].equals("--kotlin")) throw new IllegalArgumentException("Usage: core <new directory> <PluginName> [--kotlin]");
        create(Path.of(args[0]), args[1],args.length==3);
    }
    public static void create(Path root, String name) throws IOException {
        create(root,name,false);
    }
    public static void create(Path root, String name, boolean kotlin) throws IOException {
        if (!name.matches("[A-Z][A-Za-z0-9]{1,48}")) throw new IllegalArgumentException("Use a capitalized Java class name");
        Files.createDirectory(root);
        Files.writeString(Files.createDirectory(root.resolve(".run")).resolve("Hytale.run.xml"),"""
                <component name="ProjectRunConfigurationManager">
                  <configuration default="false" name="Hytale" type="HyNexusServer" factoryName="HyNexusServer" instance="local" port="5520">
                    <method v="2"><option name="Make" enabled="false"/></method>
                  </configuration>
                </component>
                """);
        Files.writeString(root.resolve(".gitignore"),".gradle/\nbuild/\n.hynexus/\n.idea/\n");
        Files.writeString(root.resolve("settings.gradle"),"""
                pluginManagement { includeBuild(providers.environmentVariable("HYNEXUS_SOURCE").get()) }
                rootProject.name = '%s'
                """.formatted(name));
        Files.writeString(root.resolve("build.gradle"),"""
                plugins {
                    id 'io.github.mystifiedsky.hynexus'
                    %s
                }
                repositories { mavenCentral() }
                group = 'dev.example'
                version = '1.0.0'
                java.toolchain.languageVersion = JavaLanguageVersion.of(25)
                """.formatted(kotlin ? "id 'org.jetbrains.kotlin.jvm' version '2.3.20'" : ""));
        if (kotlin) {
            Files.writeString(root.resolve("build.gradle"),"""
                    jar {
                        from({
                            configurations.runtimeClasspath.findAll { it.name.startsWith("kotlin-stdlib-") }
                                .collect { zipTree(it) }
                        }) {
                            exclude 'META-INF/MANIFEST.MF', 'META-INF/versions/**/module-info.class'
                        }
                    }
                    """,StandardOpenOption.APPEND);
            Path src = Files.createDirectories(root.resolve("src/main/kotlin/dev/example"));
            Files.writeString(src.resolve(name+".kt"),"""
                    package dev.example

                    import com.hypixel.hytale.server.core.plugin.JavaPlugin
                    import com.hypixel.hytale.server.core.plugin.JavaPluginInit

                    class %1$s(init: JavaPluginInit) : JavaPlugin(init) {
                        override fun setup() {
                            getLogger().atInfo().log("%1$s initialized")
                        }
                    }
                    """.formatted(name));
        } else {
            Path src = Files.createDirectories(root.resolve("src/main/java/dev/example"));
            Files.writeString(src.resolve(name+".java"),"""
                    package dev.example;

                    import com.hypixel.hytale.server.core.plugin.JavaPlugin;
                    import com.hypixel.hytale.server.core.plugin.JavaPluginInit;

                    public final class %1$s extends JavaPlugin {
                        public %1$s(JavaPluginInit init) { super(init); }
                        @Override protected void setup() {
                            getLogger().atInfo().log("%1$s initialized");
                        }
                    }
                    """.formatted(name));
        }
        Path resources = Files.createDirectories(root.resolve("src/main/resources"));
        Files.writeString(resources.resolve("manifest.json"),"""
                {
                  "Group": "dev.example",
                  "Name": "%1$s",
                  "Main": "dev.example.%1$s",
                  "Version": "1.0.0",
                  "ServerVersion": "*"
                }
                """.formatted(name));
    }
}
