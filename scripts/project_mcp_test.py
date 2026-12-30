"""Opt-in SDK test. Build and deploy only the newly generated disposable project."""
import asyncio,os,subprocess,tempfile
from pathlib import Path
from mcp import ClientSession, StdioServerParameters
from mcp.client.stdio import stdio_client

async def exercise(root,mode=None):
    env={k:v for k,v in os.environ.items() if k in ('USERPROFILE','APPDATA','LOCALAPPDATA','SYSTEMROOT','SystemRoot','PATH','TEMP','TMP','HOME','JAVA_HOME','HYTALE_HOME')}
    params=StdioServerParameters(command='java',args=['-cp',str(Path('mcp/build/install/mcp/lib').resolve()/'*'),
        'io.github.mystifiedsky.hynexus.Stdio','--project',str(root),*([mode] if mode else [])],env=env)
    async with stdio_client(params) as (reader,writer):
        async with ClientSession(reader,writer) as session:
            await session.initialize()
            names={tool.name for tool in (await session.list_tools()).tools}
            assert len(names)==22+int(mode is not None)
            assert 'execute_server_command' not in names
            if mode:
                action='build_project' if mode=='--allow-build-once' else 'deploy_plugin'
                assert action in names
                try:
                    await session.call_tool(action,{'task':'other'})
                except Exception as exc:
                    assert 'Invalid parameters' in str(exc)
                else: raise AssertionError('unexpected parameters accepted')
                result=await session.call_tool(action,{})
                assert result.structured_content['status']=='succeeded',result
                try:
                    await session.call_tool(action,{})
                except Exception as exc:
                    assert 'Invalid parameters' in str(exc)
                else: raise AssertionError('grant reused')
            else:
                assert not {'build_project','deploy_plugin'} & names
            for name in ['get_project_info','get_plugin_manifest','validate_manifest','find_plugin_main_class',
                    'list_project_assets','list_run_configurations','list_server_instances','identify_build_artifact','get_build_status']:
                result=await session.call_tool(name,{})
                assert result.structured_content
                if name=='validate_manifest': assert result.structured_content['valid']
                if name=='find_plugin_main_class': assert result.structured_content['path'].endswith('Pulsar.java')
                if name=='identify_build_artifact' and mode: assert result.structured_content['paths']
                if name=='list_server_instances' and mode=='--allow-deploy-once': assert result.structured_content['paths']
            print('Passed',mode or 'read-only',flush=True)

with tempfile.TemporaryDirectory() as t:
    project=Path(t)/'Pulsar'
    subprocess.run([Path('core/build/install/core/bin/core'+('.bat' if os.name=='nt' else '')).resolve(),project,'Pulsar'],check=True)
    for mode in [None,'--allow-build-once','--allow-deploy-once']:
        asyncio.run(exercise(project,mode))
    assert (project/'.hynexus/servers/local/mods/development.jar').is_file()
    assert len((project/'.hynexus/mcp-audit.log').read_text().splitlines())==4
