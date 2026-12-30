# Gradle plugin

Use the plugin ID io.github.mystifiedsky.hynexus. The implementation depends on the core jar. The supported local loading method is a composite build. For existing Groovy builds merge these lines into the corresponding blocks.

```groovy
// settings.gradle
pluginManagement { includeBuild(providers.environmentVariable("HYNEXUS_SOURCE").get()) }

// build.gradle
plugins { id 'io.github.mystifiedsky.hynexus' }
```

Run Gradle on JDK 25. The plugin applies java and adds the local server to compileOnly. Provide your own manifest.json in main resources. The jar task output is authoritative. deployHytale depends on build and stages a temporary file before atomic replacement. It currently checks only for a manifest entry. Do not rely on it to validate the plugin main class or dependencies.

* hytaleInfo reads the JAR manifest and archive size.
* deployHytale builds and stages the mod without starting a process.
* runHytale deploys, then attaches stdin to the server. Use --console=plain for interactive use.
* prepareHytaleBootstrap stages an installer as described in [updates](server-updates.md).

Use -Pinstance=second -Pport=29552 with runHytale. The upstream net.janrupf.hytale-dev DSL is not implemented. Do not apply both plugins to the same build.
