// Prints the names, search words and file kinds of every tool that lives in more.js, without a browser.
// The tool files only build text while they load, so a stand-in that answers every call with '' is enough.
import fs from 'node:fs';import vm from 'node:vm';import path from 'node:path';
const S=path.join(path.dirname(new URL(import.meta.url).pathname),'..','src');
const any=()=>new Proxy(function(){},{get:(t,k)=>k===Symbol.toPrimitive?()=>'':k===Symbol.iterator?[][Symbol.iterator]:k==='then'?undefined:any(),apply:()=>'',construct:()=>any(),set:()=>true});
const kit={},X=new Proxy({},{get:(t,k)=>k in t?t[k]:any(),set:(t,k,v)=>(t[k]=v,true)});
const box={document:any(),navigator:{userAgent:'',language:'en'},matchMedia:()=>({matches:false}),localStorage:any(),addEventListener(){},setTimeout(){},console,Intl,URL,Blob:any(),OffscreenCanvas:any(),performance,location:{hash:'',href:'https://localhost/'}};box.window=box.self=box.top=box;vm.createContext(box);
for(const f of['tools','tools2','tools3','tools4','tools5'])vm.runInContext(fs.readFileSync(`${S}/${f}.js`,'utf8'),box,{filename:f+'.js'});
const M=new Map,late=new Set(box.MORE5?[]:[]);for(const k of['MORE','MORE2','MORE3','MORE4'])for(const t of box[k](X))M.set(t.id,t);
for(const m of fs.readFileSync(`${S}/tools5.js`,'utf8').matchAll(/\{id:'([\w-]+)',c:'/g))M.delete(m[1]);
const want=['id','c','n','d','k','a'],out=[...M.values()].map(t=>Object.fromEntries(want.filter(k=>t[k]!==undefined).map(k=>[k,t[k]])));
for(const t of out)for(const k of['id','c','n','d','k'])if(typeof t[k]!=='string'||(k!=='k'&&!t[k])||/undefined|\[object|NaN/.test(t[k]))throw Error(`tool ${t.id}: ${k} is not plain text`);
process.stdout.write(JSON.stringify(out));
