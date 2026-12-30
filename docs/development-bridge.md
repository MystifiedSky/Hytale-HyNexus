# Runtime status probe

scripts/runtime.py launches the built agent using -javaagent with port 0 and a new random HYNEXUS_SESSION value per child. The agent binds IPv4 loopback and announces its ephemeral port. A client sends HN1, one space, the key and a newline. The server returns one JSON line containing protocol, hytaleClasses and uptimeMillis, then disconnects. A wrong key produces no response. The read timeout is 1.5 seconds.

Use only with trusted local mods. The key is visible inside the server process. The probe counts loaded classes and does not establish world readiness. The upstream Protocol Buffer command, log, translation and asset streams are not implemented. This is a diagnostic interface, not a compatible bridge.
