# Local servers

Open **View → Tool Windows → HyNexus → Servers**. Choose a JDK 25 project SDK in Project Structure and click **Refresh** after changing it. Use **Settings** for the port and maximum heap. Start or Debug creates a Hytale run configuration on first use. A Gradle Build configuration alone does not start a server.

## Existing project server

HyNexus selects **Project server** when the project root contains both `server/HytaleServer.jar` and `server/Assets.zip`. Back up the world and stop any other process using that folder before starting. The server runs inside `server/` with authenticated access on loopback. It uses the mods already in `server/mods` and can write to the existing world. It does not import settings from other plugins or attach to a running server.

To test changed code, stop the server, use the project's own deployment task and check for duplicate versions in `server/mods` before restarting. HyNexus file management and hot reload are for workspaces only.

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
