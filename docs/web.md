# Web, PWA & Hybrid Integration Guide

`updora` on npm is a zero-dependency ES module (`sdks/web/updora.js` + `sdks/web/updora.d.ts`) that shares Updora's **SemVer 2.0.0** rules and JSON manifest format with Android.

Works with:
- Vanilla HTML / JS / TypeScript
- React, Next.js, Vite, Vue, Nuxt, Svelte
- Progressive Web Apps (PWAs with Service Workers)
- Capacitor / Ionic / WebView apps
- Electron & Tauri desktop apps

## 1. Install / Copy

```bash
npm install updora
```

Or copy `sdks/web/updora.js` (and `sdks/web/updora.d.ts` for TypeScript) directly into your project. Run tests locally with:

```bash
node --test sdks/web/test.mjs
```

## 2. Check GitHub Releases or a Manifest

```js
import { checkForUpdate, mountUpdateBanner } from "./updora.js";

const result = await checkForUpdate({
  currentVersion: "1.0.0",
  channel: "stable", // or "prerelease"
  manifestUrl: "https://your-site.example/manifest.json",
  // Or check GitHub directly:
  // owner: "your-user",
  // repo: "your-repo",
});

if (result.available) {
  mountUpdateBanner(result.release, {
    title: "Update available",
    actionLabel: "Reload",
    theme: {
      surface: "#141416",
      outline: "#2C2C32",
      onBackground: "#F5F5F7",
      onSurfaceVariant: "#A1A1AA",
      accent: "#FFFFFF",
      onAccent: "#080808",
    },
    onUpdate: () => window.location.reload(),
  });
}
```

## 3. Dual-Channel Manifest Format

One JSON file can serve **both** Android and Web across `stable` and `prerelease` channels (see `shared/manifest.schema.json`):

```json
{
  "channels": {
    "stable": {
      "version": "1.2.0",
      "tag": "v1.2.0",
      "prerelease": false,
      "created_at": "2026-12-23T00:00:00Z",
      "page_url": "https://github.com/you/app/releases/tag/v1.2.0",
      "platforms": {
        "android": {
          "url": "https://github.com/you/app/releases/download/v1.2.0/app.apk",
          "file_name": "app.apk",
          "size": 2400000,
          "sha256": "..."
        },
        "web": {
          "url": "https://your-site.example",
          "reload_required": true
        }
      }
    },
    "prerelease": {
      "version": "1.3.0-beta.1",
      "prerelease": true,
      "platforms": {
        "web": { "url": "https://beta.your-site.example", "reload_required": true }
      }
    }
  }
}
```

Generate a manifest automatically in CI:

```bash
node shared/scripts/manifest.mjs \
  --repo owner/repo \
  --version 1.2.0 \
  --apk dist/app.apk \
  --web-url https://your-site.example \
  --out dist/update-manifest.json
```

## 4. PWA Service Worker Updates

```js
import { registerServiceWorkerUpdates, mountUpdateBanner } from "./updora.js";

registerServiceWorkerUpdates("/sw.js", (reg, worker) => {
  mountUpdateBanner(
    { version: "new", prerelease: false, url: "" },
    {
      title: "New version cached",
      actionLabel: "Refresh",
      onUpdate: () => {
        worker.postMessage({ type: "SKIP_WAITING" });
        window.location.reload();
      },
    }
  );
});
```

## 5. CORS Tip

When hosting `update-manifest.json` on your own domain or CDN, return:

```http
Access-Control-Allow-Origin: *
Cache-Control: public, max-age=60
```

GitHub Releases API and `raw.githubusercontent.com` already allow cross-origin browser requests.
