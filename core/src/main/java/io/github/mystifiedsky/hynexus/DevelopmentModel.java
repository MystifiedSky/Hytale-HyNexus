package io.github.mystifiedsky.hynexus;

import java.io.File;
import java.util.List;

/** Gradle Tooling API contract. Only non-sensitive build metadata crosses the boundary. */
public interface DevelopmentModel {
    int getSchema();
    String getProjectPath();
    String getInstance();
    File getServerJar();
    File getAssets();
    File getOutputJar();
    File getDirectory();
    List<String> getRunNames();
}
