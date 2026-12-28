#!/usr/bin/env python3
"""
Ultra-Amp Studio v3 Universal Deck Analyzer, Component Extractor & Clean Static-Removal Pipeline.
Processes ALL 34 SKIN_1TO1 decks from pristine un-inpainted sources:
  - 10 Original decks from git ref 13841a1
  - 12 Wave 1 decks from pristine rebranded sources
  - 12 Wave 2 decks from pristine rebranded sources
Fixes:
  1. Ensures all 34 decks have archetype="SKIN_1TO1", author, and bumped versions.
  2. Removes phantom `eq` rects from the 9 decks without an EQ panel.
  3. Extracts crisp, tight, natural-aspect-ratio `btn_*`, `btn_*_pressed`, `eq_thumb`, `seek_thumb`, `vol_thumb`.
  4. Completely erases ALL static EQ knobs/rails (all bands!), ALL static seek/volume bars & thumbs,
     and ALL cut buttons using outlier-rejected directional panel fill (zero CRT color bleed!).
"""

import ast
import io
import json
import subprocess
import sys
from pathlib import Path
from typing import Dict, List, Optional, Tuple

import cv2
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

REPO = Path("/working_dir/c_d2ad81578e1c4a67/retro-amp")
MANIFEST_PATH = REPO / "player-packs" / "manifest.json"
DECKS_DIR = REPO / "player-packs" / "decks"
TG = Path("/working_dir/c_d2ad81578e1c4a67/user_uploaded_files/ttl=63d/tool_generated")
RAW_BASE = "https://raw.githubusercontent.com/distantvision85-svg/Ultra-Amp/main/player-packs/decks"

sys.path.insert(0, str(REPO / "tools"))
from decompose_deck_pipeline import synthesize_pressed_state

W, H = 640, 1067

# Decks confirmed to have NO physical EQ slider panel
NO_EQ_DECKS = {
    "espresso-cafe-lofi",
    "firefly-pond-ambient",
    "matcha-latte-chill",
    "melody-deco-pastel",
    "terrarium-moss-groove",
    "temples-of-the-sun",
    "orbital-spire-48",
    "nebula-observation",
    "prism-dream-holo",
}

# Verified exact overrides for decks where coordinates needed precision refinement
LAYOUT_OVERRIDES: Dict[str, dict] = {
    "classic-bow-kitty-hd": {
        "seek": {"x": 0.120, "y": 0.483, "w": 0.760, "h": 0.028},
        "volume": {"x": 0.310, "y": 0.646, "w": 0.380, "h": 0.028},
        "eq": {"x": 0.090, "y": 0.735, "w": 0.820, "h": 0.080},
        "btnShuffle": {"x": 0.100, "y": 0.562, "w": 0.142, "h": 0.072},
        "btnPrev": {"x": 0.256, "y": 0.562, "w": 0.142, "h": 0.072},
        "btnPlay": {"x": 0.415, "y": 0.525, "w": 0.170, "h": 0.118},
        "btnNext": {"x": 0.602, "y": 0.562, "w": 0.142, "h": 0.072},
        "btnRepeat": {"x": 0.758, "y": 0.562, "w": 0.142, "h": 0.072},
        "btnFav": {"x": 0.812, "y": 0.442, "w": 0.068, "h": 0.036},
        "eqBandCount": 5,
    },
}


def load_wave_sources() -> Dict[str, Path]:
    """Parse pristine source filenames from /tmp/build_wave1_packs.py and /tmp/build_wave2_packs.py."""
    mapping: Dict[str, Path] = {}
    for script_path, var_name in [
        ("/tmp/build_wave1_packs.py", "WAVE1"),
        ("/tmp/build_wave2_packs.py", "DECKS"),
    ]:
        tree = ast.parse(Path(script_path).read_text())
        for node in tree.body:
            if isinstance(node, ast.Assign):
                for t in node.targets:
                    if isinstance(t, ast.Name) and t.id == var_name:
                        for elt in node.value.elts:
                            slug = None
                            src = None
                            for k, v in zip(elt.keys, elt.values):
                                if isinstance(k, ast.Constant):
                                    if k.value == "slug":
                                        slug = ast.literal_eval(v)
                                    elif k.value == "src":
                                        if isinstance(v, ast.BinOp) and isinstance(v.right, ast.Constant):
                                            src = v.right.value
                                        elif isinstance(v, ast.Constant):
                                            src = v.value
                            if slug and src:
                                mapping[slug] = TG / src
    return mapping


def load_pristine_image(slug: str, wave_sources: Dict[str, Path]) -> Image.Image:
    if slug in wave_sources:
        im = Image.open(wave_sources[slug]).convert("RGB")
        if im.size != (W, H):
            im = im.resize((W, H), Image.Resampling.LANCZOS)
        return im
    raw = subprocess.check_output(["git", "show", f"13841a1:player-packs/decks/{slug}/chassis.webp"])
    im = Image.open(io.BytesIO(raw)).convert("RGB")
    if im.size != (W, H):
        im = im.resize((W, H), Image.Resampling.LANCZOS)
    return im


def rect_to_px(rc: dict, img_w: int = W, img_h: int = H) -> Tuple[int, int, int, int]:
    x1 = max(0, min(img_w - 2, int(round(rc["x"] * img_w))))
    y1 = max(0, min(img_h - 2, int(round(rc["y"] * img_h))))
    x2 = max(x1 + 2, min(img_w, int(round((rc["x"] + rc["w"]) * img_w))))
    y2 = max(y1 + 2, min(img_h, int(round((rc["y"] + rc["h"]) * img_h))))
    return x1, y1, x2, y2


def save_webp(im: Image.Image, path: Path, quality: int = 92) -> None:
    im.save(path, "WEBP", quality=quality, method=6)


def parse_hex_rgb(val, default=(240, 120, 180)) -> Tuple[int, int, int]:
    if isinstance(val, int):
        return ((val >> 16) & 255, (val >> 8) & 255, val & 255)
    if isinstance(val, str):
        s = val.strip().lstrip("#")
        if len(s) == 8:
            s = s[2:]
        if len(s) == 6:
            return (int(s[0:2], 16), int(s[2:4], 16), int(s[4:6], 16))
    return default


def extract_clean_button(src_rgb: np.ndarray, rc: dict, is_play: bool = False) -> Image.Image:
    """
    Extract a crisp 1:1 native button sprite from pristine source art.
    Removes only outer panel-colored corner pixels via flood-fill from image corners
    so the entire button, bezel, bow, and text remain 100% intact.
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    crop = src_rgb[y1:y2, x1:x2].copy()
    ch, cw = crop.shape[:2]
    if cw < 6 or ch < 6:
        return Image.fromarray(crop).convert("RGBA")

    # Flood-fill from each of the 4 corners using that corner's OWN local color
    # (handles buttons straddling two backgrounds, e.g. dark CRT bezel at top + white chassis at bottom!)
    bg_mask = np.zeros((ch, cw), dtype=bool)
    corner_seeds = [
        (0, 0, crop[0:3, 0:3]),
        (0, cw - 1, crop[0:3, -3:]),
        (ch - 1, 0, crop[-3:, 0:3]),
        (ch - 1, cw - 1, crop[-3:, -3:]),
    ]
    crop_f = crop.astype(np.float32)
    for sy, sx, patch in corner_seeds:
        c_med = np.median(patch.reshape(-1, 3), axis=0).astype(np.float32)
        dist = np.linalg.norm(crop_f - c_med, axis=2)
        cand = (dist < 28.0).astype(np.uint8)
        num_l, labels = cv2.connectedComponents(cand, connectivity=4)
        seed_lbl = labels[sy, sx]
        if seed_lbl > 0:
            comp = (labels == seed_lbl)
            if np.mean(comp) < 0.28:
                bg_mask |= comp

    alpha = np.full((ch, cw), 255, dtype=np.uint8)
    if np.any(bg_mask):
        if np.mean(bg_mask) < 0.45:
            alpha[bg_mask] = 0
        else:
            # Fallback to soft rounded-rect mask
            pil_m = Image.new("L", (cw, ch), 0)
            r = int(min(cw, ch) * (0.34 if is_play else 0.22))
            ImageDraw.Draw(pil_m).rounded_rectangle([1, 1, cw - 2, ch - 2], radius=max(3, r), fill=255)
            alpha = np.array(pil_m)
    else:
        # Slight corner rounding for clean anti-aliased edges
        pil_m = Image.new("L", (cw, ch), 0)
        r = max(3, int(min(cw, ch) * 0.16))
        ImageDraw.Draw(pil_m).rounded_rectangle([0, 0, cw - 1, ch - 1], radius=r, fill=255)
        alpha = np.array(pil_m)

    # Soft 0.7px feather on alpha boundary
    alpha_pil = Image.fromarray(alpha).filter(ImageFilter.GaussianBlur(0.6))
    rgba = Image.fromarray(crop).convert("RGBA")
    rgba.putalpha(alpha_pil)
    return rgba


def erase_button_panel_safe(chassis: np.ndarray, rc: dict) -> None:
    """
    Erase a cut button from chassis using Outlier-Rejected Directional Panel Fill.
    Rejects any adjacent border side (like a dark CRT screen above a white Play button)
    whose color deviates significantly from the surrounding chassis panel!
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    bh, bw = y2 - y1, x2 - x1
    if bw < 4 or bh < 4:
        return

    # Sample 4px strips outside each of the 4 sides
    strip = 5
    sides = {}
    if x1 >= strip:
        sides["L"] = chassis[y1:y2, max(0, x1 - strip):x1]
    if x2 + strip <= W:
        sides["R"] = chassis[y1:y2, x2:min(W, x2 + strip)]
    if y1 >= strip:
        sides["T"] = chassis[max(0, y1 - strip):y1, x1:x2]
    if y2 + strip <= H:
        sides["B"] = chassis[y2:min(H, y2 + strip), x1:x2]

    if not sides:
        return

    meds = {k: np.median(v.reshape(-1, 3), axis=0) for k, v in sides.items()}
    # Reference panel color: prefer L, R, B median (since T is often a CRT bezel!)
    ref_keys = [k for k in ("L", "R", "B", "T") if k in meds]
    ref_med = np.median(np.array([meds[k] for k in ref_keys]), axis=0)

    valid = {k: v for k, v in sides.items() if np.linalg.norm(meds[k] - ref_med) < 38.0}
    if not valid:
        # Keep the two closest sides
        ranked = sorted(sides.keys(), key=lambda k: np.linalg.norm(meds[k] - ref_med))
        valid = {k: sides[k] for k in ranked[:2]}

    # Build smooth fill patch
    fill = np.zeros((bh, bw, 3), dtype=np.float32)
    w_sum = np.zeros((bh, bw, 1), dtype=np.float32)

    xs = np.linspace(0.0, 1.0, bw, dtype=np.float32)[None, :, None]
    ys = np.linspace(0.0, 1.0, bh, dtype=np.float32)[:, None, None]

    if "L" in valid and "R" in valid:
        l_col = np.median(valid["L"], axis=1, keepdims=True).astype(np.float32)
        r_col = np.median(valid["R"], axis=1, keepdims=True).astype(np.float32)
        horiz = l_col * (1.0 - xs) + r_col * xs
        fill += horiz * 1.2
        w_sum += 1.2
    elif "L" in valid:
        l_col = np.median(valid["L"], axis=1, keepdims=True).astype(np.float32)
        fill += np.repeat(l_col, bw, axis=1)
        w_sum += 1.0
    elif "R" in valid:
        r_col = np.median(valid["R"], axis=1, keepdims=True).astype(np.float32)
        fill += np.repeat(r_col, bw, axis=1)
        w_sum += 1.0

    if "T" in valid and "B" in valid:
        t_row = np.median(valid["T"], axis=0, keepdims=True).astype(np.float32)
        b_row = np.median(valid["B"], axis=0, keepdims=True).astype(np.float32)
        vert = t_row * (1.0 - ys) + b_row * ys
        fill += vert * 1.0
        w_sum += 1.0
    elif "B" in valid:
        b_row = np.median(valid["B"], axis=0, keepdims=True).astype(np.float32)
        fill += np.repeat(b_row, bh, axis=0) * 0.8
        w_sum += 0.8
    elif "T" in valid:
        t_row = np.median(valid["T"], axis=0, keepdims=True).astype(np.float32)
        fill += np.repeat(t_row, bh, axis=0) * 0.8
        w_sum += 0.8

    fill = np.clip(fill / np.maximum(w_sum, 1e-4), 0, 255)
    # Subtle 5% recessed socket shadow in the interior so pressing feels physical
    inner = np.zeros((bh, bw), dtype=np.float32)
    cv2.rectangle(inner, (3, 3), (max(3, bw - 4), max(3, bh - 4)), 1.0, -1)
    inner = cv2.GaussianBlur(inner, (7, 7), 0)
    fill = np.clip(fill * (1.0 - 0.05 * inner[:, :, None]), 0, 255)

    # Feathered 3px edge blend into chassis
    blend = np.ones((bh, bw), dtype=np.float32)
    blend[0, :] = 0.35
    blend[-1, :] = 0.35
    blend[:, 0] = 0.35
    blend[:, -1] = 0.35
    blend = cv2.GaussianBlur(blend, (5, 5), 0)[:, :, None]

    orig_patch = chassis[y1:y2, x1:x2].astype(np.float32)
    chassis[y1:y2, x1:x2] = np.clip(fill * blend + orig_patch * (1.0 - blend), 0, 255).astype(np.uint8)


def erase_horizontal_slider(chassis: np.ndarray, rc: dict) -> None:
    """
    Completely erase a horizontal slider track + static thumb across the ENTIRE rect
    using vertical per-column linear interpolation from clean strips above and below.
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    # Slight vertical pad of 2px to catch any drop shadow / bow tips
    y1p = max(2, y1 - 2)
    y2p = min(H - 2, y2 + 2)
    sh, sw = y2p - y1p, x2 - x1
    if sw < 6 or sh < 4:
        return

    top_strip = chassis[max(0, y1p - 5):y1p, x1:x2]
    bot_strip = chassis[y2p:min(H, y2p + 5), x1:x2]
    t_row = np.median(top_strip, axis=0, keepdims=True).astype(np.float32)
    b_row = np.median(bot_strip, axis=0, keepdims=True).astype(np.float32)

    ys = np.linspace(0.0, 1.0, sh, dtype=np.float32)[:, None, None]
    fill = t_row * (1.0 - ys) + b_row * ys
    # Smooth horizontally slightly to remove micro-noise
    fill = cv2.GaussianBlur(fill, (5, 3), 0)

    # Soft horizontal edge feathering (3px on left & right)
    mask = np.ones((sh, sw), dtype=np.float32)
    for k in range(min(3, sw // 4)):
        alpha = (k + 1) / 4.0
        mask[:, k] = alpha
        mask[:, -(k + 1)] = alpha
    mask = mask[:, :, None]

    orig = chassis[y1p:y2p, x1:x2].astype(np.float32)
    chassis[y1p:y2p, x1:x2] = np.clip(fill * mask + orig * (1.0 - mask), 0, 255).astype(np.uint8)


def erase_all_eq_bands(chassis: np.ndarray, rc: dict, band_count: int = 5) -> None:
    """
    Completely erase ALL static EQ tracks, tick marks, and ALL 5 (or N) static knobs/paws
    across the entire `layout.eq` box using horizontal per-row panel-color interpolation.
    Never touches header text above y1 or frequency labels below y2!
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    eh, ew = y2 - y1, x2 - x1
    if ew < 20 or eh < 12:
        return

    band_w = ew / float(band_count)
    # Determine clean panel background color per row from the gaps between bands
    gap_cols = []
    for i in range(band_count + 1):
        gx = int(round(x1 + i * band_w))
        for dx in (-2, -1, 0, 1, 2):
            cx = max(0, min(W - 1, gx + dx))
            gap_cols.append(cx)
    gap_cols = sorted(set(gap_cols))
    # Per-row median across the clean inter-band gaps gives exact panel gradient!
    row_panel = np.median(chassis[y1:y2, gap_cols, :], axis=1, keepdims=True).astype(np.float32)
    row_panel = cv2.GaussianBlur(row_panel, (1, 5), 0)

    # Fill the entire EQ travel zone with the clean panel gradient, feathered 2px at top/bottom/sides
    fill = np.repeat(row_panel, ew, axis=1)
    mask = np.ones((eh, ew), dtype=np.float32)
    mask[0, :] = 0.4
    mask[-1, :] = 0.4
    mask[:, 0] = 0.4
    mask[:, -1] = 0.4
    mask = cv2.GaussianBlur(mask, (5, 5), 0)[:, :, None]

    orig = chassis[y1:y2, x1:x2].astype(np.float32)
    chassis[y1:y2, x1:x2] = np.clip(fill * mask + orig * (1.0 - mask), 0, 255).astype(np.uint8)


def extract_horizontal_thumb(src_rgb: np.ndarray, rc: dict) -> Optional[Image.Image]:
    """
    Auto-locate and extract the clean slider thumb (heart, bow, cap, knob) from a horizontal
    seek or volume bar, keeping exact natural aspect ratio and removing background + track.
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    y1p = max(0, y1 - 3)
    y2p = min(H, y2 + 3)
    crop = src_rgb[y1p:y2p, x1:x2]
    ch, cw = crop.shape[:2]
    if cw < 24 or ch < 8:
        return None

    # Background color from top and bottom 2px strips
    bg = np.median(np.concatenate([crop[:2, :, :].reshape(-1, 3), crop[-2:, :, :].reshape(-1, 3)], axis=0), axis=0)
    dist = np.linalg.norm(crop.astype(np.float32) - bg.astype(np.float32), axis=2)

    # Compute foreground thickness per column (ignoring outer 10% where endpoints/icons sit)
    fg = (dist > 28.0).astype(np.uint8)
    col_thick = fg.sum(axis=0).astype(np.float32)
    margin = max(6, int(cw * 0.10))
    search_thick = col_thick[margin:cw - margin]
    if len(search_thick) < 5 or np.max(search_thick) < max(6.0, ch * 0.40):
        return None

    # Smooth column thickness to find thumb center
    kernel = np.ones(max(5, int(ch * 0.5)), dtype=np.float32)
    kernel /= kernel.sum()
    smooth = np.convolve(search_thick, kernel, mode="same")
    peak_x = margin + int(np.argmax(smooth))

    # Measure thumb width around peak where thickness exceeds median track thickness * 1.35
    med_track = float(np.median(search_thick))
    thresh = max(med_track + 3.0, med_track * 1.35, 5.0)
    lx = peak_x
    while lx > 1 and col_thick[lx] > thresh:
        lx -= 1
    rx = peak_x
    while rx < cw - 2 and col_thick[rx] > thresh:
        rx += 1

    # Pad slightly and enforce sensible thumb bounds
    pad = 2
    lx = max(0, lx - pad)
    rx = min(cw, rx + pad + 1)
    tw = rx - lx
    if tw < 6 or tw > int(cw * 0.35):
        half = max(8, min(int(ch * 0.75), int(cw * 0.12)))
        lx = max(0, peak_x - half)
        rx = min(cw, peak_x + half)

    sub = crop[:, lx:rx].copy()
    sub_dist = dist[:, lx:rx]
    sh, sw = sub.shape[:2]

    # Separate thumb from background AND strip thin horizontal track stubs using vertical morphological opening
    fg_sub = (sub_dist > 24.0).astype(np.uint8)
    bar_h = max(3, int(round(med_track)) + 2)
    if bar_h < sh - 2:
        opened = cv2.morphologyEx(fg_sub, cv2.MORPH_OPEN, np.ones((bar_h, 1), np.uint8))
        if np.sum(opened) >= 24:
            # Dilate slightly vertically to restore top/bottom curved tips of hearts/bows
            fg_sub = cv2.bitwise_and(fg_sub, cv2.dilate(opened, np.ones((3, 3), np.uint8), iterations=1))
    # Keep largest connected component near center
    num_l, labels, stats, centroids = cv2.connectedComponentsWithStats(fg_sub, connectivity=8)
    if num_l <= 1:
        return None
    best_l = max(
        range(1, num_l),
        key=lambda i: stats[i, cv2.CC_STAT_AREA] - 2.0 * abs(centroids[i][0] - sw / 2.0)
    )
    if stats[best_l, cv2.CC_STAT_AREA] < 24:
        return None

    mask = (labels == best_l).astype(np.uint8) * 255
    # Trim columns on left/right whose vertical height is <= thin bar height (strips bar stubs!)
    col_h = (mask > 0).sum(axis=0)
    max_col_h = int(col_h.max()) if len(col_h) else 0
    if max_col_h >= 12:
        bar_cut = max(3, int(med_track) + 1)
        center_x = sw // 2
        # Walk outward from center_x; zero any outer tail that is just the thin track
        for cx in range(center_x, -1, -1):
            if col_h[cx] <= bar_cut and cx < center_x - 4:
                mask[:, :cx + 1] = 0
                break
        for cx in range(center_x, sw):
            if col_h[cx] <= bar_cut and cx > center_x + 4:
                mask[:, cx:] = 0
                break
    # Trim to tight non-zero bbox
    ys, xs = np.where(mask > 0)
    if len(ys) == 0 or len(xs) == 0:
        return None
    ty1, ty2 = max(0, int(ys.min()) - 1), min(sh, int(ys.max()) + 2)
    tx1, tx2 = max(0, int(xs.min()) - 1), min(sw, int(xs.max()) + 2)
    sub_trim = sub[ty1:ty2, tx1:tx2]
    mask_trim = mask[ty1:ty2, tx1:tx2]

    if sub_trim.shape[0] < 6 or sub_trim.shape[1] < 6:
        return None

    alpha_pil = Image.fromarray(mask_trim).filter(ImageFilter.GaussianBlur(0.6))
    rgba = Image.fromarray(sub_trim).convert("RGBA")
    rgba.putalpha(alpha_pil)
    return rgba


def extract_eq_thumb(src_rgb: np.ndarray, rc: dict, band_count: int = 5) -> Optional[Image.Image]:
    """
    Scan all N bands inside `layout.eq`, locate the clearest knob/paw/cap (even light-colored
    knobs on light panels!), fill internal holes FIRST so hollow/light-center paws stay 100% solid,
    and trim tightly with clean transparency and exact natural aspect ratio.
    """
    x1, y1, x2, y2 = rect_to_px(rc)
    eh, ew = y2 - y1, x2 - x1
    if ew < 30 or eh < 20:
        return None

    band_w = ew / float(band_count)
    best_crop = None
    best_score = -1.0

    for i in range(band_count):
        bx1 = int(round(x1 + i * band_w))
        bx2 = int(round(x1 + (i + 1) * band_w))
        col = src_rgb[y1:y2, bx1:bx2]
        ch, cw = col.shape[:2]
        if cw < 14 or ch < 18:
            continue

        # Clean panel background from left and right 3px edges of this band column
        bg = np.median(np.concatenate([col[:, :3, :].reshape(-1, 3), col[:, -3:, :].reshape(-1, 3)], axis=0), axis=0)
        dist = np.linalg.norm(col.astype(np.float32) - bg.astype(np.float32), axis=2)

        # Combine color distance + edge magnitude so light knobs on light panels are fully captured
        gray = cv2.cvtColor(col, cv2.COLOR_RGB2GRAY)
        gx = cv2.Sobel(gray, cv2.CV_32F, 1, 0, ksize=3)
        gy = cv2.Sobel(gray, cv2.CV_32F, 0, 1, ksize=3)
        grad = np.sqrt(gx * gx + gy * gy)

        fg = ((dist > 16.0) | (grad > 28.0)).astype(np.uint8) * 255
        # Close tiny 3px outline breaks, then flood-fill internal holes from left/right borders
        fg = cv2.morphologyEx(fg, cv2.MORPH_CLOSE, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3)))
        inv = (255 - fg).copy()
        ff_mask = np.zeros((ch + 2, cw + 2), np.uint8)
        for fy in range(0, ch, max(1, ch // 8)):
            if inv[fy, 0] > 0:
                cv2.floodFill(inv, ff_mask, (0, fy), 0)
            if inv[fy, cw - 1] > 0:
                cv2.floodFill(inv, ff_mask, (cw - 1, fy), 0)
        solid = cv2.bitwise_or(fg, inv)

        # Measure horizontal width per row of the solid foreground
        row_w = (solid > 0).sum(axis=1).astype(np.float32)
        rail_samples = np.concatenate([row_w[:max(2, int(ch * 0.16))], row_w[-max(2, int(ch * 0.16)):]])
        rail_w = float(np.median(rail_samples)) if len(rail_samples) else float(np.median(row_w))
        peak_w = float(np.max(row_w))
        if peak_w < max(14.0, rail_w + 6.0):
            continue

        # Locate vertical peak center
        margin_y = max(3, int(ch * 0.08))
        k = np.ones(max(5, int(ch * 0.14)), dtype=np.float32)
        k /= k.sum()
        smooth = np.convolve(row_w, k, mode="same")
        peak_y = margin_y + int(np.argmax(smooth[margin_y:ch - margin_y]))

        # Expand up and down until we return to the thin vertical rail width
        thresh = max(rail_w + 4.0, rail_w * 1.35, 8.0)
        ty1 = peak_y
        while ty1 > 1 and (row_w[ty1] > thresh or (ty1 > 2 and row_w[ty1 - 1] > thresh)):
            ty1 -= 1
        ty2 = peak_y
        while ty2 < ch - 2 and (row_w[ty2] > thresh or (ty2 < ch - 3 and row_w[ty2 + 1] > thresh)):
            ty2 += 1

        ty1 = max(0, ty1 - 1)
        ty2 = min(ch, ty2 + 2)
        kh = ty2 - ty1
        if kh < 10 or kh > int(ch * 0.72):
            continue

        sub = col[ty1:ty2, :].copy()
        sub_mask = (solid[ty1:ty2, :] > 0).astype(np.uint8)
        # Keep the main centered connected component
        num_l, labels, stats, centroids = cv2.connectedComponentsWithStats(sub_mask, connectivity=8)
        if num_l <= 1:
            continue
        best_l = max(
            range(1, num_l),
            key=lambda idx: stats[idx, cv2.CC_STAT_AREA] - 4.0 * abs(centroids[idx][0] - cw / 2.0)
        )
        area = stats[best_l, cv2.CC_STAT_AREA]
        if area < 90:
            continue

        mask = (labels == best_l).astype(np.uint8) * 255
        ys, xs = np.where(mask > 0)
        my1, my2 = max(0, int(ys.min()) - 1), min(mask.shape[0], int(ys.max()) + 2)
        mx1, mx2 = max(0, int(xs.min()) - 1), min(mask.shape[1], int(xs.max()) + 2)
        trim_rgb = sub[my1:my2, mx1:mx2]
        trim_mask = mask[my1:my2, mx1:mx2]

        # Reject ultra-flat slivers (aspect ratio sanity)
        if trim_rgb.shape[0] < 10 or trim_rgb.shape[1] < 10:
            continue

        score = float(area) * (1.0 - 0.25 * abs((ty1 + ty2) / 2.0 - ch / 2.0) / ch)
        if score > best_score:
            best_score = score
            alpha_pil = Image.fromarray(trim_mask).filter(ImageFilter.GaussianBlur(0.6))
            rgba = Image.fromarray(trim_rgb).convert("RGBA")
            rgba.putalpha(alpha_pil)
            best_crop = rgba

    return best_crop


def main() -> None:
    wave_sources = load_wave_sources()
    manifest = json.loads(MANIFEST_PATH.read_text())

    rebuilt = 0
    stats = []

    for pack in manifest["packs"]:
        # Normalize Wave 2 decks that used renderMode instead of archetype
        if pack.get("archetype") is None and pack.get("renderMode") == "SKIN_1TO1":
            pack["archetype"] = "SKIN_1TO1"
            pack.pop("renderMode", None)
        if pack.get("archetype") != "SKIN_1TO1":
            continue

        slug = pack["slug"]
        if not pack.get("author"):
            pack["author"] = "Ultra-Amp Studio"

        # Bump version so existing app installs automatically re-fetch clean v3 assets
        pack["version"] = int(pack.get("version", 1)) + 1

        lay = pack.get("layout") or {}
        # Apply verified precision overrides if defined
        if slug in LAYOUT_OVERRIDES:
            for k, v in LAYOUT_OVERRIDES[slug].items():
                lay[k] = v

        # Remove phantom EQ from decks that have no EQ panel
        if slug in NO_EQ_DECKS:
            lay.pop("eq", None)
            lay.pop("eqBandCount", None)

        # Ensure per-button rects exist for all 5 transport buttons
        tr = lay.get("transport", {"x": 0.08, "y": 0.53, "w": 0.84, "h": 0.095})
        if not lay.get("btnShuffle"):
            lay["btnShuffle"] = {"x": round(tr["x"], 4), "y": round(tr["y"], 4), "w": round(tr["w"] * 0.18, 4), "h": round(tr["h"], 4)}
        if not lay.get("btnPrev"):
            lay["btnPrev"] = {"x": round(tr["x"] + tr["w"] * 0.18, 4), "y": round(tr["y"], 4), "w": round(tr["w"] * 0.19, 4), "h": round(tr["h"], 4)}
        if not lay.get("btnPlay"):
            lay["btnPlay"] = {"x": round(tr["x"] + tr["w"] * 0.37, 4), "y": round(tr["y"], 4), "w": round(tr["w"] * 0.26, 4), "h": round(tr["h"], 4)}
        if not lay.get("btnNext"):
            lay["btnNext"] = {"x": round(tr["x"] + tr["w"] * 0.63, 4), "y": round(tr["y"], 4), "w": round(tr["w"] * 0.19, 4), "h": round(tr["h"], 4)}
        if not lay.get("btnRepeat"):
            lay["btnRepeat"] = {"x": round(tr["x"] + tr["w"] * 0.82, 4), "y": round(tr["y"], 4), "w": round(tr["w"] * 0.18, 4), "h": round(tr["h"], 4)}

        # Load pristine source image
        src_pil = load_pristine_image(slug, wave_sources)
        src_rgb = np.array(src_pil)
        chassis_rgb = src_rgb.copy()

        deck_dir = DECKS_DIR / slug
        deck_dir.mkdir(parents=True, exist_ok=True)
        assets = pack.get("assets") or {}
        accent_rgb = parse_hex_rgb(pack.get("palette", {}).get("primaryAccent"))

        # 1. Extract ALL buttons (5 transport + optional btnFav / btnStop) & erase cleanly from chassis
        btn_map = [
            ("btnShuffle", "btn_shuffle", False),
            ("btnPrev", "btn_prev", False),
            ("btnPlay", "btn_play", True),
            ("btnNext", "btn_next", False),
            ("btnRepeat", "btn_repeat", False),
            ("btnFav", "btn_fav", False),
            ("btnStop", "btn_stop", False),
        ]
        extracted_btns = 0
        for lay_key, asset_key, is_play in btn_map:
            rc = lay.get(lay_key)
            if not rc:
                assets.pop(asset_key, None)
                assets.pop(f"{asset_key}_pressed", None)
                continue
            btn_img = extract_clean_button(src_rgb, rc, is_play=is_play)
            btn_pressed = Image.fromarray(synthesize_pressed_state(np.array(btn_img)))
            save_webp(btn_img, deck_dir / f"{asset_key}.webp", quality=84)
            save_webp(btn_pressed, deck_dir / f"{asset_key}_pressed.webp", quality=80)
            assets[asset_key] = f"{RAW_BASE}/{slug}/{asset_key}.webp"
            assets[f"{asset_key}_pressed"] = f"{RAW_BASE}/{slug}/{asset_key}_pressed.webp"
            erase_button_panel_safe(chassis_rgb, rc)
            extracted_btns += 1

        # 2. Extract & completely erase Seek bar + thumb
        has_seek_thumb = False
        if lay.get("seek"):
            seek_thumb = extract_horizontal_thumb(src_rgb, lay["seek"])
            if seek_thumb is not None:
                save_webp(seek_thumb, deck_dir / "seek_thumb.webp", quality=84)
                assets["seek_thumb"] = f"{RAW_BASE}/{slug}/seek_thumb.webp"
                has_seek_thumb = True
            else:
                assets.pop("seek_thumb", None)
            erase_horizontal_slider(chassis_rgb, lay["seek"])

        # 3. Extract & completely erase Volume bar + bow/thumb
        has_vol_thumb = False
        if lay.get("volume"):
            vol_thumb = extract_horizontal_thumb(src_rgb, lay["volume"])
            if vol_thumb is not None:
                save_webp(vol_thumb, deck_dir / "vol_thumb.webp", quality=84)
                assets["vol_thumb"] = f"{RAW_BASE}/{slug}/vol_thumb.webp"
                has_vol_thumb = True
            else:
                assets.pop("vol_thumb", None)
            erase_horizontal_slider(chassis_rgb, lay["volume"])
        else:
            assets.pop("vol_thumb", None)

        # 4. Extract & completely erase ALL EQ bands + knobs
        has_eq_thumb = False
        if lay.get("eq"):
            band_count = int(lay.get("eqBandCount", 5))
            eq_thumb = extract_eq_thumb(src_rgb, lay["eq"], band_count=band_count)
            if eq_thumb is not None:
                save_webp(eq_thumb, deck_dir / "eq_thumb.webp", quality=84)
                assets["eq_thumb"] = f"{RAW_BASE}/{slug}/eq_thumb.webp"
                has_eq_thumb = True
            else:
                assets.pop("eq_thumb", None)
            erase_all_eq_bands(chassis_rgb, lay["eq"], band_count=band_count)
        else:
            assets.pop("eq_thumb", None)

        # 5. Save clean chassis.webp
        save_webp(Image.fromarray(chassis_rgb), deck_dir / "chassis.webp", quality=80)
        assets["chassis"] = f"{RAW_BASE}/{slug}/chassis.webp"

        pack["layout"] = lay
        pack["assets"] = assets
        rebuilt += 1
        stats.append((slug, pack["version"], extracted_btns, bool(lay.get("eq")), has_eq_thumb, has_seek_thumb, has_vol_thumb))

    MANIFEST_PATH.write_text(json.dumps(manifest, indent=2, ensure_ascii=False) + "\n")
    print(f"\nRebuilt {rebuilt} SKIN_1TO1 decks cleanly!")
    for slug, ver, btns, has_eq, eq_t, sk_t, vl_t in stats:
        print(f"  {slug:28s} | v{ver} | btns={btns} | eq={str(has_eq):5s}(th={str(eq_t):5s}) | seek_th={str(sk_t):5s} | vol_th={str(vl_t):5s}")


if __name__ == "__main__":
    main()
