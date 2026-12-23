# Cross-Platform Support

Updora ships zero-dependency update clients for **Android**, **Web**, **iOS**, **macOS**, **Windows**, and **Linux**. Every SDK shares the same SemVer 2.0.0 rules and `ChangelogMode` choice (`auto`, `markdownOnly`, `releaseNotesOnly`).

> [!WARNING]
> **Alpha status:** Android (`updora/`) and Web (`web/`) are tested and stable. The **iOS**, **macOS**, **Windows**, and **Linux** SDKs are currently released as **Alpha** (`1.1.0-alpha.1`) and have not yet been fully verified on native device toolchains (Xcode, .NET Windows SDK, and desktop Linux runners).

| Platform | Status | Folder | Install / Use | Preferred Assets |
|---|---|---|---|---|
| **Android** | Stable | `updora/` | JitPack / GitHub Packages (`dev.rugved:updora`) | `.apk` |
| **Web / Electron / Tauri** | Stable | `web/` | `npm install updora` | JSON manifest / URL |
| **iOS** | Alpha | `ios/` | Swift Package Manager (`ios/Package.swift`) | `.ipa`, App Store/TestFlight URL |
| **macOS** | Alpha | `ios/` & `macos/` | Swift Package Manager (`.macOS(.v13)`) or `macos/updora-macos.sh` | `.dmg`, `.pkg`, `.zip` (universal / `arm64` / `x86_64`) |
| **Windows (.NET / PowerShell)** | Alpha | `windows/` | `windows/Updora.csproj` or `windows/update.ps1` | `.exe`, `.msi`, `.msix`, `.zip` |
| **Linux** | Alpha | `linux/` | `linux/updora.py` (Python stdlib) or `linux/updora.sh` | `.AppImage`, `.deb`, `.rpm`, `.tar.gz` |
| **Rust** | Alpha | `rust/` | `rust/Cargo.toml` (`updora` crate) | Native binaries (`x86_64`, `aarch64`), Wasm |

## Changelog Source Modes

Choose where Updora reads changelogs on every platform:

- **`AUTO`** (default): reads `CHANGELOG.md` first and falls back to release description notes when missing or empty.
- **`MARKDOWN_ONLY`**: reads only `CHANGELOG.md`.
- **`RELEASE_NOTES_ONLY`**: reads only release descriptions (GitHub Release `body` or JSON `description` / `notes`).

## Unified Multi-Platform JSON Manifest

Serve one JSON file to power all platforms together:

```json
{
  "version": "1.2.0",
  "publishedAt": "2026-12-23",
  "description": "### Features\n- Faster startup\n### Bug Fixes\n- Fixed update retry",
  "platforms": {
    "android": { "url": "https://example.com/app-1.2.0.apk", "sha256": "..." },
    "ios": { "url": "https://testflight.apple.com/join/EXAMPLE" },
    "windows": { "url": "https://example.com/app-1.2.0-setup.exe", "sha256": "..." },
    "linux": { "url": "https://example.com/app-1.2.0-x86_64.AppImage", "sha256": "..." },
    "web": { "url": "https://example.com/" }
  }
}
```

## Quick Examples

### Android (Kotlin)
```kotlin
val updater = Updora.github(
    context = this,
    owner = "rugved-danej",
    repo = "my-app",
    currentVersion = BuildConfig.VERSION_NAME,
    changelogMode = ChangelogMode.RELEASE_NOTES_ONLY
)
```

### iOS (Swift)
```swift
let client = UpdoraClient(
    owner: "rugved-danej",
    repo: "my-app",
    changelogMode: .releaseNotesOnly
)
let result = await client.check(currentVersion: "1.0.0")
```

### Windows (C# / .NET 8)
```csharp
var client = new UpdoraClient(changelogMode: ChangelogMode.ReleaseNotesOnly);
var result = await client.CheckGitHubAsync("rugved-danej", "my-app", "1.0.0");
if (result.HasUpdate && result.Release is not null)
{
    var path = await client.DownloadAndVerifyAsync(result.Release, Path.GetTempPath());
}
```

### Linux (Python 3)
```python
from updora import check_github, download_and_verify

update, entries = check_github("rugved-danej", "my-app", "1.0.0", changelog_mode="release_notes_only")
if update:
    file_path = download_and_verify(update, "/tmp/updora")
```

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
