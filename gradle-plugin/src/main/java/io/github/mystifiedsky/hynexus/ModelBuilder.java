package io.github.mystifiedsky.hynexus;

import java.io.*;
import java.util.*;
import org.gradle.api.Project;
import org.gradle.jvm.tasks.Jar;
import org.gradle.tooling.provider.model.ToolingModelBuilder;

final class ModelBuilder implements ToolingModelBuilder {
    private final Workspace model;
    private final HytaleExtension settings;
    ModelBuilder(Workspace model,HytaleExtension settings) {this.model=model;this.settings=settings;}
    @Override public boolean canBuild(String name) {return DevelopmentModel.class.getName().equals(name);}
    @Override public Object buildAll(String name,Project project) {
        return new Data(project.getPath(),model.instance(),model.game().server().toFile(),model.game().assets().toFile(),
                project.getTasks().named("jar",Jar.class).get().getArchiveFile().get().getAsFile(),
                model.directory().toFile(),new ArrayList<>(settings.getRuns().getNames()));
    }
    public record Data(String project,String instance,File server,File assets,File output,File dir,
                       List<String> runs) implements DevelopmentModel, Serializable {
        public int getSchema() {return 1;}
        public String getProjectPath() {return project;}
        public String getInstance() {return instance;}
        public File getServerJar() {return server;}
        public File getAssets() {return assets;}
        public File getOutputJar() {return output;}
        public File getDirectory() {return dir;}
        public List<String> getRunNames() {return runs;}
    }
}
