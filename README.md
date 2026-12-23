<p align="center">
  <img src="docs/icon.png" width="104" alt="Updora icon" />
</p>

<h1 align="center">Updora</h1>

<p align="center">
  Simple, flexible self-update library for <strong>Android (Jetpack Compose)</strong> and <strong>Web / PWA / Hybrid apps</strong>.<br />
  Minimal obsidian monochrome theme by default. Customize every color, shape, string, and release source.
</p>

<p align="center">
  <a href="https://github.com/rugved-danej/updora/actions"><img src="https://img.shields.io/github/actions/workflow/status/rugved-danej/updora/ci.yml?style=flat-square&label=CI&color=111113" alt="CI" /></a>
  <a href="https://github.com/rugved-danej/updora/releases"><img src="https://img.shields.io/github/v/release/rugved-danej/updora?style=flat-square&color=111113" alt="Release" /></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-111113?style=flat-square" alt="Android 8+" />
  <img src="https://img.shields.io/badge/Web-Zero%20Deps%20ESM-111113?style=flat-square" alt="Web ESM" />
  <img src="https://img.shields.io/badge/SemVer-2.0.0-111113?style=flat-square" alt="SemVer 2.0.0" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-111113?style=flat-square" alt="MIT" /></a>
</p>

<p align="center">
  <img src="docs/demo.gif" width="900" alt="Updora real monochrome UI flow demo" />
</p>

<p align="center">
  <img src="docs/previews.png" width="900" alt="Updora screen previews: changelog timeline, wavy progress ring, pulsing logo install, and completion" />
</p>

---

## Why Updora?

- **Easy to start:** Connect GitHub Releases and WorkManager background checks in one call (`Updora.github(...)`).
- **Minimal monochrome default:** Pure obsidian (`#080808`) and crisp white (`#FFFFFF`) out of the box, with `UpdoraColors.obsidian()`, `UpdoraColors.light()`, or `UpdoraColors.fromMaterialScheme()` to match any brand in one line.
- **Material 3 Expressive UI:** Full-screen update sheet with a vertical changelog timeline, summary step card, inline `` `code` `` chips, shimmer loading states, a **wavy circular progress ring**, pulsing logo install view, and bouncy completion check.
- **Built-in SemVer 2.0.0:** Parse, compare, bump, and classify Conventional Commits (`feat:`, `fix:`, `perf:`, `feat!:`) right inside Kotlin, JavaScript, and GitHub Actions.
- **Android + Web from one manifest:** Android's `JsonReleaseSource` and the zero-dependency `updora` module read the exact same `update-manifest.json` schema.
- **Safe by default:** Deduplicated per-channel checks, streaming SHA-256 verification, APK archive validation, metered-data prompt, and helpful error messages.

---

## Project Layout

```text
updora/
├── updora/                         # Android library (published via JitPack)
│   └── src/main/java/dev/rugved/updora/
│       ├── Updora.kt               # One-line setup helpers (github / manifest / create)
│       ├── core/                   # SemVer 2.0.0, UpdateConfig, UpdateModels
│       ├── source/                 # ReleaseSource, GitHubReleaseSource, JsonReleaseSource
│       ├── engine/                 # UpdateRepository, UpdateController, UpdateInstaller
│       ├── background/             # WorkManager worker & update notifications
│       ├── changelog/              # Markdown changelog & release-notes parser
│       └── ui/                     # UpdoraTheme, WavyProgressRing, Timeline, Dialogs, Previews
├── sample/                         # Interactive playground APK (offline demo + live check + theme switcher)
├── web/                            # updora: zero-dependency ESM helper for PWAs, WebViews & Electron
├── schemas/                        # Shared manifest.schema.json
├── scripts/                        # semver.sh & manifest.mjs
├── docs/                           # Guides (android.md, web.md, semver.md) & media assets
└── .github/                        # YAML issue templates, PR template, CI / Auto-SemVer / Release workflows
```

---

## Install (Android via JitPack)

Add JitPack to `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

Add Updora in `app/build.gradle.kts`:

```kotlin
dependencies {
    // JitPack (zero setup)
    implementation("com.github.rugved-danej:updora:v1.0.0")

    // Or GitHub Packages / Maven Central coordinates:
    // implementation("dev.rugved:updora:1.0.0")
}
```

---

## Quick Start (Android)

### 1. One-line setup

Initialize Updora inside `Application.onCreate()` (rather than only inside an Activity) so background `WorkManager` checks still have access to your repository after the OS restarts your app process:

```kotlin
val updater = Updora.github(
    context = this,
    owner = "rugved-danej",
    repo = "my-app",
    currentVersion = BuildConfig.VERSION_NAME,
    appName = "My App"
)
```

### 2. Show the banner and dialog in Compose

```kotlin
val state by updater.state.collectAsState()
var showDialog by remember { mutableStateOf(false) }

LaunchedEffect(Unit) { updater.checkOnLaunchIfEnabled() }

if (state.hasUpdate) {
    UpdateAvailableBanner(
        state = state,
        onClick = { showDialog = true }
    )
}

if (showDialog) {
    UpdateSheetDialog(
        state = state,
        appName = "My App",
        expectsUpdate = state.hasUpdate,
        onDownload = { ignoreMetered -> updater.downloadUpdate(ignoreMetered) },
        onInstall = { updater.installUpdate() },
        onRetry = { updater.downloadUpdate(ignoreMeteredCheck = true) },
        onRetryCheck = { updater.checkForUpdate(autoTriggered = false) },
        onLoadOlder = { updater.loadOlderChangelog() },
        onDismissMetered = { updater.dismissMeteredWarning() },
        onDismiss = {
            updater.resetOlderChangelog()
            showDialog = false
        }
    )
}
```

### 3. Customize colors or match Material You

```kotlin
// Default: OLED obsidian black (#080808) + crisp white (#FFFFFF)
UpdoraTheme(colors = UpdoraColors.obsidian()) { /* ... */ }

// Light monochrome
UpdoraTheme(colors = UpdoraColors.light()) { /* ... */ }

// Custom accent color
UpdoraTheme(colors = UpdoraColors.obsidian(accent = Color(0xFF22C55E))) { /* ... */ }

// Follow your host app's Material 3 theme
UpdoraTheme(colors = UpdoraColors.fromMaterialScheme(MaterialTheme.colorScheme)) { /* ... */ }
```

### 4. Required manifest permissions & `FileProvider`

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<uses-permission android:name="android.permission.REQUEST_INSTALL_PACKAGES" />
```

Include `updater/` in `res/xml/file_paths.xml`:

```xml
<paths>
    <cache-path name="updora_cache" path="updater/" />
</paths>
```

---

## Web, PWA, Capacitor & Electron (`updora`)

Updora ships a zero-dependency ES module (`web/updora.js` + `web/updora.d.ts`) that shares the same SemVer rules and JSON manifest (`schemas/manifest.schema.json`):

```js
import { checkForUpdate, mountUpdateBanner, registerServiceWorkerUpdates } from "./web/updora.js";

const result = await checkForUpdate({
  currentVersion: "1.0.0",
  manifestUrl: "https://example.com/update-manifest.json",
  // Or check GitHub directly: owner: "rugved-danej", repo: "my-app"
});

if (result.available) {
  mountUpdateBanner(result.release, {
    theme: { surface: "#141416", accent: "#FFFFFF", onAccent: "#080808" },
  });
}

// Optional PWA service worker helper
registerServiceWorkerUpdates("/sw.js", () => {
  console.log("New web version cached and ready");
});
```

Open [`web/demo.html`](web/demo.html) in a browser to try it immediately.

---

## Cross-Platform SDKs (iOS, macOS, Windows, Linux) (Alpha)

Beyond Android and Web, Updora includes lightweight, zero-dependency **Alpha** clients for Apple and desktop apps sharing the same SemVer 2.0.0 rules and `ChangelogMode` choice (`AUTO`, `MARKDOWN_ONLY`, `RELEASE_NOTES_ONLY`):

| Platform | Status | Folder | Usage |
|---|---|---|---|
| **iOS** | Alpha | [`ios/`](ios/) | Swift Package Manager (`UpdoraClient` + SwiftUI `UpdoraSheet`) |
| **macOS** | Alpha | [`ios/`](ios/) & [`macos/`](macos/) | Swift Package Manager (`.macOS(.v13)`) or `macos/updora-macos.sh` |
| **Windows (.NET 8 / PowerShell)** | Alpha | [`windows/`](windows/) | `Updora.csproj` (`UpdoraClient.cs`) or `update.ps1` |
| **Linux** | Alpha | [`linux/`](linux/) | `updora.py` (Python stdlib) or `updora.sh` (`curl` + `jq`) |

See [`docs/platforms.md`](docs/platforms.md) for the unified multi-platform JSON manifest and code examples.

---

## Built-in SemVer 2.0.0 & Automated Releases

Both Android (`SemVer.kt`) and Web (`web/updora.js`) include full SemVer parsing, precedence ordering, and Conventional Commit classification:

```kotlin
SemVer.classifyCommit("feat(ui): add light mode")      // SemVerBump.MINOR
SemVer.classifyCommit("fix(cache): avoid stale notes") // SemVerBump.PATCH
SemVer.classifyCommit("feat!: rename config")          // SemVerBump.MAJOR
SemVer.classifyCommit("docs: update README")           // SemVerBump.NONE

SemVer.nextVersionFromCommits(
    SemVer.parse("1.0.0"),
    listOf("fix: typo", "feat: theme picker")
) // 1.1.0
```

On every push to `main`, `.github/workflows/auto-semver.yml` reads commits since the last tag, updates `version.properties` and `CHANGELOG.md`, pushes the new `vX.Y.Z` tag, and triggers `release.yml` to publish:
- `updora-vX.Y.Z.aar`
- `updora-sample-vX.Y.Z.apk`
- `update-manifest.json`

See [CONTRIBUTING.md](CONTRIBUTING.md) for commit conventions.

---

## Try the Sample App

Download `updora-sample-vX.Y.Z.apk` from [Releases](https://github.com/rugved-danej/updora/releases) or build it locally:

```bash
./gradlew :sample:assembleDebug
```

The playground includes:
- **Simulate Full Update Flow** (works offline: try the timeline, wavy ring, pulsing logo, and checkmark instantly)
- **Live GitHub Check** (Stable / Pre-release channels + auto-update policies)
- **Runtime Theme Switcher** (`Obsidian`, `Light`, `Emerald`, `Crimson`, `Amber`, `Ocean`)

---

## Documentation

- [Platform & Build Systems](docs/platforms.md): Gradle (Kotlin/Groovy), JitPack, GitHub Packages, AAR drop-in, Java/XML, Termux, PWA, Capacitor, React Native, Flutter, Unity/Godot, GitLab, Gitea/Codeberg
- [Android Integration Guide](docs/android.md): setup, `FileProvider`, `Application.onCreate()`, custom themes, custom `ReleaseSource`, R8, install strategies
- [Web, PWA & Hybrid Guide](docs/web.md): `updora`, Service Workers, dual-channel manifest, CORS
- [SemVer & Automated Releases](docs/semver.md): Conventional Commits, `version.properties`, workflows
- [Contributing](CONTRIBUTING.md) · [Security Policy](SECURITY.md) · [Code of Conduct](CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md)

## Testing

```bash
./gradlew :updora:testDebugUnitTest :updora:assembleRelease :sample:assembleDebug
node --test web/test.mjs
```

## License

[MIT License](LICENSE)
