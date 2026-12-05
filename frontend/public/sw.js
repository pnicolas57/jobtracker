/*
 * Service worker de la PWA « Job Tracker — CV ».
 *
 * Rôle : rendre le site installable et accélérer l'ouverture. Il ne met en cache QUE l'interface :
 *   - fichiers produits par le build Angular avec une empreinte dans le nom (main-ABC123.js…) :
 *     cache d'abord (leur contenu ne change jamais) ;
 *   - pages et autres fichiers (index.html, icônes, manifeste) : réseau d'abord, cache en secours ;
 *   - API, Swagger, requêtes autres que GET, autres domaines : jamais touchés (toujours le serveur).
 * Après un déploiement, la page suivante charge le nouvel index.html, donc la nouvelle version.
 */
const CACHE = 'jobtracker-v1';

self.addEventListener('install', () => self.skipWaiting());

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  );
});

const NEVER_CACHED = ['/api/', '/v3/', '/swagger-ui', '/actuator'];
const HASHED_FILE = /-[A-Za-z0-9_]{8}\.(js|css)$/; // ex. main-AB12cd34.js, chunk-DLhiVNFP.js

self.addEventListener('fetch', (event) => {
  const request = event.request;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin
      || NEVER_CACHED.some((prefix) => url.pathname.startsWith(prefix))) {
    return; // le navigateur traite la requête normalement
  }
  if (HASHED_FILE.test(url.pathname)) {
    event.respondWith(cacheFirst(request));
  } else if (request.mode === 'navigate') {
    event.respondWith(networkFirst(request, '/index.html'));
  } else {
    event.respondWith(networkFirst(request));
  }
});

async function cacheFirst(request) {
  const cached = await caches.match(request);
  if (cached) {
    return cached;
  }
  const response = await fetch(request);
  if (response.ok) {
    const cache = await caches.open(CACHE);
    await cache.put(request, response.clone());
  }
  return response;
}

async function networkFirst(request, fallback) {
  try {
    const response = await fetch(request);
    if (response.ok) {
      const cache = await caches.open(CACHE);
      await cache.put(fallback ?? request, response.clone());
    }
    return response;
  } catch (err) {
    const cached = await caches.match(fallback ?? request);
    if (cached) {
      return cached;
    }
    throw err;
  }
}
