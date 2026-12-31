# HyNexus 0.2.0 acceptance report

This Windows preview implements a local project-to-server workflow. It remains short of complete upstream parity. See the [architecture](architecture.md), [acceptance evidence](test-results.md) and [open work](known-limitations.md).

## Reference mapping

The [source ledger](upstream-sources.md) lists exact revisions, PR ancestry and license texts. These are independent implementations based on the reference workflows. No reference plugin code or artwork was imported.

| Reference | Implemented here | Significant gaps |
|---|---|---|
| HytaleDocs dev, Apache-2.0 | Project generation, native run/debug, templates, asset search and server controls | Complete wizard, settings, distribution updates |
| Integration PR 15, Apache-2.0 | Gradle model, automatic agent attachment, live registry and command completion | Protocol interoperability and asset streams |
| Hytale development Gradle plugin, GPLv3 text | Local discovery, compile dependency, manifest generation, named runs and deployment | Full DSL, IDE source preparation, Eclipse |
| Hyve, Apache-2.0 | UI language support, structured inspection, schematic preview, archive tools and MCP | Full rendering, 3D and graph editing, semantic documentation |

One scaffold supplies the CLI and IDE. Gradle owns the deployed JAR and the IDE requests its model. The IDE and MCP share archive readers, which avoids maintaining separate class indexes. Added safeguards include per-instance locks, staged release imports, an authenticated development channel and single-use project action grants. See [distribution terms](licensing.md), [notices](../THIRD_PARTY_NOTICES.md) and [component hashes](../sbom.cdx.json).

## Installation and outputs

Use JDK 25, the authorized game installation and IntelliJ IDEA 2026.3.1. In Settings → Plugins → Install Plugin from Disk choose ide/build/distributions/HyNexus.zip. Restart if requested. Create a [project](project-creation.md), open it separately, sync Gradle and select Hytale. Wait for Ready in Servers. Use Stop before changing the pinned installation. See [installation](installation.md), [Gradle](gradle-plugin.md), [servers](server-management.md), [official updates](server-updates.md) and [MCP setup](mcp-setup.md).

The standalone generator is core/build/distributions/core-0.2.0.zip. The standalone MCP package is mcp/build/distributions/mcp-0.2.0.zip. The source export is build/HyNexus-source.zip. Generated reports are under build/verification-0.2.0/IU-263.8311.190. Build outputs are local and excluded from Git.

## Parity summary

The [inventory](feature-parity-matrix.md) covers 891 file records and 1,387 source or registration rows. It does not deduplicate user-visible behavior. A reliable total of distinct upstream features discovered, implemented, tested, verified or blocked remains unknown. All 1,387 rows require individual parity review. No full upstream equivalence is certified.

The following narrower acceptance sample counts one workflow per row. All 12 have implementations. Eleven have demonstrated the listed outcome. The twelfth has registration evidence only. These numbers describe this sample exclusively.

| Workflow | Observed outcome |
|---|---|
| Java scaffold | Independent project deployed and booted |
| Kotlin scaffold | Independent project deployed |
| Native Run | Nova reached Ready and stopped with exit 0 |
| Native Debug | Aurora breakpoint hit and resumed on earlier build |
| Dynamic commands | Live registry populated and help completed |
| Method reload | New method output observed, structural edit refused |
| Managed installation | Imported real assets, launched and created snapshots |
| Tooling API | Custom model, named run, generated manifest and deployed JAR checked |
| Designer | Applied and undid a UI value change |
| Explorer | Inspected installed class and PNG |
| Standalone MCP | SDK called installation, project and single-use action tools |
| Native MCP | Three descriptors visible, client execution unverified |

Next, test rollback on a disposable old installation when a newer authorized release is available, exercise native MCP calls in an explicitly enabled test profile, then complete behavioral mapping and visual editor coverage. Keep publication pending cross-platform testing and distribution review.
