# Reproduction

Use JDK 25 and Gradle wrapper 9.5.1. From the root, run ./gradlew build :core:installDist :mcp:installDist. Set IDEA_HOME before this step for the SDK compilation and ZIP. The JUnit suite uses Gradle TestKit with generated empty archives. The failure case deliberately introduces broken Java and compares the deployed bytes. Run python scripts/mcp_test.py for synthetic protocol coverage. CI runs headless checks on three OS families and needs no game files.

For private acceptance set HYNEXUS_SOURCE and HYTALE_HOME. Run python scripts/mcp_test.py --real and uv run --with mcp==2.4.1 scripts/client.py. Generate Orbit and Comet under .sandbox as in the README, adding --kotlin for Comet. Run deployHytale in each with the root wrapper. Run python scripts/runtime.py and python scripts/runtime.py --kotlin sequentially. These start the actual server, bind loopback UDP 29551, send read-only commands, and create disposable world data. The harness enforces a 150 second timeout. Never substitute a production folder.

For GUI reproduction use separate idea.config.path, idea.system.path, idea.plugins.path and idea.log.path. Extract HyNexus.zip under the test plugins path. Start IntelliJ with HYNEXUS_SOURCE set, create Aurora, open its Gradle project, select Hytale and launch. Enter help then stop. Set a breakpoint in setup(), restart with Debug, resume and stop. Check logs for both server boot and shutdown.

Verifier 1.411 was run with check-plugin ide/build/distributions/HyNexus.zip <IDE_HOME> -offline -verification-reports-dir build/verification. Use a private -Dplugin.verifier.home.dir and -Duser.home for the verifier JVM to avoid shared extraction directory conflicts. Inspect verification-verdict.txt directly.

## 0.2.0 acceptance checks

After the build, use a trusted local game installation, cached Gradle dependencies and disposable test data. Allow space for a full copy of the server and assets. Run these commands sequentially.

```powershell
python scripts/templates_test.py
python scripts/standalone_test.py
python scripts/bridge_test.py
python scripts/mcp_test.py --real
uv run --with mcp==2.4.1 scripts/client.py
uv run --with mcp==2.4.1 scripts/project_mcp_test.py
java -Xmx1g -cp core/build/libs/core-0.2.0.jar scripts/ArchiveCheck.java
git archive --format zip --output build/HyNexus-source.zip HEAD
python scripts/package_check.py
```

For scripts/ModelCheck.java use the [Gradle example](gradle-plugin.md) and pass the generated project directory. Include the core JAR and Gradle 9.5.1 lib/* on the classpath. See [observations](test-results.md).
