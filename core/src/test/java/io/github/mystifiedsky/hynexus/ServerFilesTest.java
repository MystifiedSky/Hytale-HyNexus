package io.github.mystifiedsky.hynexus;

import java.io.IOException;
import java.nio.file.*;
import java.util.jar.*;
import java.util.zip.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ServerFilesTest {
    @Rule public final TemporaryFolder temp=new TemporaryFolder();
    private void fixture(Installation game,String version) throws IOException {
        Files.createDirectories(game.server().getParent());
        Manifest manifest=new Manifest();
        manifest.getMainAttributes().putValue("Manifest-Version","1.0");
        manifest.getMainAttributes().putValue("Implementation-Version",version);
        try (var out=new JarOutputStream(Files.newOutputStream(game.server()),manifest)) {
            out.putNextEntry(new JarEntry("com/hypixel/hytale/Main.class"));
            out.write(1);
        }
        try (var out=new ZipOutputStream(Files.newOutputStream(game.assets()))) {
            out.putNextEntry(new ZipEntry("example.json"));
            out.write("{}".getBytes());
        }
    }
    @Test public void protectsWorldAndPreviousRelease() throws Exception {
        var game=new Installation(temp.newFolder("game").toPath());
        fixture(game,"0.1.0");
        var model=new Workspace(temp.newFolder("project").toPath(),"sable",game);
        var files=new ServerFiles(model);
        assertEquals("0.1.0",files.install());
        Installation old=files.selected();
        assertNotEquals(old.home(),game.home());
        var world=Files.createDirectories(model.directory().resolve("universe")).resolve("world.json");
        Files.writeString(world,"keep");
        Files.writeString(model.directory().resolve("auth.key"),"test");
        try (var backup=new ZipFile(files.backup().toFile())) {
            assertNull(backup.getEntry("auth.key"));
            assertNotNull(backup.getEntry("universe/world.json"));
            assertTrue(backup.stream().noneMatch(e->e.getName().contains("Assets.zip")));
        }
        Files.writeString(game.assets(),"damaged");
        assertThrows(IOException.class,files::install);
        assertEquals(old,files.selected());
        fixture(game,"0.2.0");
        assertEquals("0.2.0",files.install());
        assertEquals("0.1.0",ServerFiles.version(old));
        assertEquals("0.2.0",ServerFiles.version(files.selected()));
        assertEquals("keep",Files.readString(world));
        Files.writeString(model.directory().resolve(".hynexus-version"),"../other");
        assertThrows(IOException.class,files::selected);
    }
}
