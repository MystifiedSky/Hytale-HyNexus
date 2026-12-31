package io.github.mystifiedsky.hynexus;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class JdkFinderTest {
    @Rule public TemporaryFolder temp=new TemporaryFolder();

    private Path fixture(String version,boolean compiler) throws IOException {
        Path home=temp.newFolder().toPath().toRealPath();
        Path bin=Files.createDirectory(home.resolve("bin"));
        String suffix=java.io.File.separatorChar=='\\'?".exe":"";
        Files.createFile(bin.resolve("java"+suffix)).toFile().setExecutable(true);
        if (compiler) Files.createFile(bin.resolve("javac"+suffix));
        Files.writeString(home.resolve("release"),"JAVA_VERSION=\""+version+"\"\n");
        return home;
    }

    @Test public void manualOverridesAndProjectDefaults() throws IOException {
        var home=fixture("25.0.2",true);
        var manual=fixture("26",true);
        var project=JdkFinder.resolve("",home.toString(),List.of());
        assertEquals("Project SDK",project.source());
        assertEquals(home,project.home());
        assertEquals("25.0.2",project.version());
        var chosen=JdkFinder.resolve(manual.toString(),home.toString(),List.of());
        assertEquals("Manual",chosen.source());
        assertEquals(manual,chosen.home());
        assertEquals(chosen,JdkFinder.resolve(chosen.executable().toString(),home.toString(),List.of()));
    }

    @Test public void rejectsOldIncompleteAndInvalidManualJdks() throws IOException {
        var valid=fixture("25",true);
        for (var path:List.of(fixture("24",true),fixture("25",false),fixture("invalid",true),Path.of("relative"))) {
            assertNull(JdkFinder.resolve(path.toString(),valid.toString(),List.of()));
        }
    }

    @Test public void fallsBackWhenNoProjectSdkIsConfigured() {
        var match=JdkFinder.resolve("",null,List.of(System.getProperty("java.home")));
        assertNotNull(match);
        assertTrue(Runtime.Version.parse(match.version()).feature()>=25);
    }
}
