#!/usr/bin/env python3
"""Copies the finished website into an Android app without changing a byte, and adds the two files that only the app needs.
usage: python3 scripts/www.py light|full <output folder> [https://your-site.example/]   (or set PB_SITE)
  native.js     connects the page to the phone
  headers.txt   the website's security headers, which the app sends with every file
Left out: the graphics-chip engine (all apps) and the several-core engine (light), because the app never asks for them."""
import json,os,shutil,sys,re
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)));S=R+'/dist/site'
DROP={'full':{'ort-gpu.js','ort-gpu-wasm.js'},'light':{'ort-gpu.js','ort-gpu-wasm.js','ort-threads.js'}}
SAME=['index.html','tools.js','more.js','LICENSES.txt','manifest.webmanifest','icon-192.png'] # and lib/*
def main(kind,out,site=''):
    site=site or os.environ.get('PB_SITE','');assert kind in DROP,'light or full';assert not site or re.fullmatch(r'https://[\w.-]+(/[\w./-]*)?/',site),'the site address must start with https:// and end with /'
    assert os.path.exists(S+'/index.html'),'run scripts/build.py first'
    if os.path.isdir(out):
        assert not os.listdir(out) or os.path.exists(out+'/headers.txt'),f'{out} is not a folder that this script made';shutil.rmtree(out)
    os.makedirs(out+'/lib')
    for f in SAME:shutil.copyfile(f'{S}/{f}',f'{out}/{f}')
    for f in sorted(os.listdir(S+'/lib')):
        if f not in DROP[kind]:shutil.copyfile(f'{S}/lib/{f}',f'{out}/lib/{f}')
    t=open(R+'/app/native.js',encoding='utf-8').read();assert t.count('%%SITE%%')==1
    open(out+'/native.js','w',encoding='utf-8',newline='\n').write(t.replace('%%SITE%%',site))
    open(out+'/headers.txt','w',newline='\n').write(''.join(f'{k}: {v}\n' for k,v in json.load(open(R+'/src/headers.json')).items()))
    print(kind,'app files:',round(sum(os.path.getsize(os.path.join(r,f)) for r,_,fs in os.walk(out) for f in fs)/1e6,1),'MB')
if __name__=='__main__':main(*sys.argv[1:])
