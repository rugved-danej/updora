# Updora for macOS (Alpha)

> **Status: Alpha (`1.1.0-alpha.1`).** Untested on native macOS/Xcode toolchains.

Two zero-dependency options for macOS 13+ apps (Intel and Apple Silicon):

1. **Swift Package Manager (`ios/Package.swift`)**:
   Supports `.macOS(.v13)` alongside `.iOS(.v15)`. Import `Updora`, instantiate `UpdoraClient(owner:repo:changelogMode:)`, and prefer `.dmg`, `.pkg`, or `.zip` release assets automatically.
2. **Shell CLI (`macos/updora-macos.sh`)**:
   Lightweight `curl` + `jq` + `shasum -a 256` updater that detects `arm64` / `x86_64` / `universal` builds, downloads atomically via `.part`, and verifies SHA-256.

```bash
bash macos/updora-macos.sh rugved-danej my-app 1.0.0
```
