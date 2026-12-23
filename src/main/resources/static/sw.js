// Service worker de AgendeX: permite instalar la app y abrirla sin conexión.
//
// Privacidad: solo se guardan en caché los archivos estáticos (estilos,
// scripts, íconos) y la página "sin conexión". Las páginas con tus contactos
// NUNCA se guardan en el dispositivo: siempre se piden al servidor.
const VERSION = "agendex-v2";
const ESTATICOS = [
  "/offline.html",
  "/css/app.css",
  "/js/app.js",
  "/js/tema.js",
  "/js/offline.js",
  "/vendor/materialize/materialize.min.css",
  "/vendor/materialize/materialize.min.js",
  "/vendor/material-icons/material-icons.css",
  "/vendor/material-icons/material-icons.woff2",
  "/images/icono-192.png",
  "/images/contactos.png",
];

self.addEventListener("install", function (evento) {
  evento.waitUntil(
    caches.open(VERSION).then(function (cache) {
      return cache.addAll(ESTATICOS);
    }).then(function () {
      return self.skipWaiting();
    })
  );
});

self.addEventListener("activate", function (evento) {
  evento.waitUntil(
    caches.keys().then(function (claves) {
      return Promise.all(claves.filter(function (k) {
        return k !== VERSION;
      }).map(function (k) {
        return caches.delete(k);
      }));
    }).then(function () {
      return self.clients.claim();
    })
  );
});

function esEstatico(url) {
  return url.origin === self.location.origin &&
    /^\/(css|js|vendor|images)\//.test(url.pathname);
}

self.addEventListener("fetch", function (evento) {
  const peticion = evento.request;
  if (peticion.method !== "GET") {
    return;
  }
  const url = new URL(peticion.url);
  if (esEstatico(url)) {
    // Estáticos: primero la caché, y se actualiza en segundo plano.
    evento.respondWith(
      caches.open(VERSION).then(function (cache) {
        return cache.match(peticion).then(function (guardada) {
          const red = fetch(peticion).then(function (respuesta) {
            if (respuesta.ok) {
              cache.put(peticion, respuesta.clone());
            }
            return respuesta;
          }).catch(function () {
            return guardada;
          });
          return guardada || red;
        });
      })
    );
    return;
  }
  if (peticion.mode === "navigate") {
    // Páginas: siempre a la red; sin conexión, la página de aviso.
    evento.respondWith(
      fetch(peticion).catch(function () {
        return caches.match("/offline.html");
      })
    );
  }
});
