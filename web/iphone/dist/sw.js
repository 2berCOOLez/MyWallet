const CACHE = 'mywallet-shell-v2';
const ASSETS = ['./','./index.html','./styles.css','./app.js','./data.js','./stores.js','./vendor/bwip-js.min.js','./vendor/zxing-browser.min.js','./manifest.webmanifest','./icon.svg','./wallet.svg','./icon-180.png','./icon-192.png','./icon-512.png'];
self.addEventListener('install',event => { event.waitUntil(caches.open(CACHE).then(async cache => {
  // Do not cache a hosting sign-in redirect as the wallet shell.
  for (const path of ASSETS) { const response = await fetch(new Request(path,{cache:'reload'})); if (!response.ok || response.redirected) throw new Error('Shell unavailable'); await cache.put(path,response); }
  await self.skipWaiting();
})); });
self.addEventListener('activate',event => { event.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(k => k.startsWith('mywallet-shell-') && k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())); });
self.addEventListener('fetch',event => {
  if (event.request.method !== 'GET' || new URL(event.request.url).origin !== self.location.origin) return;
  if (event.request.mode === 'navigate') {
    event.respondWith(fetch(event.request).catch(async () => (await caches.open(CACHE)).match('./index.html')));
  } else {
    event.respondWith(caches.open(CACHE).then(async cache => (await cache.match(event.request)) || fetch(event.request)));
  }
});
