# updora

Zero-dependency in-app update checker, **SemVer 2.0.0** engine, Conventional Commit classifier, and minimal monochrome update banner for web apps, PWAs, Capacitor, and Electron.

Part of [rugved-danej/updora](https://github.com/rugved-danej/updora) (Android Jetpack Compose + Web sharing one manifest format).

## Install

```bash
npm install updora
```

## Quick Start

```js
import { checkForUpdate, mountUpdateBanner } from "updora";

const res = await checkForUpdate({
  currentVersion: "1.0.0",
  channel: "stable", // or "prerelease"
  // Either check GitHub Releases directly:
  owner: "rugved-danej",
  repo: "my-app",
  // Or point to your own manifest JSON:
  // manifestUrl: "https://example.com/update-manifest.json",
});

if (res.available) {
  mountUpdateBanner(res.release, {
    title: "Update available",
    actionLabel: "Reload",
    onUpdate: () => window.location.reload(),
  });
}
```

## Features

- **Zero dependencies** (works in browsers, Node 18+, Deno, Bun, React/Vite, Next.js, Vue, Capacitor, Electron)
- **Full SemVer 2.0.0** (`parseSemVer`, `compareSemVer`, `isNewerVersion`, `isPrerelease`, `normalizeVersion`)
- **Conventional Commits helper** (`classifyCommit`, `nextVersionFromCommits`)
- **Markdown changelog parser** (`parseChangelog`)
- **PWA Service Worker helper** (`registerServiceWorkerUpdates`)
- **XSS-safe UI banner** (`mountUpdateBanner`) using pure DOM `textContent` and customizable colors (obsidian `#080808` + `#FFFFFF` by default)
- **TypeScript declarations included** (`updora.d.ts`)

## Dual-Channel Manifest Format

Use one JSON file for both Web and Android (and both `stable` and `prerelease` channels):

```json
{
  "channels": {
    "stable": {
      "version": "1.2.0",
      "prerelease": false,
      "platforms": {
        "web": { "url": "https://example.com", "reload_required": true }
      }
    },
    "prerelease": {
      "version": "1.3.0-beta.1",
      "prerelease": true,
      "platforms": {
        "web": { "url": "https://beta.example.com", "reload_required": true }
      }
    }
  }
}
```

## License

[MIT](https://github.com/rugved-danej/updora/blob/main/LICENSE)
