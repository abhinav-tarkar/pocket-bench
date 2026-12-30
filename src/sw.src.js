// Keeps Pocket Bench working offline. Written by the build: V changes with the pages, H holds a fingerprint of each library file.
const V='pb-%%V%%',LIBS='pb-lib',CORE=%%CORE%%,MORE=%%MORE%%,H=%%H%%,ISO=%%ISO%%;
// hosts that cannot set headers (such as GitHub Pages) still get cross-origin isolation from here, from the second visit on
const iso=r=>{if(!r||r.type==='opaque'||r.status===0||ISO.every(([k])=>r.headers.has(k)))return r;const h=new Headers(r.headers);for(const[k,v]of ISO)h.set(k,v);return new Response(r.body,{status:r.status,statusText:r.statusText,headers:h})};
const key=f=>new URL('./lib/'+f+'?v='+H[f],self.registration.scope).href;
// one library file: from the cache if its fingerprint matches, otherwise from the network. A full disk never breaks the tool.
const part=async(f,req,ev)=>{const c=await caches.open(LIBS),k=key(f),h=await c.match(k);if(h)return h;const r=await fetch(req||k);if(r.ok){const w=c.put(k,r.clone()).catch(()=>{});if(ev)ev.waitUntil(w);else await w}return r};
self.addEventListener('install',e=>e.waitUntil(caches.open(V).then(c=>c.addAll(CORE.map(u=>new Request(u,{cache:'no-cache'})))).then(()=>self.skipWaiting())));
// an update removes old pages and changed libraries only, so unchanged ones are not downloaded again
self.addEventListener('activate',e=>e.waitUntil((async()=>{for(const k of await caches.keys())if(k.startsWith('pb-')&&k!==V&&k!==LIBS)await caches.delete(k);const c=await caches.open(LIBS),ok=new Set(Object.keys(H).map(key));for(const r of await c.keys())if(!ok.has(r.url))await c.delete(r);await self.clients.claim()})()));
self.addEventListener('message',e=>{if(e.data==='more')e.waitUntil((async()=>{for(const f of MORE)await part(f).catch(()=>{})})());
 if(e.data==='all')e.waitUntil((async()=>{const F=Object.keys(H).filter(f=>!f.startsWith('ort-gpu')),c=await caches.open(LIBS);let n=0,bad=0;for(const f of F){await part(f).catch(()=>{});if(!await c.match(key(f)))bad++;e.ports[0]?.postMessage([++n,F.length,bad])}})())});
self.addEventListener('fetch',e=>{const u=new URL(e.request.url);if(e.request.method!=='GET'||u.origin!==location.origin||u.searchParams.has('net')||/\/android\/[^/]*$/.test(u.pathname))return;/* the app download is never kept here */const f=u.pathname.split('/lib/')[1];
 if(f&&H[f]&&!e.request.headers.has('range'))return e.respondWith(part(f,e.request,e).then(iso));
 e.respondWith((async()=>{const h=await(await caches.open(V)).match(e.request,{ignoreSearch:true});if(h)return iso(h);try{return iso(await fetch(e.request))}catch(x){if(e.request.mode==='navigate')return iso(await caches.match('./index.html'))||Response.error();throw x}})())});
