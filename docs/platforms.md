# Cross-Platform Support

Updora ships zero-dependency update clients, extension hosts, tests, and unified UI components for **Android**, **iOS**, **macOS**, **Windows**, **Linux**, **Web**, and **Rust**. Every SDK shares consistent release parsing, SHA-256 verification, `ChangelogMode` (`AUTO`, `MARKDOWN_ONLY`, `RELEASE_NOTES_ONLY`), accurate relative dates, and Dark/Light obsidian themes.

## Unified UI Families

- **Mobile UI (Android == iOS):** `UpdateInAppNotification` / `UpdoraInAppNotification`, full-screen or swipeable bottom sheet (`UpdateSheetDialog` / `UpdoraSheet`), Wavy Circular Progress Ring, timeline changelog with interactive category filter pills (`Features`, `Fixes`, `Security`, `Breaking`, `Performance`, `Improvements` + `Clear`), `Minimize` into `UpdateFloatingDock` / `UpdoraFloatingDock`, and Dark/Light monochrome themes.
- **Desktop UI (macOS == Windows == Linux):** `UpdoraDesktopWindow` (`520x660`), `UpdoraDesktopToast`, `UpdoraDesktopDock`, matching `#080808` Dark and `#F8F9FA` Light palettes, Wavy Circular Progress Ring, interactive category filter pills + `Clear` chip, accurate relative release dates, `Download · Size` CTA, and `Minimize` / `Cancel` actions.

| Platform | Status | Folder | Test Command |
|---|---|---|---|
| **Android** | Stable | `updora/` | `./gradlew :updora:testDebugUnitTest` |
| **iOS** | Stable | `ios/` | `swift test --package-path ios` |
| **macOS** | Stable | `macos/` | `swift test --package-path macos` |
| **Windows (.NET / WPF)** | Stable | `windows/` | `dotnet test windows/Updora.Tests/UpdoraTests.csproj` |
| **Linux (Python / Tk / Bash)** | Stable | `linux/` | `python3 -m unittest discover -s linux -p "test_*.py" -v` |
| **Web / Electron / Tauri** | Stable | `web/` | `node --test web/test.mjs` |
| **Dart / Flutter** | Stable | `dart/` | `dart run test/updora_test.dart` |
| **Go** | Stable | `go/` | `go test -v ./...` |
| **C++20 / C ABI** | Stable | `cpp/` | `c++ -std=c++20 -Iinclude src/updora_c.cpp tests/updora_test.cpp && ./updora_test` |
| **Rust** | Stable | `rust/` | `cargo test --manifest-path rust/Cargo.toml` |

## Changelog Source Modes

Choose where Updora reads changelogs on every platform:

- **`AUTO`** (default): reads `CHANGELOG.md` first and falls back to release description notes when missing or empty.
- **`MARKDOWN_ONLY`**: reads only `CHANGELOG.md`.
- **`RELEASE_NOTES_ONLY`**: reads only release descriptions (GitHub Release `body` or JSON `description` / `notes`).

## Quick Examples

### Android & iOS (Mobile UI)
- Android: `UpdateSheetDialog`, `UpdateInAppNotification`, `UpdateFloatingDock`, `WavyProgressRing`
- iOS: `UpdoraSheet`, `UpdoraInAppNotification`, `UpdoraFloatingDock`, `WavyProgressRing`

### macOS, Windows & Linux (Desktop UI)
- macOS: `UpdoraDesktopWindow`, `UpdoraDesktopToast`, `UpdoraDesktopDock` (`macos/Sources/UpdoraDesktop/`)
- Windows: `UpdoraDesktopWindow`, `UpdoraDesktopToast`, `UpdoraDesktopDock` (`windows/Updora.Desktop/`)
- Linux: `show_updora_desktop_window(...)` (`linux/updora_ui.py`)

### Rust
```rust
use std::path::PathBuf;
use updora::{ExtensionHost, SemVer};

let current = SemVer::parse("1.0.0").unwrap();
let latest = SemVer::parse("1.2.0").unwrap();
assert!(latest > current);

let host = ExtensionHost::new(Some(PathBuf::from("./extensions")));
println!("Loaded {} extension files", host.discovered_files().len());
```

### Dart / Flutter, Go & C++ / C ABI
- **Dart / Flutter (`dart/`):** `SemVer`, `parseChangelogMarkdown`, `DesktopTokens`, `ExtensionHost`
- **Go (`go/`):** `ParseSemVer`, `DownloadAndVerify`, `ExtensionHost`
- **C++20 & C ABI (`cpp/`):** `updora::SemVer`, `updora_is_newer(...)`, `updora::ExtensionHost`
