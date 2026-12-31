"""Opt-in test after deploying the generated Orbit example. Uses disposable world data."""
import sys, os, socket, subprocess, secrets, json, time, threading, re
from pathlib import Path
from build_version import version
home=Path(os.environ['HYTALE_HOME']).resolve()
root=Path(__file__).resolve().parents[1]
name='Comet' if '--kotlin' in sys.argv else 'Orbit'
work=root/'.sandbox'/name/'.hynexus/servers/local'
assert (work/'mods/development.jar').is_file() and work.resolve()==work
token=secrets.token_hex(32)
agent=root/f'agent/build/libs/agent-{version}.jar'
proc=subprocess.Popen(['java','-Xmx3G',f'-javaagent:{agent}=0','-jar',home/'Server/HytaleServer.jar','--bind','127.0.0.1:29551','--assets',home/'Assets.zip','--disable-sentry','--auth-mode','offline'],env=dict(os.environ,HYNEXUS_SESSION=token),cwd=work,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
timer=threading.Timer(150,lambda: proc.kill() if proc.poll() is None else None)
timer.start()
port=None
ready=initialized=False
try:
    for raw in proc.stdout:
        line=re.sub(r'\x1b\[[0-9;]*m','',raw.decode(errors='replace')).strip()
        if 'probe listening on' in line: port=int(line.split()[-1])
        if name+' initialized' in line: initialized=True
        if any(x in line for x in (name,'booted','Failed to load plugin','Exception','Shutdown complete')):
            print(line[:250],flush=True)
        if 'Server Booted' in line or 'Server booted' in line:
            ready=True
            with socket.create_connection(('127.0.0.1',port),3) as s:
                s.sendall(b'HN1 '+b'0'*64+b'\n')
                assert not s.recv(1)
            with socket.create_connection(('127.0.0.1',port),3) as s:
                s.sendall(('HN1 '+token+'\n').encode())
                status=json.load(s.makefile())
                print(status,flush=True)
                assert status['hytaleClasses']>0
            proc.stdin.write(b'help\nupdate check\nstop\n')
            proc.stdin.flush()
    assert proc.wait()==0 and ready and initialized
finally:
    timer.cancel()
    if proc.poll() is None: proc.kill()
    proc.wait()
