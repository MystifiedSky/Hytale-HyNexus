"""Build after :mcp:installDist and build. Inventory packaged libraries and the wrapper."""
import json,hashlib
from pathlib import Path
components=[]
for folder in ['agent/build/libs','ide/build/libs','gradle-plugin/build/libs','mcp/build/install/mcp/lib','gradle/wrapper']:
    for jar in sorted(Path(folder).glob('*.jar')):
        name,_,version=jar.stem.rpartition('-')
        if jar.stem=='gradle-wrapper':name,version=jar.stem,'9.5.1'
        components.append({'type':'library','name':name,'version':version,'hashes':[
            {'alg':'SHA-256','content':hashlib.sha256(jar.read_bytes()).hexdigest()}]})
assert len(components)>=10
Path('sbom.cdx.json').write_text(json.dumps({'bomFormat':'CycloneDX','specVersion':'1.5',
    'version':1,'components':components},indent=2)+'\n')
