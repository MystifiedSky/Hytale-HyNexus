# Windows acceptance record, 2026-12-30

Local preview 0.1.0. Windows x64, Temurin 25.0.3, Gradle 9.5.1, IntelliJ IDEA 2026.3.1 IU-263.8311.190, Hytale 0.8.3 release. ZIP SHA-256 21153E28CAE66E3F448831D1D63ADDCFD6AD01914427B633FEC92A5FE8F19197.

| Check | Outcome | Evidence |
|---|---|---|
| Local multi-module build | Passed | Gradle build, :core:installDist and :mcp:installDist |
| TestKit and path guards | 2 tests passed | gradle-plugin/build/reports/tests/test/index.html |
| Installer staging | Passed | Nebula prepareHytaleBootstrap copied only the authorized JAR to a fresh folder. Fixture test compares bytes |
| CLI-generated Java and Kotlin | Passed | Orbit and Comet deployed, initialized, enabled and shut down on real server |
| Diagnostic agent | Passed | Rejected wrong key and counted 25,929 and 25,987 loaded game classes on separate launches |
| Sandbox ZIP | Loaded | Custom plugin logged as Hytale HyNexus 0.1.0, displayed in Islands Dark and Islands Light |
| Searches | Passed | .png returned 100 entries and JavaPlugin.class returned two paths |
| GUI generation | Passed | Aurora.java and Nebula.kt created. Nebula also compiled and deployed independently |
| IntelliJ Gradle sync and Run | Passed | Aurora server started on 127.0.0.1 port 29552. Console executed help and stop. Boot at 22:43:40 UTC, exit 0 |
| Debug after IDE restart | Passed | Selected Hytale persisted. Suspended in Aurora.java line 9 in setup(), inspected this, resumed, booted at 22:45:45 UTC and stopped with exit 0 |
| Plugin Verifier | Compatible | build/verification/IU-263.8311.190/report.html and verification-verdict.txt |
| MCP | Passed | Synthetic and real JSON-RPC tests. Python MCP SDK 2.4.1 negotiated 2025-11-25 and called all three tools. Claude Code reported Connected. Codex registration read back only |
| Official update availability | Passed | Disposable loopback server authenticated by device login at 23:20:38 UTC. Manual update check at 23:20:40 UTC returned 0.8.3 as current. No update applied. |

The first test XML used the wrong factory name. The corrected HyNexusServer factory was used for Run and Debug and is now generated. During selection the IDE also attempted a separate Build Mod configuration exposed by the reference checkout. Its shadowJar task was absent and it failed. This is not a HyNexus task. The sandbox showed a warning about the local ZIP having no update source. The test profile's sign-in prompt was canceled. The physical desktop was not used.

Build and verification directories are generated locally. The GUI checks spanned incremental builds. The final debug build was verified after replacing a deprecated API. Full GUI regression on every revision, upstream test suites, remote CI, Marketplace installation, Linux and macOS have not been verified.
