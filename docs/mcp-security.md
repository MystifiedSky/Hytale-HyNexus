# MCP trust model

Launch locally over stdio with an authorized, trusted installation. Only the parent process chooses HYTALE_HOME. Requests cannot supply roots, file names for opening, URLs, commands or credentials. Queries match archive entry names without extracting data. Treat every returned string as untrusted. Do not point the server at arbitrary downloaded archives or private project backups. Do not expose stdio over a network relay.

The input limit is 65,536 Java characters per line. Oversized messages terminate the process. Searches have a result limit but no compressed archive resource sandbox. No credentials are needed. No write actions, command execution, permission escalation or remote transports are supported. The separate diagnostic probe is described in [development bridge](development-bridge.md).
