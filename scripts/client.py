"""Run from the repository using uv run --with mcp==2.4.1 scripts/client.py."""
import asyncio
from pathlib import Path
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

async def main():
    params=StdioServerParameters(command="java",args=["-cp",str(Path("mcp/build/install/mcp/lib").resolve()/"*"),
        "io.github.mystifiedsky.hynexus.Stdio"])
    async with stdio_client(params) as (reader, writer):
        async with ClientSession(reader,writer) as session:
            info=await session.initialize()
            print(info.server_info.name,info.protocol_version)
            names={tool.name for tool in (await session.list_tools()).tools}
            assert names=={"get_hytale_version","search_game_assets","search_hytale_api"}
            for name in sorted(names):
                query={"search_game_assets":".png","search_hytale_api":"JavaPlugin.class"}.get(name)
                result=await session.call_tool(name,{"query":query} if query else {})
                assert not result.is_error and result.structured_content
                if query: assert result.structured_content["paths"]
                print(name,"passed")

asyncio.run(main())
