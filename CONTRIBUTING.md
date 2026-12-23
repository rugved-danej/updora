# Contributing to Updora

Thanks for contributing! Updora uses **Conventional Commits** so versioning, tags, and changelogs stay predictable and automated.

## Commit Format (SemVer)

| Prefix | Example | Version Bump |
|---|---|---|
| `feat:` / `feat(scope):` | `feat(ui): add light monochrome preset` | **Minor** (`1.0.0` → `1.1.0`) |
| `fix:` / `perf:` / `refactor:` / `revert:` | `fix(installer): clarify FileProvider hint` | **Patch** (`1.0.0` → `1.0.1`) |
| `feat!:` or `BREAKING CHANGE:` | `feat!: require UpdoraTheme colors` | **Major** (`1.0.0` → `2.0.0`) |
| `docs:` / `chore:` / `test:` / `ci:` / `style:` | `docs: expand web integration guide` | **None** |

You can test the same logic locally:

```bash
# Bash (matches GitHub Actions)
./shared/scripts/semver.sh 1.0.0 HEAD~3..HEAD

# Kotlin (inside Updora)
SemVer.classifyCommit("feat(ui): add theme override") // SemVerBump.MINOR
```

## Local Verification

```bash
# Android library tests + release AAR + sample APK
./gradlew :updora:testDebugUnitTest :updora:assembleRelease :sample:assembleDebug

# Web, Linux Python, Dart, Go, C++, Rust, Swift, and .NET tests
node --test sdks/web/test.mjs
python3 -m unittest discover -s sdks/linux/tests -p "test_*.py" -v
dart run sdks/dart/test/updora_test.dart
(cd sdks/go && go test -v ./...)
c++ -std=c++20 -Wall -Wextra -Isdks/cpp/include sdks/cpp/src/updora_c.cpp sdks/cpp/tests/updora_test.cpp -o updora_test && ./updora_test
cargo test --manifest-path sdks/rust/Cargo.toml
swift test --package-path sdks/apple/ios
swift test --package-path sdks/apple/macos
dotnet test sdks/windows/tests/Updora.Tests/UpdoraTests.csproj
```

## Opening Issues & PRs

- Use the structured forms under `.github/ISSUE_TEMPLATE/`.
- Keep code simple, readable, and well-scoped. Add short comments where behavior isn't obvious.
- If you change Compose UI, update or add a `@Preview` in `UpdoraPreviews.kt`.
