# Updora for macOS

Full-featured updater and unified Desktop UI (`UpdoraDesktopWindow`, `UpdoraDesktopToast`, `UpdoraDesktopDock`) for macOS 13+ apps (Intel and Apple Silicon), sharing the exact same design and behavior with Windows and Linux.

Two zero-dependency options:

1. **Swift Package Manager (`sdks/apple/macos/Package.swift` + `sdks/apple/ios/Package.swift`)**:
   Import `Updora` and `UpdoraDesktop` for `UpdoraClient`, SHA-256 verification, unified Obsidian/Light desktop UI with Wavy Progress Ring, interactive category filters, relative dates, and `UpdoraExtensionHost`.
2. **Shell CLI (`sdks/apple/macos/updora-macos.sh`)**:
   Lightweight `curl` + `jq` + `shasum -a 256` updater that detects `arm64` / `x86_64` / `universal` builds, downloads atomically via `.part`, and verifies SHA-256.

```bash
swift test --package-path sdks/apple/macos
bash sdks/apple/macos/updora-macos.sh rugved-danej my-app 1.0.0
```
