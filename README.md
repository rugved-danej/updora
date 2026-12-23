<p align="center">
  <img src="docs/icon.png" width="104" alt="Updora icon" />
</p>

<h1 align="center">Updora</h1>

<p align="center">
  Simple, flexible self-update library for <strong>Android, iOS, macOS, Windows, Linux, Web, Dart/Flutter, Go, Rust, and C/C++</strong>.<br />
  Unified obsidian Dark &amp; Light themes by default. Customize every color, shape, string, sound, release source, and extension.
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
│       ├── extension/              # Unrestricted UpdoraExtension & UpdoraExtensionHost
│       ├── background/             # WorkManager worker & update notifications
│       ├── changelog/              # Markdown changelog & release-notes parser
│       └── ui/                     # UpdoraTheme, WavyProgressRing, Timeline, Dialogs, Previews
├── sample/                         # Interactive playground APK (offline demo + live check + theme switcher)
├── ios/                            # Swift Package for iOS 16+ (Mobile UI parity + tests)
├── macos/                          # Swift Package & CLI for macOS 13+ (Desktop UI parity + tests)
├── windows/                        # .NET 8, WPF Desktop UI, PowerShell & xUnit tests
├── linux/                          # Python 3, Tkinter Desktop UI, Bash CLI & unittest suite
├── web/                            # updora: zero-dependency ESM helper for PWAs, WebViews & Electron
├── dart/                           # Zero-dependency Dart & Flutter SDK + tests
├── go/                             # Zero-dependency Go SDK + tests
├── cpp/                            # Header-only C++20 & C ABI SDK + tests
├── rust/                           # Zero-dependency Rust crate (SemVer, ReleaseAsset, ExtensionHost)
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
    implementation("com.github.rugved-danej:updora:v1.1.0")

    // Or GitHub Packages / Maven Central coordinates:
    // implementation("dev.rugved:updora:1.1.0")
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

### 2. Show the top in-app notification, floating dock, and update sheet in Compose

```kotlin
val state by updater.state.collectAsState()
var showDialog by remember { mutableStateOf(false) }
var showTopNotif by remember { mutableStateOf(true) }

LaunchedEffect(Unit) {
    if (!updater.handleIntent(intent) { showDialog = true }) {
        updater.checkOnLaunchIfEnabled()
    }
}

// Top in-app notification (auto-dismisses after 6s; tap to update)
UpdateInAppNotification(
    visible = showTopNotif && state.hasUpdate && !showDialog,
    state = state,
    onClick = { showTopNotif = false; showDialog = true },
    onDismiss = { showTopNotif = false }
)

// Floating dock when minimized during download or install
UpdateFloatingDock(
    state = if (!showDialog) state else null,
    onClick = { showDialog = true },
    onCancelDownload = { updater.cancelDownload() }
)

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
        onCancelDownload = { updater.cancelDownload() },
        onMinimize = { showDialog = false },
        onDismiss = {
            updater.resetOlderChangelog()
            showDialog = false
        }
    )
}
```

### 3. Customize colors, sounds, strings, or install strategy

```kotlin
// Default: OLED obsidian black (#080808) + crisp white (#FFFFFF)
UpdoraTheme(colors = UpdoraColors.obsidian()) { /* ... */ }

// Light monochrome
UpdoraTheme(colors = UpdoraColors.light()) { /* ... */ }

// Custom accent color or host Material 3 scheme
UpdoraTheme(colors = UpdoraColors.obsidian(accent = Color(0xFF22C55E))) { /* ... */ }
UpdoraTheme(colors = UpdoraColors.fromMaterialScheme(MaterialTheme.colorScheme)) { /* ... */ }

// Optional sound hooks & full string localization
val updater = Updora.github(
    context = this,
    owner = "rugved-danej",
    repo = "my-app",
    currentVersion = BuildConfig.VERSION_NAME
) { config ->
    config.copy(
        sounds = UpdateSoundConfig(
            updateAvailableRes = R.raw.update_chime,
            updateCompletedRes = R.raw.update_done
        ),
        strings = UpdateStrings(updateAvailableTitle = "Update ready"),
        extensionsDirectory = File(filesDir, "updora-extensions")
    )
}
```

Drop `.updora.json` / `.json` manifests or `.jar` / `.apk` / `.dex` modules into `extensionsDirectory`, or register `UpdoraExtension` implementations at runtime with full access to `UpdateController`, `ReleaseSource`, `UpdateThemeSpec`, `UpdateStrings`, lifecycle hooks, and `ExtraSheetContent` Compose UI.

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

## Cross-Platform SDKs & Unified UI

Every platform is backed by automated CI tests in [`.github/workflows/ci.yml`](.github/workflows/ci.yml):
- **Mobile UI parity (`Android` == `iOS`):** Same obsidian Dark/Light theme, Wavy Circular Progress Ring, swipeable Bottom Sheet / Full Screen dialog, Top In-App Notification, Floating Dock, and interactive filter pills.
- **Desktop UI parity (`macOS` == `Windows` == `Linux`):** Same `520x660` desktop layout, Dark/Light monochrome tokens, Wavy Circular Progress Ring, interactive category filter pills + `Clear` chip, top toast, and Floating Dock.

| Platform | Status | Folder | Usage |
|---|---|---|---|
| **Android** | Stable | [`updora/`](updora/) | JitPack / GitHub Packages (`dev.rugved:updora`) |
| **iOS** | Stable | [`ios/`](ios/) | Swift Package Manager (`UpdoraClient`, `UpdoraSheet`, `UpdoraInAppNotification`, `UpdoraFloatingDock`) |
| **macOS** | Stable | [`macos/`](macos/) | Swift Package Manager (`UpdoraDesktopWindow`) or `updora-macos.sh` |
| **Windows (.NET 8 / WPF)** | Stable | [`windows/`](windows/) | `Updora.csproj` + `Updora.Desktop` (`UpdoraDesktopWindow`) or `update.ps1` |
| **Linux (Python / Tk / Bash)** | Stable | [`linux/`](linux/) | `updora.py` + `updora_ui.py` (`show_updora_desktop_window`) or `updora.sh` |
| **Web / Electron / Tauri** | Stable | [`web/`](web/) | `npm install updora` (`web/updora.js`) |
| **Dart / Flutter** | Stable | [`dart/`](dart/) | `dart/pubspec.yaml` (`lib/updora.dart`, `SemVer`, `ExtensionHost`) |
| **Go** | Stable | [`go/`](go/) | `go/go.mod` (`ParseSemVer`, `DownloadAndVerify`, `ExtensionHost`) |
| **C++20 / C ABI** | Stable | [`cpp/`](cpp/) | `cpp/include/updora.hpp` + `updora.h` (`updora_is_newer`, `ExtensionHost`) |
| **Rust** | Stable | [`rust/`](rust/) | `rust/Cargo.toml` (`SemVer`, `ExtensionHost`, `UpdoraExtension`) |

See [`docs/platforms.md`](docs/platforms.md) for tests and code examples on every OS.

---

## Repository SemVer & Automated Releases

> Note: Updora's automated SemVer workflows (`auto-semver.yml`, `version.properties`, `scripts/semver.sh`) manage versioning for **this Updora repository** itself. Host apps using the Updora library are never locked to SemVer and can pass any custom `VersionComparator` via `UpdateConfig.versionComparator`.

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
- **Simulate Full Update Flow** (works offline: try the timeline, interactive category filter pills, wavy ring, floating dock minimize, pulsing logo, and checkmark instantly)
- **Live GitHub Check** (Stable / Pre-release channels, `ChangelogMode`, + auto-update policies)
- **Runtime Theme Switcher** (`Dark` and `Light` inbuilt presets + custom accent hex & live JSON UI spec)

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
python3 -m unittest discover -s linux -p "test_*.py" -v
dart run dart/test/updora_test.dart
(cd go && go test -v ./...)
c++ -std=c++20 -Wall -Wextra -Icpp/include cpp/src/updora_c.cpp cpp/tests/updora_test.cpp -o updora_test && ./updora_test
cargo test --manifest-path rust/Cargo.toml
```

## License

[MIT License](LICENSE)
