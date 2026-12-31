# Development bridge

IntelliJ Run and Debug attach the packaged JVM agent and pass a fresh HYNEXUS_SESSION secret to the child. The bridge uses loopback, an ephemeral port, authenticated challenges and bounded frames. Status includes server boot state and command names. Servers polls for changes and offers command completion. Commands use the process console. Review commands before sending them.

Trust every mod in the server JVM. Code inside the process can read its environment. Never publish environment dumps or expose the channel through a proxy. Gradle command-line launches use the agent in lock-only mode. The older diagnostic protocol used in scripts/runtime.py counts classes. It cannot establish boot readiness.

This protocol is private to HyNexus. Upstream protobuf streams for logs, translations and assets have no compatibility guarantee.
