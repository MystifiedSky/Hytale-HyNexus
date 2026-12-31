"""Exercise a self-contained core distribution on an authorized installation."""
from pathlib import Path
import os,subprocess,tempfile,threading
root=Path(__file__).resolve().parents[1]
env={k:v for k,v in os.environ.items() if k not in {'IDEA_HOME','HYNEXUS_SOURCE'}}
ext='.bat' if os.name=='nt' else ''
launcher=root/('core/build/install/core/bin/core'+ext)
with tempfile.TemporaryDirectory() as temp:
    for name,flags in [('Lumen',[]),('Spark',['--kotlin'])]:
        project=Path(temp)/name
        subprocess.run([launcher,project,name,*flags],env=env,check=True)
        wrapper=project/('gradlew'+ext)
        subprocess.run([wrapper,'--offline','deployHytale'],cwd=project,env=env,check=True,timeout=120)
        assert (project/'.hynexus/servers/local/mods/development.jar').exists()
        if flags: continue
        subprocess.run([wrapper,'--offline','planHytaleUpdate','installHytaleServer'],cwd=project,env=env,check=True,timeout=180)
        server=project/'.hynexus/servers/local'
        pinned=server/(server/'.hynexus-version').read_text().strip()
        assert (pinned/'Assets.zip').stat().st_size>0 and (pinned/'Server/HytaleServer.jar').is_file()
        assert len(list((server/'snapshots').glob('*.zip')))==1
        proc=subprocess.Popen([wrapper,'--offline','--console=plain','runHytale','-Pport=29557'],
                              env=env,cwd=project,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,stdin=subprocess.PIPE)
        def stop():
            if proc.poll() is None:
                try:
                    proc.stdin.write(b'stop\n')
                    proc.stdin.flush()
                except (ValueError,OSError): pass
        timer=threading.Timer(120,stop)
        timer.start()
        ready=loaded=stopped=False
        try:
            for line in proc.stdout:
                if b'Lumen initialized' in line: loaded=True
                if b'Server Booted' in line:
                    ready=True
                    stop()
                if b'Shutdown completed' in line: stopped=True
                if b'FAILURE:' in line or b'Exception in thread' in line: print(line[:180])
            assert proc.wait()==0 and ready and loaded and stopped
        finally:
            timer.cancel()
        subprocess.run([wrapper,'--offline','backupHytaleServer'],cwd=project,env=env,check=True,timeout=120)
        assert len(list((server/'snapshots').glob('*.zip')))==2
        print('CLI local import, boot, shutdown and backup passed',flush=True)
