"""Opt-in real server test of authenticated discovery and live JVM method redefinition."""
from pathlib import Path
from build_version import version
import hashlib, hmac, os, queue, re, secrets, socket, struct, subprocess, tempfile, threading, time

root=Path(__file__).resolve().parents[1]
home=Path(os.environ['HYTALE_HOME']).resolve()
token=secrets.token_hex(32)
env=dict(os.environ,HYNEXUS_SOURCE=str(root))
gradle=root/('gradlew.bat' if os.name=='nt' else 'gradlew')
def build(task):
    subprocess.run([gradle,'--offline','-p',project,task],env=env,check=True,timeout=120)

def call(request,secret=token):
    with socket.create_connection(('127.0.0.1',port),4) as sock:
        sock.settimeout(20)
        f=sock.makefile('rb')
        nonce=f.read(32)
        proof=hmac.digest(secret.encode(),nonce+b'request '+request.encode(),'sha256')
        sock.sendall(struct.pack('>H',len(request))+request.encode()+proof)
        header=f.read(4)
        if not header: return None
        size=struct.unpack('>I',header)[0]
        assert size<=512*1024
        data=f.read(size)
        assert hmac.compare_digest(hmac.digest(secret.encode(),proof+data,'sha256'),f.read(32))
        return data.decode()

def lines():
    for raw in process.stdout:
        line=re.sub(r'\x1b\[[0-9;]*m','',raw.decode(errors='replace'))
        if 'HyNexus bridge v2 listening on ' in line: messages.put(('port',int(line.split()[-1])))
        if 'Server Booted' in line: messages.put(('boot',True))
        if 'LIVE_SECOND' in line: messages.put(('reloaded',True))
        if 'LIVE_FIRST' in line: messages.put(('original',True))
    messages.put(('exit',False))

def wait_for(name):
    deadline=time.monotonic()+90
    while time.monotonic()<deadline:
        label,value=messages.get(timeout=90)
        assert label!='exit','Unexpected server exit'
        if name==label: return value
    raise TimeoutError(name)

def reload_plugin():
    build('stageHytaleReload')
    return call('reload '+hashlib.sha256((work/'reload.jar').read_bytes()).hexdigest())

(root/'.sandbox').mkdir(exist_ok=True)
with tempfile.TemporaryDirectory(dir=root/'.sandbox') as temp:
    project=Path(temp)/'Beacon'
    subprocess.run(['java','-cp',root/f'core/build/libs/core-{version}.jar',
                    'io.github.mystifiedsky.hynexus.Scaffold',project,'Beacon'],check=True)
    source=project/'src/main/java/dev/example/Beacon.java'
    code=source.read_text().replace('getLogger().atInfo().log("Beacon initialized");','''
        Thread.ofPlatform().daemon().start(() -> {
            while (true) {
                ping();
                try { Thread.sleep(1500); }
                catch (InterruptedException e) { return; }
            }
        });
    }
    private void ping() {
        getLogger().atInfo().log("LIVE_FIRST");''')
    source.write_text(code)
    build('deployHytale')
    work=project/'.hynexus/servers/local'
    agent=root/f'agent/build/libs/agent-{version}.jar'
    process=subprocess.Popen(['java','-Xmx3G',f'-javaagent:{agent}=ide','-jar',home/'Server/HytaleServer.jar',
        '--bind','127.0.0.1:29556','--assets',home/'Assets.zip','--disable-sentry','--auth-mode','offline'],
        env=dict(env,HYNEXUS_SESSION=token),cwd=work,stdin=subprocess.PIPE,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
    messages=queue.Queue()
    threading.Thread(target=lines,daemon=True).start()
    try:
        port=wait_for('port')
        assert call('snapshot','bad') is None
        wait_for('original')
        wait_for('boot')
        state=call('snapshot').splitlines()
        print('Bridge',state[0],len(state)-1,'paths',flush=True)
        assert state[0]=='Ready' and {'help','stop','update check'}<=set(state)
        assert call('reload '+'0'*64)=='Missing or oversized staged plugin'
        source.write_text(code.replace('LIVE_FIRST','LIVE_SECOND'))
        result=reload_plugin()
        print(result,flush=True)
        assert result=='Reloaded 1 class'
        wait_for('reloaded')
        source.write_text(code.replace('private void ping()', 'private int extra; private void ping()'))
        assert reload_plugin().startswith('Restart required')
        print('Verified live method replacement and refused structural change',flush=True)
    finally:
        if process.poll() is None:
            process.stdin.write(b'stop\n')
            process.stdin.flush()
            try:process.wait(timeout=20)
            except subprocess.TimeoutExpired:process.kill();process.wait()
    assert process.returncode==0
