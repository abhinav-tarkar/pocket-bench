#!/usr/bin/env python3
"""Builds the website from src/, lib/ and assets/. The same input always gives the same bytes: no clock, no network, no installed packages.
usage: python3 scripts/build.py [output folder, default dist]
  dist/site                the website, for any static host
  dist/pocket-bench-site.zip
  dist/art, dist/one       a build without web workers' headers, and a single-file copy
Needs Python 3.9 or newer, and Node for the syntax checks and the tool list."""
import datetime,hashlib,json,os,re,shutil,subprocess,sys,zipfile
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));OUT=os.path.abspath(sys.argv[1] if len(sys.argv)>1 else R+'/dist');D=OUT+'/site'
rd=lambda p:open(R+'/'+p,encoding='utf-8').read()
def wr(p,t):
    os.makedirs(os.path.dirname(p),exist_ok=True);open(p,'w',encoding='utf-8',newline='\n').write(t)
sha=lambda b:hashlib.sha256(b).hexdigest()
def one(t,a,b):
    assert t.count(a)==1,(t.count(a),a[:80]);return t.replace(a,b)
VER=json.loads(rd('VERSION.json'));HD=json.loads(rd('src/headers.json'));day=datetime.date.fromisoformat(VER['date']);day=f'{day.day} {day.strftime("%B %Y")}'
FIRST=['ai.js','tools5.js','aitab.js','getapp.js'];LATER=['tools.js','tools2.js','tools3.js','tools4.js'] # LATER goes into more.js
ALL=['ai.js','tools.js','tools2.js','tools3.js','tools4.js','tools5.js','aitab.js','getapp.js']
S={f:rd('src/'+f) for f in ALL+['app.js']};thumbs='window.PB_TH='+rd('assets/thumbs.json').strip()+';'
for f in os.listdir(OUT) if os.path.isdir(OUT) else []:
    assert f in('site','art','one','pocket-bench-site.zip','app') or f.startswith('.'),f'{OUT} holds something else: {f}'
for f in('site','art','one'):shutil.rmtree(f'{OUT}/{f}',ignore_errors=True)

# ---------- the page without the bundling, for places that load each script by itself ----------
def colours(t):
    """light-dark(a,b) needs a browser from 2024. var(--L,a) var(--D,b) says the same to every browser: one of the two is empty."""
    while(i:=t.find('light-dark('))>=0:
        d,cut,k=1,None,i+11
        while d:
            c=t[k];d+=(c=='(')-(c==')')
            if c==','and d==1 and cut is None:cut=k
            k+=1
        t=t[:i]+'var(--L,'+t[i+11:cut].strip()+') var(--D,'+t[cut+1:k-1].strip()+')'+t[k:]
    on,off='{--L:initial;--D: }','{--L: ;--D:initial}'
    return t.replace('<style>',f'<style>:root{on}@media(prefers-color-scheme:dark){{:root:not([data-theme=light]){off}}}:root[data-theme=dark]{off}:root[data-mode=light]{on}:root[data-mode=dark]{off}'
     '@supports not (color:color-mix(in srgb,red,red)){:root,[class*=k-]{--brick:var(--L,var(--c)) var(--D,#f3f3f6)!important;--tint:var(--L,#eceffb) var(--D,#262a38)!important}}',1)
html=one(colours(rd('src/shell.html')),'%%SCRIPT%%',S['app.js'])
G='https://fonts.googleapis.com/css2?family=Figtree:wght@400;500;700;800;900&family=Kalam&family=Caveat&family=Patrick+Hand&family=Homemade+Apple&display=swap'
glink=one(html,'href="fonts.css"',f'href="{G}"');HOSTED={'ort-gpu.js','ort-gpu-wasm.js','ort-threads.js'} # need headers that only a real host gives
S1=dict(S);S1['aitab.js']=thumbs+'\n'+S['aitab.js'];wr(OUT+'/art/index.html',glink)
for f in ALL:wr(f'{OUT}/art/{f}',S1[f])
os.makedirs(OUT+'/art/lib')
for f in sorted(os.listdir(R+'/lib')):
    if f.endswith('.js') and f not in HOSTED:shutil.copyfile(f'{R}/lib/{f}',f'{OUT}/art/lib/{f}')
t=glink
for f in ALL:
    assert '</script' not in S1[f].lower();t=one(t,f'<script src="{f}"></script>','<script>'+('window.PB_ONE=1;'+rd('lib/gifenc.js') if f=='tools.js' else '')+S1[f]+'</script>')
wr(OUT+'/one/pocket-bench.html',t)

# ---------- the website ----------
shutil.copytree(R+'/lib',D+'/lib');h8=lambda b:sha(b)[:8];libs=sorted(os.listdir(R+'/lib'));B={f:open(f'{R}/lib/{f}','rb').read() for f in libs};H={f:h8(B[f]) for f in libs}
DATA=['bg-model.js','face-net.js','ort-wasm.js','ort-threads.js','ort-gpu-wasm.js','ocr-eng.js','ocr-hin.js'] # checked by size and SHA-256 before use
more='\n;'.join(S[f] for f in LATER)+'\n;'+thumbs+'\n';wr(D+'/more.js',more)
idx=subprocess.run(['node',R+'/scripts/index.mjs'],capture_output=True,text=True);assert idx.returncode==0,idx.stderr[-600:]
v=h8((''.join(S[f] for f in ALL+['app.js'])+json.dumps(H)).encode());J=lambda x:json.dumps(x,ensure_ascii=False,separators=(',',':'))
wr(D+'/tools.js',f"if(window.PB_OLD)throw Error('This browser is too old');window.PB_V={{v:'{v}',d:'{day}'}};window.PB_MORE='more.js?v={h8(more.encode())}';window.PB_H={J({k:x for k,x in H.items() if k.endswith('.js')})};window.PB_S={J({f:[len(B[f]),sha(B[f])] for f in DATA})};\nwindow.PB_IDX={idx.stdout};\n"+'\n;'.join(S[f] for f in FIRST)+'\n;'+S['app.js'])
tools=open(D+'/tools.js','rb').read()
web=one(html,''.join(f'<script src="{f}"></script>' for f in ALL),'');i=web.index(S['app.js']);web=web[:web.rindex('<script>',0,i)]+web[web.index('</script>',i)+9:]
web=one(web,'<link rel="stylesheet" href="fonts.css">','<link rel="preload" href="lib/figtree-latin-wght-normal.woff2" as="font" type="font/woff2" crossorigin><style>'+rd('assets/fonts.css')+'</style>'
 # inside the Android app, native.js connects the page to the phone; a browser never asks for it
 '<script>if(window.PBApp)document.write(\'<script src="native.js"><\\/script>\')</script>'
 f'<script defer src="tools.js?v={h8(tools)}"></script>'
 '<link rel="manifest" href="manifest.webmanifest"><link rel="icon" href="icon-192.png"><link rel="apple-touch-icon" href="icon-192.png"><meta name="theme-color" content="#2447f0"><meta property="og:title" content="Pocket Bench"><meta property="og:description" content="Free tools for PDFs, photos, money, study and everyday jobs.">')
wr(D+'/index.html',web);wr(D+'/404.html',rd('scripts/templates/404.html'));wr(D+'/README.md',rd('scripts/templates/README.md'));wr(D+'/LICENSES.txt',rd('assets/LICENSES.txt'))
for s in(192,512):shutil.copyfile(f'{R}/assets/icon-{s}.png',f'{D}/icon-{s}.png')
wr(D+'/manifest.webmanifest',json.dumps({'name':'Pocket Bench','short_name':'Pocket Bench','start_url':'./','scope':'./','display':'standalone','background_color':'#2447f0','theme_color':'#2447f0','description':'Free tools for PDFs, photos, money, study and everyday jobs.','icons':[{'src':f'icon-{s}.png','sizes':f'{s}x{s}','type':'image/png','purpose':p} for s in(192,512) for p in('any','maskable')]},indent=1)+'\n')
wr(D+'/_headers',one(rd('scripts/templates/_headers'),'%%HEADERS%%','\n'.join(f'  {k}: {x}' for k,x in HD.items())));wr(D+'/.htaccess',one(rd('scripts/templates/htaccess'),'%%HEADERS%%','\n'.join(f'Header set {k} "{x}"' for k,x in HD.items())))
wr(D+'/android/version.json','{"version": null}\n') # the release pipeline puts the real one here
files=sorted(os.path.relpath(os.path.join(r,f),D) for r,_,fs in os.walk(D) for f in fs)
cache=h8(''.join(f+sha(open(D+'/'+f,'rb').read()) for f in files if not f.startswith('android/')).encode())
core=['./','./index.html','./tools.js','./more.js','./manifest.webmanifest','./icon-192.png'];early=['figtree-latin-wght-normal.woff2','pdf.js','pdf.worker.js','pdf-lib.js','qrcode.js']
sw=rd('src/sw.src.js')
for k,x in{'V':cache,'CORE':J(core),'MORE':J(early),'H':J(H),'ISO':J([[k,x] for k,x in HD.items() if k.startswith('Cross')])}.items():sw=one(sw,f'%%{k}%%',x)
wr(D+'/sw.js',sw)

# ---------- checks: nothing missing, nothing unused, every script parses, every server line has the right shape ----------
src=''.join(S.values());have=set(libs);named=set(re.findall(r"'((?:ort|bg|face|ocr|tesseract|demos)[\w-]*\.js)'",src))|{'ocr-eng.js','ocr-hin.js'}|set(re.findall(r"\['([\w.-]+\.js)','",src))|set(re.findall(r"lib/([\w.-]+\.js)",src))|set(re.findall(r"part\('([\w.-]+\.js)'",src))|set(re.findall(r"url\(lib/([^)]+)\)",rd('assets/fonts.css')))
assert named==have,('missing',named-have,'unused',have-named);assert all(m in have for m in early) and all(os.path.exists(D+'/'+c) for c in core)
for f in [D+'/tools.js',D+'/more.js',D+'/sw.js',R+'/app/native.js']+[f'{R}/src/{x}' for x in ALL]:
    q=subprocess.run(['node','--check',f],capture_output=True,text=True);assert q.returncode==0,q.stderr[:500]
for l in open(D+'/.htaccess').read().split('\n'):
    assert not l.strip() or l.startswith('#') or re.fullmatch(r'</?(IfModule|FilesMatch)( [^<>]+| "[^"]+")?>|AddType [\w.+-]+/[\w.+-]+ \.\w+|AddOutputFilterByType DEFLATE( [\w.+-]+/[\w.+-]+)+|Header set [\w-]+ "[^"]+"|ErrorDocument 404 /404\.html',l),('.htaccess line',l)
for l in open(D+'/_headers').read().split('\n'):assert not l or l.startswith('#') or re.fullmatch(r'/\S*|  [\w-]+: \S.*',l),('_headers line',l)
def pack(z,root,names):
    """A ZIP with fixed times and order, so equal content gives an equal file."""
    with zipfile.ZipFile(z,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as o:
        for f in names:
            i=zipfile.ZipInfo(f,tuple(map(int,VER['date'].split('-')))+(0,0,0));i.compress_type=zipfile.ZIP_DEFLATED;i.external_attr=0o644<<16;o.writestr(i,open(root+'/'+f,'rb').read())
pack(OUT+'/pocket-bench-site.zip',D,sorted(files+['sw.js']))
print(f"website {v}, {day}: {len(files)+1} files, {sum(os.path.getsize(D+'/'+f) for f in files)/1e6:.1f} MB, fonts used: {sum(f.endswith('.woff2') for f in named)} of {sum(f.endswith('.woff2') for f in libs)}")
print(sha(open(OUT+'/pocket-bench-site.zip','rb').read()),'pocket-bench-site.zip')
