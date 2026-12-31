# MCP trust model

Use stdio locally. The launcher selects the installation and any project root. Treat results as untrusted data. Avoid untrusted archives and private backups. Search limits do not sandbox decompression. Never pass credentials or relay the connection over the network.

By default only installation queries are exposed. Adding --project grants metadata access to one project. A separate --allow-build-once or --allow-deploy-once grant allows a single fixed offline Gradle invocation in that process. Deployment targets the local instance. The wrapper, scripts, plugins and tasks execute with your user privileges. Offline Gradle resolution cannot prevent arbitrary build logic from accessing the network, changing files or reading secrets. Review the entire project first.

Never persist an action grant in client settings. Restarting the server renews the grant. Keep .hynexus/mcp-audit.log private. Check build output and deployed bytes independently. The server exposes no general command tool. Native JetBrains MCP has separate settings and permissions.
