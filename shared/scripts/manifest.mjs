#!/usr/bin/env node
import { readFileSync, writeFileSync, statSync } from "node:fs";
import { createHash } from "node:crypto";
import { basename } from "node:path";

// Generates update-manifest.json shared by all Updora SDKs.
// Usage:
//   node shared/scripts/manifest.mjs --repo owner/name --version v1.1.1 \
//     [--apk path] [--asset platform=path ...] [--web-url url] [--out update-manifest.json]

const args = process.argv.slice(2);
function flag(name, fallback = "") {
  const i = args.indexOf(`--${name}`);
  return i >= 0 && args[i + 1] ? args[i + 1] : fallback;
}
function flags(name) {
  const out = [];
  for (let i = 0; i < args.length; i++) {
    if (args[i] === `--${name}` && args[i + 1]) {
      out.push(args[i + 1]);
      i++;
    }
  }
  return out;
}

function describeFile(repo, tag, filePath) {
  const buf = readFileSync(filePath);
  const sha256 = createHash("sha256").update(buf).digest("hex");
  const fileName = basename(filePath);
  return {
    url: `https://github.com/${repo}/releases/download/${tag}/${fileName}`,
    file_name: fileName,
    size: statSync(filePath).size,
    sha256,
  };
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
  const info = describeFile(repo, tag, apkPath);
  manifest.download_url = info.url;
  manifest.file_name = info.file_name;
  manifest.size = info.size;
  manifest.sha256 = info.sha256;
  manifest.platforms.android = info;
}

for (const entry of flags("asset")) {
  const eq = entry.indexOf("=");
  if (eq <= 0) continue;
  const platform = entry.slice(0, eq).trim().toLowerCase();
  const filePath = entry.slice(eq + 1).trim();
  if (!platform || !filePath) continue;
  const info = describeFile(repo, tag, filePath);
  if (platform === "android" && !manifest.download_url) {
    manifest.download_url = info.url;
    manifest.file_name = info.file_name;
    manifest.size = info.size;
    manifest.sha256 = info.sha256;
  }
  if (platform === "web") {
    manifest.platforms.web = {
      ...info,
      reload_required: false,
    };
  } else {
    manifest.platforms[platform] = info;
  }
}

if (webUrl) {
  manifest.platforms.web = {
    ...(manifest.platforms.web || {}),
    url: webUrl,
    reload_required: true,
  };
}

writeFileSync(outPath, JSON.stringify(manifest, null, 2) + "\n", "utf8");
console.log(`Wrote ${outPath} for ${tag} (${Object.keys(manifest.platforms).length} platforms)`);
