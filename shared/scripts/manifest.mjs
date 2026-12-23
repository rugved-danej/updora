#!/usr/bin/env node
import { readFileSync, writeFileSync, statSync } from "node:fs";
import { createHash } from "node:crypto";
import { basename } from "node:path";

// Generates update-manifest.json shared by Updora Android and updora.
// Usage: node shared/scripts/manifest.mjs --repo owner/name --version 1.0.0 [--apk path] [--web-url url] [--out update-manifest.json]

const args = process.argv.slice(2);
function flag(name, fallback = "") {
  const i = args.indexOf(`--${name}`);
  return i >= 0 && args[i + 1] ? args[i + 1] : fallback;
}

const repo = flag("repo", "rugved-danej/updora");
const version = flag("version", "1.0.0").replace(/^v/i, "");
const apkPath = flag("apk");
const webUrl = flag("web-url");
const outPath = flag("out", "update-manifest.json");
const tag = `v${version}`;

const manifest = {
  version,
  tag,
  prerelease: version.includes("-") && !/-(debug|release)$/i.test(version),
  created_at: new Date().toISOString(),
  page_url: `https://github.com/${repo}/releases/tag/${tag}`,
  changelog_url: `https://raw.githubusercontent.com/${repo}/main/CHANGELOG.md`,
  platforms: {},
};

if (apkPath) {
  const buf = readFileSync(apkPath);
  const sha256 = createHash("sha256").update(buf).digest("hex");
  const fileName = basename(apkPath);
  manifest.download_url = `https://github.com/${repo}/releases/download/${tag}/${fileName}`;
  manifest.file_name = fileName;
  manifest.size = statSync(apkPath).size;
  manifest.sha256 = sha256;
  manifest.platforms.android = {
    url: manifest.download_url,
    file_name: fileName,
    size: manifest.size,
    sha256,
  };
}

if (webUrl) {
  manifest.platforms.web = {
    url: webUrl,
    reload_required: true,
  };
}

writeFileSync(outPath, JSON.stringify(manifest, null, 2) + "\n", "utf8");
console.log(`Wrote ${outPath} for ${tag}`);
