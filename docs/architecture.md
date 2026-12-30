# Architecture

The Gradle root conditionally includes ide when IDEA_HOME is set. Java 21 bytecode is built with JDK 25. No IntelliJ classes are required for the headless build.

* core owns Installation, Workspace and Scaffold. Installation discovers a game root and opens archives for bounded substring searches. Workspace constrains instance names, prepares paths and atomically stages a mod. Scaffold writes new source projects.
* gradle-plugin adds compileOnly and lifecycle tasks. The IDE calls the same deployHytale through the Tooling API. The project SDK runs the server through JavaCommandLineState. Debug uses ModuleRunProfile with IntelliJ's Java debugger.
* ide registers a configuration factory and a single tool window. Archive and generation work run on pooled threads. The plugin uses native run configuration XML for instance and port.
* mcp is a stdio process over the same Installation search. agent provides a separate, read-only JVM status probe. Neither requires the IDE.

Configuration remains split across environment discovery, per-run fields and Gradle properties. The probe is independent of the IDE. Multi-module resolution, authoritative Gradle tooling models, credential storage, managed processes and shared indexes remain open design work.
