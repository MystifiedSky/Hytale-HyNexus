# Local MCP

Build with ./gradlew :mcp:installDist. Start the client with Java 21+ on PATH. Use the absolute Java path when a desktop app cannot see your shell environment. The stdio process uses local discovery or HYTALE_HOME. Do not pass any credentials.

## Codex and Claude Code

Run from the checkout in PowerShell. Pick the commands for your client. Check existing names before adding an entry. These commands were tested with separate temporary CODEX_HOME and CLAUDE_CONFIG_DIR values. Claude Code connected. Codex read back the settings. No existing user configuration was changed.

```powershell
$cp = "$PWD\mcp\build\install\mcp\lib\*"
codex mcp add hynexus -- java -cp "$cp" io.github.mystifiedsky.hynexus.Stdio
codex mcp get hynexus
claude mcp add --scope user --transport stdio hynexus -- java -cp "$cp" io.github.mystifiedsky.hynexus.Stdio
claude mcp list
```

For bash use cp="$PWD/mcp/build/install/mcp/lib/*" and keep the quoted variable in the commands. To remove only this entry use codex mcp remove hynexus or claude mcp remove --scope user hynexus.

## Desktop JSON clients

The [MCP local server guide](https://modelcontextprotocol.io/docs/develop/connect-local-servers) and [Cursor MCP guide](https://cursor.com/docs/context/mcp) describe local process configuration. In Claude Desktop use the developer configuration editor, or in Cursor open MCP settings. Merge only the hynexus member into mcpServers, replacing the example absolute path. Restart the client. These desktop clients were not exercised.

```json
{
  "mcpServers": {
    "hynexus": {
      "command": "java",
      "args": ["-cp", "C:/src/HyNexus/mcp/build/install/mcp/lib/*", "io.github.mystifiedsky.hynexus.Stdio"]
    }
  }
}
```

The extracted standalone distribution also works with its lib/* path. Ask for get_hytale_version and search_hytale_api with JavaPlugin.class. Verify methods separately in the project SDK. This server can coexist with JetBrains MCP under a distinct name. It provides no IDE control.

## Project mode

Append --project and the absolute path to a trusted root after the Stdio class name. Start with get_project_info. Keep permanent registrations read-only. See the [tool list](mcp-tools.md) and [grant rules](mcp-security.md).
