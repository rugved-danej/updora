<p align="center">
  <img src="docs/icon.png" width="104" alt="Updora icon" />
</p>

<h1 align="center">Updora</h1>

<p align="center">
  Simple, flexible in-app update library for <strong>Android, iOS, macOS, Windows, Linux, Web, Dart/Flutter, Go, Rust, and C/C++</strong>.<br />
  Unified obsidian Dark &amp; Light themes by default. Customize every color, shape, string, sound, release source, and extension.
</p>

<p align="center">
  <a href="https://github.com/rugved-danej/updora/actions"><img src="https://img.shields.io/github/actions/workflow/status/rugved-danej/updora/ci.yml?style=flat-square&label=CI&color=111113" alt="CI" /></a>
  <a href="https://github.com/rugved-danej/updora/releases"><img src="https://img.shields.io/github/v/release/rugved-danej/updora?style=flat-square&color=111113" alt="Release" /></a>
  <a href="https://www.npmjs.com/package/updora"><img src="https://img.shields.io/npm/dt/updora?style=flat-square&label=npm%20downloads&color=111113" alt="npm downloads" /></a>
  <a href="https://github.com/rugved-danej/updora/releases"><img src="https://img.shields.io/github/downloads/rugved-danej/updora/total?style=flat-square&label=release%20downloads&color=111113" alt="GitHub release downloads" /></a>
  <a href="https://github.com/rugved-danej/updora/stargazers"><img src="https://img.shields.io/github/stars/rugved-danej/updora?style=flat-square&color=111113" alt="GitHub stars" /></a>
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
- **Android + Web from one manifest:** Android's `JsonReleaseSource` and the zero-dependency `updora` module read the exact same `shared/manifest.schema.json` format.
- **Safe by default:** Deduplicated per-channel checks, streaming SHA-256 verification, APK archive validation, metered-data prompt, and helpful error messages.

---

## Project Layout

```text
updora/
├── sdks/                           # All platform & language client SDKs
│   ├── android/                    # Gradle library `:updora` (Kotlin & Java Compose UI)
│   │   └── src/main/java/dev/rugved/updora/
│   │       ├── Updora.kt           # One-line setup helpers (github / manifest / create)
│   │       ├── core/               # SemVer 2.0.0, UpdateConfig, UpdateModels
│   │       ├── source/             # ReleaseSource, GitHubReleaseSource, JsonReleaseSource
│   │       ├── engine/             # UpdateRepository, UpdateController, UpdateInstaller
│   │       ├── extension/          # Unrestricted UpdoraExtension & UpdoraExtensionHost
│   │       ├── background/         # WorkManager worker & update notifications
│   │       ├── changelog/          # Markdown changelog & release-notes parser
│   │       └── ui/                 # UpdoraTheme, WavyProgressRing, Timeline, Dialogs, Previews
│   ├── apple/                      # iOS 16+ & macOS 13+ Swift Packages + macOS CLI
│   │   ├── ios/                    # Mobile UI parity (UpdoraSheet, WavyProgressRing, tests)
│   │   └── macos/                  # Desktop UI parity (UpdoraDesktopWindow, tests, CLI)
│   ├── windows/                    # Updora.sln (.NET 8, WPF Desktop UI, PowerShell CLI, xUnit)
│   ├── linux/                      # Python package (`updora`), Tkinter Desktop UI, Bash CLI, unittest
│   ├── web/                        # npm `updora` zero-deps ESM helper for PWAs, WebViews & Electron
│   ├── dart/                       # Dart & Flutter SDK + tests
│   ├── go/                         # Go module + tests
│   ├── rust/                       # Rust crate (`SemVer`, `ExtensionHost`, `UpdoraExtension`)
│   └── cpp/                        # C++20 header-only library & C ABI (`include/`, `src/`, `tests/`)
├── examples/                       # Runnable example apps for every platform
│   ├── android-sample/             # Gradle app `:sample` (offline demo + live check + theme switcher)
│   ├── ios-sample/                 # SwiftPM iOS example (`UpdoraSheet` + top notification)
│   ├── macos-sample/               # SwiftPM macOS example (`UpdoraDesktopWindow`)
│   ├── windows-sample/             # .NET 8 Windows example
│   ├── linux-sample/               # Python / Tkinter Linux example (`--cli` or GUI)
│   ├── web-sample/                 # Browser demo with Light / Dark toggle
│   ├── dart-sample/                # Dart & Flutter example
│   ├── go-sample/                  # Go example
│   ├── rust-sample/                # Rust example
│   └── cpp-sample/                 # C++20 & C ABI example
├── shared/                         # manifest.schema.json + semver.sh, manifest.mjs & stats.mjs scripts
├── docs/                           # Guides (android.md, web.md, platforms.md, semver.md) & media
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

Updora ships a zero-dependency ES module (`sdks/web/updora.js` + `sdks/web/updora.d.ts`) that shares the same SemVer rules and JSON manifest (`shared/manifest.schema.json`):

```js
import { checkForUpdate, mountUpdateBanner, registerServiceWorkerUpdates } from "./sdks/web/updora.js";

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

Open [`examples/web-sample/index.html`](examples/web-sample/index.html) in a browser to try it immediately.

---

## Cross-Platform SDKs & Unified UI

Every platform is backed by automated CI tests in [`.github/workflows/ci.yml`](.github/workflows/ci.yml):
- **Mobile UI parity (`Android` == `iOS`):** Same obsidian Dark/Light theme, Wavy Circular Progress Ring, swipeable Bottom Sheet / Full Screen dialog, Top In-App Notification, Floating Dock, and interactive filter pills.
- **Desktop UI parity (`macOS` == `Windows` == `Linux`):** Same `520x660` desktop layout, Dark/Light monochrome tokens, Wavy Circular Progress Ring, interactive category filter pills + `Clear` chip, top toast, and Floating Dock.

| Platform | Status | Folder | Usage |
|---|---|---|---|
| **Android** | Stable | [`sdks/android/`](sdks/android/) | JitPack / GitHub Packages (`dev.rugved:updora`) |
| **iOS** | Stable | [`sdks/apple/ios/`](sdks/apple/ios/) | Swift Package Manager (`UpdoraClient`, `UpdoraSheet`, `UpdoraInAppNotification`, `UpdoraFloatingDock`) |
| **macOS** | Stable | [`sdks/apple/macos/`](sdks/apple/macos/) | Swift Package Manager (`UpdoraDesktopWindow`) or `cli/update.sh` |
| **Windows (.NET 8 / WPF)** | Stable | [`sdks/windows/`](sdks/windows/) | `Updora.sln` (`Core`, `Desktop`, `Tests`) or `cli/update.ps1` |
| **Linux (Python / Tk / Bash)** | Stable | [`sdks/linux/`](sdks/linux/) | `updora` package (`core`, `ui`) or `cli/update.sh` |
| **Web / Electron / Tauri** | Stable | [`sdks/web/`](sdks/web/) | `npm install updora` (`sdks/web/updora.js`) |
| **Dart / Flutter** | Stable | [`sdks/dart/`](sdks/dart/) | `sdks/dart/pubspec.yaml` (`lib/updora.dart`, `SemVer`, `ExtensionHost`) |
| **Go** | Stable | [`sdks/go/`](sdks/go/) | `sdks/go/go.mod` (`ParseSemVer`, `DownloadAndVerify`, `ExtensionHost`) |
| **C++20 / C ABI** | Stable | [`sdks/cpp/`](sdks/cpp/) | `sdks/cpp/include/updora.hpp` + `updora.h` (`updora_is_newer`, `ExtensionHost`) |
| **Rust** | Stable | [`sdks/rust/`](sdks/rust/) | `sdks/rust/Cargo.toml` (`SemVer`, `ExtensionHost`, `UpdoraExtension`) |

See [`docs/platforms.md`](docs/platforms.md) for tests and code examples on every OS.

---

## Repository SemVer & Automated Releases

> Note: Updora's automated SemVer workflows (`auto-semver.yml`, `version.properties`, `shared/scripts/semver.sh`) manage versioning for **this Updora repository** itself. Host apps using the Updora library are never locked to SemVer and can pass any custom `VersionComparator` via `UpdateConfig.versionComparator`.

Both Android (`SemVer.kt`) and Web (`sdks/web/updora.js`) include full SemVer parsing, precedence ordering, and Conventional Commit classification:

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

## Example Apps (Every Platform)

Every SDK has a matching runnable example under [`examples/`](examples/):

| Platform | Example | Run / Build |
|---|---|---|
| **Android** | [`examples/android-sample/`](examples/android-sample/) | `./gradlew :sample:assembleDebug` (or download APK from Releases) |
| **iOS** | [`examples/ios-sample/`](examples/ios-sample/) | `swift build --package-path examples/ios-sample` |
| **macOS** | [`examples/macos-sample/`](examples/macos-sample/) | `swift build --package-path examples/macos-sample` |
| **Windows (.NET)** | [`examples/windows-sample/`](examples/windows-sample/) | `dotnet run --project examples/windows-sample/App.csproj` |
| **Linux (Python / Tk)** | [`examples/linux-sample/`](examples/linux-sample/) | `python3 examples/linux-sample/main.py` (or `--cli`) |
| **Web / PWA** | [`examples/web-sample/`](examples/web-sample/) | Open `examples/web-sample/index.html` in a browser |
| **Dart / Flutter** | [`examples/dart-sample/`](examples/dart-sample/) | `(cd examples/dart-sample && dart pub get && dart run bin/main.dart)` |
| **Go** | [`examples/go-sample/`](examples/go-sample/) | `(cd examples/go-sample && go run .)` |
| **Rust** | [`examples/rust-sample/`](examples/rust-sample/) | `cargo run --manifest-path examples/rust-sample/Cargo.toml` |
| **C++20 / C ABI** | [`examples/cpp-sample/`](examples/cpp-sample/) | `c++ -std=c++20 -Isdks/cpp/include sdks/cpp/src/c_api.cpp examples/cpp-sample/main.cpp -o /tmp/cpp_sample && /tmp/cpp_sample` |

The Android playground includes:
- **Simulate Full Update Flow** (works offline: try the timeline, interactive category filter pills, wavy ring, floating dock minimize, pulsing logo, and checkmark instantly)
- **Live GitHub Check** (Stable / Pre-release channels, `ChangelogMode`, and update check policies)
- **Runtime Theme Switcher** (`Dark` and `Light` inbuilt presets + custom accent hex & live JSON UI spec)

---

## Usage & Adoption Stats (Privacy-First)

Updora embeds **zero silent telemetry** in host apps. To see real public usage counts from npm downloads, GitHub Release downloads, stars/forks, and public GitHub code dependents:

```bash
node shared/scripts/stats.mjs
# Or with GITHUB_TOKEN / GH_TOKEN for public dependent repository count:
GITHUB_TOKEN=$(gh auth token) node shared/scripts/stats.mjs --json
```

The weekly [`.github/workflows/stats.yml`](.github/workflows/stats.yml) workflow also publishes the latest snapshot to the GitHub Actions summary. Live badges above update automatically without bot commits.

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
node --test sdks/web/test.mjs
python3 -m unittest discover -s sdks/linux/tests -p "test_*.py" -v
dart run sdks/dart/test/core_test.dart
(cd sdks/go && go test -v ./...)
c++ -std=c++20 -Wall -Wextra -Isdks/cpp/include sdks/cpp/src/c_api.cpp sdks/cpp/tests/core_test.cpp -o /tmp/core_test && /tmp/core_test
cargo test --manifest-path sdks/rust/Cargo.toml
```

## License

[MIT License](LICENSE)
