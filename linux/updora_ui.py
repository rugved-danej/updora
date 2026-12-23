#!/usr/bin/env python3
"""
Unified Updora Desktop UI for Linux (tkinter, zero external dependencies).
Matches macOS and Windows desktop layouts: Dark/Light obsidian tokens,
520x660 card window, top in-app toast notification, summary card with
interactive category filter pills + Clear chip, relative dates, custom
Canvas Wavy Circular Progress Ring (no speed/ETA), and floating dock.
"""

import math
from typing import Callable, Dict, List, Optional
from updora import (
    ChangelogEntry,
    DESKTOP_THEMES,
    ReleaseAsset,
    classify_section,
    filter_entries_by_kind,
    format_bytes,
    format_release_date,
    section_plural_label,
)


def compute_wavy_ring_points(
    cx: float,
    cy: float,
    base_radius: float,
    progress: float,
    phase: float = 0.0,
    wave_count: int = 14,
) -> List[float]:
    clamped = max(0.0, min(1.0, progress))
    if clamped <= 0.002:
        return []
    steps = max(36, int(220 * clamped))
    start = -math.pi / 2.0
    end = start + math.pi * 2.0 * clamped
    coords: List[float] = []
    for i in range(steps + 1):
        t = i / steps
        angle = start + (end - start) * t
        fade = min(1.0, math.sin(t * math.pi) * 3.0)
        r = base_radius + math.sin(angle * wave_count + phase) * 3.0 * fade
        coords.append(cx + math.cos(angle) * r)
        coords.append(cy + math.sin(angle) * r)
    return coords


def show_updora_desktop_window(
    app_name: str,
    current_version: str,
    release: Optional[ReleaseAsset],
    entries: List[ChangelogEntry],
    theme_mode: str = "dark",
    on_download: Optional[Callable[[Callable[[int, int], None]], None]] = None,
) -> None:
    import tkinter as tk

    tokens = DESKTOP_THEMES.get(theme_mode, DESKTOP_THEMES["dark"])
    root = tk.Tk()
    root.title(f"Update available · v{release.version}" if release else "Updora")
    root.geometry("520x660")
    root.configure(bg=tokens["background"])

    state = {"filter": None, "minimized": False, "cancelled": False}

    header = tk.Frame(root, bg=tokens["background"], padx=20, pady=16)
    header.pack(fill="x")
    header_left = tk.Frame(header, bg=tokens["background"])
    header_left.pack(side="left", fill="x", expand=True)
    tk.Label(
        header_left,
        text="Update available" if release else "Changelog",
        font=("Sans", 16, "bold"),
        bg=tokens["background"],
        fg=tokens["on_background"],
        anchor="w",
    ).pack(anchor="w")
    tk.Label(
        header_left,
        text=f"{app_name} · v{release.version if release else current_version}",
        font=("Sans", 10),
        bg=tokens["background"],
        fg=tokens["on_surface_variant"],
        anchor="w",
    ).pack(anchor="w")

    toast_frame = tk.Frame(
        root,
        bg=tokens["surface_elevated"],
        highlightbackground=tokens["outline"],
        highlightthickness=1,
        padx=14,
        pady=8,
    )
    if release:
        tk.Label(
            toast_frame,
            text=f"Update available · v{release.version} · Click Download below",
            bg=tokens["surface_elevated"],
            fg=tokens["on_background"],
            font=("Sans", 9, "bold"),
        ).pack(side="left", fill="x", expand=True)
        tk.Button(
            toast_frame,
            text="✕",
            bg=tokens["surface_elevated"],
            fg=tokens["on_surface_variant"],
            relief="flat",
            command=toast_frame.pack_forget,
        ).pack(side="right")
        toast_frame.pack(fill="x", padx=20, pady=(0, 8))
        root.after(6000, toast_frame.pack_forget)

    body = tk.Frame(root, bg=tokens["background"], padx=20)
    body.pack(fill="both", expand=True)

    footer = tk.Frame(root, bg=tokens["background"], padx=20, pady=14)
    footer.pack(fill="x")

    def render_changelog() -> None:
        for w in body.winfo_children():
            w.destroy()
        counts: Dict[str, int] = {}
        for entry in entries:
            for sec in entry.sections:
                k = classify_section(sec.category)
                counts[k] = counts.get(k, 0) + len(sec.items)

        pill_bar = tk.Frame(body, bg=tokens["background"])
        pill_bar.pack(fill="x", pady=(0, 10))
        for k in ("features", "fixes", "security", "breaking", "performance", "improvements"):
            if counts.get(k, 0) <= 0:
                continue
            active = state["filter"] == k
            tk.Button(
                pill_bar,
                text=f"{counts[k]} {section_plural_label(k, counts[k])}",
                bg=tokens["surface_elevated"],
                fg=tokens["accent"] if active else tokens["on_surface_variant"],
                relief="flat",
                command=lambda kind=k: toggle_filter(kind),
            ).pack(side="left", padx=3)
        if state["filter"]:
            tk.Button(
                pill_bar,
                text="Clear",
                bg=tokens["surface_elevated"],
                fg=tokens["on_background"],
                relief="flat",
                command=lambda: toggle_filter(None),
            ).pack(side="left", padx=3)

        for entry in filter_entries_by_kind(entries, state["filter"]):
            card = tk.Frame(
                body,
                bg=tokens["surface"],
                highlightbackground=tokens["outline"],
                highlightthickness=1,
                padx=14,
                pady=12,
            )
            card.pack(fill="x", pady=5)
            tk.Label(
                card,
                text=f"v{entry.version}   {format_release_date(entry.date)}",
                font=("Sans", 11, "bold"),
                bg=tokens["surface"],
                fg=tokens["on_background"],
                anchor="w",
            ).pack(fill="x")
            for sec in entry.sections:
                tk.Label(
                    card,
                    text=sec.category,
                    font=("Sans", 9, "bold"),
                    bg=tokens["surface"],
                    fg=tokens["on_surface_variant"],
                    anchor="w",
                ).pack(fill="x", pady=(6, 1))
                for item in sec.items:
                    tk.Label(
                        card,
                        text=f"• {item}",
                        bg=tokens["surface"],
                        fg=tokens["on_background"],
                        justify="left",
                        wraplength=440,
                        anchor="w",
                    ).pack(fill="x")

    def toggle_filter(kind: Optional[str]) -> None:
        state["filter"] = None if state["filter"] == kind else kind
        render_changelog()

    def start_download() -> None:
        for w in body.winfo_children():
            w.destroy()
        canvas = tk.Canvas(body, width=180, height=180, bg=tokens["background"], highlightthickness=0)
        canvas.pack(pady=(60, 12))
        canvas.create_oval(10, 10, 170, 170, outline=tokens["track"], width=9)
        pct_label = tk.Label(
            body,
            text="0%",
            font=("Sans", 16, "bold"),
            bg=tokens["background"],
            fg=tokens["on_background"],
        )
        pct_label.pack()

        dock_win = {"win": None, "label": None}

        def minimize_to_dock() -> None:
            root.withdraw()
            d = tk.Toplevel(root)
            d.title("Updora Dock")
            d.configure(bg=tokens["surface_elevated"])
            lbl = tk.Label(
                d,
                text=pct_label.cget("text"),
                bg=tokens["surface_elevated"],
                fg=tokens["on_background"],
                padx=12,
                pady=8,
            )
            lbl.pack(side="left")
            tk.Button(
                d,
                text="Open",
                bg=tokens["accent"],
                fg=tokens["on_accent"],
                relief="flat",
                command=lambda: (d.destroy(), root.deiconify()),
            ).pack(side="left", padx=4)
            tk.Button(
                d,
                text="✕",
                bg=tokens["surface_elevated"],
                fg=tokens["error"],
                relief="flat",
                command=lambda: (state.__setitem__("cancelled", True), d.destroy(), root.destroy()),
            ).pack(side="left", padx=4)
            dock_win["win"] = d
            dock_win["label"] = lbl

        btn_row = tk.Frame(body, bg=tokens["background"])
        btn_row.pack(pady=8)
        tk.Button(
            btn_row,
            text="Minimize",
            bg=tokens["surface_elevated"],
            fg=tokens["on_background"],
            relief="flat",
            padx=14,
            pady=6,
            command=minimize_to_dock,
        ).pack(side="left", padx=6)
        tk.Button(
            btn_row,
            text="Cancel",
            bg=tokens["surface_elevated"],
            fg=tokens["error"],
            relief="flat",
            padx=14,
            pady=6,
            command=lambda: (state.__setitem__("cancelled", True), render_changelog()),
        ).pack(side="left", padx=6)

        def on_prog(downloaded: int, total: int) -> None:
            if state["cancelled"]:
                return
            frac = downloaded / total if total > 0 else 0.0
            txt = (
                f"{int(frac * 100)}% · {format_bytes(downloaded)} / {format_bytes(total)}"
                if total > 0
                else format_bytes(downloaded)
            )
            pct_label.config(text=txt)
            if dock_win["label"] is not None:
                dock_win["label"].config(text=f"Downloading · {int(frac * 100)}%")
            pts = compute_wavy_ring_points(90, 90, 80, frac)
            canvas.delete("wave")
            if len(pts) >= 4:
                canvas.create_line(*pts, fill=tokens["accent"], width=9, capstyle="round", tags="wave")
            root.update_idletasks()

        if on_download:
            on_download(on_prog)

    render_changelog()
    if release:
        size_suffix = f" · {format_bytes(release.size_bytes)}" if release.size_bytes > 0 else ""
        tk.Button(
            footer,
            text=f"Download{size_suffix}",
            bg=tokens["accent"],
            fg=tokens["on_accent"],
            font=("Sans", 11, "bold"),
            relief="flat",
            pady=10,
            command=start_download,
        ).pack(fill="x")

    root.mainloop()
