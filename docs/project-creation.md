# Creating a plugin

In the HyNexus window select Create plugin in project. Supply a new class and directory name starting with an uppercase ASCII letter followed by 1–48 ASCII letters or digits. Choose Java or Kotlin and open the resulting subdirectory separately. The wizard refuses an existing destination. To create a sibling project instead, use the core launcher from the README. Append --kotlin for Kotlin.

Each project includes settings.gradle, build.gradle, .run/Hytale.run.xml, a JavaPlugin subclass and src/main/resources/manifest.json. The Kotlin template uses Kotlin JVM 2.3.20 and includes the Kotlin standard library in the mod. The first Kotlin build needs Maven and Gradle Plugin Portal access. Before distribution change dev.example consistently in source, manifest and build file, set your server compatibility and review runtime licensing. The generated wildcard server version is only a development default.

The packaged launcher and plugin include a Gradle wrapper and copy the matching plugin repository into .hynexus/repository. First use still requires the wrapper distribution and any external dependencies. If the ignored repository is missing after cloning, point HYNEXUS_SOURCE to a trusted matching checkout before syncing. Keep new projects outside the toolkit checkout.
