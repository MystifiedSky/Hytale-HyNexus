<p align="center">
  <img src="ide/src/main/resources/META-INF/pluginIcon.svg" width="88" height="88" alt="">
</p>

<h1 align="center">HyNexus</h1>

<p align="center">
  <strong>A free, open-source IntelliJ IDEA plugin for Hytale server development.</strong><br>
  Write your mod in Java or Kotlin, press Debug, and hit a breakpoint on your local server.
</p>

<p align="center">
  <a href="https://github.com/MystifiedSky/Hytale-HyNexus/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/MystifiedSky/Hytale-HyNexus?style=flat-square&amp;color=20a5b5"></a>
  <a href="https://github.com/MystifiedSky/Hytale-HyNexus/actions/workflows/check.yml"><img alt="Headless checks" src="https://github.com/MystifiedSky/Hytale-HyNexus/actions/workflows/check.yml/badge.svg"></a>
  <a href="#download"><img alt="IntelliJ IDEA 2026.3" src="https://img.shields.io/badge/IntelliJ_IDEA-2026.3-357ec7?style=flat-square"></a>
  <a href="LICENSE"><img alt="GPL v3" src="https://img.shields.io/badge/license-GPLv3-555?style=flat-square"></a>
</p>

<p align="center">
  <a href="#download"><strong>Install HyNexus</strong></a> ·
  <a href="#test-your-first-change">Quick start</a> ·
  <a href="#features">Features</a> ·
  <a href="#make-it-yours">Settings</a> ·
  <a href="https://github.com/MystifiedSky/Hytale-HyNexus/issues">Get help</a>
</p>

![Run or Debug builds your Gradle archive, installs the matching mod in server/mods, and starts Hytale on localhost.](docs/images/project-server.svg)

## Download

### Install from JetBrains Marketplace

<a href="https://plugins.jetbrains.com/plugin/38044-hynexus"><img src="docs/images/marketplace.svg" width="245" height="48" alt="Get HyNexus from JetBrains Marketplace"></a>

Once JetBrains approves HyNexus, you can install it from the listing above or open **Settings → Plugins → Marketplace** in IntelliJ IDEA, search for **HyNexus** by **MystifiedSky**, and click **Install**. If the listing isn't available yet, use the GitHub release below.

### Install from a GitHub release

1. Open the [latest GitHub release](https://github.com/MystifiedSky/Hytale-HyNexus/releases/latest) and download **HyNexus-X.Y.Z.zip** under **Assets**. Keep it zipped. Skip the GitHub source archives.
2. In IntelliJ IDEA, open **Settings → Plugins → ⚙ → Install Plugin from Disk…** and select the ZIP.

### After installation

Restart IntelliJ IDEA if prompted. Open a trusted Gradle project and choose **View → Tool Windows → HyNexus** after indexing.

| What you need | What to check |
| --- | --- |
| IntelliJ IDEA 2026.3 | Build `263.*` with the Java and Gradle plugins enabled |
| JDK 25 | Select it as the project SDK. HyNexus also checks installed JDKs and `JAVA_HOME`. |
| Local Hytale files | Supply your own server and assets. For game discovery, `HYTALE_HOME` should contain `Server/HytaleServer.jar` and `Assets.zip`. |

## Test your first change

### Already have a mod?

1. Open the project root containing your Gradle build. Put `HytaleServer.jar` and `Assets.zip` in the project's `server/` directory, or select your existing test directory in **Settings → Tools → HyNexus Server**. Back up any worlds you want to keep.
2. Change a startup log message in your mod. Select **HyNexus Server** in the top toolbar and press **Run**, or choose **HyNexus → Servers → Start**. A Gradle **Build** configuration alone won't start Hytale.
3. Look for your message in **Console**. Send `help` to check that the server responds. Choose **Stop** before launching again.
4. Set a breakpoint on that line and press **Debug**. When execution pauses, inspect the plugin state and resume to finish startup.

### Starting from scratch?

In **Explorer**, choose **Create plugin in project…**, enter `MyQuest`, and choose Java or Kotlin. Open the new `MyQuest` directory as a Gradle project, select JDK 25, and run **Hytale**. Generated projects keep test instances under `.hynexus/servers/`. [Follow the project guide](docs/project-creation.md).

## Features

### Test the JAR you just built

When you bump `myquest-1.0.0.jar` to `myquest-1.0.1.jar`, the next Run or Debug matches the installed mod by its manifest ID and updates the filename. Your mod's data directory stays in place. A failed build or duplicate ID blocks startup so you can fix it before testing.

| In the HyNexus window | Try this |
| --- | --- |
| [Servers](docs/server-management.md) | Check the detected JDK, server files and port. Start, debug or stop a session. |
| [Console](docs/server-management.md) | Watch startup logs, complete a command with Tab and send it to the selected session. |
| [Explorer](docs/asset-manager.md) | Search **Server API** for `JavaPlugin.class` to inspect signatures, or browse textures, items and NPC roles. |
| [Designer](docs/ui-editor.md) | Open a project `.ui` file, select an element, change a value and undo the edit in the IDE. Verify the layout in game. |

### Test a method without restarting

In a **HyNexus workspace**, wait for the bridge to connect, edit a loaded method body and choose **Build and reload**. Trigger the method again to test the change. Restart for new fields, registration changes or updated resources. [See reload limits](docs/hot-reload.md).

## Make it yours

Open **Settings → Tools → HyNexus Server** for the selected run configuration.

| If you want to… | Set this |
| --- | --- |
| Build a specific module | Set the archive task to `:plugin:shadowJar`. The default `auto` checks the root project's `shadowJar`, then `jar`. |
| Prevent deploying the wrong mod | Set **Required mod ID** to the exact `Group:Name` from `manifest.json`. |
| Test the installed mods unchanged | Turn off **Build and install before Run and Debug** for the project server. |
| Keep a recovery copy | Enable the previous JAR backup. Configure world backups separately. |
| Run a second instance | Use a separate server directory and UDP port. The default address is `127.0.0.1:5520`. |

[Server settings](docs/server-management.md) · [Server updates](docs/server-updates.md) · [Gradle tasks](docs/gradle-plugin.md) · [Local MCP setup](docs/mcp-setup.md) · [MCP permissions](docs/mcp-security.md)

## Contributing

Read the [contribution guide](CONTRIBUTING.md) and [testing notes](docs/testing.md). Use a disposable world for live tests.

<details>
<summary><strong>Build the plugin and generate a sample project</strong></summary>

With JDK 25 on your path, run these commands from the repository root in PowerShell. Set `IDEA_HOME` to the actual IDEA 2026.3 installation containing `product-info.json`. Without it, Gradle skips the IDE module.

```powershell
$env:IDEA_HOME = 'C:\Program Files\JetBrains\IntelliJ IDEA 2026.3'
$env:HYNEXUS_SOURCE = $PWD.Path
.\gradlew.bat build :ide:buildPlugin :core:installDist :mcp:installDist
.\core\build\install\core\bin\core.bat ..\MyQuest MyQuest
.\gradlew.bat -p ..\MyQuest hytaleInfo deployHytale
```

Install `ide/build/distributions/HyNexus.zip` from disk. On Linux and macOS use `export`, `./gradlew` and the extensionless launchers. On macOS, set the IDE home to the app's `Contents` directory.

</details>

<details>
<summary><strong>Publish a release from main</strong></summary>

Run [Release HyNexus](https://github.com/MystifiedSky/Hytale-HyNexus/actions/workflows/release.yml) on `main` with an unused `X.Y.Z` version. Omit the leading `v`. The job checks out the latest `main` when it starts and records the commit. **Build and test only** produces a rehearsal artifact.

A normal run tags that commit and publishes the plugin ZIP and SHA-256 checksum to GitHub Releases. The workflow needs write access to repository contents. Upload the inner `HyNexus-X.Y.Z.zip` to [JetBrains Marketplace](https://plugins.jetbrains.com/) manually. To reproduce a release, check out its tag and run `./gradlew "-PreleaseVersion=X.Y.Z" build :ide:buildPlugin` with the numeric version.

Edit the Marketplace description in [plugin.xml](ide/src/main/resources/META-INF/plugin.xml) before building. In Marketplace **General Information**, select the description from `plugin.xml` so each upload refreshes the listing. Maintain the separate **Getting Started** section in Marketplace.

</details>

## Community

[Report a bug or suggest a feature](https://github.com/MystifiedSky/Hytale-HyNexus/issues) · [Troubleshooting](docs/troubleshooting.md) · [Known limitations](docs/known-limitations.md) · [Contributors](CONTRIBUTORS.md)

For startup issues, include your IDEA build, JDK version, archive task and the first relevant error. Remove tokens, personal paths and server credentials before sharing logs.

## License

HyNexus is an unofficial community project licensed under [GNU GPL v3](LICENSE). Hytale game files are supplied by the user. See [third-party notices](THIRD_PARTY_NOTICES.md) and [distribution notes](docs/licensing.md).
