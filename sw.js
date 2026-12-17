// сначала сеть (чтобы приходили обновления), без сети — сохранённая копия
var C='dolya-tv-v3';
self.addEventListener('install',function(e){e.waitUntil(caches.open(C).then(function(c){return c.add('./')}));self.skipWaiting()});
self.addEventListener('fetch',function(e){if(e.request.mode!=='navigate')return;
  e.respondWith(fetch(e.request).then(function(r){if(r.ok){var x=r.clone();caches.open(C).then(function(c){c.put('./',x)})}return r}).catch(function(){return caches.match('./')}))});
