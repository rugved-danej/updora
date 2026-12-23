import test from "node:test";
import assert from "node:assert/strict";
import {
  parseSemVer,
  compareSemVer,
  isNewerVersion,
  classifyCommit,
  nextVersionFromCommits,
  parseChangelog,
  checkForUpdate,
} from "./updora.js";

test("SemVer parsing and ordering matches 2.0.0 rules", () => {
  assert.deepEqual(parseSemVer("v1.2.3-beta.1+build.4"), {
    major: 1,
    minor: 2,
    patch: 3,
    prerelease: "beta.1",
    buildMetadata: "build.4",
  });
  assert.equal(isNewerVersion("1.0.0", "1.0.0-beta.1"), true);
  assert.equal(isNewerVersion("1.0.0-beta.10", "1.0.0-beta.2"), true);
  assert.equal(compareSemVer("v1.0.0-debug", "1.0.0"), 0);
});

test("Conventional Commit classifier computes next SemVer", () => {
  assert.equal(classifyCommit("feat!: drop old format"), "major");
  assert.equal(classifyCommit("feat(web): add banner"), "minor");
  assert.equal(classifyCommit("fix: handle 404 cleanly"), "patch");
  assert.equal(classifyCommit("docs: update README"), "none");
  assert.equal(nextVersionFromCommits("1.2.3", ["docs: readme", "feat: theme"]), "1.3.0");
  assert.equal(nextVersionFromCommits("1.2.3", ["fix: a", "feat!: b"]), "2.0.0");
});

test("parseChangelog reads headings and sections", () => {
  const entries = parseChangelog(`
## [1.2.0] (2026-12-23)
### Features
- Obsidian monochrome theme
- Zero-dependency web module
  `);
  assert.equal(entries.length, 1);
  assert.equal(entries[0].version, "1.2.0");
  assert.equal(entries[0].sections[0].items.length, 2);
});

test("checkForUpdate supports multi-channel manifests", async () => {
  const fakeFetch = async () => ({
    ok: true,
    status: 200,
    json: async () => ({
      channels: {
        stable: { version: "1.2.0", prerelease: false, platforms: { web: { url: "https://example.com/stable" } } },
        prerelease: { version: "1.3.0-beta.1", prerelease: true, platforms: { web: { url: "https://example.com/beta" } } },
      },
    }),
  });
  const stable = await checkForUpdate({ currentVersion: "1.0.0", channel: "stable", manifestUrl: "https://example.com/m.json", fetchImpl: fakeFetch });
  const pre = await checkForUpdate({ currentVersion: "1.0.0", channel: "prerelease", manifestUrl: "https://example.com/m.json", fetchImpl: fakeFetch });
  assert.equal(stable.release.version, "1.2.0");
  assert.equal(pre.release.version, "1.3.0-beta.1");
});

test("checkForUpdate parses unified manifest", async () => {
  const fakeFetch = async () => ({
    ok: true,
    status: 200,
    json: async () => ({
      version: "1.4.0",
      tag: "v1.4.0",
      prerelease: false,
      created_at: "2026-12-23T00:00:00Z",
      description: "Web release",
      platforms: { web: { url: "https://example.com" } },
    }),
  });
  const res = await checkForUpdate({
    currentVersion: "1.0.0",
    manifestUrl: "https://example.com/update-manifest.json",
    fetchImpl: fakeFetch,
  });
  assert.equal(res.available, true);
  assert.equal(res.release.version, "1.4.0");
});
