# The site

Plain static files. Nothing to build, nothing to install.

```
index.html        the whole page (one page, sections switched in JS)
css/style.css     all styles
js/app.js         menu rendering, search, cart, WhatsApp ordering
data/menu.js      the content: brand, menu, offers, platters
data/*.json       the same documents as plain JSON (what the app uploads)
assets/           photos, the logo, the favicon, and the self-hosted fonts
tools/stamp.js    bumps the cache-busting version on each publish
build.txt         the build stamp of the deployed copy
```

`data/menu.js` is the only file you need to touch to change the content by hand. It is a JSON document assigned to `window.NAJASHI_MENU` so the page can load it with a `<script>` tag.

Prices are in Egyptian pounds. `"price": null` shows the dish without a price.

The menu in this copy is empty on purpose: the owner fills it from the app, and the deployed site currently has no items.
