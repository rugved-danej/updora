## Summary
<!-- Briefly explain what changed and why. -->

## Commit Type (SemVer)
- [ ] `feat:` new feature (minor bump)
- [ ] `fix:` / `perf:` / `refactor:` bug fix or improvement (patch bump)
- [ ] `feat!:` or `BREAKING CHANGE:` breaking API change (major bump)
- [ ] `docs:` / `chore:` / `test:` / `ci:` no version bump

## Checklist
- [ ] `./gradlew :updora:testDebugUnitTest :sample:assembleDebug` passes
- [ ] `node --test web/test.mjs` passes (if web files changed)
- [ ] Added or updated Compose `@Preview`s (if UI changed)
- [ ] Updated `README.md` or inline KDoc where helpful
