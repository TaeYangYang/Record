// 데스크톱 앱(PWA) 설치용 서비스 워커.
// 데이터는 항상 서버에서 받아야 하므로 API(/api)는 건드리지 않고,
// 화면 이동 요청만 네트워크 우선으로 처리하되 오프라인일 때 마지막으로 받은 첫 화면을 보여준다.
var CACHE = 'we-notes-shell-v1';

self.addEventListener('install', function (event) {
  self.skipWaiting();
});

self.addEventListener('activate', function (event) {
  event.waitUntil(
    caches.keys().then(function (keys) {
      return Promise.all(
        keys.filter(function (key) { return key !== CACHE; }).map(function (key) { return caches.delete(key); })
      );
    }).then(function () { return self.clients.claim(); })
  );
});

self.addEventListener('fetch', function (event) {
  var request = event.request;
  if (request.method !== 'GET' || request.mode !== 'navigate') return;

  event.respondWith(
    fetch(request)
      .then(function (response) {
        var copy = response.clone();
        caches.open(CACHE).then(function (cache) { cache.put('/', copy); });
        return response;
      })
      .catch(function () {
        return caches.match('/').then(function (cached) {
          return cached || new Response('오프라인 상태입니다. 인터넷 연결을 확인해주세요.', {
            status: 503,
            headers: { 'Content-Type': 'text/plain; charset=utf-8' }
          });
        });
      })
  );
});
