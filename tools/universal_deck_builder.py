#!/usr/bin/env python3
"""
Ultra-Amp Universal Deck-Agnostic Build, Scaffold & Quality Audit Pipeline.
Supports building ANY deck archetype (SKIN_1TO1, BLUEPRINT_V1, or procedural) to a high standard:
  - Main deck surface controls can vary freely in location, count, and function.
  - Every deck MUST satisfy the Universal Theme Token Contract so standardized sub-menus
    (Preferences, Chat, Fullscreen Video HUD, Visualizer HUD, Playlist Dialogs) automatically
    inherit the parent deck's colors with verified readability/contrast.

Usage:
  python3 tools/universal_deck_builder.py --audit
  python3 tools/universal_deck_builder.py --scaffold <slug> --name "My Deck" --archetype BLUEPRINT_V1
"""

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Dict, List, Tuple

REPO = Path("/working_dir/c_d2ad81578e1c4a67/retro-amp")
MANIFEST_PATH = REPO / "player-packs" / "manifest.json"
DECKS_DIR = REPO / "player-packs" / "decks"

REQUIRED_PALETTE_KEYS = [
    "shellTop", "shellMid", "shellBottom", "borderAccent",
    "primaryAccent", "secondaryAccent", "screenBg",
    "textPrimary", "textSecondary", "lightMode"
]


def parse_hex_rgb(val) -> Tuple[int, int, int]:
    if isinstance(val, int):
        return ((val >> 16) & 255, (val >> 8) & 255, val & 255)
    s = str(val).strip().lstrip("#")
    if len(s) == 8:
        s = s[2:]
    if len(s) == 6:
        return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))
    raise ValueError(f"Invalid hex color: {val}")


def rel_luminance(rgb: Tuple[int, int, int]) -> float:
    def lin(c: int) -> float:
        s = c / 255.0
        return s / 12.92 if s <= 0.03928 else ((s + 0.055) / 1.055) ** 2.4
    r, g, b = rgb
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)


def contrast_ratio(c1: Tuple[int, int, int], c2: Tuple[int, int, int]) -> float:
    l1, l2 = rel_luminance(c1), rel_luminance(c2)
    hi, lo = max(l1, l2), min(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


def audit_manifest() -> int:
    manifest = json.loads(MANIFEST_PATH.read_text())
    packs = manifest.get("packs", [])
    errors: List[str] = []
    warnings: List[str] = []

    print(f"=== ULTRA-AMP UNIVERSAL DECK AUDIT ({len(packs)} packs) ===")
    for p in packs:
        slug = p.get("slug", "<missing>")
        arch = p.get("archetype")
        if not arch:
            errors.append(f"{slug}: missing archetype")
        if not p.get("author"):
            errors.append(f"{slug}: missing author")

        pal = p.get("palette") or {}
        missing_pal = [k for k in REQUIRED_PALETTE_KEYS if k not in pal]
        if missing_pal:
            errors.append(f"{slug}: missing palette keys {missing_pal}")
            continue

        try:
            shell_top = parse_hex_rgb(pal["shellTop"])
            shell_mid = parse_hex_rgb(pal["shellMid"])
            primary = parse_hex_rgb(pal["primaryAccent"])
            screen_bg = parse_hex_rgb(pal["screenBg"])
            txt_pri = parse_hex_rgb(pal["textPrimary"])
        except Exception as exc:
            errors.append(f"{slug}: invalid palette hex ({exc})")
            continue

        # Check sub-menu theme readability (textPrimary vs shellMid, primaryAccent vs screenBg)
        cr_shell = contrast_ratio(txt_pri, shell_mid)
        cr_screen = contrast_ratio(primary, screen_bg)
        if cr_shell < 3.0:
            warnings.append(f"{slug}: low shell contrast ({cr_shell:.2f}:1) — adaptive theme will auto-compensate")
        if cr_screen < 2.2:
            warnings.append(f"{slug}: low accent/screen contrast ({cr_screen:.2f}:1)")

        # Verify asset files exist on disk for SKIN_1TO1
        if arch == "SKIN_1TO1":
            for ak, url in (p.get("assets") or {}).items():
                m_rel = re.search(r"/main/(player-packs/.+)$", str(url))
                if m_rel:
                    fp = REPO / m_rel.group(1)
                    if not fp.exists() or fp.stat().st_size == 0:
                        errors.append(f"{slug}: missing or empty asset {ak} -> {m_rel.group(1)}")

    print(f"Checked {len(packs)} packs | Errors: {len(errors)} | Warnings: {len(warnings)}")
    for w in warnings[:10]:
        print(f"  [WARN] {w}")
    for e in errors[:20]:
        print(f"  [ERR ] {e}")
    return 1 if errors else 0


def scaffold_deck(slug: str, name: str, archetype: str, category: str, light_mode: bool) -> int:
    if not re.match(r"^[a-z0-9][a-z0-9_-]{1,48}$", slug):
        print(f"Invalid slug: {slug}")
        return 1
    out_dir = DECKS_DIR / slug
    out_dir.mkdir(parents=True, exist_ok=True)

    palette = (
        {
            "shellTop": "#FFF4F8", "shellMid": "#FDE6EF", "shellBottom": "#F8D3E2",
            "borderAccent": "#E88FB4", "primaryAccent": "#E63E8A", "secondaryAccent": "#FF9EC9",
            "screenBg": "#2A1422", "textPrimary": "#2B1424", "textSecondary": "#7A4C66", "lightMode": True
        }
        if light_mode else
        {
            "shellTop": "#1C2130", "shellMid": "#141824", "shellBottom": "#0C0F18",
            "borderAccent": "#4B638E", "primaryAccent": "#00E5FF", "secondaryAccent": "#FF3DA5",
            "screenBg": "#080B12", "textPrimary": "#F0F5FF", "textSecondary": "#9AB0D4", "lightMode": False
        }
    )

    blueprint = {
        "schemaVersion": "1.0",
        "slug": slug,
        "name": name,
        "shortLabel": name[:12].upper(),
        "category": category,
        "author": "Ultra-Amp Studio",
        "archetype": archetype,
        "palette": palette,
        "subMenuThemeSync": True,
        "layout": {
            "lcd": {"x": 0.08, "y": 0.10, "w": 0.84, "h": 0.09},
            "vis": {"x": 0.08, "y": 0.21, "w": 0.84, "h": 0.22},
            "seek": {"x": 0.08, "y": 0.45, "w": 0.84, "h": 0.032},
            "transport": {"x": 0.08, "y": 0.51, "w": 0.84, "h": 0.10},
            "volume": {"x": 0.16, "y": 0.63, "w": 0.68, "h": 0.032},
            "eq": {"x": 0.08, "y": 0.69, "w": 0.84, "h": 0.11},
            "eqBandCount": 5,
            "queue": {"x": 0.08, "y": 0.82, "w": 0.84, "h": 0.15},
            "visStyle": "WAVEFORM",
            "fxStyle": "SPARKLES",
            "controlStyle": "STANDARD",
        },
        "components": [
            {"id": "btn_shuffle", "type": "button", "action": "TOGGLE_SHUFFLE", "shape": "pill"},
            {"id": "btn_prev", "type": "button", "action": "PREV_TRACK", "shape": "pill"},
            {"id": "btn_play", "type": "button", "action": "PLAY_PAUSE", "shape": "circle"},
            {"id": "btn_next", "type": "button", "action": "NEXT_TRACK", "shape": "pill"},
            {"id": "btn_repeat", "type": "button", "action": "TOGGLE_REPEAT", "shape": "pill"},
            {"id": "btn_fav", "type": "button", "action": "TOGGLE_FAVORITE", "shape": "pill"},
            {"id": "seek_bar", "type": "slider", "orientation": "horizontal", "binding": "PLAYBACK_POSITION"},
            {"id": "vol_bar", "type": "slider", "orientation": "horizontal", "binding": "MASTER_VOLUME"},
            {"id": "eq_bank", "type": "eq_slider_bank", "bands": 5, "binding": "EQ_BANDS"},
        ],
    }

    bp_path = out_dir / "blueprint.json"
    bp_path.write_text(json.dumps(blueprint, indent=2) + "\n")
    print(f"Scaffolded {archetype} blueprint -> {bp_path}")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="Ultra-Amp Universal Deck Builder & Audit Pipeline")
    ap.add_argument("--audit", action="store_true", help="Audit all decks in manifest.json for theme contrast & asset integrity")
    ap.add_argument("--scaffold", type=str, help="Scaffold a new standardized deck blueprint by slug")
    ap.add_argument("--name", type=str, default="Custom Deck")
    ap.add_argument("--archetype", type=str, default="BLUEPRINT_V1")
    ap.add_argument("--category", type=str, default="Custom Studio")
    ap.add_argument("--light", action="store_true")
    args = ap.parse_args()

    if args.audit:
        return audit_manifest()
    if args.scaffold:
        return scaffold_deck(args.scaffold, args.name, args.archetype, args.category, args.light)
    ap.print_help()
    return 0


if __name__ == "__main__":
    sys.exit(main())
