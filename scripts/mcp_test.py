"""Run after :mcp:installDist. Supply --real for local read-only acceptance."""
import json, os, subprocess, tempfile, zipfile, sys
from pathlib import Path
from queries import queries

def exercise(home):
    env=dict(os.environ)
    if home: env['HYTALE_HOME']=str(home)
    proc=subprocess.Popen(['java','-cp','mcp/build/install/mcp/lib/*','io.github.mystifiedsky.hynexus.Stdio'],
                          stdin=subprocess.PIPE,stdout=subprocess.PIPE,text=True,env=env)
    def rpc(method,params=None,code=None):
        proc.stdin.write(json.dumps(dict(jsonrpc='2.0',id=7,method=method,params=params or {}))+'\n')
        proc.stdin.flush()
        msg=json.loads(proc.stdout.readline())
        assert msg['id']==7
        if code: assert msg['error']['code']==code,msg
        else: return msg['result']
    try:
        rpc('tools/list',code=-32002)
        assert rpc('initialize',{'protocolVersion':'2025-06-18'})['protocolVersion']=='2025-06-18'
        proc.stdin.write('{"jsonrpc":"2.0","method":"notifications/initialized"}\n')
        names={item['name'] for item in rpc('tools/list')['tools']}
        uri=rpc('resources/list')['resources'][0]['uri']
        assert json.loads(rpc('resources/read',{'uri':uri})['contents'][0]['text'])['assets']>=120
        prompt=rpc('prompts/list')['prompts'][0]['name']
        assert rpc('prompts/get',{'name':prompt})['messages']
        rpc('resources/read',{'uri':'file:///bad'},-32602)
        cases=queries(home is not None)
        assert names==set(cases)
        for name in sorted(names-{'get_hytale_version','search_game_assets','search_hytale_api'}):
            query=cases[name]
            args={} if query is None else {'query':query}
            content=rpc('tools/call',dict(name=name,arguments=args))['structuredContent']
            assert content,name
            if name=='get_index_status': assert content['assets']>=120
            if name=='get_ui_diagnostics': assert content['diagnostics']==[]
            if name=='get_class_details': assert content['signatures']
            if name in ('get_game_item','get_npc_definition','inspect_prefab'): assert content['entries']>1
            rpc('tools/call',dict(name=name,arguments={'path':'../'}),-32602)
            names.remove(name)
        assert 'get_hytale_version' in names
        names.remove('get_hytale_version')
        version=rpc('tools/call',dict(name='get_hytale_version'))['structuredContent']
        assert version['version']!='unknown' and version['patchline']!='unknown'
        rpc('tools/call',dict(name='get_hytale_version',arguments={'file':'../'}),-32602)
        assert names=={'search_hytale_api','search_game_assets'}
        for name in names:
            query='JavaPlugin.class' if name.endswith('api') else '.png'
            data=rpc('tools/call',dict(name=name,arguments=dict(query=query)))
            hits=data['structuredContent']['paths']
            assert 0<len(hits)<=100 and all(query.lower() in p.lower() for p in hits)
            assert json.loads(data['content'][0]['text'])==data['structuredContent']
            for args in ({},{'query':' '},{'query':0},{'query':'a','path':'../'},{'query':'x'*129}):
                rpc('tools/call',dict(name=name,arguments=args),-32602)
        rpc('tools/call',dict(name='execute_server_command',arguments=dict(query='stop')),-32602)
        rpc('unknown',code=-32601)
    finally:
        proc.stdin.close()
        assert proc.wait(10)==0
    print('MCP passed', 'fixtures' if home else 'installed game')

with tempfile.TemporaryDirectory() as d:
    base=Path(d)
    (base/'Server').mkdir()
    src=base/'Main.java'
    src.write_text('package com.hypixel.hytale; public class Main { public void test() {} }')
    subprocess.run(['javac','-d',base,src],check=True)
    with zipfile.ZipFile(base/'Server/HytaleServer.jar','w') as z:
        z.write(base/'com/hypixel/hytale/Main.class','com/hypixel/hytale/Main.class')
        z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\nImplementation-Version: 0.8.0\nImplementation-Patchline: fixture\n\n')
        z.writestr('com/hypixel/hytale/JavaPlugin.class','')
    with zipfile.ZipFile(base/'Assets.zip','w') as z:
        for path in set(queries(True).values()):
            if path and path.endswith('.ui'): z.writestr(path,'@Page = Group { Label { Text: "Hi"; } }')
            if path and path.endswith('.json'): z.writestr(path,'{"name":"fixture"}')
        for i in range(120): z.writestr(str(i)+'.PNG','')
    exercise(base)
if '--real' in sys.argv: exercise(None)
