# Changelog

## [Unreleased]

### Features
- Complete multi-language app SDK coverage: Kotlin & Java (Android), JavaScript & TypeScript (Web/PWA/Electron/React Native), Swift (iOS & macOS), C#/.NET + PowerShell (Windows), Python & Bash (Linux), Rust (`rust/`), Dart/Flutter (`dart/`), Go (`go/`), and C++20 / C ABI (`cpp/`).
- Full cross-platform stability & UI parity: unified Mobile UI (`Android` == `iOS` with `UpdoraInAppNotification`, `UpdoraFloatingDock`, Wavy Progress Ring, swipeable Bottom Sheet, interactive filter pills + `Clear`) and unified Desktop UI (`macOS` == `Windows` == `Linux` sharing identical Dark/Light obsidian tokens, Wavy Ring, top toast, filter pills, and Floating Dock).
- Automated unit test suites and multi-OS CI matrix across Android, Web, iOS (`macos-latest`), macOS (`UpdoraDesktopTests`), Windows (`Updora.Tests` + WPF `Updora.Desktop` + PowerShell parser), Linux (`test_updora.py` + bash syntax checks), and Rust (`cargo test` across Linux, macOS, Windows).
- Zero-storage `PACKAGE_INSTALLER_SESSION` streaming default (`streamInstallToSession`) with built-in `PackageInstaller` status `BroadcastReceiver` handling user confirmation, completion, and failures.
- Top in-app update notification (`UpdateInAppNotification`), minimizable `UpdateFloatingDock`, native bottom sheet drag-to-dismiss (`SheetStyle.BOTTOM_SHEET`), APK size on CTA, and `cancelDownload()`.
- Interactive changelog filter pills (`Features`, `Fixes`, `Security`, `Breaking`, `Performance`, `Improvements`, `Clear`), accurate ISO-8601 relative dates, and higher-contrast shimmer sweep.
- `UpdateSoundConfig` hooks for update-available and install-completed audio/callbacks, `UpdateController.handleIntent(...)`, `UpdateNotifications.hasNotificationPermission(...)`, clean Markdown notification previews, and `UpdateCheckWorker` cold-start snapshot resilience.
- Unrestricted `UpdoraExtension` & `UpdoraExtensionHost` supporting custom `extensionsDirectory` discovery (`.updora.json` / `.json` manifests and `.jar` / `.apk` / `.dex` compiled modules) plus runtime hooks and Compose UI slots.
- Added zero-dependency **Rust** crate (`rust/Cargo.toml`, `rust/src/lib.rs`) with `SemVer`, `ReleaseAsset`, `ChangelogMode`, `UpdoraExtension`, and `ExtensionHost`.

## [1.0.1] (2026-12-23)

- fix(web): add npm package README and chain release workflows cleanly

## [1.0.0] (2026-12-23)

### Features
- Clean modular package layout (`core`, `source`, `engine`, `background`, `changelog`, `ui`) plus one-line `Updora` facade for beginners.
- **Minimal monochrome default theme** (`#080808` obsidian + `#FFFFFF` crisp white) with full color/shape overrides (`UpdoraTheme`, `UpdoraColors.obsidian()`, `UpdoraColors.light()`, `UpdoraColors.fromMaterialScheme()`).
- Built-in **SemVer 2.0.0** engine (`SemVer`) with parsing, precedence ordering, bumping, and Conventional Commit classification (`feat:`, `fix:`, `perf:`, `BREAKING CHANGE:`).
- Material 3 Expressive full-screen update dialog with wavy circular progress ring (`WavyProgressRing`), vertical changelog timeline, summary step card, inline `` `code` `` chips, shimmer skeletons, pulsing logo install screen, bouncy completion check, and Compose `@Preview`s.
- Pluggable `ReleaseSource` backends (`GitHubReleaseSource`, `JsonReleaseSource`) with SHA-256 verification and APK zip validation.
- Companion **`updora`** zero-dependency ES module + TypeScript types + JSON Schema (`schemas/manifest.schema.json`) for PWAs, WebViews, Capacitor, and Electron.
- Interactive **`:sample`** Android playground APK with offline simulation mode, live GitHub check, and runtime theme switcher.
- Automated SemVer GitHub Actions workflows (`ci.yml`, `auto-semver.yml`, `release.yml`) and structured YAML issue templates.
