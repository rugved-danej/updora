/**
 * updora: zero-dependency update helper for PWAs, WebViews, Capacitor, and Electron.
 * Shares the exact same SemVer 2.0.0 rules and JSON manifest format as Updora Android.
 */

const SEMVER_RE = /^[vV]?(\d+)(?:\.(\d+))?(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+([0-9A-Za-z.-]+))?$/;
const BREAKING_RE = /^[a-z]+(\([^)]+\))?!:/;
const MINOR_RE = /^feat(\([^)]+\))?:/;
const PATCH_RE = /^(fix|perf|refactor|revert)(\([^)]+\))?:/;

/** Parse a SemVer string leniently (`v1.2.3-beta.1+build.2`), or return null. */
export function parseSemVer(raw) {
  if (typeof raw !== "string") return null;
  const m = SEMVER_RE.exec(raw.trim());
  if (!m) return null;
  return {
    major: Number(m[1]),
    minor: Number(m[2] ?? 0),
    patch: Number(m[3] ?? 0),
    prerelease: m[4] || null,
    buildMetadata: m[5] || null,
  };
}

export function isPrerelease(raw) {
  const v = parseSemVer(raw);
  if (!v || !v.prerelease) return false;
  const lower = v.prerelease.toLowerCase();
  return lower !== "debug" && lower !== "release";
}

export function normalizeVersion(raw) {
  const v = parseSemVer(raw);
  if (!v) return String(raw ?? "").trim().replace(/^v/i, "").split("+")[0];
  return `${v.major}.${v.minor}.${v.patch}${v.prerelease ? `-${v.prerelease}` : ""}`;
}

export function compareSemVer(a, b) {
  const l = parseSemVer(a);
  const r = parseSemVer(b);
  if (!l || !r) return normalizeVersion(a).localeCompare(normalizeVersion(b));
  for (const key of ["major", "minor", "patch"]) {
    if (l[key] !== r[key]) return l[key] - r[key];
  }
  const lp = isPrerelease(a) ? l.prerelease : null;
  const rp = isPrerelease(b) ? r.prerelease : null;
  if (!lp && !rp) return 0;
  if (!lp) return 1;
  if (!rp) return -1;
  const la = lp.split(".");
  const ra = rp.split(".");
  for (let i = 0; i < Math.max(la.length, ra.length); i++) {
    if (la[i] === undefined) return -1;
    if (ra[i] === undefined) return 1;
    const ln = /^\d+$/.test(la[i]) ? Number(la[i]) : null;
    const rn = /^\d+$/.test(ra[i]) ? Number(ra[i]) : null;
    if (ln !== null && rn !== null && ln !== rn) return ln - rn;
    if (ln !== null && rn === null) return -1;
    if (ln === null && rn !== null) return 1;
    const cmp = la[i].localeCompare(ra[i], undefined, { sensitivity: "base" });
    if (cmp !== 0) return cmp;
  }
  return 0;
}

export function isNewerVersion(candidate, current) {
  return compareSemVer(candidate, current) > 0;
}

/** Classify a Conventional Commit message into `"major" | "minor" | "patch" | "none"`. */
export function classifyCommit(message) {
  const text = String(message ?? "").trim();
  if (!text) return "none";
  const header = text.split(/\r?\n/, 1)[0].trim();
  if (text.includes("BREAKING CHANGE:") || BREAKING_RE.test(header)) return "major";
  if (MINOR_RE.test(header)) return "minor";
  if (PATCH_RE.test(header)) return "patch";
  return "none";
}

/** Compute the next SemVer version given a list of commit messages. */
export function nextVersionFromCommits(current, messages) {
  const v = parseSemVer(current);
  if (!v) throw new Error(`Invalid SemVer: ${current}`);
  const rank = { none: 0, patch: 1, minor: 2, major: 3 };
  let best = "none";
  for (const msg of messages) {
    const bump = classifyCommit(msg);
    if (rank[bump] > rank[best]) best = bump;
  }
  if (best === "major") return `${v.major + 1}.0.0`;
  if (best === "minor") return `${v.major}.${v.minor + 1}.0`;
  if (best === "patch") return `${v.major}.${v.minor}.${v.patch + 1}`;
  return normalizeVersion(current);
}

/** Parse a Markdown changelog into version entries matching Android's MarkdownChangelogParser. */
export function parseChangelog(markdown) {
  if (!markdown || !markdown.trim()) return [];
  const headerRe = /^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?/;
  const sectionRe = /^###\s+(.+)$/;
  const bulletRe = /^[-*]\s+(.+)$/;
  const entries = [];
  let cur = null;
  let category = "Changes";

  const flush = () => {
    if (!cur) return;
    cur.sections = [...cur.sectionMap.entries()]
      .filter(([, items]) => items.length > 0)
      .map(([cat, items]) => ({ category: cat, items }));
    delete cur.sectionMap;
    entries.push(cur);
    cur = null;
    category = "Changes";
  };

  for (const line of markdown.split(/\r?\n/)) {
    const trimmed = line.trim();
    const h = headerRe.exec(trimmed);
    if (h) {
      flush();
      const version = normalizeVersion(h[1]);
      cur = { version, date: h[2] || "", isPrerelease: isPrerelease(version), sectionMap: new Map(), rawNotes: "" };
      continue;
    }
    if (!cur) continue;
    cur.rawNotes += line + "\n";
    const s = sectionRe.exec(trimmed);
    if (s) {
      category = s[1].trim();
      if (!cur.sectionMap.has(category)) cur.sectionMap.set(category, []);
      continue;
    }
    const b = bulletRe.exec(trimmed);
    if (b && b[1].trim()) {
      if (!cur.sectionMap.has(category)) cur.sectionMap.set(category, []);
      cur.sectionMap.get(category).push(b[1].trim());
    }
  }
  flush();
  return entries;
}

/**
 * Check for updates from either GitHub Releases or a shared `update-manifest.json` URL.
 * Works in browsers, PWAs, Electron, Tauri, Capacitor, and Node.js 18+.
 */
export async function checkForUpdate({
  currentVersion,
  channel = "stable",
  owner,
  repo,
  manifestUrl,
  fetchImpl = globalThis.fetch,
}) {
  if (!fetchImpl) throw new Error("fetch is not available in this environment");
  if (manifestUrl) {
    const res = await fetchImpl(manifestUrl, { headers: { Accept: "application/json" } });
    if (!res.ok) throw new Error(`Manifest request failed (HTTP ${res.status})`);
    const raw = await res.json();
    const data = raw.channels
      ? (channel === "prerelease" ? (raw.channels.prerelease || raw.channels.stable || raw) : (raw.channels.stable || raw))
      : raw;
    const version = normalizeVersion(data.version);
    const pre = data.prerelease ?? isPrerelease(version);
    if (channel === "stable" && pre) return { available: false, status: "up-to-date" };
    if (!isNewerVersion(version, currentVersion)) return { available: false, status: "up-to-date" };
    return {
      available: true,
      status: "available",
      release: {
        version,
        tag: data.tag || `v${version}`,
        url: data.platforms?.web?.url || data.platforms?.android?.url || data.download_url || data.page_url || "",
        pageUrl: data.page_url || "",
        changelogUrl: data.changelog_url || "",
        notes: data.description || "",
        prerelease: pre,
        publishedAt: (data.created_at || "").slice(0, 10),
      },
    };
  }

  if (!owner || !repo) throw new Error("Provide either manifestUrl or both owner and repo");
  const res = await fetchImpl(`https://api.github.com/repos/${owner}/${repo}/releases?per_page=15`, {
    headers: { Accept: "application/vnd.github+json" },
  });
  if (res.status === 404) return { available: false, status: "up-to-date" };
  if (!res.ok) throw new Error(`GitHub releases request failed (HTTP ${res.status})`);
  const releases = await res.json();
  const candidates = releases
    .filter((r) => !r.draft && (channel === "prerelease" || !r.prerelease))
    .map((r) => ({
      version: normalizeVersion(r.tag_name),
      tag: r.tag_name,
      url: r.html_url,
      pageUrl: r.html_url,
      notes: (r.body || "").trim(),
      prerelease: Boolean(r.prerelease),
      publishedAt: (r.published_at || "").slice(0, 10),
    }))
    .sort((a, b) => compareSemVer(b.version, a.version));

  const newest = candidates[0];
  if (!newest || !isNewerVersion(newest.version, currentVersion)) {
    return { available: false, status: "up-to-date" };
  }
  return { available: true, status: "available", release: newest };
}

/**
 * Mounts a minimal monochrome update banner inside any browser app / PWA.
 * Pass `accent`, `background`, or `surface` in `theme` to customize colors.
 */
export function mountUpdateBanner(release, {
  theme = {},
  onUpdate = () => {
    if (release.url) window.open(release.url, "_blank", "noopener");
  },
  title = "Update available",
  actionLabel = "Update",
} = {}) {
  if (typeof document === "undefined") return null;
  const bg = theme.surface || "#141416";
  const border = theme.outline || "#2C2C32";
  const fg = theme.onBackground || "#F5F5F7";
  const muted = theme.onSurfaceVariant || "#A1A1AA";
  const accent = theme.accent || "#FFFFFF";
  const onAccent = theme.onAccent || "#080808";

  const el = document.createElement("div");
  el.setAttribute("role", "status");
  el.style.cssText = `
    position:fixed; left:50%; bottom:20px; transform:translateX(-50%);
    z-index:99999; display:flex; align-items:center; gap:14px;
    padding:12px 16px; border-radius:999px; background:${bg};
    border:1px solid ${border}; color:${fg}; font-family:system-ui,-apple-system,sans-serif;
    box-shadow:0 12px 32px rgba(0,0,0,0.45); max-width:calc(100vw - 32px);
  `;
  const textWrap = document.createElement("div");
  textWrap.style.cssText = "display:flex;flex-direction:column;gap:2px;";

  const heading = document.createElement("strong");
  heading.style.cssText = "font-size:14px;line-height:1.2;";
  heading.textContent = `${title} · v${release.version}`;

  const sub = document.createElement("span");
  sub.style.cssText = `font-size:12px;color:${muted};`;
  sub.textContent = release.prerelease ? "Pre-release build" : "Ready to apply";

  textWrap.append(heading, sub);

  const updateBtn = document.createElement("button");
  updateBtn.type = "button";
  updateBtn.style.cssText = `border:0;cursor:pointer;border-radius:999px;padding:8px 16px;background:${accent};color:${onAccent};font-weight:600;font-size:13px;`;
  updateBtn.textContent = actionLabel;

  const closeBtn = document.createElement("button");
  closeBtn.type = "button";
  closeBtn.setAttribute("aria-label", "Dismiss");
  closeBtn.style.cssText = `border:0;cursor:pointer;background:transparent;color:${muted};font-size:18px;line-height:1;padding:0 4px;`;
  closeBtn.textContent = "×";

  el.append(textWrap, updateBtn, closeBtn);
  updateBtn.addEventListener("click", () => onUpdate(release));
  closeBtn.addEventListener("click", () => el.remove());
  document.body.appendChild(el);
  return el;
}

/** Register a PWA service worker and invoke `onUpdateReady` when a new build waits. */
export async function registerServiceWorkerUpdates(swUrl = "/sw.js", onUpdateReady = () => {}) {
  if (typeof navigator === "undefined" || !("serviceWorker" in navigator)) return null;
  const reg = await navigator.serviceWorker.register(swUrl);
  reg.addEventListener("updatefound", () => {
    const worker = reg.installing;
    if (!worker) return;
    worker.addEventListener("statechange", () => {
      if (worker.state === "installed" && navigator.serviceWorker.controller) {
        onUpdateReady(reg, worker);
      }
    });
  });
  return reg;
}
