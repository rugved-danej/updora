# SemVer & Automated Releases

Updora ships **SemVer 2.0.0** in three places so versioning stays identical everywhere:

1. **Android / Kotlin:** `dev.rugved.updora.core.SemVer`
2. **Web / JS / TS:** `web/updora.js` (`parseSemVer`, `compareSemVer`, `classifyCommit`, `nextVersionFromCommits`)
3. **CI / Shell:** `scripts/semver.sh` + `.github/workflows/auto-semver.yml`

## Commit Rules

| Commit Prefix | Example | Bump |
|---|---|---|
| `feat!:` or `BREAKING CHANGE:` | `feat!: drop old config` | **Major** (`1.2.3` → `2.0.0`) |
| `feat:` / `feat(scope):` | `feat(ui): add light theme` | **Minor** (`1.2.3` → `1.3.0`) |
| `fix:` / `perf:` / `refactor:` / `revert:` | `fix: resume HTTP 206` | **Patch** (`1.2.3` → `1.2.4`) |
| `docs:` / `chore:` / `test:` / `ci:` / `style:` | `docs: expand guide` | **None** |

Include `[skip ci]` in a commit message to skip `auto-semver.yml` manually.

## How Automated Releases Run

1. Every push to `main` triggers `.github/workflows/auto-semver.yml`.
2. It compares commits since the last tag using `scripts/semver.sh`.
3. If a `MAJOR`, `MINOR`, or `PATCH` bump is needed:
   - Updates `version.properties` (`VERSION_CODE` + `VERSION_NAME`)
   - Prepends the new version section to `CHANGELOG.md`
   - Commits with `[skip ci]`, tags `vX.Y.Z`, and pushes both
   - Dispatches `release.yml` for that tag
4. `release.yml` runs Android & Web tests, builds the AAR + shrunk sample APK + `update-manifest.json`, and publishes the GitHub Release.

## Single Source of Truth

Both `:updora` and `:sample` read `version.properties`:

```properties
VERSION_CODE=1
VERSION_NAME=1.0.0
```

You never need to edit version numbers in multiple Gradle files.
