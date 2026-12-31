# Tool reference

Standalone stdio advertises 13 installation tools. Use tools/list for argument schemas. Pass {} for status tools. For other installation tools use {"query":"..."} with a search fragment, fully qualified class name or exact archive path. See [tested inputs](../scripts/queries.py).

| Input | Tools |
|---|---|
| None | get_hytale_version, get_index_status, get_server_compatibility |
| Fragment | search_hytale_api, search_game_assets, search_game_data |
| JVM class | get_class_details |
| Item, NPC or prefab archive path | get_game_item, get_npc_definition, inspect_prefab |
| UI archive path | get_ui_element_tree, get_ui_diagnostics, find_ui_templates |

With --project and an absolute trusted root, nine more tools inspect that project. Call get_project_info, get_plugin_manifest, validate_manifest, find_plugin_main_class, get_build_status, identify_build_artifact, list_project_assets, list_run_configurations and list_server_instances with {}.

For a disposable process, --allow-build-once adds build_project or --allow-deploy-once adds deploy_plugin. Each takes {}. The actions are mutually exclusive. See [security](mcp-security.md) before granting either. There are 24 distinct standalone names and at most 23 in one process.

The optional JetBrains extension separately registers hynexus_search_api, hynexus_class_details and hynexus_search_assets with a query string. Inspect AI → MCP Server → Exposed Tools → Native Tools in the tested IDE. Enabling JetBrains MCP can expose unrelated IDE operations. HyNexus does not enable it.
