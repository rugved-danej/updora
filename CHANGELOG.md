# Changelog

## [1.2.1] (2026-12-27)

- fix(android): replace `material-icons-extended` dependency with built-in `UpdoraIcons` vectors so standalone AAR consumers (without `material-icons-extended` on their classpath) never hit `NoClassDefFoundError` when expanding changelog or status views

## [1.2.0] (2026-12-27)

- feat(android): add native compact status mode (`compactStatusWhenUpToDate`) with `History`, `Check Again`, `Retry`, and not-configured states inside `UpdateSheetDialog` / `UpdateSheetContent`
- feat(android): add `UpdateCheckInterval.MONTHLY` and custom interval scheduling via `intervalMinutesProvider` and `UpdateCheckWorker.scheduleMinutes()`
- feat(android): add `UpdateConfig.enabled`, `customHeaders`, `UpdateCallbacks`, `Updora.disabled()`, and `force` refresh + `clearCache()` on `UpdateController` / `UpdateRepository`
- feat(android): expose full composable slot & icon overrides (`headerSlot`, `bodySlot`, `footerSlot`, `statusContentSlot`, `UpdateSheetOptions`) and backdrop-tap dismissal
- feat(android): localize all previously hardcoded UI strings through `UpdateStrings` and persist full config snapshot fields in `WorkerSnapshotStore`

## [1.1.1] (2026-12-23)

- chore(ci): remove auto-semver workflow, script, and doc (manual releases via `version.properties` and signed tags)
- chore(ci): expose Swift `ReleaseAsset` public initializer, track Dart example entry point, and fix nullable return warning in Windows `Client.cs`
- ci(stats): verify all platform examples in CI and add privacy-first weekly adoption stats workflow and README badges
- chore(examples): add runnable example apps for all 10 platforms under `examples/`
- chore(cleanup): drop redundant `Updora`/`Update` prefixes from internal files, remove unused files/imports, and standardize on "in-app update" wording
- chore(structure): organize SDKs under `sdks/`, examples under `examples/`, and schema/scripts under `shared/`

## [1.1.0] (2026-12-23)

- docs(meta): finalize cross-platform metadata, schemas, and guides for main
- ci: run automated test suites for Dart, Go, and C++ alongside all platform jobs
- feat(sdks): add zero-dependency Dart/Flutter, Go, and C++20/C ABI SDKs with tests
- fix(windows): exclude WPF and test projects from core Updora.csproj compilation
- ci: add full 7-platform test workflows and graduate cross-platform docs
- feat(linux): add unified Tkinter desktop UI, plugin host, and Python test suite
- feat(windows): add unified desktop WPF UI, extensions, and xUnit test suite
- feat(apple): unify iOS mobile UI with Android and add macOS desktop UI + Swift tests
- ci: publish packages only when a GitHub Release is published
- docs: update README, platforms guide, and changelog
- test(updora): add unit tests for notification previews, config overrides, and extensions
- feat(ui): add top notification, floating dock, interactive filters, and sheet polish
- feat(extensions): add unrestricted folder-based extension system and Rust crate
- feat(engine): add zero-storage session install, sound hooks, and notification intent handler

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
