# Gradle development

Run the generated wrapper on JDK 25. The plugin io.github.mystifiedsky.hynexus adds Java and the authorized server as compileOnly. Use hytaleInfo to check discovery. deployHytale builds, checks manifest identity, main class and duplicate plugins, then replaces mods/development.jar atomically under the instance lock. A valid manifest alone cannot ensure binary compatibility.

Projects start with src/main/resources/manifest.json. To use generation instead, remove the static file from resources and configure the following in build.gradle, adapting the class and author.

```groovy
hytale {
    manifest {
        main('dev.example.ModelSample')
        author { name('Local Test') }
        includesAssetPack(false)
    }
    runs {
        create('alternate') {
            jvmArg('-Xmx3G')
            port = 29560
        }
    }
}
```

generatePluginManifest writes build/generated/hynexus/manifest.json. The example adds runAlternate alongside runServer. runHytale delegates to runServer. Use -Pinstance=second -Pport=29552 for an independent launch. Native launch reads DevelopmentModel schema 1 via the Tooling API. Extra Gradle run arguments apply to the Gradle task. Do not combine this plugin with net.janrupf.hytale-dev in one project.

See [server management](server-management.md) for release tasks and [reload](hot-reload.md) for staging changes.
