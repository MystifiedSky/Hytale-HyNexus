# Local servers

HyNexus adds **HyNexus Server** to IntelliJ's Run configurations when a trusted project opens with `server/HytaleServer.jar` and `server/Assets.zip`. It keeps the current toolbar selection. Choose **HyNexus Server** once to use the top Run and Debug buttons. Existing HyNexus project configurations are reused under their current names. You can also use **HyNexus > Servers > Start**.

## Existing project server

Open **Settings > Tools > HyNexus Server** to configure the selected HyNexus server. For a custom project-relative directory, choose **Project server** and supply the directory containing both files. The Server tab shows the detected Java executable and checks for both server files. Use Browse to choose a specific JDK or Auto to return to automatic discovery. HyNexus checks the project SDK, JAVA_HOME, IntelliJ SDKs, PATH and common installation folders for a full JDK 25 or newer. A manual override always takes priority. Set the UDP port, initial and maximum heap (0 uses JVM defaults), authentication, operator commands, early plugins, automatic world backups, console preferences and optional arguments here. Each configuration has its own settings. The quick authentication selector applies to the next launch.

Project servers default to authenticated access on 127.0.0.1 port 5520. Settings from other plugins are not imported. Stop other processes using that folder before starting. Back up your world before testing. A mod backup only covers the previous mod JAR.

### Build and install on launch

**Deployment > Build and install before Run and Debug** is on by default for project servers, including existing configurations. Both Run and Debug ask Gradle for the current output before launching. Use a trusted build with no separate copy-to-server hooks.

* Leave the archive task on `auto` to use the root `shadowJar` task when present or `jar` otherwise. For multi-module builds enter an exact task such as `:plugin:shadowJar`. Use an archive task, not a copy task such as `deployToServer`.
* Set **Required mod ID** to the exact `Group:Name` from the mod manifest to guard against choosing the wrong module. Leaving it blank uses the built manifest.
* The installer validates the manifest and main class. It matches the installed mod by ID and uses the Gradle archive filename in `mods/` on every launch. A versioned build such as `example-1.6.2.jar` replaces the previous name even if the contents are identical. Duplicate IDs, unreadable JARs, filename collisions or a failed build block startup. No mod data directories are replaced.
* The backup option retains one previous JAR per filename in `.hynexus-mod-backups/` under the server directory. Disable deployment to run installed mods unchanged. Hot reload remains specific to HyNexus workspaces.

Use **Console** for the selected session's recent output and commands. Try `help` and press Enter. Pick the session under **Server activity** before sending commands or pressing **Stop**. IntelliJ's Run or Debug window also shows output.

## HyNexus workspace

Choose Hytale Development Server under Run → Edit Configurations. Use a unique instance name and UDP port. The default is local on 127.0.0.1 port 5520. Start a name with a letter followed by up to 39 letters, digits, hyphens or underscores.

Run and Debug build and deploy via Gradle. Server data lives below .hynexus/servers/<instance>. Native launches check UDP availability, reserve a session and attach the agent. The lock protects cooperating processes. Another program can still claim a port between the check and startup. Offline authentication is for private local use. Never forward the port.

Wait for Ready, type hel and press Tab in Console, then send help. Use Stop and check the console for exit 0. See [reload limits](hot-reload.md).

## Managing a stopped instance

1. Use backupHytaleServer -Pinstance=local to snapshot development data. Snapshots exclude runtime releases, logs, telemetry and known authentication files. They can still include sensitive data. Make an independent private backup and verify it before changing versions.
2. Use planHytaleUpdate to compare the selected installation with the instance. Use installHytaleServer to stage and compare local copies of the server and assets before switching the version pointer. Allow several GB per release. Until pinned, launches use the discovered installation.
3. Start and test the new release with disposable worlds. Keep the prior release and matching world backup. Automatic rollback is unavailable.

See [official update testing](server-updates.md) for authentication and download limits.
