#!/usr/bin/env python3
"""Runnable Updora Linux example app using the unified responsive Desktop UI (Tkinter) or --cli mode."""

import os
import sys

SDK_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", "sdks", "linux"))
sys.path.insert(0, SDK_ROOT)

from updora import (
    ChangelogEntry,
    ChangelogSection,
    DESKTOP_THEMES,
    ReleaseAsset,
    from_release_notes,
    is_newer,
    show_updora_desktop_window,
)


def main() -> None:
    current = "1.0.0"
    release = ReleaseAsset(
        version="1.2.0",
        tag="v1.2.0",
        name="MyApp-1.2.0-x86_64.AppImage",
        download_url="https://example.com/MyApp-1.2.0-x86_64.AppImage",
        page_url="https://github.com/rugved-danej/updora/releases",
        size_bytes=18_500_000,
        sha256=None,
        notes=(
            "### Features\n"
            "- Unified mobile and desktop UI with timeline rail and section cards\n"
            "- Responsive layout across compact windows, laptops, tablets, and 4K displays\n"
            "- Animated wavy circular progress ring and floating pill dock\n"
            "### Improvements\n"
            "- Adaptive spacing and dynamic progress ring scaling on window resize\n"
            "### Security\n"
            "- SHA-256 verified downloads"
        ),
        is_prerelease=False,
        published_at="2026-12-23T08:00:00Z",
    )
    older = ChangelogEntry(
        version="1.1.1",
        date="2026-12-21",
        is_prerelease=False,
        sections=[
            ChangelogSection("Bug Fixes", ["Fixed window sizing on smaller displays"]),
            ChangelogSection("Performance", ["Reduced memory footprint during update checks"]),
        ],
        raw_notes="",
    )
    entries = [from_release_notes(release), older]

    if "--cli" in sys.argv:
        print(
            f"Updora Linux Example | Update: {is_newer(release.version, current)} | "
            f"Releases: {len(entries)} | Theme bg: {DESKTOP_THEMES['dark']['background']}"
        )
        return

    import time

    def simulate_download(on_progress):
        total = release.size_bytes
        for step in range(1, 26):
            on_progress(int(total * step / 25), total)
            time.sleep(0.08)

    show_updora_desktop_window(
        app_name="Updora Linux Sample",
        current_version=current,
        release=release,
        entries=entries,
        theme_mode="dark",
        on_download=simulate_download,
    )


if __name__ == "__main__":
    main()
