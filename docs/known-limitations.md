# Open work

This preview does not meet the full parity criteria. The inventory is a starting point for human review. No total for distinct upstream features, migrated features or remaining features can be certified. The source and registration rows are not equivalent to features.

* Native IDE support covers one Gradle root, local run settings, Java debugging, a tool window and basic scaffolding. No standalone new-project provider, Maven, full settings, migration assistant, theme, template set or legacy conflict detection.
* The Gradle implementation lacks upstream DSL compatibility, generated manifests for arbitrary projects, source decompilation, Eclipse support and a versioned custom tooling model. Standard IntelliJ composite sync may index the toolkit checkout and discover unrelated .run files.
* No full server lifecycle state machine, automatic update application, backups, recovery, authenticated update installation tests, port collision handling, remote attach, dedicated command registry, completion or custom log filtering. No automatic runtime probe attachment or bridge command protocol. No production deployment support.
* Hyve visual editors, language services, Blockbench, runtime hot reload, offline documentation, semantic knowledge indexing and native IntelliJ MCP remain unimplemented. Only three standalone read-only tools are advertised.
* No manual review of every upstream file, adaptation of upstream suites, exhaustive security assessment, dependency audit or final distribution review. Source attribution and the SBOM cover the current preview only.

Prioritize a verified project model with per-module resolution, isolation of referenced builds, and the authenticated bridge before widening the write surface. Add editor and indexing tests independently of live server tests.
