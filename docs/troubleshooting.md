# Troubleshooting

If :ide is absent, set IDEA_HOME to an IDE root containing lib and plugins, then rerun Gradle. Use the 263 release line. If the plugin fails to load, check that Java and Gradle support are enabled and read idea.log.

If Gradle cannot read the provider in settings.gradle, launch the IDE from an environment containing HYNEXUS_SOURCE and restart Gradle sync. Use a trusted checkout. For a missing installation set HYTALE_HOME to the parent of Assets.zip and Server. Restart clients after changing the environment. For a failed run execute deployHytale from a terminal to see the original Gradle error. Select Hytale with the teal icon, not an unrelated imported configuration. If an old test XML shows Unknown type, recreate it via Hytale Development Server.

Stop any existing process for the chosen instance before deploying. A locked development.jar can prevent replacement on Windows. Never remove a live server's working directory. See [server updates](server-updates.md) for layout and login limitations. If MCP cannot initialize check that stdout contains only protocol messages and that the classpath wildcard is a single argument.
