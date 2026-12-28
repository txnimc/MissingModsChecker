"""The release jars' window, in a real game start: python ../slot.py -- python dev/playtest/window/window.py [target[/watch+direct+fork+gdi+server+boot] ...]

First `gradlew dist` and the playtestClientLaunch and playtestServerLaunch tasks of the targets. Starts a dev game that has no
trace of the mod but the jar in its mods folder, with its own game folder and home in build/window. Downloads only from
127.0.0.1. Ui.java is a Java agent that presses buttons and draws the window into a picture. Windows only.
"""
import io,json,os,re,shutil,subprocess,sys,threading,time,zipfile
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
S=Path(__file__).resolve().parent; M=S.parents[2]; B=M/'build/window'; B.mkdir(parents=True,exist_ok=True); PORT=8793
b=io.BytesIO()
with zipfile.ZipFile(b,'w') as z: z.writestr('a.bin',os.urandom(3_000_000))
ZIP=b.getvalue(); hits=[]
class H(BaseHTTPRequestHandler):
    protocol_version='HTTP/1.1'
    def do_GET(self):
        hits.append((self.path,self.headers.get('User-Agent','')[:11]))
        if self.path=='/moved.zip': self.send_response(302); self.send_header('Location','files/real%20one.zip'); self.send_header('Content-Length','0'); self.end_headers(); return
        if self.path=='/web.zip': self.send_response(200); self.send_header('Content-Type','text/html'); self.send_header('Content-Length','2'); self.end_headers(); self.wfile.write(b'hi'); return
        self.send_response(200)
        if self.path=='/named.zip':
            self.send_header('Content-Disposition',"attachment; filename*=UTF-8''Named%20Pack%20v2.zip"); self.send_header('Transfer-Encoding','chunked'); self.end_headers()
            for i in range(0,len(ZIP),100000): c=ZIP[i:i+100000]; self.wfile.write(b'%x\r\n'%len(c)+c+b'\r\n')
            self.wfile.write(b'0\r\n\r\n'); return
        self.send_header('Content-Length',str(len(ZIP))); self.end_headers(); self.wfile.write(ZIP)
    def log_message(self,*a): pass
threading.Thread(target=ThreadingHTTPServer(('127.0.0.1',PORT),H).serve_forever,daemon=True).start()
CF='https://www.curseforge.com/x'
def ps(script,*a): return subprocess.run(['powershell','-NoProfile','-File',str(S/script),*map(str,a)],capture_output=True,text=True).stdout.strip()
def command(target,mode,g,extra):
    L=json.loads((M/'versions'/target/'build/playtest'/f'{mode}.launch.json').read_text()); files=g/'launch'; files.mkdir(exist_ok=True)
    run=str(M/'versions'/target/'run')
    def argfile(p,n):
        t=Path(p.replace('\\\\','\\')).read_text(); t=re.sub(r'--mixin\.config\s+\S+\s*','',t).replace('@SCRIPT@','x').replace('@OUT@','x').replace('@PID@','x'); t=re.sub(r'(?m)^-Dcomparator.*$','',t)
        m=re.search(r'-DlegacyClassPath.file=(\S+)',t)
        if m:
            q=Path(m[1].replace('\\\\','\\')); keep=[x for x in q.read_text().splitlines() if 'comparator' not in x.lower() and str(M).lower()+'\\versions' not in x.lower() or 'moddev' in x]
            (files/'legacy.txt').write_text('\n'.join(keep)); t=t.replace(m[1],(files/'legacy.txt').as_posix())
        (files/n).write_text(t); return '@'+str(files/n)
    jvm=[]
    for x in L['jvmArgs']:
        if x.startswith(('-Dcomparator','-Dfml.modFolders')): continue
        if x.startswith('-Dfabric.dli.config='):
            t=Path(x.split('=',1)[1]).read_text(); t=re.sub(r'\t--mixin\.config\n\t\S+\n?','',t); t=re.sub(r'(?m)^\tfabric\.classPathGroups=.*\n','',t); (files/'launch.cfg').write_text(t); x='-Dfabric.dli.config='+str(files/'launch.cfg')
        jvm.append(argfile(x[1:],'jvm.txt') if x.startswith('@') else x)
    args=[argfile(x[1:],'args.txt') if x.startswith('@') else x for x in L['args']]
    own=str(M).lower()
    cp=[x for x in L['classpath'] if 'comparator' not in x.lower() and 'modernfix' not in x.lower() and 'ksyxis' not in x.lower() and not (x.lower().startswith(own) and 'moddev' not in x and 'loom-cache' not in x)]
    env={k:v for k,v in {**os.environ,**L.get('environment',{})}.items() if k!='MOD_CLASSES'}; env['CLASSPATH']=os.pathsep.join(cp); env['MMC_UI']=str(g/'ui'); env['JAVA_TOOL_OPTIONS']='-javaagent:'+(B/'ui.jar').as_posix()
    if 'forge' in target and '1.16.5' not in target: (g/'dummy').mkdir(exist_ok=True); env['MOD_CLASSES']=f"dummy%%{g/'dummy'}" 
    if L['javaVersion']<9: head=[]
    else: (files/'cp.txt').write_text('-cp\n"'+os.pathsep.join(cp).replace('\\','\\\\')+'"'); head=['@'+str(files/'cp.txt')]; env.pop('CLASSPATH')
    return [L['java'],f'-Duser.home={g/"home"}',f'-Dmissingmodschecker.downloads={g/"home/Downloads"}',*extra,*jvm,*head,L['mainClass'],*args],env
def folder(target,name,cfg):
    g=B/f'{target}-{name}'; shutil.rmtree(g,ignore_errors=True)
    for d in ('mods','config','resourcepacks','shaderpacks','home/Downloads','ui'): (g/d).mkdir(parents=True)
    jar=[j for j in (M/'dist').glob(f'*+{target}.jar')]; assert len(jar)==1,jar; shutil.copy(jar[0],g/'mods')
    (g/'config/missing_mods_checker.json').write_text(json.dumps([dict(zip(('displayName','pattern','url','destination'),c)) for c in cfg])); return g
fails=[]
def play(*a,**k):
    if play1(*a,**k)=='again': play1(*a,**k)
def play1(target,name,g,step,limit=90,mode='client',extra=()):
    cmd,env=command(target,mode,g,list(extra)); out=[]; t=time.time(); res=None
    p=subprocess.Popen(cmd,cwd=g,env=env,stdin=subprocess.DEVNULL,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,encoding='utf-8',errors='replace')
    r=threading.Thread(target=lambda:[out.append(x) for x in p.stdout],daemon=True); r.start(); st={'pid':p.pid,'g':g}
    while time.time()-t<limit and res is None:
        time.sleep(.4); code=p.poll()
        if code is not None: r.join(2)
        res=step(''.join(out),st,code)
        if code is not None and res is None: res=f'FAIL ended with {code}'
    if p.poll() is None: subprocess.run(['taskkill','/T','/F','/PID',str(p.pid)],capture_output=True)
    (B/f'{target}-{name}.log').write_text(''.join(out),encoding='utf-8'); res=res or 'FAIL too slow'
    if 'Failed to remap mods' in ''.join(out): print(target,name,'Fabric Loader could not remap the dev jars, again',flush=True); return 'again'
    if not res.startswith('PASS'): fails.append(f'{target} {name}')
    print(target,name,res,f'{time.time()-t:.0f}s',flush=True)
def ui(g,cmd,done):
    (g/'ui'/cmd).write_text('')
    for i in range(40):
        time.sleep(.25)
        if (g/'ui'/done).exists() and (g/'ui'/done).stat().st_size: time.sleep(.3); return (g/'ui'/done)
    return None
def shot(st,target,name):
    f=ui(st['g'],'shot-'+name,name+'.png')
    if f: shutil.copy(f,B/f'{target}-{name}-ui.png')
    r=ps('cap.ps1','-TargetPid',st['pid'],'-Out',B/f'{target}-{name}.png'); return r if 'captured' in r else ''
def child(pid): 
    r=subprocess.run(['powershell','-NoProfile','-Command',f"(Get-CimInstance Win32_Process -Filter 'ParentProcessId={pid}' | ? Name -like 'java*').ProcessId"],capture_output=True,text=True).stdout.split(); return int(r[0]) if r else 0
def install(target,name,direct,fork=False):
    def step(o,st,code):
        if 'All mods found!' in o: return 'FAIL nothing was missing'
        if fork and 'child' not in st:
            c=child(st['pid']); 
            if not c: return
            st['child']=c; st['pid']=c
        if 'x' not in st:
            r=shot(st,target,name+'-start')
            if not r: return
            time.sleep(1); shot(st,target,name+'-start'); st['x']=r
            if direct: f=ui(st['g'],'click-Download all','done-click-Download all'); print('   pressed',f and f.read_text(),flush=True)
            else:
                for n in FILES: (st['g']/'home/Downloads'/n).write_bytes(ZIP[:0]+b'x')
            return
        n=o.count('Direct-downloaded') if direct else o.count('Installed ')
        if n>=3 and 'c' not in st:
            time.sleep(2.5); shot(st,target,name+'-done'); st['c']=ps('click.ps1','-TargetPid',st['pid'],'-Do','close')
        if code is not None and 'c' in st:
            there=sorted(x.name for d in ('resourcepacks','shaderpacks','mods') for x in (st['g']/d).iterdir() if x.suffix=='.zip')
            ok=code==0 and len(there)==3 and 'missingmodsExiting' in o and not re.search(r"Exception|Couldn't"+('' if fork else '|title bar keeps'),o)
            return ('PASS ' if ok else 'FAIL ')+f'exit {code} {there} {st["x"]}'
    return step
FILES=['Shader_r5.zip','Better [1.20.1 (x).zip','Mod-2.zip']
W=[('Shader','Shader_r5.zip',CF,'shaderpacks'),('Odd name','Better [1.20.1 (x).zip',CF,'resourcepacks'),('A mod','Mod-.*\\.zip',CF,'mods')]
U=f'http://127.0.0.1:{PORT}/'
D=[('Redirected','moved.zip',U+'moved.zip','resourcepacks'),('Named by the server','Named Pack v\\d.zip',U+'named.zip','shaderpacks'),('Plain','plain.zip',U+'files/plain.zip','resourcepacks')]
def found(o,st,code): return 'PASS all found, the game goes on' if 'All mods found!' in o and re.search(r'Setting user|Backend library',o.split('All mods found!')[1]) else None
def booted(o,st,code): return 'PASS server started with nothing missing' if 'loaded on' in o and re.search(r'Done \([\d.,]+s\)!',o) else None
def server(o,st,code): return ('PASS' if code==1 and 'Put the files there and start the server again' in o else 'FAIL')+f' exit {code}' if code is not None else None
jdk=Path(next(json.loads(f.read_text())['java'] for f in M.glob('versions/*/build/playtest/client.launch.json') if 'fabric' in str(f) and '1.16.5' not in str(f))).parent
subprocess.run([str(jdk/'javac'),'-nowarn','--release','8','-d',str(B/'agent'),str(S/'Ui.java')],check=True,capture_output=True); (B/'agent/m.txt').write_text('Premain-Class: Ui\n')
subprocess.run([str(jdk/'jar'),'cfm',str(B/'ui.jar'),str(B/'agent/m.txt'),'-C',str(B/'agent'),'.'],check=True)
for t in sys.argv[1:] or sorted(p.name for p in (M/'versions').iterdir()):
    t,_,only=t.partition('/'); do=lambda n: not only or n in only.split('+')
    if do('watch'): g=folder(t,'watch',W); play(t,'watch',g,install(t,'watch',False)); play(t,'relaunch',g,found,150)
    if 'gdi' in only: play(t,'gdi',folder(t,'gdi',W),install(t,'gdi',False),extra=['-Dsun.java2d.d3d=false','-Dsun.java2d.noddraw=true'])
    if do('direct'): play(t,'direct',folder(t,'direct',D),install(t,'direct',True))
    if do('fork'): play(t,'fork',folder(t,'fork',W),install(t,'fork',False,True),extra=['-Dmissingmodschecker.fork=true'])
    if do('server'): g=folder(t,'server',W); (g/'libraries/net/minecraft/server').mkdir(parents=True); play(t,'server',g,server,mode='server')
    if do('boot'): g=folder(t,'boot',[]); (g/'eula.txt').write_text('eula=true'); (g/'server.properties').write_text('server-port=25793\nserver-ip=127.0.0.1\nonline-mode=false\nlevel-type=flat\n'); play(t,'boot',g,booted,240,mode='server')
print(hits); print('FAILED',fails) if fails else print('ALL PASSED'); sys.exit(bool(fails))
