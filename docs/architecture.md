# Architecture

Build the Java 21 bytecode with JDK 25. Setting IDEA_HOME includes the IntelliJ module. Headless builds omit it.

* core resolves installations, checks names and paths, validates manifests, stages deployments, locks instances, manages local releases and generates projects. It defines the serializable DevelopmentModel and bridge wire format.
* gradle-plugin provides the hytale extension, custom Tooling API model, manifest generation, build and server tasks. The generated wrapper resolves the plugin and core from a private file repository.
* ide requests the Gradle deployment and model before starting JavaCommandLineState. ModuleRunProfile integrates with Java debugging. A project service tracks sessions. The HyNexus window contains Explorer, Servers and Designer. The optional MCP extension depends on JetBrains MCP.
* agent holds the instance lock. Native runs also enable the [development bridge](development-bridge.md).
* knowledge reads the local archives, inspects bytecode via ASM and parses assets. The IDE and standalone mcp process share these readers. Each process has its own memory cache.

The supported project layout is one Gradle root. Run configuration XML stores the instance and port. Local server files and the generated repository belong under .hynexus. Keep that directory private.
