// Service worker do HealthSys (RF22/RNF25): guarda a "casca" do site (HTML, JS e CSS) para que a página
// abra mesmo sem conexão. Os DADOS ficam no localStorage (ver src/offline.js). Pedidos /api/ nunca
// passam por aqui: sempre vão ao servidor (e, sem conexão, a tela usa a fila offline).
const CACHE = 'healthsys-site-v1';

self.addEventListener('install', (evento) => {
  evento.waitUntil(caches.open(CACHE).then((c) => c.addAll(['/', '/index.html'])).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (evento) => {
  evento.waitUntil(
    caches.keys()
      .then((nomes) => Promise.all(nomes.filter((n) => n !== CACHE).map((n) => caches.delete(n))))
      .then(() => self.clients.claim()),
  );
});

self.addEventListener('fetch', (evento) => {
  const pedido = evento.request;
  const url = new URL(pedido.url);
  if (pedido.method !== 'GET' || url.origin !== self.location.origin || url.pathname.startsWith('/api/')) return;

  // Páginas: tenta a rede (versão mais nova); sem conexão, usa a cópia guardada.
  if (pedido.mode === 'navigate') {
    evento.respondWith(
      fetch(pedido)
        .then((resposta) => {
          const copia = resposta.clone();
          caches.open(CACHE).then((c) => c.put('/index.html', copia));
          return resposta;
        })
        .catch(() => caches.match('/index.html')),
    );
    return;
  }

  // Arquivos do site (/assets/... têm o hash no nome, então nunca mudam): usa a cópia, senão baixa e guarda.
  evento.respondWith(
    caches.match(pedido).then((guardado) => guardado || fetch(pedido).then((resposta) => {
      if (resposta.ok) {
        const copia = resposta.clone();
        caches.open(CACHE).then((c) => c.put(pedido, copia));
      }
      return resposta;
    })),
  );
});
