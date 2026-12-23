# Changelog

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
