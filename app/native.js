// Runs only inside the Android app, before the website's own script. It connects the page to the phone through window.PBApp.
(()=>{const A=window.PBApp;if(!A)return;const N=window.PB_NATIVE=JSON.parse(A.info()),root=document.documentElement,SITE='%%SITE%%';
const dark=d=>{root.dataset.theme=d?'dark':'light'};dark(N.dark);
window.MORENATIVE=(X,H)=>{const{$,say,toast}=X,ml=X.ml;let news={made:0,last:''};try{news=Object.assign(news,JSON.parse(localStorage.getItem('pb-app')))}catch{}

// ---------- colours behind the status bar ----------
const bars=()=>{const m=getComputedStyle(document.body).backgroundColor.match(/[\d.]+/g).slice(0,3).map(Number);A.bars('#'+m.map(v=>Math.round(v).toString(16).padStart(2,'0')).join(''),m[0]*.3+m[1]*.59+m[2]*.11>140)};
new MutationObserver(bars).observe(root,{attributes:true,attributeFilter:['data-mode','data-theme']});bars();window.PB_DARK=d=>dark(d);

// ---------- news for the widget: one short line of text, sent when a tool opens or a file is saved ----------
let sent='';const tell=()=>{const s=JSON.stringify({last:news.last,made:news.made,ai:'AI tools built in'});if(s===sent)return;sent=s;try{localStorage.setItem('pb-app',s)}catch{}A.state(s)};
addEventListener('hashchange',()=>setTimeout(()=>{const t=H.tool();if(t)news.last=t.n;tell();$('nsv')?.remove()},400));tell();

// ---------- saving, in pieces so that large videos do not fill the memory ----------
let allow=null;window.PB_ALLOW=ok=>{allow?.(ok);allow=null};
const b64=b=>new Promise((ok,no)=>{const r=new FileReader;r.onload=()=>ok(r.result.slice(r.result.indexOf(',')+1));r.onerror=()=>no(r.error);r.readAsDataURL(b)});
const BIT=768*1024;H.saver({where:' in Downloads, in the Pocket Bench folder',save:async({filename,data})=>{const blob=data instanceof Blob?data:new Blob([data]);$('nsv')?.remove();let r=A.saveBegin(filename);
 if(r==='ask'){const ok=await new Promise(y=>allow=y);r=ok?A.saveBegin(filename):'no:Pocket Bench needs permission to save files.'}
 if(!r.startsWith('id:'))throw Error(r.slice(3)||'The file could not be saved.');const id=r.slice(3);
 try{for(let at=0;at<blob.size;at+=BIT)if(!A.saveChunk(id,await b64(blob.slice(at,at+BIT))))throw Error('The phone ran out of space.')}catch(e){A.saveCancel(id);throw e}
 const u=A.saveEnd(id,String(blob.size));if(!u)throw Error('The file was not saved completely. Check the free space.');
 news.made++;tell();if(u.startsWith('content://'))setTimeout(()=>{const d=document.createElement('div');d.id='nsv';d.className='bar';d.innerHTML='<button type="button">Open it</button><button type="button">Share it</button>';const[o,s]=d.children;o.onclick=()=>A.open(u);s.onclick=()=>A.share(JSON.stringify([u]));$('nsv')?.remove();$('msg')?.after(d)},0)}});
X.clip=async t=>A.copy(t);

// ---------- files sent from other apps ----------
window.PB_INBOX=async()=>{let L=[];try{L=JSON.parse(A.inbox())}catch{}if(!L.length)return;const F=[];for(const f of L){if(f.size>5e8){toast('That file is too large for this app',1);continue}try{const r=await fetch(`/_in/${f.n}`,{cache:'no-store'});if(!r.ok)throw 0;const b=await r.blob();if(b.size)F.push(new File([b],f.name,{type:f.type&&f.type!=='application/octet-stream'?f.type:''}))}catch{}}A.inboxDone();if(F.length)H.take(F);else toast('That file could not be opened',1)};PB_INBOX();

// ---------- back button, memory and restarts ----------
window.PB_BACK=()=>H.closed();
// 15: the phone is very short of memory while the app is in use. 40 and above: the app is in the background.
window.PB_TRIM=level=>{if(level===15)ml.lite=true;if((level===15||level>=40)&&!document.querySelector('.aistop'))ml.end()};
if(N.crash){ml.lite=true;setTimeout(()=>toast('Android restarted the page to free memory. Try a smaller file.',1),600)}

// ---------- app facts in the footer ----------
const p=document.createElement('p');p.textContent=`App version ${N.version}. This app has no internet permission. `;if(/^https:/.test(SITE)){const a=document.createElement('a');a.href=`${SITE}?app=${N.code}#android`;a.textContent='Look for a newer version';p.append(a)}document.querySelector('footer .in')?.append(p)}})();
