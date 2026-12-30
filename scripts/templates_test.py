"""Compile all built-in Java live template expansions against the authorized server."""
from pathlib import Path
import subprocess,os,tempfile,xml.etree.ElementTree as ET
root=Path("ide/src/main/resources")
jar=Path(os.environ['HYTALE_HOME'])/'Server/HytaleServer.jar'
data={x.attrib['name']:x.attrib['value'].replace('$END$','') for x in ET.parse(root/'liveTemplates/HyNexus.xml').getroot()}
assert len(data)==10
plugin=data['hyplugin'].replace('getLogger().atInfo().log("Plugin initialized");',data['hyevent']+'\n'+data['hylogger'])
cmd=data['hycmd'].replace('context.sendMessage(com.hypixel.hytale.server.core.Message.raw("Hello from Hytale"));',data['hymsg'])
cmd=cmd.replace('super("hello", "Send a greeting");','super("hello", "Send a greeting");'+data['hypermission'])
plugin=plugin[:-1]+'\n'+cmd+'\n'+data['hyecs']+'\n'+data['hylistener']+'\nvoid example(){var query='+data['hyquery']+';}\n}'
plugin=plugin.replace('public HelloCommand()', 'void attachChild(){'+data['hysubcmd']+'}\npublic HelloCommand()')
with tempfile.TemporaryDirectory() as d:
    p=Path(d)
    (p/'HelloPlugin.java').write_text(plugin)
    for item in ('Plugin','Command','System'):
        body=(root/f'fileTemplates/HyNexus {item}.java.ft').read_text().split('#end\n')[1].replace('$'+'{NAME}','Test'+item)
        (p/('Test'+item+'.java')).write_text(body)
    subprocess.run(['javac','-proc:none','-cp',jar,*p.glob('*.java')],check=True)
print('Compiled 10 live templates and 3 Java file templates')
