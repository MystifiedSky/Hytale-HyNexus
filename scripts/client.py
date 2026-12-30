"""Run from the repository using uv run --with mcp==2.4.1 scripts/client.py."""
import asyncio
from queries import queries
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
            assert names==set(queries())
            for name in sorted(names):
                query=queries()[name]
                result=await session.call_tool(name,{"query":query} if query else {})
                assert not result.is_error and result.structured_content
                if name.startswith('search_'): assert result.structured_content["paths"]
                if name=='get_class_details': assert any("getFile" in s for s in result.structured_content['signatures'])
                if name=='get_ui_diagnostics': assert not result.structured_content["diagnostics"]
                if name=='get_ui_element_tree': assert result.structured_content["nodes"]
                print(name,"passed")

asyncio.run(main())
