#!/usr/bin/env python3
"""Fails when the website, the apps and their settings no longer match.
usage: python3 scripts/check.py                    after scripts/build.py
       python3 scripts/check.py <apk, zip or folder> ...   also compares those, file by file, with the website
       python3 scripts/check.py --lock             after changing lib/ or the licences on purpose"""
import hashlib,json,os,re,subprocess,sys,tempfile,zipfile
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));S=R+'/dist/site';sys.path.insert(0,R+'/scripts');import www
sha=lambda b:hashlib.sha256(b).hexdigest();rd=lambda p:open(p,'rb').read();bad=[]
def ok(good,text):
    print(('ok    ' if good else 'WRONG ')+text);bad.extend([] if good else [text])
def tree(d,skip=()):return{os.path.relpath(os.path.join(r,f),d).replace(os.sep,'/'):sha(rd(os.path.join(r,f))) for r,ds,fs in os.walk(d) for f in fs if f not in skip}
LOCK=R+'/lib.lock.json';now={**{'lib/'+k:v for k,v in tree(R+'/lib').items()},'assets/LICENSES.txt':sha(rd(R+'/assets/LICENSES.txt'))}
if sys.argv[1:]==['--lock']:
    open(LOCK,'w').write(json.dumps(dict(sorted(now.items())),indent=1)+'\n');print('locked',len(now),'files');sys.exit()

# 1. the libraries and models are the ones that were reviewed
want=json.load(open(LOCK));ok(now==want,f'{len(want)} libraries, models, fonts and licences match lib.lock.json'+(''.join('\n        '+k for k in sorted(set(now)|set(want)) if now.get(k)!=want.get(k))))
# 2. the same source gives the same website
with tempfile.TemporaryDirectory() as t:
    q=subprocess.run([sys.executable,R+'/scripts/build.py',t],capture_output=True,text=True);ok(q.returncode==0 and tree(t+'/site')==tree(S),'a second build gives the same website'+('' if q.returncode==0 else ': '+q.stderr[-300:]))
# 3. one set of security headers in every place that sends them
H=json.load(open(R+'/src/headers.json'));t=open(S+'/_headers').read();b=re.search(r'^/\*\n((?:  .+\n)+)',t,re.M)[1]
ok(dict(l.strip().split(': ',1) for l in b.splitlines())==H,'_headers matches src/headers.json')
ha=open(S+'/.htaccess').read();ok({k:v for k,v in re.findall(r'^Header set ([\w-]+) "([^"]+)"$',ha,re.M) if k!='Cache-Control'}==H,'.htaccess matches src/headers.json')
iso=json.loads(re.search(r'ISO=(\[\[.*?\]\]);',open(S+'/sw.js').read())[1]);ok(dict(iso)=={k:v for k,v in H.items() if k.startswith('Cross')},'sw.js matches src/headers.json')
ok('AddType application/wasm .wasm\n' in ha and '/*.wasm\n  Content-Type: application/wasm\n' in t and '"wasm", "application/wasm"' in open(R+'/app/shared/java/app/pocketbench/Shell.java').read(),'application/wasm is set for .wasm in all three places')
# 4. the apps hold the website's own files
def compare(name,get,names):
    kind='full' if 'lib/ort-threads.js' in names else 'light';need=set(www.SAME)|{'lib/'+f for f in os.listdir(S+'/lib') if f not in www.DROP[kind]};diff=[f for f in sorted(need) if f not in names or sha(get(f))!=sha(rd(S+'/'+f))]
    extra=sorted(n for n in names if n not in need and n not in('native.js','headers.txt','cordova.js','cordova_plugins.js') and not n.endswith('/'))
    ok(not diff and not extra,f'{name}: {len(need)} files are identical to the website ({kind})'+''.join('\n        differs: '+f for f in diff)+''.join('\n        not expected: '+f for f in extra))
    ok('headers.txt' in names and dict(l.split(': ',1) for l in get('headers.txt').decode().splitlines())==H,f'{name}: headers.txt matches src/headers.json')
    ok(re.sub(rb"SITE='[^']*'",b"SITE='%%SITE%%'",get('native.js'))==rd(R+'/app/native.js'),f'{name}: native.js matches app/native.js')
for p in sys.argv[1:]:
    if os.path.isdir(p):compare(p,lambda f:rd(p+'/'+f),set(tree(p)))
    else:
        z=zipfile.ZipFile(p);pre='assets/public/' if any(n.startswith('assets/public/') for n in z.namelist()) else 'base/assets/public/';compare(os.path.basename(p),lambda f:z.read(pre+f),{n[len(pre):] for n in z.namelist() if n.startswith(pre)})
# 5. both apps receive the same kinds of files
share=re.sub(r'\s+',' ',open(R+'/app/share-filters.xml').read()).strip();ok(share in re.sub(r'\s+',' ',open(R+'/app/android/app/src/main/AndroidManifest.xml').read()),'the full app has the filters of share-filters.xml')
for f in('app/light/AndroidManifest.xml','app/android/app/src/main/AndroidManifest.xml'):
    m=re.sub(r'<!--.*?-->','',open(R+'/'+f).read(),flags=re.S);ok(all('tools:node="remove"' in x for x in re.findall(r'<uses-permission[^>]*INTERNET[^>]*>',m)),f'{f} does not ask for the internet')
# 6. versions and secrets
v=json.load(open(R+'/VERSION.json'));ok(1000<=v['lightCode']<2000<=v['appCode'] and re.fullmatch(r'\d+\.\d+\.\d+',v['app']) and re.fullmatch(r'\d+\.\d+\.\d+',v['light']) is not None,'VERSION.json is in order')
SKIP={'node_modules','.git','dist','build','.gradle','www','assets/public'}
keys=[os.path.join(r,f) for r,ds,fs in os.walk(R) if not SKIP&set(os.path.relpath(r,R).split(os.sep)) for f in fs if re.search(r'\.(jks|keystore|p12|pem)$',f)];ok(not keys,'no signing key is in the project'+''.join('\n        '+k for k in keys))
sys.exit(f'{len(bad)} checks failed' if bad else 0)
