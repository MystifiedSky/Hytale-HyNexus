# Read-only tools

All calls require a local installation. Each returns structuredContent and a text JSON representation. Tools do not accept arbitrary paths or extra arguments.

| Tool | Arguments | Result |
|---|---|---|
| get_hytale_version | {} | version and patchline labels from the installed server manifest, with unknown for missing labels |
| search_hytale_api | {"query":"JavaPlugin.class"} | paths array of matching class entries under com/hypixel/hytale |
| search_game_assets | {"query":"BlockTextures/"} | paths array from Assets.zip |

Search accepts one nonblank string up to 128 characters and returns up to 100 case-insensitive substring matches. Missing configuration and unreadable archives produce error -32001. Unknown tools and invalid arguments produce -32602. No tools launch processes, fetch URLs or modify files. See [tests](testing.md).
