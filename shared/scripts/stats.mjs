#!/usr/bin/env node
/**
 * Fetches real, public adoption metrics for Updora from npm and GitHub APIs.
 * Zero silent telemetry or tracking is ever embedded in user apps.
 *
 * Usage:
 *   node shared/scripts/stats.mjs [--repo owner/name] [--npm pkg] [--json] [--out path]
 */

import { writeFileSync } from "node:fs";

const args = process.argv.slice(2);
function flag(name, fallback = "") {
  const i = args.indexOf(`--${name}`);
  return i >= 0 && args[i + 1] ? args[i + 1] : fallback;
}
const asJson = args.includes("--json");
const repo = flag("repo", "rugved-danej/updora");
const npmPkg = flag("npm", "updora");
const outPath = flag("out", "");
const token = process.env.GITHUB_TOKEN || process.env.GH_TOKEN || "";

async function fetchJson(url, headers = {}) {
  try {
    const res = await fetch(url, {
      headers: { "User-Agent": "Updora-Stats/1.0", ...headers },
    });
    if (!res.ok) return { ok: false, status: res.status, data: null };
    return { ok: true, status: res.status, data: await res.json() };
  } catch (err) {
    return { ok: false, status: 0, error: String(err), data: null };
  }
}

const ghHeaders = {
  Accept: "application/vnd.github+json",
  ...(token ? { Authorization: `Bearer ${token}` } : {}),
};

const today = new Date().toISOString().slice(0, 10);
const [
  npmWeek,
  npmMonth,
  npmTotal,
  repoInfo,
  releasesInfo,
  codeDependents,
] = await Promise.all([
  fetchJson(`https://api.npmjs.org/downloads/point/last-week/${encodeURIComponent(npmPkg)}`),
  fetchJson(`https://api.npmjs.org/downloads/point/last-month/${encodeURIComponent(npmPkg)}`),
  fetchJson(`https://api.npmjs.org/downloads/point/2026-01-01:${today}/${encodeURIComponent(npmPkg)}`),
  fetchJson(`https://api.github.com/repos/${repo}`, ghHeaders),
  fetchJson(`https://api.github.com/repos/${repo}/releases?per_page=100`, ghHeaders),
  token
    ? fetchJson(
        `https://api.github.com/search/code?q=${encodeURIComponent(
          `"dev.rugved:updora" OR "com.github.rugved-danej:updora" -repo:${repo}`
        )}&per_page=1`,
        ghHeaders
      )
    : Promise.resolve({ ok: false, status: 0, data: null }),
]);

const releaseDownloads = Array.isArray(releasesInfo.data)
  ? releasesInfo.data.reduce(
      (sum, rel) =>
        sum +
        (Array.isArray(rel.assets)
          ? rel.assets.reduce((aSum, a) => aSum + (Number(a.download_count) || 0), 0)
          : 0),
      0
    )
  : 0;

const metrics = {
  generatedAt: new Date().toISOString(),
  repo,
  npmPackage: npmPkg,
  npm: {
    lastWeek: npmWeek.ok ? Number(npmWeek.data?.downloads || 0) : npmWeek.status === 404 ? 0 : null,
    lastMonth: npmMonth.ok ? Number(npmMonth.data?.downloads || 0) : npmMonth.status === 404 ? 0 : null,
    totalSince2026: npmTotal.ok ? Number(npmTotal.data?.downloads || 0) : npmTotal.status === 404 ? 0 : null,
    statsPending: npmWeek.status === 404,
  },
  github: {
    stars: repoInfo.ok ? Number(repoInfo.data?.stargazers_count || 0) : null,
    forks: repoInfo.ok ? Number(repoInfo.data?.forks_count || 0) : null,
    watchers: repoInfo.ok ? Number(repoInfo.data?.subscribers_count || 0) : null,
    openIssues: repoInfo.ok ? Number(repoInfo.data?.open_issues_count || 0) : null,
    releasesCount: Array.isArray(releasesInfo.data) ? releasesInfo.data.length : null,
    releaseAssetDownloads: releasesInfo.ok ? releaseDownloads : null,
    publicCodeDependents: codeDependents.ok ? Number(codeDependents.data?.total_count || 0) : null,
  },
  totals: {
    combinedKnownDownloads:
      (npmTotal.ok ? Number(npmTotal.data?.downloads || 0) : 0) +
      (releasesInfo.ok ? releaseDownloads : 0),
  },
};

if (outPath) {
  writeFileSync(outPath, JSON.stringify(metrics, null, 2) + "\n", "utf8");
}

if (asJson) {
  console.log(JSON.stringify(metrics, null, 2));
} else {
  const fmt = (v) => (v === null ? "n/a" : v.toLocaleString("en-US"));
  console.log(`Updora Usage Stats (${metrics.generatedAt.slice(0, 10)})`);
  console.log(`----------------------------------------`);
  console.log(`npm (${npmPkg}) last week:          ${fmt(metrics.npm.lastWeek)}${metrics.npm.statsPending ? " (pending daily rollup)" : ""}`);
  console.log(`npm (${npmPkg}) last month:         ${fmt(metrics.npm.lastMonth)}${metrics.npm.statsPending ? " (pending daily rollup)" : ""}`);
  console.log(`npm (${npmPkg}) total (since 2026): ${fmt(metrics.npm.totalSince2026)}${metrics.npm.statsPending ? " (pending daily rollup)" : ""}`);
  console.log(`GitHub release asset downloads:  ${fmt(metrics.github.releaseAssetDownloads)}`);
  console.log(`Combined known downloads:        ${fmt(metrics.totals.combinedKnownDownloads)}`);
  console.log(`GitHub stars / forks / watchers: ${fmt(metrics.github.stars)} / ${fmt(metrics.github.forks)} / ${fmt(metrics.github.watchers)}`);
  console.log(`Public code dependents (GitHub): ${metrics.github.publicCodeDependents === null ? "requires GITHUB_TOKEN" : fmt(metrics.github.publicCodeDependents)}`);
}
