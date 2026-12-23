#!/usr/bin/env python3
"""Zero-dependency Updora self-update client for Linux (and macOS/Windows Python apps)."""

from dataclasses import dataclass
import hashlib
import json
import os
import platform
import re
import stat
import urllib.request
from typing import List, Optional, Tuple


@dataclass
class ReleaseAsset:
    version: str
    tag: str
    name: str
    download_url: str
    page_url: str
    size_bytes: int
    sha256: Optional[str]
    notes: str
    is_prerelease: bool
    published_at: str


@dataclass
class ChangelogSection:
    category: str
    items: List[str]


@dataclass
class ChangelogEntry:
    version: str
    date: str
    is_prerelease: bool
    sections: List[ChangelogSection]
    raw_notes: str


def parse_semver(raw: str) -> Tuple[int, int, int, int, List[str]]:
    base = raw.strip().lstrip("vV").split("+", 1)[0]
    parts = base.split("-", 1)
    core = [int(p) if p.isdigit() else 0 for p in parts[0].split(".")]
    major = core[0] if len(core) > 0 else 0
    minor = core[1] if len(core) > 1 else 0
    patch = core[2] if len(core) > 2 else 0
    pre = parts[1].split(".") if len(parts) > 1 and parts[1] else []
    is_stable = 1 if not pre else 0
    return major, minor, patch, is_stable, pre


def compare_semver(a: str, b: str) -> int:
    ma, mia, pa, sa, prea = parse_semver(a)
    mb, mib, pb, sb, preb = parse_semver(b)
    if (ma, mia, pa, sa) != (mb, mib, pb, sb):
        return -1 if (ma, mia, pa, sa) < (mb, mib, pb, sb) else 1
    for i in range(max(len(prea), len(preb))):
        if i >= len(prea):
            return -1
        if i >= len(preb):
            return 1
        xa, xb = prea[i], preb[i]
        if xa == xb:
            continue
        if xa.isdigit() and xb.isdigit():
            return -1 if int(xa) < int(xb) else 1
        if xa.isdigit() != xb.isdigit():
            return -1 if xa.isdigit() else 1
        return -1 if xa < xb else 1
    return 0


def is_newer(candidate: str, current: str) -> bool:
    return compare_semver(candidate, current) > 0


def normalize_version(raw: str) -> str:
    ma, mia, pa, _, pre = parse_semver(raw)
    base = f"{ma}.{mia}.{pa}"
    return f"{base}-{'.'.join(pre)}" if pre else base


def parse_changelog_markdown(markdown: str) -> List[ChangelogEntry]:
    header_re = re.compile(
        r"^#{1,2}\s+\[?v?([0-9]+(?:\.[0-9]+)*(?:-[A-Za-z0-9._-]+)?)\]?(?:.*?(\d{4}-\d{2}-\d{2}))?"
    )
    entries: List[ChangelogEntry] = []
    cur_ver: Optional[str] = None
    cur_date = ""
    cur_cat = "Changes"
    sections: dict = {}
    raw_lines: List[str] = []

    def flush() -> None:
        nonlocal cur_ver, cur_date, cur_cat, sections, raw_lines
        if not cur_ver:
            return
        built = [ChangelogSection(k, v) for k, v in sections.items() if v]
        _, _, _, is_stable, _ = parse_semver(cur_ver)
        entries.append(
            ChangelogEntry(
                version=normalize_version(cur_ver),
                date=cur_date,
                is_prerelease=(is_stable == 0),
                sections=built,
                raw_notes="\n".join(raw_lines).strip(),
            )
        )
        cur_ver = None
        cur_date = ""
        cur_cat = "Changes"
        sections = {}
        raw_lines = []

    for line in markdown.splitlines():
        trimmed = line.strip()
        m = header_re.match(trimmed)
        if m:
            flush()
            cur_ver = m.group(1)
            cur_date = m.group(2) or ""
            continue
        if cur_ver is None:
            continue
        raw_lines.append(line)
        if trimmed.startswith("### "):
            cur_cat = trimmed[4:].strip()
        elif trimmed.startswith("- ") or trimmed.startswith("* "):
            item = trimmed[2:].strip()
            if item:
                sections.setdefault(cur_cat, []).append(item)
    flush()
    return entries


def from_release_notes(asset: ReleaseAsset) -> ChangelogEntry:
    sections: dict = {}
    cur_cat = "Highlights"
    for line in asset.notes.splitlines():
        trimmed = line.strip()
        if trimmed.startswith("### "):
            cur_cat = trimmed[4:].strip()
        elif trimmed.startswith("- ") or trimmed.startswith("* "):
            item = trimmed[2:].strip()
            if item:
                sections.setdefault(cur_cat, []).append(item)
    built = [ChangelogSection(k, v) for k, v in sections.items() if v]
    if not built and asset.notes.strip():
        built = [ChangelogSection("Release Notes", [asset.notes.strip()])]
    return ChangelogEntry(
        version=asset.version,
        date=asset.published_at,
        is_prerelease=asset.is_prerelease,
        sections=built,
        raw_notes=asset.notes,
    )


def _pick_linux_asset(assets: List[dict]) -> Optional[dict]:
    machine = platform.machine().lower()
    arch_tokens = ["arm64", "aarch64"] if ("arm" in machine or "aarch64" in machine) else ["x86_64", "amd64", "x64"]
    preferred_exts = (".appimage", ".deb", ".rpm", ".tar.gz")
    ranked = []
    for a in assets:
        name = (a.get("name") or "").lower()
        ext_score = next((len(preferred_exts) - i for i, e in enumerate(preferred_exts) if name.endswith(e)), 0)
        arch_score = 2 if any(tok in name for tok in arch_tokens) else 0
        ranked.append((ext_score + arch_score, a))
    ranked.sort(key=lambda pair: pair[0], reverse=True)
    return ranked[0][1] if ranked else None


def check_github(
    owner: str,
    repo: str,
    current_version: str,
    include_prereleases: bool = False,
    changelog_mode: str = "auto",
    stable_branch: str = "main",
    prerelease_branch: str = "dev",
    changelog_path: str = "CHANGELOG.md",
) -> Tuple[Optional[ReleaseAsset], List[ChangelogEntry]]:
    req = urllib.request.Request(
        f"https://api.github.com/repos/{owner}/{repo}/releases?per_page=15",
        headers={"Accept": "application/vnd.github+json", "User-Agent": "Updora-Linux/1.0"},
    )
    with urllib.request.urlopen(req, timeout=15) as resp:
        data = json.loads(resp.read().decode("utf-8"))

    releases: List[ReleaseAsset] = []
    for obj in data:
        if obj.get("draft"):
            continue
        pre = bool(obj.get("prerelease"))
        if not include_prereleases and pre:
            continue
        tag = (obj.get("tag_name") or "").strip()
        if not tag:
            continue
        chosen = _pick_linux_asset(obj.get("assets") or [])
        digest = (chosen or {}).get("digest") or ""
        sha = digest.removeprefix("sha256:") if digest.startswith("sha256:") else None
        releases.append(
            ReleaseAsset(
                version=normalize_version(tag),
                tag=tag,
                name=(chosen or {}).get("name", ""),
                download_url=(chosen or {}).get("browser_download_url", ""),
                page_url=obj.get("html_url", ""),
                size_bytes=int((chosen or {}).get("size") or 0),
                sha256=sha,
                notes=(obj.get("body") or "").strip(),
                is_prerelease=pre,
                published_at=(obj.get("published_at") or "")[:10],
            )
        )

    latest = max(releases, key=lambda r: parse_semver(r.version), default=None)
    entries: List[ChangelogEntry] = []
    if changelog_mode == "release_notes_only":
        entries = [from_release_notes(r) for r in releases]
    else:
        branch = prerelease_branch if include_prereleases else stable_branch
        try:
            raw_url = f"https://raw.githubusercontent.com/{owner}/{repo}/{branch}/{changelog_path}"
            with urllib.request.urlopen(raw_url, timeout=15) as resp:
                entries = parse_changelog_markdown(resp.read().decode("utf-8"))
        except Exception:
            if changelog_mode == "markdown_only":
                entries = []
        if not entries and changelog_mode == "auto":
            entries = [from_release_notes(latest)] if latest else [from_release_notes(r) for r in releases]

    if latest and is_newer(latest.version, current_version):
        return latest, entries
    return None, entries


def download_and_verify(asset: ReleaseAsset, dest_dir: str) -> str:
    os.makedirs(dest_dir, exist_ok=True)
    name = asset.name or f"update-{asset.version}.AppImage"
    dest = os.path.join(dest_dir, name)
    part = f"{dest}.part"
    h = hashlib.sha256()
    req = urllib.request.Request(asset.download_url, headers={"User-Agent": "Updora-Linux/1.0"})
    with urllib.request.urlopen(req, timeout=60) as resp, open(part, "wb") as out:
        while True:
            chunk = resp.read(65536)
            if not chunk:
                break
            out.write(chunk)
            h.update(chunk)
    actual = h.hexdigest()
    if asset.sha256 and actual.lower() != asset.sha256.lower():
        os.remove(part)
        raise ValueError(f"SHA-256 mismatch: expected {asset.sha256}, got {actual}")
    os.replace(part, dest)
    if dest.lower().endswith(".appimage"):
        mode = os.stat(dest).st_mode
        os.chmod(dest, mode | stat.S_IXUSR | stat.S_IXGRP)
    return dest


if __name__ == "__main__":
    import sys

    if len(sys.argv) < 4:
        print("Usage: updora.py <owner> <repo> <current-version> [changelog-mode]")
        sys.exit(2)
    mode = sys.argv[4] if len(sys.argv) > 4 else "auto"
    update, notes = check_github(sys.argv[1], sys.argv[2], sys.argv[3], changelog_mode=mode)
    if not update:
        print(f"Up to date ({sys.argv[3]}).")
        sys.exit(0)
    print(f"Update available: {sys.argv[3]} -> {update.version} ({update.name})")
    print(f"Download: {update.download_url}")
