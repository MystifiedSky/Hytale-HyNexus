# Local servers

Select Hytale Development Server in Run → Edit Configurations. Give each instance a unique name and UDP port. The default is local on 127.0.0.1 port 5520. Use a letter followed by up to 39 letters, digits, hyphens or underscores. Use separate development projects for independently versioned game installations.

Run and Debug use Gradle Tooling API to execute deployHytale. The Java launcher runs the installation JAR with explicit asset path, loopback binding, offline authentication and Sentry disabled. Writes go to .hynexus/servers/<instance> within the project. Only mods/development.jar is replaced. The game distribution stays external. Offline mode is for private local tests. Do not forward the port.

Watch for Hytale Server Booted, enter help, then stop. Check for Shutdown completed and process exit before another launch. There is no automatic process lock or port reservation. Back up the complete stopped instance, including worlds and configuration, to private storage before changing versions. Do not upload credentials, saves or logs.
