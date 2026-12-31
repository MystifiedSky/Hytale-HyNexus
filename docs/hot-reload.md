# Replace running methods

Start the native Hytale configuration. Wait for Ready and Connected in HyNexus → Servers. Edit the body of a loaded method, then choose Build and reload. The IDE saves documents and invokes stageHytaleReload. The JVM agent checks loaded classes and applies supported redefinitions. Exercise the method again to see its effect. A running frame may finish with its original code.

Restart for fields, changed class structure, plugin registration, manifest changes or resources. A restart rebuilds the deployed JAR. Runtime replacement does not replay initialization or migrate existing objects. If the bridge disconnects, inspect the Run console and stop normally before redeployment.
