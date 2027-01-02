/* network first, cached copy when offline */
const CACHE = "harianku-6";
const FILES = ["/", "/style.css", "/app.js", "/push.js", "/icon.svg", "/manifest.webmanifest", "/fonts/grotesk.woff2", "/fonts/jakarta.woff2"];
self.addEventListener("install", e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(FILES)).then(() => self.skipWaiting())));
self.addEventListener("activate", e => e.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(key => key.startsWith("harianku-") && key !== CACHE).map(key => caches.delete(key)))).then(() => self.clients.claim())));
self.addEventListener("fetch", e => {
  if (e.request.method !== "GET" || new URL(e.request.url).origin !== location.origin || new URL(e.request.url).pathname.startsWith("/api/")) return;
  e.respondWith(fetch(e.request).then(r => {
    if (r.ok) { const copy = r.clone(); caches.open(CACHE).then(c => c.put(e.request, copy)); }
    return r;
  }).catch(() => caches.match(e.request)));
});
self.addEventListener("notificationclick", e => {
  e.notification.close();
  e.waitUntil(self.clients.matchAll({ type: "window" }).then(w => w[0] ? w[0].focus() : self.clients.openWindow("/#tasks")));
});
self.addEventListener("push", e => {
  let n = {};
  try { n = e.data.json(); } catch { /* show a generic reminder */ }
  e.waitUntil(self.registration.showNotification(n.title || "Harianku", { body: n.body || "Cek tugasmu.", tag: n.tag, icon: "/icon.svg", vibrate: [200, 100, 200], renotify: !!n.tag }));
});
