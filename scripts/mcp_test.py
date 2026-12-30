"""Run after :mcp:installDist. Supply --real for local read-only acceptance."""
import json, os, subprocess, tempfile, zipfile, sys
from pathlib import Path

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
    with zipfile.ZipFile(base/'Server/HytaleServer.jar','w') as z:
        z.writestr('META-INF/MANIFEST.MF','Manifest-Version: 1.0\nImplementation-Version: 0.8.0\nImplementation-Patchline: fixture\n\n')
        z.writestr('com/hypixel/hytale/JavaPlugin.class','')
    with zipfile.ZipFile(base/'Assets.zip','w') as z:
        for i in range(120): z.writestr(str(i)+'.PNG','')
    exercise(base)
if '--real' in sys.argv: exercise(None)
