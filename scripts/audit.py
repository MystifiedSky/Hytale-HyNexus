"""Run from repository root with the four checkouts described in upstream-sources."""
from pathlib import Path
import subprocess as sp, re, hashlib, json
def git(repo,*args):
    return sp.check_output(['git','-C','.refs/'+repo,*args]).decode().strip()
out=Path('docs')
out.mkdir(exist_ok=True)
matrix=['# Feature parity inventory','','Rows track implementation surfaces. Multiple rows may serve one feature. Tests are candidates matched by filename, not evidence of execution. All rows await individual behavioral review. See test-results.md for cross-cutting experiments.','','ID | Name | Origin | Location | Behavior signals | Tests | Dependencies | Target | Status | Regression | Evidence | Limits','---|---|---|---|---|---|---|---|---|---|---|---']
inventory={}
for repo in ('tools','pr','gradle','hyve'):
    files=git(repo,'ls-files').splitlines()
    changes=git(repo,'diff','--name-only','dev...pr15').splitlines() if repo=='pr' else files
    for file in changes:
        raw=(Path('.refs')/repo/file).read_bytes()
        src='' if b'\0' in raw else raw.decode(errors='replace')
        names=re.findall(r'\b(?:class|interface|object|record|message|enum|fun)\s+(\w+)|\bpublic (?:static )?\w+ (\w+)\(',src)
        deps=re.findall(r'^import ([\w.]+)',src,re.M)
        registrations=re.findall(r'<([\w.]+)\s[^>]*?(?:id|implementation|class|name|implementationClass)="([^"]+)"',src)
        key=repo+'/'+file
        inventory[key]=dict(blob=hashlib.sha256(raw).hexdigest(),symbols=sorted(set(a+b for a,b in names)),imports=deps,extensions=registrations,headings=re.findall('^#+ (.+)',src,re.M) if file.endswith('.md') else [])
        if '/test/' in file or file.endswith(('Test.kt','.md','.jar')):continue
        name=Path(file).stem
        tests=[Path(f).stem for f in files if 'Test' in f and name.lower() in Path(f).stem.lower()]
        actions=re.findall(r'fun (\w+)|public (?:static )?\w+ (\w+)\(|register\(\s*"(\w+)"',src)
        signals=[a+b+c for a,b,c in actions if a+b+c not in ('get','set','invoke','equals','hashCode','toString')]
        target='Gradle' if repo=='gradle' else 'IDE'
        for match,dest in [('bridge','Bridge'),('agent/','Agent'),('knowledge','Knowledge'),('mcp','MCP'),('prefab','Prefab'),('npc','NPC'),('hyve-ui','UI'),('wizard','Wizard'),('asset','Assets'),('server','Server')]:
            if match in file.lower():target=dest;break
        for i,(kind,value) in enumerate([('source',name)]+registrations):
            ident=hashlib.sha1((key+str(i)).encode()).hexdigest()[:10]
            row=[ident,value,repo,file,kind+' '+', '.join(signals[:5]),', '.join(tests[:4]) or 'unknown',', '.join(d.split('.')[-1] for d in deps[:3]) or 'see inventory',target,'Not started','compare '+value+' with baseline','pending','review required']
            if value in {'HytaleNewProjectWizard','HytaleRunConfigurationSetup','AssetScannerService','HytaleDevPlugin','HytaleInstallationFinder','DevBridgeServer','DevBridgeConnection','HytaleKnowledgeToolset','HytaleToolWindowFactory','HytaleModuleBuilder'}:
                row[8]='In progress'
                row[10]='test-results.md'
                row[11]='partial alternative only, parity unverified'
            matrix.append(' | '.join(x.replace('|','/') for x in row))
(out/'inventory.json').write_text(json.dumps(inventory,indent=1),encoding='utf8')
(out/'feature-parity-matrix.md').write_text('\n'.join(matrix)+'\n',encoding='utf8')
print(len(inventory),len(matrix)-5)
