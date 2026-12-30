"""Verify preview archives and local Markdown links from the checkout root."""
from pathlib import Path
from zipfile import ZipFile
import re,io,json,hashlib
for path in [Path('README.md'),*Path('docs').glob('*.md')]:
    for link in re.findall(r'\]\(([^) ]+)\)',path.read_text(encoding='utf8')):
        if '://' not in link and not link.startswith('#'):
            assert (path.parent/link.split('#')[0]).exists(),(path,link)
components=json.loads(Path('sbom.cdx.json').read_text())['components']
known={c['hashes'][0]['content'] for c in components}
def validate(z):
    assert z.testzip() is None
    for name in z.namelist():
        assert not name.startswith(('/','.sandbox/','.refs/')) and '..' not in Path(name).parts
        assert not name.lower().endswith(('hytaleserver.jar','assets.zip','auth.enc','auth.key','.env'))
        if name.endswith('.jar'):
            data=z.read(name)
            assert hashlib.sha256(data).hexdigest() in known,name
            with ZipFile(io.BytesIO(data)) as nested: validate(nested)
for path in [Path('ide/build/distributions/HyNexus.zip'),Path('mcp/build/distributions/mcp-0.1.0.zip'),
             Path('core/build/distributions/core-0.1.0.zip'),Path('build/HyNexus-source.zip')]:
    with ZipFile(path) as archive:
        validate(archive)
        if path.name=='HyNexus.zip':
            assert sorted(n for n in archive.namelist() if n.endswith('.jar') and '/tooling/' not in n)==[
                'HyNexus/lib/asm-9.9.1.jar','HyNexus/lib/core-0.1.0.jar','HyNexus/lib/ide-0.1.0.jar',
                'HyNexus/lib/knowledge-0.1.0.jar','HyNexus/runtime/agent-0.1.0.jar']
    print(path,'OK')
