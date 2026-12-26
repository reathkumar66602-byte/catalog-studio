/* Catalog Studio Web Push Service Worker extension (imported by Workbox sw.js). */

self.addEventListener("push", (event) => {
  let payload = {
    title: "Catalog Studio",
    body: "You have a new update.",
    deepLink: "/dashboard",
    tag: "catalog-studio",
    icon: "/favicon.svg",
    badge: "/favicon.svg",
  };
  if (event.data) {
    try {
      const parsed = event.data.json();
      payload = { ...payload, ...parsed };
    } catch {
      const text = event.data.text();
      if (text) payload.body = text;
    }
  }

  const options = {
    body: payload.body || "",
    icon: payload.icon || "/favicon.svg",
    badge: payload.badge || "/favicon.svg",
    tag: payload.tag || "catalog-studio",
    renotify: true,
    vibrate: [140, 60, 140],
    data: {
      deepLink: payload.deepLink || "/dashboard",
      id: payload.id || "",
      category: payload.category || "GENERAL",
    },
  };

  event.waitUntil(self.registration.showNotification(payload.title || "Catalog Studio", options));
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const rawLink = (event.notification && event.notification.data && event.notification.data.deepLink) || "/dashboard";
  const targetUrl = new URL(rawLink, self.location.origin).href;

  event.waitUntil(
    self.clients.matchAll({ type: "window", includeUncontrolled: true }).then((clientList) => {
      for (const client of clientList) {
        if (client.url.startsWith(self.location.origin) && "focus" in client) {
          if ("navigate" in client) {
            return client.navigate(targetUrl).then((navigated) => (navigated ? navigated.focus() : client.focus()));
          }
          return client.focus();
        }
      }
      if (self.clients.openWindow) {
        return self.clients.openWindow(targetUrl);
      }
      return undefined;
    }),
  );
});
