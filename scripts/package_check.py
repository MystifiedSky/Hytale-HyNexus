"""Verify preview archives and local Markdown links from the checkout root."""
from pathlib import Path
from build_version import version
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
for path in [Path('ide/build/distributions/HyNexus.zip'),Path(f'mcp/build/distributions/mcp-{version}.zip'),
             Path(f'core/build/distributions/core-{version}.zip'),Path('build/HyNexus-source.zip')]:
    with ZipFile(path) as archive:
        validate(archive)
        if path.name=='HyNexus.zip':
            assert sorted(n for n in archive.namelist() if n.endswith('.jar') and '/tooling/' not in n)==[
                'HyNexus/lib/asm-9.9.1.jar',f'HyNexus/lib/core-{version}.jar',f'HyNexus/lib/ide-{version}.jar',
                f'HyNexus/lib/knowledge-{version}.jar',f'HyNexus/runtime/agent-{version}.jar']
    print(path,'OK')
