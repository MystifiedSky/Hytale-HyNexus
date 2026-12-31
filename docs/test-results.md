# Windows acceptance record

## 0.2.0 on 2026-12-30

Windows x64, JDK 25, Gradle 9.5.1, IU-263.8311.190 and local Hytale 0.8.3. ZIP SHA-256 67A8E81EB416FBE0F7CE39AA9323CCD69B283B2CC5D978A7BFD8A7A72212C282. Plugin Verifier 1.411 reported Compatible. See build/verification-0.2.0/IU-263.8311.190/report.html.

* Offline clean builds ran in two worktrees. Eight JUnit and TestKit tests passed. Fixtures cover failed builds, deployment validation, locks and local version changes. They do not simulate an official download.
* standalone_test.py removed IDEA_HOME and HYNEXUS_SOURCE, generated Lumen and Spark, deployed both using cached dependencies and ran the Java project against an imported server. Boot, plugin initialization, graceful exit and snapshots passed.
* ModelCheck.java exercised deployHytale with a real generated project, custom manifest and alternate run. Native Nova loaded the 0.2.0 Tooling API model and started the real server. Servers showed Ready, Connected and 893 command paths. Stop returned exit 0.
* bridge_test.py exercised a wrong key, changed a live method and refused a structural change. Earlier Lunar GUI testing completed help and reloaded one class. Designer edited and undid a Panel.ui value. Explorer displayed JVM signatures and a 32 by 32 PNG.
* ArchiveCheck.java accepted 166 UI files, 10,080 prefab files and 1,149 NPC role files. This measures structural parsing only. templates_test.py compiled ten live templates and three Java file templates.
* Synthetic and real MCP checks passed. Python SDK 2.4.1 negotiated 2025-11-25 and exercised all 13 installation tools. project_mcp_test.py tested nine metadata tools and both action modes, including replay refusal. Earlier client smoke tests are recorded below.
* The first 0.2.0 native MCP build failed descriptor generation. After switching to McpToolCallResult, all three names appeared under Exposed Tools. The sandbox MCP server stayed disabled. No external invocation was attempted.

GUI tests span incremental builds. The final ZIP normalizes descriptor line endings. The entire GUI suite was not repeated after that normalization. The Manage and Check update buttons, continuous editor refresh, non-Windows platforms and a newer official installation remain unverified.

## Earlier 0.1.0 evidence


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
