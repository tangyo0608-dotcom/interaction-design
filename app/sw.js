'use strict'
const prefix='fazi-book-ar-'
const name=prefix+'0f7e7cb35447-c8cb2b4a'
const base=self.registration.scope
const files=['index.html','../manifest.webmanifest','../fazi-192.png','../fazi-512.png','story.html'].map(path=>new URL(path,base).href)
self.addEventListener('install',e=>e.waitUntil((async()=>{
 const cache=await caches.open(name)
 await cache.addAll(files.map(url=>new Request(url,{cache:'reload'})))
 await self.skipWaiting()
})()))
self.addEventListener('activate',e=>e.waitUntil((async()=>{
 const keys=await caches.keys()
 await Promise.all(keys.filter(k=>k.startsWith(prefix)&&k!==name).map(k=>caches.delete(k)))
 await self.clients.claim()
})()))
self.addEventListener('fetch',event=>{
 const req=event.request
 if(req.method!=='GET')return
 const u=new URL(req.url)
 const plain=u.origin+u.pathname
 const page=plain===base||plain===files[0]
 if(!page&&!files.includes(plain))return
 const key=page?files[0]:plain
 event.respondWith((async()=>{
  const cache=await caches.open(name)
  const local=await cache.match(key)
  if(!page&&local)return local
  const net=fetch(req,{cache:'no-cache'}).then(async r=>{
   if(r.ok&&!r.redirected&&r.type==='basic'&&(!page||r.headers.get('Content-Type')?.includes('text/html'))){
    try{await cache.put(key,r.clone())}catch{}
   }
   return r.ok?r:local||r
  }).catch(()=>local||Response.error())
  return local?Promise.race([net,new Promise(resolve=>setTimeout(()=>resolve(local),2400))]):net
 })())
})

self.addEventListener('message',event=>{
 if(event.data?.type!=='checkStory'||!event.source)return
 event.waitUntil((async()=>{
  const cache=await caches.open(name)
  const stored=!!(await cache.match(files[0]))&&!!(await cache.match(files[4]))
  event.source.postMessage({type:'storyStatus',stored})
 })())
})
