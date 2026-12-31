# Hytale HyNexus

**One plugin. Endless possibilities.**

An unofficial community toolkit for Hytale plugin authors. This 0.2.0 development build creates Java and Kotlin projects, compiles against your local server, deploys to isolated folders, runs and debugs from IntelliJ, and searches installed archives. It also supports local server snapshots, method reload, structured asset editing and MCP. See the [0.2.0 acceptance report](docs/report.md) for the scope of this preview. See [test evidence](docs/test-results.md) and [remaining work](docs/known-limitations.md).

## Quick start on Windows

Use JDK 25. Set IDEA_HOME to the IntelliJ 2026.3 installation containing product-info.json. Set HYTALE_HOME to your authorized game folder containing Server/HytaleServer.jar and Assets.zip if auto-discovery fails. Run in PowerShell at the checkout root.

```powershell
$env:HYNEXUS_SOURCE = $PWD.Path
$env:IDEA_HOME = 'C:\Program Files\JetBrains\IntelliJ IDEA 2025.3.3'
.\gradlew.bat build :core:installDist :mcp:installDist
.\core\build\install\core\bin\core.bat ..\MyQuest MyQuest
.\gradlew.bat -p ..\MyQuest hytaleInfo deployHytale
```

The example IDE path is the locally observed directory. Check product-info.json because the folder may retain an older version name. Without IDEA_HOME the build skips the IntelliJ module. Generated projects use a bundled wrapper and local plugin repository. HYNEXUS_SOURCE is a fallback when that repository is missing. On Linux and macOS use export, ./gradlew and the extensionless launchers. Those platforms have not been tested.

Install [the ZIP](docs/installation.md), open the generated directory as a Gradle project, select a JDK 25 project SDK and choose **Hytale** in the run selector. Run starts the server on loopback. Debug can stop on the log line in setup(). Type `stop` in the console before redeploying.

## Guides

[Project creation](docs/project-creation.md) · [Gradle](docs/gradle-plugin.md) · [Server management](docs/server-management.md) · [Updates](docs/server-updates.md) · [Assets](docs/asset-manager.md) · [MCP](docs/mcp-setup.md) · [Troubleshooting](docs/troubleshooting.md) · [Architecture](docs/architecture.md) · [Testing](docs/testing.md) · [Upstream record](docs/upstream-sources.md) · [Parity inventory](docs/feature-parity-matrix.md) · [Licensing](docs/licensing.md)
