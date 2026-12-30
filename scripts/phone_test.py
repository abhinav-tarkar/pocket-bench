#!/usr/bin/env python3
"""Installs both apps on a connected phone or emulator and uses them as a person would.
usage: python3 scripts/phone_test.py <light.apk> <full.apk> <folder for screenshots>
Both must be signed with the same key. It needs adb. Turn on USB debugging for a real phone."""
import os,re,subprocess,sys,time,xml.etree.ElementTree as ET
P='app.pocketbench';LIGHT,FULL,SHOTS=sys.argv[1:4];os.makedirs(SHOTS,exist_ok=True)
def adb(*a,ok=True,raw=False,secs=120):
    try:r=subprocess.run(['adb',*a],capture_output=True,timeout=secs)
    except subprocess.TimeoutExpired:
        if ok:stop(f"adb {' '.join(a)[:120]} did not answer in {secs} s")
        return b'' if raw else ''
    if ok and r.returncode:stop(f"adb {' '.join(a)[:120]}: {(r.stdout+r.stderr).decode(errors='replace')[-600:]}")
    return r.stdout if raw else r.stdout.decode(errors='replace')
def stop(why):
    """Ends the test with what is needed to understand it: a picture, what is in front, and the phone's own log."""
    shot('stopped');log=adb('logcat','-d','-v','brief',ok=False,secs=40).splitlines()
    want=re.compile(r'pocketbench|chromium|WebView|AndroidRuntime|ANR|am_anr|Watchdog|lowmemory',re.I);print('--- log');print('\n'.join(l[:300] for l in [x for x in log if want.search(x)][-60:]))
    print('--- in front:',re.findall(r'(?:topResumedActivity|mCurrentFocus|ResumedActivity)[^\n]*',adb('shell','dumpsys','activity','activities',ok=False,secs=40))[:3]);print('--- web view:',WV);raise SystemExit(why)
WV='unknown'
def shot(n):open(f'{SHOTS}/{n}.png','wb').write(adb('exec-out','screencap','-p',raw=True,ok=False,secs=40))
def nodes():
    adb('shell','rm','-f','/sdcard/w.xml',ok=False,secs=40);adb('shell','uiautomator','dump','/sdcard/w.xml',ok=False,secs=60);t=adb('exec-out','cat','/sdcard/w.xml',ok=False,secs=40)
    try:return[(((n.get('text') or '')+' '+(n.get('content-desc') or '')).strip(),n.get('bounds')) for n in ET.fromstring(t[t.index('<'):]).iter('node')]
    except(ValueError,ET.ParseError):return[]
def alive():
    log=adb('logcat','-d','-b','crash',ok=False)
    if P in log:stop('The app crashed:\n'+log[-3000:])
def wait(want,secs,what):
    end=time.time()+secs
    while time.time()<end:
        for t,b in nodes():
            if re.search(want,t):return t,b
        alive();time.sleep(1.5)
    stop(f'Not seen after {secs} s: {what}. On screen: {[t for t,_ in nodes() if t][:40]}')
def tap(b):
    x0,y0,x1,y1=map(int,re.findall(r'\d+',b));adb('shell','input','tap',str((x0+x1)//2),str((y0+y1)//2))
def go(tool):adb('shell','am','start','-a','android.intent.action.VIEW','-d',f'pocketbench://tool/{tool}',P)
def info(k):return re.search(rf'{k}=(\S+(?: \S+)?)',adb('shell','dumpsys','package',P))[1]
def look(name):
    """The app's own check of every kind of tool, run on this device."""
    go('device-check');_,b=wait(r'^Run the check$',90,'the button of “Check this device”');tap(b)
    t,_=wait(r'Everything works on this device|checks did not pass',240,'the result of the check');shot(name+'-check');alive()
    if 'did not pass' in t:stop(f"{t}: {[x for x,_ in nodes() if x]}")
    print(name,'passed its own check')

adb('wait-for-device');adb('shell','settings','put','global','airplane_mode_on','1',ok=False);adb('shell','cmd','connectivity','airplane-mode','enable',ok=False)
adb('uninstall',P,ok=False);adb('logcat','-c','-b','all',ok=False)
m=re.search(r'Current WebView package[^:]*: \(([\w.]+), ([\d.]+)\)',adb('shell','dumpsys','webviewupdate',ok=False));WV=m[1]+' '+m[2] if m else 'unknown';print('web view:',WV)
adb('install',LIGHT);print('light app installed, with the phone in flight mode')
if m and int(m[2].split('.')[0])<92: # too old for the page: people must see what to do, not an empty screen
    for f,n in((LIGHT,'light'),(FULL,'full')):
        adb('install','-r',f);go('device-check');wait(r'Android needs an update|needs a newer|not supported|Please update',90,'the message about the old web view');shot(n+'-old');alive();print(n,'explains that Android System WebView must be updated')
    sys.exit()
look('light')
go('image-text');wait('Copy text from a picture',30,'the text reader, opened by a link');shot('light-reader')
adb('shell','input','keyevent','KEYCODE_BACK');time.sleep(2);alive()
adb('shell','cmd','uimode','night','yes',ok=False);time.sleep(3);shot('light-dark');alive()
first,code=info('firstInstallTime'),int(info('versionCode').split()[0])
adb('install','-r',FULL);new=int(info('versionCode').split()[0]);assert new>code and info('firstInstallTime')==first,('the update did not keep the installed app',code,new);print('updated in place from',code,'to',new)
adb('shell','am','force-stop',P);look('full')
adb('shell','am','send-trim-memory',P,'RUNNING_CRITICAL',ok=False);time.sleep(3);alive()
adb('shell','input','keyevent','KEYCODE_HOME');adb('shell','am','start','-n',f'{P}/.MainActivity');time.sleep(2);shot('full-again');alive()
w=adb('shell','dumpsys','appwidget');assert f'{P}/{P}.BenchWidget' in w or f'{P}/.BenchWidget' in w,'Android does not list the widget';print('widget is offered to the home screen')
print('all phone checks passed')
