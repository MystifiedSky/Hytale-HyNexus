# Reference snapshots

Local git checkouts under ignored .refs preserve history. No upstream plugin code imported. inventory.json records checkout byte hashes, imports, headings, registrations and declarations. Run python scripts/audit.py to regenerate the initial backlog.

* tools https://github.com/timiliris/hytaledDocs-intelliJ-plugin dev v1.4.2 8e4a856542ac304a5bfe2d6e71d8ad690c1d89af Apache-2.0
* pr https://github.com/Janrupf/hytaledDocs-intelliJ-plugin feature/integrate-gradle-plugin 763bd14c815994de7a210dee7b96400c46bdfa83 Apache-2.0. Fetch pull/15/head as pr15 in tools and add a sibling worktree pr. Base e47487cac5daa40f4b056d4cc2ed9e7d890878e0. Full diff in .refs/pr15.patch.
* gradle https://github.com/Janrupf/hytale-dev-gradle-plugin main 34dda783012dbd825c483e53b0dd66872938c325 GPLv3 text. Version 0.2.0, no tags or GitHub releases returned.
* hyve https://github.com/KyuubiDDragon/Hyve main 8942ed262d8f298196a99f227508ad721188bed6 1.1.0 Apache-2.0

## Integration review

PR history covers executable mode f7712be, Foojay upgrade 042b1b9, JBR override 9c0bc63, bridge foundation 690af71, logging 105d053, Gradle model detection 54d2ac1, asset and command sync 3253b9a and wizard defaults 763bd14. The two proto files match apart from package declarations. Dev subsequently changed server management, Windows launch, wrapper permissions, null completion data and indexing. Avoid replacing those paths wholesale. The maarten2000ha Feat/general-improvements branch (tools ref extra) adds file classification tests, resource reload and jar updates worth evaluating separately. Hyve redesign e998e85 is outside the chosen baseline. No fork patches applied. Automated inventory is preliminary. Detailed behavior review and upstream test porting remain open.
