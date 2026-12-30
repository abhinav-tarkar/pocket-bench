#!/usr/bin/env python3
"""Writes the version.json that the website reads.
usage: python3 scripts/version.py light|full <apk> <address of the apk, or its file name when it sits beside version.json>"""
import hashlib,json,os,sys
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
def make(kind,apk,url):
    v=json.load(open(R+'/VERSION.json'));b=open(apk,'rb').read()
    return{'version':v['app' if kind=='full' else 'light'],'versionCode':v['appCode' if kind=='full' else 'lightCode'],'apkUrl':url,'sizeBytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'minSdk':v['minSdk'],'multicore':kind=='full','date':v['date']}
if __name__=='__main__':print(json.dumps(make(*sys.argv[1:4]),indent=1))
