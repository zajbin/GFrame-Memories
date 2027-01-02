/* GWeb Memories service worker.
   Only the app shell is cached so modern browsers can install GWeb as an app.
   Album HTML, relay responses and Google Photos images are never cached here. */
var CACHE = 'gweb-shell-2.01';
var SHELL = [
  './',
  './index.html',
  './pair.html',
  './pair-lib.js',
  './manifest.webmanifest',
  './icons/gweb-192-v5.png',
  './icons/gweb-512-v5.png',
  './icons/gweb-180-v5.png',
  './icons/gweb-152-v5.png',
  './icons/gweb-120-v5.png'
];

self.addEventListener('install', function (event) {
  event.waitUntil(
    caches.open(CACHE).then(function (cache) { return cache.addAll(SHELL); })
      .then(function () { return self.skipWaiting(); })
  );
});

self.addEventListener('activate', function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(keys.map(function (key) {
        return key === CACHE ? null : caches.delete(key);
      }));
    }).then(function () { return self.clients.claim(); })
  );
});

self.addEventListener('fetch', function (event) {
  var req = event.request;
  if (req.method !== 'GET') return;

  var url = new URL(req.url);
  if (url.origin !== self.location.origin) return; // album/relay/photos: network only

  /* Network-first for the shell: updates arrive immediately when online,
     while the cached copy still lets the installed app open offline. */
  event.respondWith(
    fetch(req).then(function (res) {
      if (res && res.ok) {
        var copy = res.clone();
        caches.open(CACHE).then(function (cache) { cache.put(req, copy); });
      }
      return res;
    }).catch(function () {
      return caches.match(req, { ignoreSearch: true }).then(function (hit) {
        return hit || caches.match('./index.html');
      });
    })
  );
});
