# Installing the preview

Build with IDEA_HOME set to an IntelliJ installation. On macOS the IDE home is normally the Contents directory inside the app bundle. Use the local SDK jars from that installation. Only IU-263.8311.190 has been exercised.

In Settings → Plugins → gear → Install Plugin from Disk select ide/build/distributions/HyNexus.zip. Enable the Java and Gradle plugins and restart if prompted. Open a project and choose View → Tool Windows → HyNexus. The window becomes available after indexing. Local ZIP installs have no automatic Marketplace update source. Use the same process to replace a local build.

The sandbox acceptance test extracted the ZIP directly under a dedicated plugins directory with separate config, log and system paths. It did not exercise the installation dialog. To uninstall, remove Hytale HyNexus under Installed. Keep project files and worlds until you have backed them up.
