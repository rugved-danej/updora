# Cross-Platform Support

Updora ships zero-dependency update clients, extension hosts, tests, runnable examples, and unified UI components under `sdks/` and `examples/` for **Android**, **iOS**, **macOS**, **Windows**, **Linux**, **Web**, **Dart/Flutter**, **Go**, **Rust**, and **C++20 / C ABI**. Every SDK shares consistent release parsing, SHA-256 verification, `ChangelogMode` (`AUTO`, `MARKDOWN_ONLY`, `RELEASE_NOTES_ONLY`), accurate relative dates, and Dark/Light obsidian themes.

## Unified UI Families

- **Mobile UI (Android == iOS):** `UpdateInAppNotification` / `UpdoraInAppNotification`, full-screen or swipeable bottom sheet (`UpdateSheetDialog` / `UpdoraSheet`), Wavy Circular Progress Ring, timeline changelog with interactive category filter pills (`Features`, `Fixes`, `Security`, `Breaking`, `Performance`, `Improvements` + `Clear`), `Minimize` into `UpdateFloatingDock` / `UpdoraFloatingDock`, and Dark/Light monochrome themes.
- **Desktop UI (macOS == Windows == Linux):** `UpdoraDesktopWindow` (`520x660`), `UpdoraDesktopToast`, `UpdoraDesktopDock`, matching `#080808` Dark and `#F8F9FA` Light palettes, Wavy Circular Progress Ring, interactive category filter pills + `Clear` chip, accurate relative release dates, `Download · Size` CTA, and `Minimize` / `Cancel` actions.

| Platform | SDK | Example App | Test Command |
|---|---|---|---|
| **Android** | `sdks/android/` | `examples/android-sample/` | `./gradlew :updora:testDebugUnitTest :sample:assembleRelease` |
| **iOS** | `sdks/apple/ios/` | `examples/ios-sample/` | `swift test --package-path sdks/apple/ios` |
| **macOS** | `sdks/apple/macos/` | `examples/macos-sample/` | `swift test --package-path sdks/apple/macos` |
| **Windows (.NET / WPF)** | `sdks/windows/` | `examples/windows-sample/` | `dotnet test sdks/windows/tests/Tests/Tests.csproj` |
| **Linux (Python / Tk / Bash)** | `sdks/linux/` | `examples/linux-sample/` | `python3 -m unittest discover -s sdks/linux/tests -p "test_*.py" -v` |
| **Web / Electron / Tauri** | `sdks/web/` | `examples/web-sample/` | `node --test sdks/web/test.mjs` |
| **Dart / Flutter** | `sdks/dart/` | `examples/dart-sample/` | `dart run sdks/dart/test/core_test.dart` |
| **Go** | `sdks/go/` | `examples/go-sample/` | `(cd sdks/go && go test -v ./...)` |
| **C++20 / C ABI** | `sdks/cpp/` | `examples/cpp-sample/` | `c++ -std=c++20 -Isdks/cpp/include sdks/cpp/src/c_api.cpp sdks/cpp/tests/core_test.cpp -o /tmp/core_test && /tmp/core_test` |
| **Rust** | `sdks/rust/` | `examples/rust-sample/` | `cargo test --manifest-path sdks/rust/Cargo.toml` |

## Changelog Source Modes

Choose where Updora reads changelogs on every platform:

- **`AUTO`** (default): reads `CHANGELOG.md` first and falls back to release description notes when missing or empty.
- **`MARKDOWN_ONLY`**: reads only `CHANGELOG.md`.
- **`RELEASE_NOTES_ONLY`**: reads only release descriptions (GitHub Release `body` or JSON `description` / `notes`).

## Quick Examples

### Android & iOS (Mobile UI)
- Android: `UpdateSheetDialog`, `UpdateInAppNotification`, `UpdateFloatingDock`, `WavyProgressRing` (`sdks/android/`)
- iOS: `UpdoraSheet`, `UpdoraInAppNotification`, `UpdoraFloatingDock`, `WavyProgressRing` (`sdks/apple/ios/`)

### macOS, Windows & Linux (Desktop UI)
- macOS: `UpdoraDesktopWindow`, `UpdoraDesktopToast`, `UpdoraDesktopDock` (`sdks/apple/macos/Sources/Desktop/`)
- Windows: `UpdoraDesktopWindow`, `UpdoraDesktopToast`, `UpdoraDesktopDock` (`sdks/windows/src/Desktop/`)
- Linux: `show_updora_desktop_window(...)` (`sdks/linux/updora/ui.py`)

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
- **Dart / Flutter (`sdks/dart/`):** `SemVer`, `parseChangelogMarkdown`, `DesktopTokens`, `ExtensionHost`
- **Go (`sdks/go/`):** `ParseSemVer`, `DownloadAndVerify`, `ExtensionHost`
- **C++20 & C ABI (`sdks/cpp/`):** `updora::SemVer`, `updora_is_newer(...)`, `updora::ExtensionHost`
