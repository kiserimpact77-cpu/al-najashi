# مطعم النجاشي — the site and the app that edits it

The restaurant's website, and the Android app its owner uses to change it from his phone.

Two folders, one job. `site/` is the website: plain static files, hosted free on Neocities. `android/` is a small control app that rewrites those files through the Neocities API. There is no server, no database, no hosting bill and no build service. The app uploads the files directly, so an edit is live in seconds.

**Live site:** https://najashi-dalga.neocities.org/

## How the two fit together

The website has no backend. Its whole content lives in `data/menu.js`, a JSON document the page reads with a script tag. To change the site by hand you edit that one file and upload it.

The app does the same thing without a laptop. It keeps that document in `SharedPreferences` on the phone and draws every screen from it: the menu, the offers, the platters, the site settings. On save it regenerates `data/menu.js`, `data/menu.json`, `data/site.json`, `data/offers.json` and `data/feasts.json`, then uploads them to `https://neocities.org/api/upload` with the site's API key in an `Authorization: Bearer` header. It lists and deletes files through the same API, which is what the site-files screen does.

The key is typed once on first run and stays on the device. There is no account system, no sync and nothing in between.

## Screenshots

| Site, desktop | Site, phone |
| --- | --- |
| ![site on desktop](screenshots/site-desktop.png) | ![site on a phone](screenshots/site-mobile.png) |

| App, home | App, menu |
| --- | --- |
| ![app home](screenshots/app-home.png) | ![app menu](screenshots/app-menu.png) |

The full twelve-screen set: [screenshots/app-all-screens.png](screenshots/app-all-screens.png). More in [`screenshots/`](screenshots): the drawer, a menu item being edited, the live site's gallery band.

These are renders of the real code and captures of the live URL, not mockups.

## What's in here

```
site/           the website
  index.html      one page, sections switched in JS
  css/style.css   all styles
  js/app.js       menu rendering, search, cart, WhatsApp ordering
  data/menu.js    the content: brand, menu, offers, platters
  data/*.json     the same documents as plain JSON (what the app uploads)
  assets/         photos, logo, favicon, self-hosted fonts
  build.txt       build stamp of the deployed copy
android/        the control app
  app/            screens and state (MainActivity, Store, Photo, ExportProvider)
  core/           data and site layer (Api, Model, Mirror, SiteHtml, SiteBundle)
  res/ assets/    icon, drawables, artwork
  lib/json.jar    org.json
  build.sh        aapt2 -> javac -> d8 -> zipalign -> apksigner
screenshots/    the images above
```

## The site

Static HTML, CSS and vanilla JavaScript. No framework, no bundler, nothing to install: open `index.html` and it runs. One page with sections; `js/app.js` renders the menu from `data/menu.js`, filters it by search, keeps a cart and builds the order message.

Arabic, right to left, Egyptian colloquial copy. Display face Lalezar, body Cairo, both self-hosted as woff2 under `assets/fonts/`. Prices are in Egyptian pounds. Orders go out over WhatsApp, never through a payment form.

The menu in this copy is empty on purpose. The owner fills it from the app, and the deployed site currently has no items yet.

## The app

Java 8, one activity, no Gradle. Package `com.kaiser.cody`, min SDK 21, target SDK 34, portrait, `Theme.Material.NoActionBar`. The screens are built in code on top of a hand-rolled layout helper, not XML: `MainActivity.show()` swaps the content and the drawer, `header()` builds each screen's top bar. `org.json` is the only dependency, vendored as `lib/json.jar`.

Screens: home, menu, offers, platters, site data and restaurant settings, site files, and a developer screen. All of them edit the same document, and the site-files screen talks to the Neocities API directly.

## Build the app

You need JDK 17, Android SDK build-tools 34.0.0 and platform `android-34`. The paths are set at the top of `build.sh`; edit them for your machine.

```bash
cd android
./build.sh
```

That produces `najashi-control.apk`, signed. Signing needs two things that are **not** in this repository: a keystore at `android/keystore.jks` and its password in `android/.ks_pass` (one line, read by `build.sh`). Bring your own key. Android only installs an update over an existing copy when the signing key matches, so a build with a different key has to be uninstalled first.

## Secrets

Nothing in this repository can sign the app or edit the site. Left out on purpose, and listed in `.gitignore` so it stays out:

- the signing keystore and its password (`keystore.jks`, `*.jks`, `.ks_pass`)
- the Neocities API key and the site's login (`*nckey*`, `*.token`, `.env*`)
- build output and any built APK (`build/`, `out/`, `*.apk`, `*.idsig`, `*.dex`, `*.class`)

The Neocities key is not in the code either. The app asks for it on first run and keeps it on the device.

## Credits

Site, app and artwork for مطعم النجاشي, Dalga, Minya, Egypt.
