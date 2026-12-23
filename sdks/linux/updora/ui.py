#!/usr/bin/env python3
"""
Unified, fully responsive Updora Desktop UI for Linux (tkinter, zero external dependencies).
Matches Android/iOS mobile and Windows/macOS desktop UIs: Dark/Light obsidian tokens,
circular header icon badge, theme toggle, top in-app toast notification, version-transition
summary card with tone-colored filter pills + Clear chip, vertical timeline rail with
halo/node dots, Latest/Pre-release/Installed badges, relative dates, section icon cards with
count badges and hairline dividers, dynamic Canvas Wavy Circular Progress Ring (no speed/ETA),
installing/completed/failed states, and floating dock. Adapts across every window size and
screen resolution (320x420 through 4K/ultrawide).
"""

import math
from typing import Callable, Dict, List, Optional
from .core import (
    ChangelogEntry,
    DESKTOP_THEMES,
    ReleaseAsset,
    classify_section,
    filter_entries_by_kind,
    format_bytes,
    format_release_date,
    normalize_version,
    section_plural_label,
)

MAX_CONTENT_WIDTH = 720
MIN_WINDOW_WIDTH = 320
MIN_WINDOW_HEIGHT = 420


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
    amp = max(2.2, base_radius * 0.036)
    coords: List[float] = []
    for i in range(steps + 1):
        t = i / steps
        angle = start + (end - start) * t
        fade = min(1.0, math.sin(t * math.pi) * 3.0)
        r = base_radius + math.sin(angle * wave_count + phase) * amp * fade
        coords.append(cx + math.cos(angle) * r)
        coords.append(cy + math.sin(angle) * r)
    return coords


def _kind_glyph(kind: str) -> str:
    return {
        "features": "✦",
        "fixes": "●",
        "security": "⛨",
        "breaking": "!",
        "performance": "⚡",
        "improvements": "≡",
    }.get(kind, "•")


def _kind_color(kind: str, tokens: Dict[str, str]) -> str:
    return {
        "breaking": tokens["error"],
        "fixes": tokens["warning"],
        "performance": tokens["success"],
        "features": tokens["accent"],
        "security": tokens["accent"],
    }.get(kind, tokens["on_surface_variant"])


def show_updora_desktop_window(
    app_name: str,
    current_version: str,
    release: Optional[ReleaseAsset],
    entries: List[ChangelogEntry],
    theme_mode: str = "dark",
    on_download: Optional[Callable[[Callable[[int, int], None]], None]] = None,
) -> None:
    import tkinter as tk

    root = tk.Tk()
    screen_w = root.winfo_screenwidth()
    screen_h = root.winfo_screenheight()
    init_w = min(520, int(screen_w * 0.9))
    init_h = min(680, int(screen_h * 0.9))
    min_w = min(MIN_WINDOW_WIDTH, int(screen_w * 0.9))
    min_h = min(MIN_WINDOW_HEIGHT, int(screen_h * 0.9))
    x_pos = max(0, (screen_w - init_w) // 2)
    y_pos = max(0, (screen_h - init_h) // 2)

    root.title(f"Update available · v{release.version}" if release else app_name)
    root.geometry(f"{init_w}x{init_h}+{x_pos}+{y_pos}")
    root.minsize(min_w, min_h)

    state = {
        "theme": theme_mode if theme_mode in DESKTOP_THEMES else "dark",
        "stage": "available" if release else "idle",
        "filter": None,
        "show_toast": release is not None,
        "cancelled": False,
        "downloaded": 0,
        "total": release.size_bytes if release else 0,
        "ring_canvas": None,
        "dock_win": None,
        "dock_label": None,
        "last_w": init_w,
        "wrap_labels": [],
    }

    def tk_tokens() -> Dict[str, str]:
        return DESKTOP_THEMES[state["theme"]]

    def content_width() -> int:
        w = root.winfo_width() if root.winfo_width() > 50 else state["last_w"]
        return max(260, min(w, MAX_CONTENT_WIDTH))

    outer = tk.Frame(root)
    outer.pack(fill="both", expand=True)

    center = tk.Frame(outer)
    center.place(relx=0.5, rely=0.0, anchor="n", relheight=1.0, width=content_width())

    toast_host = tk.Frame(center)
    toast_host.pack(fill="x")

    header = tk.Frame(center)
    header.pack(fill="x")

    body_container = tk.Frame(center)
    body_container.pack(fill="both", expand=True)

    scroll_canvas = tk.Canvas(body_container, highlightthickness=0, bd=0)
    scrollbar = tk.Scrollbar(body_container, orient="vertical", command=scroll_canvas.yview)
    scroll_canvas.configure(yscrollcommand=scrollbar.set)
    scroll_inner = tk.Frame(scroll_canvas)
    scroll_window = scroll_canvas.create_window((0, 0), window=scroll_inner, anchor="nw")

    scroll_inner.bind(
        "<Configure>",
        lambda _e: scroll_canvas.configure(scrollregion=scroll_canvas.bbox("all")),
    )
    scroll_canvas.bind(
        "<Configure>",
        lambda e: scroll_canvas.itemconfigure(scroll_window, width=e.width),
    )

    def _on_wheel(event) -> None:
        if getattr(event, "num", None) == 4:
            scroll_canvas.yview_scroll(-2, "units")
        elif getattr(event, "num", None) == 5:
            scroll_canvas.yview_scroll(2, "units")
        elif getattr(event, "delta", 0):
            scroll_canvas.yview_scroll(int(-1 * (event.delta / 120)), "units")

    root.bind_all("<MouseWheel>", _on_wheel)
    root.bind_all("<Button-4>", _on_wheel)
    root.bind_all("<Button-5>", _on_wheel)

    footer = tk.Frame(center)
    footer.pack(fill="x")

    def toggle_theme() -> None:
        state["theme"] = "light" if state["theme"] == "dark" else "dark"
        render_all()

    def clear_children(widget) -> None:
        for child in widget.winfo_children():
            child.destroy()

    def close_dock() -> None:
        if state["dock_win"] is not None:
            try:
                state["dock_win"].destroy()
            except Exception:
                pass
            state["dock_win"] = None
            state["dock_label"] = None

    def render_toast() -> None:
        t = tk_tokens()
        clear_children(toast_host)
        pad = 14 if content_width() < 420 else 20
        toast_host.configure(bg=t["background"], padx=pad, pady=0)
        if not (state["show_toast"] and release and state["stage"] == "available"):
            return
        bar = tk.Frame(
            toast_host,
            bg=t["surface_elevated"],
            highlightbackground=t["outline"],
            highlightthickness=1,
            padx=14,
            pady=8,
        )
        bar.pack(fill="x", pady=(10, 0))
        lbl = tk.Label(
            bar,
            text=f"Update available · v{release.version} · Click to update",
            bg=t["surface_elevated"],
            fg=t["on_background"],
            font=("Sans", 9, "bold"),
            cursor="hand2",
            anchor="w",
        )
        lbl.pack(side="left", fill="x", expand=True)
        lbl.bind("<Button-1>", lambda _e: start_download())
        tk.Button(
            bar,
            text="✕",
            bg=t["surface_elevated"],
            fg=t["on_surface_variant"],
            activebackground=t["surface_elevated"],
            bd=0,
            relief="flat",
            command=lambda: (state.__setitem__("show_toast", False), render_toast()),
        ).pack(side="right")

    def render_header() -> None:
        t = tk_tokens()
        clear_children(header)
        pad = 14 if content_width() < 420 else 20
        header.configure(bg=t["background"], padx=pad, pady=14)

        icon_c = tk.Canvas(header, width=48, height=48, bg=t["background"], highlightthickness=0)
        icon_c.pack(side="left", padx=(0, 14))
        icon_c.create_oval(2, 2, 46, 46, fill=t["surface_elevated"], outline=t["outline"], width=1)
        icon_c.create_text(24, 24, text="↓", fill=t["accent"], font=("Sans", 18, "bold"))

        titles = tk.Frame(header, bg=t["background"])
        titles.pack(side="left", fill="x", expand=True)
        title_map = {
            "downloading": "Downloading update",
            "installing": "Installing update",
            "installed": "Update completed",
            "failed": "Update failed",
        }
        title_text = title_map.get(state["stage"], "Update available" if release else "Changelog")
        tk.Label(
            titles,
            text=title_text,
            font=("Sans", 16, "bold"),
            bg=t["background"],
            fg=t["on_background"],
            anchor="w",
        ).pack(anchor="w")
        ver = release.version if release else current_version
        tk.Label(
            titles,
            text=f"{app_name} · v{ver.lstrip('v')}",
            font=("Sans", 10),
            bg=t["background"],
            fg=t["on_surface_variant"],
            anchor="w",
        ).pack(anchor="w")

        tk.Button(
            header,
            text="☀" if state["theme"] == "dark" else "☾",
            bg=t["surface_elevated"],
            fg=t["on_surface_variant"],
            activebackground=t["surface_elevated"],
            highlightbackground=t["outline"],
            highlightthickness=1,
            relief="flat",
            width=3,
            command=toggle_theme,
        ).pack(side="left", padx=(8, 4))

        active = state["stage"] in ("downloading", "installing")
        tk.Button(
            header,
            text="⌄" if active else "✕",
            bg=t["background"],
            fg=t["on_surface_variant"],
            activebackground=t["background"],
            bd=0,
            relief="flat",
            width=3,
            command=minimize_to_dock if active else root.destroy,
        ).pack(side="left")

    def toggle_filter(kind: Optional[str]) -> None:
        state["filter"] = None if state["filter"] == kind else kind
        render_all()

    def draw_ring() -> None:
        t = tk_tokens()
        rc = state["ring_canvas"]
        if rc is None:
            return
        cw = content_width()
        ch = root.winfo_height() if root.winfo_height() > 50 else init_h
        size = int(max(128, min(220, min(cw, ch) * 0.42)))
        stroke = max(6, int(size * 0.048))
        radius = (size - stroke * 2) / 2.0
        cx = size / 2.0
        cy = size / 2.0
        total = state["total"]
        downloaded = state["downloaded"]
        frac = downloaded / total if total > 0 else 0.0

        rc.configure(width=size, height=size, bg=t["background"])
        rc.delete("all")
        rc.create_oval(cx - radius, cy - radius, cx + radius, cy + radius, outline=t["track"], width=stroke)
        pts = compute_wavy_ring_points(cx, cy, radius, frac)
        if len(pts) >= 4:
            rc.create_line(*pts, fill=t["accent"], width=stroke, capstyle="round")
        pct_text = f"{int(frac * 100)}%" if total > 0 else format_bytes(downloaded)
        sub_text = f"{format_bytes(downloaded)} / {format_bytes(total)}" if total > 0 else format_bytes(downloaded)
        rc.create_text(cx, cy - 10, text=pct_text, fill=t["on_background"], font=("Sans", max(16, int(size * 0.14)), "bold"))
        rc.create_text(cx, cy + max(18, int(size * 0.11)), text=sub_text, fill=t["on_surface_variant"], font=("Sans", 9))

    def render_body() -> None:
        t = tk_tokens()
        clear_children(scroll_inner)
        state["wrap_labels"] = []
        state["ring_canvas"] = None
        cw = content_width()
        pad = 14 if cw < 420 else 20

        body_container.configure(bg=t["background"])
        scroll_canvas.configure(bg=t["background"])
        scroll_inner.configure(bg=t["background"], padx=pad, pady=6)

        if state["stage"] in ("available", "idle"):
            scroll_canvas.pack(side="left", fill="both", expand=True)
            scrollbar.pack(side="right", fill="y")
        else:
            scrollbar.pack_forget()
            scroll_canvas.pack(side="left", fill="both", expand=True)

        if state["stage"] == "downloading":
            rc = tk.Canvas(scroll_inner, bg=t["background"], highlightthickness=0)
            rc.pack(pady=(56, 20))
            state["ring_canvas"] = rc
            draw_ring()
            return

        if state["stage"] == "installing":
            ic = tk.Canvas(scroll_inner, width=84, height=84, bg=t["background"], highlightthickness=0)
            ic.pack(pady=(80, 14))
            ic.create_oval(2, 2, 82, 82, fill=t["surface_elevated"], outline=t["outline"], width=1)
            ic.create_text(42, 42, text="↻", fill=t["accent"], font=("Sans", 34, "bold"))
            tk.Label(scroll_inner, text="Installing update", font=("Sans", 16, "bold"), bg=t["background"], fg=t["on_background"]).pack()
            tk.Label(scroll_inner, text="Preparing package...", font=("Sans", 10), bg=t["background"], fg=t["on_surface_variant"]).pack(pady=4)
            return

        if state["stage"] == "installed":
            ic = tk.Canvas(scroll_inner, width=84, height=84, bg=t["background"], highlightthickness=0)
            ic.pack(pady=(80, 14))
            ic.create_oval(2, 2, 82, 82, fill=t["surface_elevated"], outline=t["success"], width=2)
            ic.create_text(42, 42, text="✓", fill=t["success"], font=("Sans", 34, "bold"))
            tk.Label(scroll_inner, text="Update completed", font=("Sans", 16, "bold"), bg=t["background"], fg=t["on_background"]).pack()
            if release:
                tk.Label(scroll_inner, text=f"Now running v{release.version.lstrip('v')}", font=("Sans", 10), bg=t["background"], fg=t["on_surface_variant"]).pack(pady=4)
            return

        # Version-transition summary card matching mobile ChangelogUpdateSummary
        if release and entries:
            summary = tk.Frame(
                scroll_inner,
                bg=t["surface"],
                highlightbackground=t["outline"],
                highlightthickness=1,
                padx=16,
                pady=18,
            )
            summary.pack(fill="x", pady=(0, 18))

            ver_row = tk.Frame(summary, bg=t["surface"])
            ver_row.pack()
            if current_version:
                tk.Label(
                    ver_row,
                    text=f"v{current_version.lstrip('v')}",
                    bg=t["surface_elevated"],
                    fg=t["on_surface_variant"],
                    font=("Sans", 9, "bold"),
                    padx=10,
                    pady=3,
                ).pack(side="left")
                tk.Label(ver_row, text="  →  ", bg=t["surface"], fg=t["on_surface_variant"], font=("Sans", 10, "bold")).pack(side="left")
            tk.Label(
                ver_row,
                text=f"v{release.version.lstrip('v')}",
                bg=t["surface_elevated"],
                fg=t["accent"],
                font=("Sans", 9, "bold"),
                padx=10,
                pady=3,
            ).pack(side="left")

            tk.Label(
                summary,
                text="1 new release" if len(entries) == 1 else f"{len(entries)} new releases",
                font=("Sans", 13, "bold"),
                bg=t["surface"],
                fg=t["on_background"],
            ).pack(pady=(12, 10))

            counts: Dict[str, int] = {}
            for entry in entries:
                for sec in entry.sections:
                    k = classify_section(sec.category)
                    counts[k] = counts.get(k, 0) + len(sec.items)

            # Wrapped pill rows for narrow & wide viewports
            max_pill_w = max(200, cw - pad * 2 - 48)
            pill_wrap = tk.Frame(summary, bg=t["surface"])
            pill_wrap.pack()
            cur_row = tk.Frame(pill_wrap, bg=t["surface"])
            cur_row.pack()
            row_used = 0
            pill_items = [
                (k, f"{_kind_glyph(k)}  {counts[k]} {section_plural_label(k, counts[k])}", _kind_color(k, t))
                for k in ("features", "fixes", "security", "breaking", "performance", "improvements")
                if counts.get(k, 0) > 0
            ]
            if state["filter"]:
                pill_items.append((None, "✕  Clear", t["on_surface_variant"]))

            for kind, text, fg in pill_items:
                est_w = len(text) * 8 + 26
                if row_used > 0 and row_used + est_w > max_pill_w:
                    cur_row = tk.Frame(pill_wrap, bg=t["surface"])
                    cur_row.pack(pady=(6, 0))
                    row_used = 0
                active = kind is not None and state["filter"] == kind
                tk.Button(
                    cur_row,
                    text=text,
                    bg=t["surface_elevated"],
                    fg=fg if (state["filter"] is None or active or kind is None) else t["on_surface_variant"],
                    activebackground=t["surface_elevated"],
                    highlightbackground=fg if active else t["outline"],
                    highlightthickness=1,
                    relief="flat",
                    font=("Sans", 9, "bold"),
                    padx=10,
                    pady=4,
                    command=(lambda k=kind: toggle_filter(k)),
                ).pack(side="left", padx=4)
                row_used += est_w

        # Vertical changelog timeline rail + halo/node dots + section icon cards
        filtered = filter_entries_by_kind(entries, state["filter"])
        norm_installed = normalize_version(current_version) if current_version else ""
        wrap_len = max(140, cw - pad * 2 - 96)

        for idx, entry in enumerate(filtered):
            is_first = idx == 0
            is_last = idx == len(filtered) - 1

            row = tk.Frame(scroll_inner, bg=t["background"])
            row.pack(fill="x")

            rail = tk.Canvas(row, width=24, bg=t["background"], highlightthickness=0)
            rail.pack(side="left", fill="y", padx=(0, 10))

            def _paint_rail(event, c=rail, first=is_first, last=is_last, tok=t) -> None:
                c.delete("all")
                top_y = 14 if first else 0
                bot_y = 14 if last else event.height
                if bot_y > top_y:
                    c.create_line(12, top_y, 12, bot_y, fill=tok["outline"], width=2)
                c.create_oval(2, 4, 22, 24, fill=tok["surface_elevated"], outline="")
                c.create_oval(7, 9, 17, 19, fill=tok["accent"], outline="")

            rail.bind("<Configure>", _paint_rail)

            right = tk.Frame(row, bg=t["background"])
            right.pack(side="left", fill="x", expand=True, pady=(0, 0 if is_last else 16))

            title_row = tk.Frame(right, bg=t["background"])
            title_row.pack(fill="x")
            tk.Label(
                title_row,
                text=f"v{entry.version.lstrip('v')}",
                font=("Sans", 13, "bold"),
                bg=t["background"],
                fg=t["on_background"],
            ).pack(side="left", padx=(0, 8))
            if is_first:
                tk.Label(title_row, text="Latest", font=("Sans", 8, "bold"), bg=t["surface_elevated"], fg=t["accent"], padx=8, pady=2).pack(side="left", padx=2)
            if entry.is_prerelease:
                tk.Label(title_row, text="Pre-release", font=("Sans", 8, "bold"), bg=t["surface_elevated"], fg=t["warning"], padx=8, pady=2).pack(side="left", padx=2)
            if norm_installed and normalize_version(entry.version) == norm_installed:
                tk.Label(title_row, text="Installed", font=("Sans", 8, "bold"), bg=t["surface_elevated"], fg=t["success"], padx=8, pady=2).pack(side="left", padx=2)

            rel_date = format_release_date(entry.date)
            if rel_date:
                tk.Label(
                    right,
                    text=rel_date,
                    font=("Sans", 9),
                    bg=t["background"],
                    fg=t["on_surface_variant"],
                    anchor="w",
                ).pack(fill="x", pady=(2, 8))

            for sec in entry.sections:
                kind = classify_section(sec.category)
                tone = _kind_color(kind, t)
                card = tk.Frame(
                    right,
                    bg=t["surface"],
                    highlightbackground=t["outline"],
                    highlightthickness=1,
                )
                card.pack(fill="x", pady=(0, 10))

                head = tk.Frame(card, bg=t["surface"], padx=14, pady=10)
                head.pack(fill="x")
                tk.Label(
                    head,
                    text=_kind_glyph(kind),
                    font=("Sans", 10, "bold"),
                    bg=t["surface_elevated"],
                    fg=tone,
                    width=3,
                    pady=2,
                ).pack(side="left", padx=(0, 10))
                tk.Label(
                    head,
                    text=sec.category,
                    font=("Sans", 10, "bold"),
                    bg=t["surface"],
                    fg=t["on_background"],
                ).pack(side="left")
                tk.Label(
                    head,
                    text=str(len(sec.items)),
                    font=("Sans", 8, "bold"),
                    bg=t["surface_elevated"],
                    fg=t["on_surface_variant"],
                    padx=8,
                    pady=2,
                ).pack(side="right")

                for item in sec.items:
                    tk.Frame(card, height=1, bg=t["outline"]).pack(fill="x")
                    ir = tk.Frame(card, bg=t["surface"], padx=14, pady=9)
                    ir.pack(fill="x")
                    tk.Label(ir, text="●", font=("Sans", 6), bg=t["surface"], fg=tone).pack(side="left", anchor="n", padx=(2, 10), pady=4)
                    msg = tk.Label(
                        ir,
                        text=item,
                        bg=t["surface"],
                        fg=t["on_background"],
                        justify="left",
                        wraplength=wrap_len,
                        anchor="w",
                    )
                    msg.pack(side="left", fill="x", expand=True)
                    state["wrap_labels"].append(msg)

    def render_footer() -> None:
        t = tk_tokens()
        clear_children(footer)
        pad = 14 if content_width() < 420 else 20
        footer.configure(bg=t["background"], padx=pad, pady=14)

        if state["stage"] == "downloading":
            row = tk.Frame(footer, bg=t["background"])
            row.pack(fill="x")
            tk.Button(
                row,
                text="⌄  Minimize",
                bg=t["background"],
                fg=t["on_background"],
                highlightbackground=t["outline"],
                highlightthickness=1,
                relief="flat",
                font=("Sans", 10, "bold"),
                pady=10,
                command=minimize_to_dock,
            ).pack(side="left", fill="x", expand=True, padx=(0, 6))
            tk.Button(
                row,
                text="✕  Cancel",
                bg=t["background"],
                fg=t["error"],
                highlightbackground=t["error"],
                highlightthickness=1,
                relief="flat",
                font=("Sans", 10, "bold"),
                pady=10,
                command=cancel_download,
            ).pack(side="left", fill="x", expand=True, padx=(6, 0))
        elif state["stage"] == "installing":
            return
        elif state["stage"] == "installed":
            tk.Button(
                footer,
                text="Close",
                bg=t["background"],
                fg=t["on_background"],
                highlightbackground=t["outline"],
                highlightthickness=1,
                relief="flat",
                font=("Sans", 11, "bold"),
                pady=10,
                command=root.destroy,
            ).pack(fill="x")
        elif release:
            size_suffix = f" · {format_bytes(release.size_bytes)}" if release.size_bytes > 0 else ""
            tk.Button(
                footer,
                text=f"↓  Download{size_suffix}",
                bg=t["accent"],
                fg=t["on_accent"],
                relief="flat",
                font=("Sans", 11, "bold"),
                pady=11,
                command=start_download,
            ).pack(fill="x")
        else:
            tk.Button(
                footer,
                text="Close",
                bg=t["background"],
                fg=t["on_background"],
                highlightbackground=t["outline"],
                highlightthickness=1,
                relief="flat",
                font=("Sans", 11, "bold"),
                pady=10,
                command=root.destroy,
            ).pack(fill="x")

    def render_all() -> None:
        t = tk_tokens()
        root.configure(bg=t["background"])
        outer.configure(bg=t["background"])
        center.configure(bg=t["background"])
        render_toast()
        render_header()
        render_body()
        render_footer()

    def minimize_to_dock() -> None:
        if state["dock_win"] is not None:
            return
        t = tk_tokens()
        root.withdraw()
        d = tk.Toplevel(root)
        d.title("Updora Download")
        d.configure(bg=t["surface_elevated"], highlightbackground=t["outline"], highlightthickness=1)
        d.attributes("-topmost", True)
        frac = (state["downloaded"] / state["total"]) if state["total"] > 0 else 0.0
        lbl = tk.Label(
            d,
            text=f"Downloading · {int(frac * 100)}%",
            bg=t["surface_elevated"],
            fg=t["on_background"],
            font=("Sans", 9, "bold"),
            padx=14,
            pady=10,
            cursor="hand2",
        )
        lbl.pack(side="left")
        lbl.bind("<Button-1>", lambda _e: (close_dock(), root.deiconify()))
        tk.Button(
            d,
            text="Open",
            bg=t["accent"],
            fg=t["on_accent"],
            relief="flat",
            padx=10,
            pady=4,
            command=lambda: (close_dock(), root.deiconify()),
        ).pack(side="left", padx=4)
        tk.Button(
            d,
            text="✕",
            bg=t["surface_elevated"],
            fg=t["error"],
            bd=0,
            relief="flat",
            padx=8,
            command=cancel_download,
        ).pack(side="left", padx=(2, 6))
        state["dock_win"] = d
        state["dock_label"] = lbl

    def cancel_download() -> None:
        state["cancelled"] = True
        close_dock()
        root.deiconify()
        state["stage"] = "available" if release else "idle"
        state["downloaded"] = 0
        render_all()

    def start_download() -> None:
        state["cancelled"] = False
        state["show_toast"] = False
        state["stage"] = "downloading"
        state["downloaded"] = 0
        state["total"] = release.size_bytes if release else 0
        render_all()

        def on_prog(downloaded: int, total: int) -> None:
            if state["cancelled"]:
                return
            state["downloaded"] = downloaded
            state["total"] = total
            frac = downloaded / total if total > 0 else 0.0
            draw_ring()
            if state["dock_label"] is not None:
                state["dock_label"].config(text=f"Downloading · {int(frac * 100)}%")
            if total > 0 and downloaded >= total:
                close_dock()
                root.deiconify()
                state["stage"] = "installing"
                render_all()
                root.after(900, lambda: (state.__setitem__("stage", "installed"), render_all()) if root.winfo_exists() else None)
            if root.winfo_exists():
                root.update()

        if on_download:
            on_download(on_prog)

    def on_root_resize(event) -> None:
        if event.widget is not root:
            return
        if abs(event.width - state["last_w"]) < 4:
            return
        state["last_w"] = event.width
        cw = content_width()
        center.place_configure(width=cw)
        pad = 14 if cw < 420 else 20
        wrap_len = max(140, cw - pad * 2 - 96)
        for lbl in state["wrap_labels"]:
            if lbl.winfo_exists():
                lbl.configure(wraplength=wrap_len)
        if state["stage"] == "downloading":
            draw_ring()

    root.bind("<Configure>", on_root_resize)
    render_all()
    root.mainloop()
