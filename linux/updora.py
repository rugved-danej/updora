#!/usr/bin/env python3
"""Zero-dependency Updora self-update client, extension host, and desktop tokens for Linux."""

from dataclasses import dataclass, field
from datetime import datetime, timezone
import hashlib
import importlib.util
import json
import os
import platform
import re
import stat
import urllib.request
from typing import Callable, Dict, List, Optional, Tuple


DESKTOP_THEMES: Dict[str, Dict[str, str]] = {
    "dark": {
        "background": "#080808",
        "surface": "#111113",
        "surface_elevated": "#18181B",
        "outline": "#27272A",
        "on_background": "#FAFAFA",
        "on_surface_variant": "#A1A1AA",
        "accent": "#FFFFFF",
        "on_accent": "#080808",
        "track": "#27272A",
        "success": "#22C55E",
        "warning": "#F59E0B",
        "error": "#EF4444",
    },
    "light": {
        "background": "#F8F9FA",
        "surface": "#FFFFFF",
        "surface_elevated": "#F1F3F5",
        "outline": "#E2E8F0",
        "on_background": "#0A0A0B",
        "on_surface_variant": "#64748B",
        "accent": "#0A0A0B",
        "on_accent": "#FFFFFF",
        "track": "#E2E8F0",
        "success": "#16A34A",
        "warning": "#D97706",
        "error": "#DC2626",
    },
}


@dataclass
class SoundConfig:
    on_update_available: Optional[Callable[[], None]] = None
    on_update_completed: Optional[Callable[[], None]] = None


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


def classify_section(category: str) -> str:
    low = (category or "").lower()
    if any(tok in low for tok in ("break", "remov", "deprecat")):
        return "breaking"
    if any(tok in low for tok in ("secur", "cve", "vuln", "privac")):
        return "security"
    if any(tok in low for tok in ("feat", "new", "added")):
        return "features"
    if any(tok in low for tok in ("fix", "bug")):
        return "fixes"
    if any(tok in low for tok in ("perf", "speed")):
        return "performance"
    if any(tok in low for tok in ("improv", "change", "refactor", "ui")):
        return "improvements"
    return "other"


def section_plural_label(kind: str, count: int) -> str:
    return {
        "features": "feature" if count == 1 else "features",
        "fixes": "fix" if count == 1 else "fixes",
        "security": "patch" if count == 1 else "patches",
        "breaking": "breaking change" if count == 1 else "breaking changes",
        "performance": "perf",
        "improvements": "improvement" if count == 1 else "improvements",
    }.get(kind, "note" if count == 1 else "notes")


def format_bytes(num_bytes: int) -> str:
    if num_bytes <= 0:
        return "0 B"
    kb = 1024.0
    mb = kb * 1024.0
    gb = mb * 1024.0
    if num_bytes >= gb:
        return f"{num_bytes / gb:.2f} GB"
    if num_bytes >= mb:
        return f"{num_bytes / mb:.1f} MB"
    if num_bytes >= kb:
        return f"{num_bytes / kb:.0f} KB"
    return f"{num_bytes} B"


def format_release_date(raw: str, now: Optional[datetime] = None) -> str:
    trimmed = (raw or "").strip()
    if not trimmed:
        return ""
    cur = now or datetime.now(timezone.utc)
    if cur.tzinfo is None:
        cur = cur.replace(tzinfo=timezone.utc)

    instant: Optional[datetime] = None
    if "T" in trimmed:
        try:
            iso_str = trimmed.replace("Z", "+00:00")
            instant = datetime.fromisoformat(iso_str)
            if instant.tzinfo is None:
                instant = instant.replace(tzinfo=timezone.utc)
        except ValueError:
            instant = None

    if instant is not None:
        date_text = instant.astimezone(cur.tzinfo).strftime("%b %d, %Y").replace(" 0", " ")
        elapsed = (cur - instant).total_seconds()
        if 0 <= elapsed < 86400:
            mins = int(elapsed // 60)
            hours = int(elapsed // 3600)
            if mins < 1:
                return f"Just now · {date_text}"
            if mins < 60:
                return f"{mins}m ago · {date_text}"
            return f"{hours}h ago · {date_text}"
        day_diff = (cur.date() - instant.astimezone(cur.tzinfo).date()).days
        return _combine_relative_days(day_diff, date_text)

    try:
        day_only = datetime.strptime(trimmed[:10], "%Y-%m-%d").date()
        date_text = day_only.strftime("%b %d, %Y").replace(" 0", " ")
        day_diff = (cur.date() - day_only).days
        return _combine_relative_days(day_diff, date_text)
    except ValueError:
        return raw


def _combine_relative_days(day_diff: int, date_text: str) -> str:
    if day_diff == 0:
        return f"Today · {date_text}"
    if day_diff == 1:
        return f"Yesterday · {date_text}"
    if 2 <= day_diff <= 6:
        return f"{day_diff} days ago · {date_text}"
    if 7 <= day_diff <= 29:
        weeks = day_diff // 7
        label = "1 week ago" if weeks == 1 else f"{weeks} weeks ago"
        return f"{label} · {date_text}"
    return date_text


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


def filter_entries_by_kind(entries: List[ChangelogEntry], kind: Optional[str]) -> List[ChangelogEntry]:
    if not kind:
        return entries
    out: List[ChangelogEntry] = []
    for entry in entries:
        matching = [s for s in entry.sections if classify_section(s.category) == kind]
        if matching:
            out.append(
                ChangelogEntry(
                    version=entry.version,
                    date=entry.date,
                    is_prerelease=entry.is_prerelease,
                    sections=matching,
                    raw_notes=entry.raw_notes,
                )
            )
    return out


class UpdoraExtension:
    """Unrestricted extension base class for Linux Python plugins."""

    id: str = "extension"
    name: str = "Extension"
    version: str = "1.0.0"

    def on_load(self, extensions_dir: Optional[str]) -> None:
        pass

    def on_update_found(self, release: ReleaseAsset) -> Optional[ReleaseAsset]:
        return release

    def on_install_completed(self, release: Optional[ReleaseAsset]) -> None:
        pass

    def override_title(self, current: str) -> str:
        return current


@dataclass
class JsonDeclaredExtension(UpdoraExtension):
    id: str
    name: str
    version: str
    title_override: Optional[str] = None

    def override_title(self, current: str) -> str:
        return self.title_override if self.title_override else current


class UpdoraExtensionHost:
    """Scans a user-defined folder for `.updora.json`, `.json`, and `.py` plugins."""

    def __init__(self, directory: Optional[str] = None) -> None:
        self.directory = directory
        self.runtime_extensions: List[UpdoraExtension] = []
        self.disk_extensions: List[UpdoraExtension] = []

    @property
    def extensions(self) -> List[UpdoraExtension]:
        seen = set()
        merged: List[UpdoraExtension] = []
        for ext in self.runtime_extensions + self.disk_extensions:
            if ext.id not in seen:
                seen.add(ext.id)
                merged.append(ext)
        return merged

    def register(self, ext: UpdoraExtension) -> None:
        self.runtime_extensions = [e for e in self.runtime_extensions if e.id != ext.id]
        self.runtime_extensions.append(ext)
        ext.on_load(self.directory)

    def reload(self) -> None:
        self.disk_extensions.clear()
        if self.directory:
            os.makedirs(self.directory, exist_ok=True)
            for name in sorted(os.listdir(self.directory)):
                path = os.path.join(self.directory, name)
                if not os.path.isfile(path):
                    continue
                low = name.lower()
                if low.endswith(".updora.json") or low.endswith(".json"):
                    ext = self._load_json(path)
                    if ext:
                        self.disk_extensions.append(ext)
                elif low.endswith(".py"):
                    ext = self._load_python(path)
                    if ext:
                        self.disk_extensions.append(ext)
        for ext in self.extensions:
            ext.on_load(self.directory)

    @staticmethod
    def _load_json(path: str) -> Optional[UpdoraExtension]:
        try:
            with open(path, "r", encoding="utf-8") as fh:
                data = json.load(fh)
            ext_id = data.get("id") or os.path.splitext(os.path.basename(path))[0]
            return JsonDeclaredExtension(
                id=ext_id,
                name=data.get("name", ext_id),
                version=data.get("version", "1.0.0"),
                title_override=(data.get("strings") or {}).get("updateAvailableTitle"),
            )
        except Exception:
            return None

    @staticmethod
    def _load_python(path: str) -> Optional[UpdoraExtension]:
        try:
            spec = importlib.util.spec_from_file_location("updora_user_ext", path)
            if spec is None or spec.loader is None:
                return None
            mod = importlib.util.module_from_spec(spec)
            spec.loader.exec_module(mod)
            factory = getattr(mod, "create_extension", None)
            if callable(factory):
                ext = factory()
                if isinstance(ext, UpdoraExtension):
                    return ext
            return None
        except Exception:
            return None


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


def parse_manifest_payload(data: dict, current_version: str) -> Tuple[Optional[ReleaseAsset], List[ChangelogEntry]]:
    linux_obj = (data.get("platforms") or {}).get("linux") or {}
    version = str(linux_obj.get("version") or data.get("version") or "")
    url = str(linux_obj.get("url") or data.get("url") or "")
    page_url = str(linux_obj.get("pageUrl") or data.get("pageUrl") or url)
    notes = str(linux_obj.get("notes") or data.get("description") or "").strip()
    norm = normalize_version(version) if version else ""
    _, _, _, is_stable, _ = parse_semver(version or "0.0.0")
    asset = ReleaseAsset(
        version=norm,
        tag=version,
        name=str(linux_obj.get("name") or ""),
        download_url=url,
        page_url=page_url,
        size_bytes=int(linux_obj.get("sizeBytes") or 0),
        sha256=linux_obj.get("sha256"),
        notes=notes,
        is_prerelease=(is_stable == 0),
        published_at=str(data.get("publishedAt") or ""),
    )
    entries = [from_release_notes(asset)] if (notes or norm) else []
    if version and is_newer(version, current_version):
        return asset, entries
    return None, entries


def check_github(
    owner: str,
    repo: str,
    current_version: str,
    include_prereleases: bool = False,
    changelog_mode: str = "auto",
    stable_branch: str = "main",
    prerelease_branch: str = "dev",
    changelog_path: str = "CHANGELOG.md",
    sounds: Optional[SoundConfig] = None,
) -> Tuple[Optional[ReleaseAsset], List[ChangelogEntry]]:
    req = urllib.request.Request(
        f"https://api.github.com/repos/{owner}/{repo}/releases?per_page=15",
        headers={"Accept": "application/vnd.github+json", "User-Agent": "Updora-Linux/1.1"},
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
                published_at=obj.get("published_at") or "",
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
        if sounds and sounds.on_update_available:
            sounds.on_update_available()
        return latest, entries
    return None, entries


def download_and_verify(
    asset: ReleaseAsset,
    dest_dir: str,
    on_progress: Optional[Callable[[int, int], None]] = None,
) -> str:
    os.makedirs(dest_dir, exist_ok=True)
    name = asset.name or f"update-{asset.version}.AppImage"
    dest = os.path.join(dest_dir, name)
    part = f"{dest}.part"
    h = hashlib.sha256()
    req = urllib.request.Request(asset.download_url, headers={"User-Agent": "Updora-Linux/1.1"})
    try:
        with urllib.request.urlopen(req, timeout=60) as resp, open(part, "wb") as out:
            total = int(resp.headers.get("Content-Length") or asset.size_bytes or 0)
            copied = 0
            while True:
                chunk = resp.read(65536)
                if not chunk:
                    break
                out.write(chunk)
                h.update(chunk)
                copied += len(chunk)
                if on_progress:
                    on_progress(copied, total)
        actual = h.hexdigest()
        if asset.sha256 and actual.lower() != asset.sha256.lower():
            raise ValueError(f"SHA-256 mismatch: expected {asset.sha256}, got {actual}")
        os.replace(part, dest)
        if dest.lower().endswith(".appimage"):
            mode = os.stat(dest).st_mode
            os.chmod(dest, mode | stat.S_IXUSR | stat.S_IXGRP)
        return dest
    except Exception:
        if os.path.exists(part):
            os.remove(part)
        raise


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
