# Creating a plugin

In the HyNexus window select Create plugin in project. Supply a new class and directory name starting with an uppercase ASCII letter followed by 1–48 ASCII letters or digits. Choose Java or Kotlin and open the resulting subdirectory separately. The wizard refuses an existing destination. To create a sibling project instead, use the core launcher from the README. Append --kotlin for Kotlin.

Each project includes settings.gradle, build.gradle, .run/Hytale.run.xml, a JavaPlugin subclass and src/main/resources/manifest.json. The Kotlin template uses Kotlin JVM 2.3.20 and includes the Kotlin standard library in the mod. The first Kotlin build needs Maven and Gradle Plugin Portal access. Before distribution change dev.example consistently in source, manifest and build file, set your server compatibility and review runtime licensing. The generated wildcard server version is only a development default.

The generated settings include the HyNexus build through HYNEXUS_SOURCE. A standalone wrapper is not generated. Avoid nesting projects inside the toolkit checkout because Gradle composite import can expose unrelated local run configurations.
