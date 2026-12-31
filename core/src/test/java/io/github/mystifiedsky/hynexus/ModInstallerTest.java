package io.github.mystifiedsky.hynexus;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import java.io.*;
import java.nio.file.*;
import java.util.jar.*;
import static org.junit.Assert.*;

public class ModInstallerTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();

    private Path mod(String filename,String name,String version) throws IOException {
        Path path=temp.newFile(filename).toPath();
        try (var out=new JarOutputStream(Files.newOutputStream(path))) {
            out.putNextEntry(new JarEntry("manifest.json"));
            out.write(("""
                    {"Group":"example","Name":"%s","Main":"demo.Main","Version":"%s"}
                    """).formatted(name,version).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.putNextEntry(new JarEntry("demo/Main.class"));
            new DataOutputStream(out).writeInt(0xcafebabe);
        }
        return path;
    }

    @Test public void upgradesOnlyMatchingIdAndKeepsOneInstalledCopy() throws Exception {
        var server=temp.newFolder("server").toPath().toRealPath();
        var old=mod("mod-dev-dev.jar","Demo","1");
        var update=mod("mod-2.jar","Demo","2");
        var other=mod("other.jar","Other","1");
        var installed=ModInstaller.install(server,old,"",true);
        var unrelated=ModInstaller.install(server,other,"",true);
        var deployed=ModInstaller.install(server,update,"example:Demo",true);
        assertEquals(installed.resolveSibling("mod-2.jar"),deployed);
        assertFalse(Files.exists(installed));
        assertEquals(-1,Files.mismatch(update,deployed));
        assertEquals(-1,Files.mismatch(other,unrelated));
        ModInstaller.install(server,update,"",true);
        try (var backups=Files.list(server.resolve(".hynexus-mod-backups"))) {
            var copies=backups.toList();
            assertEquals(1,copies.size());
            assertEquals(-1,Files.mismatch(old,copies.getFirst()));
        }
    }

    @Test public void repairsStaleFilenameEvenWhenBytesAreIdentical() throws Exception {
        var server=temp.newFolder("server").toPath().toRealPath();
        var update=mod("mod-1.6.2.jar","Demo","1.6.2");
        var mods=Files.createDirectory(server.resolve("mods"));
        var stale=Files.copy(update,mods.resolve("mod-1.6.1.jar"));
        var deployed=ModInstaller.install(server,update,"",true);
        assertEquals(mods.resolve(update.getFileName()),deployed);
        assertFalse(Files.exists(stale));
        assertEquals(-1,Files.mismatch(deployed,update));
        assertFalse(Files.exists(server.resolve(".hynexus-mod-backups")));
    }

    @Test public void refusesRenameOntoUnrelatedJar() throws Exception {
        var server=temp.newFolder("server").toPath().toRealPath();
        var old=mod("old.jar","Demo","1");
        var update=mod("new.jar","Demo","2");
        var other=mod("other.jar","Other","1");
        var installed=ModInstaller.install(server,old,"",false);
        var conflict=Files.copy(other,installed.resolveSibling("new.jar"));
        assertThrows(IOException.class,()->ModInstaller.install(server,update,"",true));
        assertEquals(-1,Files.mismatch(old,installed));
        assertEquals(-1,Files.mismatch(other,conflict));
    }

    @Test public void refusesDuplicateWrongIdentityAndBrokenBuild() throws Exception {
        var server=temp.newFolder("server").toPath().toRealPath();
        var old=mod("old.jar","Demo","1");
        var update=mod("new.jar","Demo","2");
        var installed=ModInstaller.install(server,old,"",false);
        assertThrows(IOException.class,()->ModInstaller.install(server,update,"example:Another",false));
        var broken=temp.newFile("broken.jar").toPath();
        assertThrows(IOException.class,()->ModInstaller.install(server,broken,"",false));
        Files.copy(old,installed.resolveSibling("duplicate.jar"));
        assertThrows(IOException.class,()->ModInstaller.install(server,update,"",false));
        assertEquals(-1,Files.mismatch(old,installed));
        assertFalse(Files.exists(installed.resolveSibling("new.jar")));
    }

    @Test public void refusesCollisionsBusyServersAndTraversal() throws Exception {
        var root=temp.getRoot().toPath().toRealPath();
        var server=temp.newFolder("server").toPath().toRealPath();
        assertEquals(server,ModInstaller.directory(root,"server"));
        assertThrows(IOException.class,()->ModInstaller.directory(root,".."));
        assertThrows(IOException.class,()->ModInstaller.directory(root,"."));
        var old=mod("old.jar","Demo","1");
        var update=mod("new.jar","Other","1");
        Files.createDirectory(server.resolve("mods"));
        var existing=Files.copy(old,server.resolve("mods/new.jar"));
        assertThrows(IOException.class,()->ModInstaller.install(server,update,"",false));
        try (var lease=new InstanceLock(server)) {
            assertThrows(IOException.class,()->ModInstaller.install(server,old,"",false));
        }
        assertEquals(-1,Files.mismatch(existing,old));
    }
}
