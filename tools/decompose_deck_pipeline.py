#!/usr/bin/env python3
"""
Ultra-Amp Studio Component Decomposition Pipeline (v2)
------------------------------------------------------
Converts flat 1:1 concept player plates into clean, studio-decomposed decks:
  1. Contour-detected tight per-button SkinRect hitboxes (btnShuffle/Prev/Play/Next/Repeat)
     — handles standard rows, protruding bows, and stacked 2-row decks like Kawaii OS.
  2. Edge-aware OpenCV GrabCut matte extraction + feathered alpha edges (zero rectangular halos).
  3. Auto-synthesized tactile State 2 pressed button assets (btn_*_pressed.webp).
  4. Empty-groove EQ, Seekbar, and Volume reconstruction with extracted real thumb assets.
  5. Automated 4-column Visual QA Contact Sheet (Original | Clean Chassis | Cutouts | Re-Composited).
"""

import argparse
import json
import subprocess
from pathlib import Path
import cv2
import numpy as np
from PIL import Image, ImageDraw

RAW_BASE = "https://raw.githubusercontent.com/distantvision85-svg/Ultra-Amp/main/player-packs/decks"


def rect_px(r, W, H):
    x1 = max(0, min(W - 1, int(round(r["x"] * W))))
    y1 = max(0, min(H - 1, int(round(r["y"] * H))))
    x2 = max(x1 + 2, min(W, int(round((r["x"] + r["w"]) * W))))
    y2 = max(y1 + 2, min(H, int(round((r["y"] + r["h"]) * H))))
    return x1, y1, x2, y2


def px_to_rect(x1, y1, x2, y2, W, H):
    return {
        "x": round(max(0.0, x1 / W), 4),
        "y": round(max(0.0, y1 / H), 4),
        "w": round(min(1.0, (x2 - x1) / W), 4),
        "h": round(min(1.0, (y2 - y1) / H), 4),
    }


def initial_button_zones(slug, layout):
    """Base search zones for each button before contour tightening."""
    t = layout["transport"]
    # Special stacked 2-row transport layout on Kawaii OS (top row: Prev/Rew/Play/Ff/Next, bottom row: Shuffle/Repeat/Loop/Cue)
    if slug == "kawaii-os-cyber":
        return {
            "btn_prev":    {"x": t["x"],                 "y": t["y"],                "w": t["w"] * 0.17, "h": t["h"] * 0.48},
            "btn_shuffle": {"x": t["x"],                 "y": t["y"] + t["h"] * 0.50,"w": t["w"] * 0.17, "h": t["h"] * 0.48},
            "btn_repeat":  {"x": t["x"] + t["w"] * 0.17, "y": t["y"] + t["h"] * 0.50,"w": t["w"] * 0.18, "h": t["h"] * 0.48},
            "btn_play":    {"x": t["x"] + t["w"] * 0.36, "y": t["y"] - 0.012,        "w": t["w"] * 0.28, "h": t["h"] + 0.016},
            "btn_next":    {"x": t["x"] + t["w"] * 0.83, "y": t["y"],                "w": t["w"] * 0.17, "h": t["h"] * 0.48},
        }
    if layout.get("controlStyle") == "GAMEBOY":
        return {
            "btn_prev":    {"x": t["x"],                  "y": t["y"], "w": t["w"] * 0.18, "h": t["h"]},
            "btn_next":    {"x": t["x"] + t["w"] * 0.18,  "y": t["y"], "w": t["w"] * 0.18, "h": t["h"]},
            "btn_shuffle": {"x": t["x"] + t["w"] * 0.36,  "y": t["y"], "w": t["w"] * 0.14, "h": t["h"]},
            "btn_repeat":  {"x": t["x"] + t["w"] * 0.50,  "y": t["y"], "w": t["w"] * 0.14, "h": t["h"]},
            "btn_play":    {"x": t["x"] + t["w"] * 0.64,  "y": t["y"], "w": t["w"] * 0.20, "h": t["h"]},
        }
    # Standard 5-button row (expand Play upward slightly so bows/cat-ears above Play are fully captured!)
    play_top_pad = 0.016 if slug in ("classic-bow-kitty-hd", "gothic-punk-kitty-hd", "rose-quartz-luxury") else 0.006
    return {
        "btn_shuffle": {"x": t["x"],                  "y": t["y"],                "w": t["w"] * 0.18, "h": t["h"]},
        "btn_prev":    {"x": t["x"] + t["w"] * 0.18,  "y": t["y"],                "w": t["w"] * 0.19, "h": t["h"]},
        "btn_play":    {"x": t["x"] + t["w"] * 0.37,  "y": t["y"] - play_top_pad, "w": t["w"] * 0.26, "h": t["h"] + play_top_pad},
        "btn_next":    {"x": t["x"] + t["w"] * 0.63,  "y": t["y"],                "w": t["w"] * 0.19, "h": t["h"]},
        "btn_repeat":  {"x": t["x"] + t["w"] * 0.82,  "y": t["y"],                "w": t["w"] * 0.18, "h": t["h"]},
    }


def grabcut_extract_rgba(crop_bgr, protect_center_frac=0.48, corner_tol=28.0):
    """Edge-aware GrabCut matte extraction seeded from border background + protected core."""
    h, w = crop_bgr.shape[:2]
    if h < 10 or w < 10:
        rgba = cv2.cvtColor(crop_bgr, cv2.COLOR_BGR2RGBA)
        rgba[:, :, 3] = 255
        return rgba

    # Estimate border background color from 4 corners
    corners = np.vstack([
        crop_bgr[0:3, 0:3].reshape(-1, 3),
        crop_bgr[0:3, w - 3:w].reshape(-1, 3),
        crop_bgr[h - 3:h, 0:3].reshape(-1, 3),
        crop_bgr[h - 3:h, w - 3:w].reshape(-1, 3),
    ]).astype(np.float32)
    bg_color = np.median(corners, axis=0)
    diff = np.linalg.norm(crop_bgr.astype(np.float32) - bg_color[None, None, :], axis=2)

    # Seed GrabCut trimap
    mask = np.full((h, w), cv2.GC_PR_FGD, dtype=np.uint8)
    # Definite background on 2px outer frame where color matches border
    border_bg = (diff < corner_tol)
    mask[0:2, :] = np.where(border_bg[0:2, :], cv2.GC_BGD, cv2.GC_PR_BGD)
    mask[h - 2:h, :] = np.where(border_bg[h - 2:h, :], cv2.GC_BGD, cv2.GC_PR_BGD)
    mask[:, 0:2] = np.where(border_bg[:, 0:2], cv2.GC_BGD, cv2.GC_PR_BGD)
    mask[:, w - 2:w] = np.where(border_bg[:, w - 2:w], cv2.GC_BGD, cv2.GC_PR_BGD)
    # Probable background anywhere connected to corners with small diff
    flood_cand = (diff < corner_tol).astype(np.uint8) * 255
    cy, cx = h // 2, w // 2
    ry, rx = max(2, int(h * protect_center_frac * 0.5)), max(2, int(w * protect_center_frac * 0.5))
    flood_cand[cy - ry:cy + ry, cx - rx:cx + rx] = 0
    ff_mask = np.zeros((h + 2, w + 2), np.uint8)
    for sx, sy in [(0, 0), (w - 1, 0), (0, h - 1), (w - 1, h - 1)]:
        if flood_cand[sy, sx] == 255:
            cv2.floodFill(flood_cand, ff_mask, (sx, sy), 128)
    mask[flood_cand == 128] = cv2.GC_BGD

    # Definite foreground in central core
    mask[cy - ry:cy + ry, cx - rx:cx + rx] = cv2.GC_FGD

    try:
        bgd_model = np.zeros((1, 65), np.float64)
        fgd_model = np.zeros((1, 65), np.float64)
        cv2.grabCut(crop_bgr, mask, None, bgd_model, fgd_model, 3, cv2.GC_INIT_WITH_MASK)
        fg = np.where((mask == cv2.GC_FGD) | (mask == cv2.GC_PR_FGD), 255, 0).astype(np.uint8)
    except Exception:
        fg = np.where(flood_cand == 128, 0, 255).astype(np.uint8)

    # Keep largest connected foreground component + fill internal holes (e.g. hollow play icons/bows)
    contours, _ = cv2.findContours(fg, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    if contours:
        largest = max(contours, key=cv2.contourArea)
        if cv2.contourArea(largest) > (h * w * 0.12):
            clean_fg = np.zeros_like(fg)
            cv2.drawContours(clean_fg, [largest], -1, 255, thickness=-1)
            fg = clean_fg

    # Smooth anti-aliased alpha edge
    alpha = cv2.GaussianBlur(fg, (3, 3), 0.75)
    rgba = cv2.cvtColor(crop_bgr, cv2.COLOR_BGR2RGBA)
    rgba[:, :, 3] = alpha
    return rgba


def tighten_button_crop(orig_bgr, x1, y1, x2, y2, W, H):
    """Run GrabCut on the search zone and tighten the bounding box around the actual foreground button."""
    rgba = grabcut_extract_rgba(orig_bgr[y1:y2, x1:x2], protect_center_frac=0.46)
    alpha = rgba[:, :, 3]
    ys, xs = np.where(alpha > 45)
    if len(xs) > 20 and len(ys) > 20:
        bx1 = max(0, int(xs.min()) - 2)
        by1 = max(0, int(ys.min()) - 2)
        bx2 = min(rgba.shape[1], int(xs.max()) + 3)
        by2 = min(rgba.shape[0], int(ys.max()) + 3)
        tight_rgba = rgba[by1:by2, bx1:bx2]
        abs_x1, abs_y1 = x1 + bx1, y1 + by1
        abs_x2, abs_y2 = x1 + bx2, y1 + by2
        return tight_rgba, (abs_x1, abs_y1, abs_x2, abs_y2)
    return rgba, (x1, y1, x2, y2)


def synthesize_pressed_state(rgba):
    """Generate a tactile State 2 pressed version: subtle inner-bevel darkening + glowing icon boost."""
    out = rgba.astype(np.float32).copy()
    h, w = out.shape[:2]
    rgb = out[:, :, :3]
    alpha = out[:, :, 3]
    fg = alpha > 40

    # Slight vertical depression (+2px shift down inside canvas)
    shifted = np.zeros_like(out)
    shift_y = min(2, max(1, h // 32))
    shifted[shift_y:, :, :] = out[:h - shift_y, :, :]
    out = shifted
    rgb = out[:, :, :3]
    alpha = out[:, :, 3]
    fg = alpha > 40

    # Subtle recessed darkening on outer bevel + emissive boost on bright/saturated icon pixels
    luma = 0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2]
    sat = np.max(rgb, axis=2) - np.min(rgb, axis=2)
    # Darken body by 12% for physical depression feel
    rgb[fg] *= 0.88
    # Boost bright/vibrant icon highlights by +24% so symbols light up on press
    emissive = fg & ((luma > 165) | (sat > 75))
    rgb[emissive] = np.clip(rgb[emissive] * 1.24 + 14.0, 0, 255)

    # Top inner shadow band (simulates button sinking into chassis socket)
    top_band = max(2, int(h * 0.14))
    grad = np.linspace(0.76, 1.0, top_band, dtype=np.float32)[:, None, None]
    out[:top_band, :, :3] *= grad

    out[:, :, :3] = np.clip(out[:, :, :3], 0, 255)
    return out.astype(np.uint8)


def inpaint_button_socket(img_bgr, x1, y1, x2, y2, fg_alpha):
    """Erase the exact button silhouette via OpenCV Telea inpaint and shade a subtle recessed socket."""
    h, w = img_bgr.shape[:2]
    mask = np.zeros((h, w), np.uint8)
    bh, bw = y2 - y1, x2 - x1
    if fg_alpha.shape[0] == bh and fg_alpha.shape[1] == bw:
        local_mask = (fg_alpha > 25).astype(np.uint8) * 255
        local_mask = cv2.dilate(local_mask, np.ones((5, 5), np.uint8), iterations=1)
        mask[y1:y2, x1:x2] = local_mask
    else:
        cv2.rectangle(mask, (x1, y1), (x2, y2), 255, -1)
    inpainted = cv2.inpaint(img_bgr, mask, 9, cv2.INPAINT_TELEA)
    # Subtle socket shading strictly inside button footprint
    socket_region = mask > 0
    inpainted[socket_region] = np.clip(inpainted[socket_region].astype(np.float32) * 0.91, 0, 255).astype(np.uint8)
    return inpainted


def find_eq_thumb_y(col_bgr):
    h, w = col_bgr.shape[:2]
    med_row = np.median(col_bgr.astype(np.float32), axis=0)
    row_diff = np.mean(np.linalg.norm(col_bgr.astype(np.float32) - med_row[None, :, :], axis=2), axis=1)
    win = max(5, int(h * 0.24))
    score = np.convolve(row_diff, np.ones(win, dtype=np.float32) / win, mode="same")
    margin = max(3, int(h * 0.08))
    return margin + int(np.argmax(score[margin:h - margin]))


def clean_eq_column(img_bgr, x1, y1, x2, y2, thumb_cy):
    col_h = y2 - y1
    thumb_half = max(12, int(col_h * 0.26))
    ty1 = max(y1 + 2, thumb_cy - thumb_half)
    ty2 = min(y2 - 2, thumb_cy + thumb_half)
    col = img_bgr[y1:y2, x1:x2]
    ref_rows = []
    if ty1 - y1 >= 6:
        ref_rows.append(col[2:min(col_h - 1, max(5, (ty1 - y1) - 2)), :, :])
    if y2 - ty2 >= 6:
        ref_rows.append(col[min(col_h - 3, (ty2 - y1) + 2):col_h - 2, :, :])
    if ref_rows:
        clean_row = np.median(np.concatenate(ref_rows, axis=0), axis=0).astype(np.uint8)
        zone_h = ty2 - ty1
        if zone_h > 2:
            fill = np.tile(clean_row[None, :, :], (zone_h, 1, 1)).astype(np.float32)
            orig = img_bgr[ty1:ty2, x1:x2].astype(np.float32)
            alpha = np.ones((zone_h, 1, 1), dtype=np.float32)
            f = min(4, zone_h // 4)
            if f > 0:
                alpha[:f, 0, 0] = np.linspace(0.25, 1.0, f)
                alpha[-f:, 0, 0] = np.linspace(1.0, 0.25, f)
            img_bgr[ty1:ty2, x1:x2] = np.clip(fill * alpha + orig * (1.0 - alpha), 0, 255).astype(np.uint8)
    return img_bgr


def find_horiz_thumb_x(strip_bgr):
    h, w = strip_bgr.shape[:2]
    bar_band = strip_bgr[0:max(6, int(h * 0.72)), :, :]
    med_col = np.median(bar_band.astype(np.float32), axis=1)
    col_diff = np.mean(np.linalg.norm(bar_band.astype(np.float32) - med_col[:, None, :], axis=2), axis=0)
    win = max(7, int(h * 0.85))
    score = np.convolve(col_diff, np.ones(win, dtype=np.float32) / win, mode="same")
    m_left = max(8, int(w * 0.22))
    m_right = min(w - 8, int(w * 0.78))
    return m_left + int(np.argmax(score[m_left:m_right]))


def clean_horiz_bar(img_bgr, x1, y1, x2, y2):
    strip = img_bgr[y1:y2, x1:x2]
    sh, sw = strip.shape[:2]
    bh = max(6, int(sh * 0.72))
    bar_strip = strip[:bh, :, :]
    right_start = min(sw - 10, int(sw * 0.72))
    if sw - right_start >= 6:
        clean_col = np.median(bar_strip[:, right_start:sw - 4, :], axis=1).astype(np.uint8)
        pad = max(6, int(sw * 0.05))
        gx1, gx2 = x1 + pad, x2 - pad
        if gx2 - gx1 > 4:
            img_bgr[y1:y1 + bh, gx1:gx2] = np.tile(clean_col[:, None, :], (1, gx2 - gx1, 1))
    return img_bgr


def save_rgba_webp(rgba, path):
    Image.fromarray(rgba, mode="RGBA").save(path, format="WEBP", quality=92, method=5)


def load_pristine_chassis(repo_root, slug, git_ref=None):
    if git_ref:
        raw = subprocess.check_output(["git", "-C", str(repo_root), "show", f"{git_ref}:player-packs/decks/{slug}/chassis.webp"])
        arr = np.frombuffer(raw, dtype=np.uint8)
        bgr = cv2.imdecode(arr, cv2.IMREAD_COLOR)
        if bgr is not None:
            return bgr
    p = repo_root / "player-packs" / "decks" / slug / "chassis.webp"
    return cv2.cvtColor(np.array(Image.open(p).convert("RGB")), cv2.COLOR_RGB2BGR)


def build_qa_sheet(qa_rows, out_path):
    """4-column QA sheet: Original | Clean Empty Chassis | Cutouts (S1/S2/Thumbs) | Re-Composited."""
    if not qa_rows:
        return
    row_h = 260
    sheet_w = 1120
    sheet = Image.new("RGB", (sheet_w, row_h * len(qa_rows)), (20, 23, 34))
    draw = ImageDraw.Draw(sheet)
    for idx, row in enumerate(qa_rows):
        y0 = idx * row_h
        orig_im = Image.fromarray(cv2.cvtColor(row["orig"], cv2.COLOR_BGR2RGB)).resize((146, 244))
        clean_im = Image.fromarray(cv2.cvtColor(row["clean"], cv2.COLOR_BGR2RGB)).resize((146, 244))
        comp_im = row["recomp"].resize((146, 244))
        sheet.paste(orig_im, (8, y0 + 8))
        sheet.paste(clean_im, (164, y0 + 8))
        sheet.paste(comp_im, (966, y0 + 8))
        draw.text((322, y0 + 6), f"{row['slug']} (v5 studio pipeline)", fill=(255, 220, 240))
        # Row 1: State 1 buttons + thumbs; Row 2: State 2 pressed buttons
        x = 322
        for k in ["btn_shuffle", "btn_prev", "btn_play", "btn_next", "btn_repeat", "eq_thumb", "seek_thumb"]:
            if k in row["cutouts"]:
                im = Image.fromarray(row["cutouts"][k], mode="RGBA")
                im.thumbnail((82, 82))
                tile = Image.new("RGB", (86, 86), (42, 47, 64))
                tile.paste(im, ((86 - im.width) // 2, (86 - im.height) // 2), im)
                sheet.paste(tile, (x, y0 + 26))
            pk = f"{k}_pressed"
            if pk in row["cutouts"]:
                im2 = Image.fromarray(row["cutouts"][pk], mode="RGBA")
                im2.thumbnail((82, 82))
                tile2 = Image.new("RGB", (86, 86), (32, 36, 50))
                tile2.paste(im2, ((86 - im2.width) // 2, (86 - im2.height) // 2), im2)
                sheet.paste(tile2, (x, y0 + 124))
            x += 90
    sheet.save(out_path)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--repo", default="/working_dir/c_d2ad81578e1c4a67/retro-amp")
    parser.add_argument("--source-git-ref", default="13841a1", help="Git ref holding pristine pre-inpaint chassis plates")
    parser.add_argument("--qa-out", default="/tmp/qa_studio_v216.png")
    parser.add_argument("--qa-limit", type=int, default=4)
    args = parser.parse_args()

    repo = Path(args.repo)
    manifest_path = repo / "player-packs" / "manifest.json"
    decks_dir = repo / "player-packs" / "decks"
    manifest = json.loads(manifest_path.read_text())

    qa_rows = []
    layout_key_map = {
        "btn_shuffle": "btnShuffle",
        "btn_prev": "btnPrev",
        "btn_play": "btnPlay",
        "btn_next": "btnNext",
        "btn_repeat": "btnRepeat",
    }

    for pack in manifest["packs"]:
        if pack.get("archetype") != "SKIN_1TO1":
            continue
        slug = pack["slug"]
        deck_dir = decks_dir / slug
        orig_bgr = load_pristine_chassis(repo, slug, args.source_git_ref)
        H, W = orig_bgr.shape[:2]
        clean_bgr = orig_bgr.copy()
        layout = pack["layout"]

        assets = {"chassis": f"{RAW_BASE}/{slug}/chassis.webp"}
        cutouts = {}
        placed_buttons = []

        # 1. Contour-tightened GrabCut buttons + State 2 pressed pairs
        for btn_key, zone in initial_button_zones(slug, layout).items():
            zx1, zy1, zx2, zy2 = rect_px(zone, W, H)
            tight_rgba, (bx1, by1, bx2, by2) = tighten_button_crop(orig_bgr, zx1, zy1, zx2, zy2, W, H)
            pressed_rgba = synthesize_pressed_state(tight_rgba)

            save_rgba_webp(tight_rgba, deck_dir / f"{btn_key}.webp")
            save_rgba_webp(pressed_rgba, deck_dir / f"{btn_key}_pressed.webp")
            assets[btn_key] = f"{RAW_BASE}/{slug}/{btn_key}.webp"
            assets[f"{btn_key}_pressed"] = f"{RAW_BASE}/{slug}/{btn_key}_pressed.webp"

            layout[layout_key_map[btn_key]] = px_to_rect(bx1, by1, bx2, by2, W, H)
            clean_bgr = inpaint_button_socket(clean_bgr, bx1, by1, bx2, by2, tight_rgba[:, :, 3])

            cutouts[btn_key] = tight_rgba
            cutouts[f"{btn_key}_pressed"] = pressed_rgba
            placed_buttons.append((tight_rgba, bx1, by1))

        # 2. GrabCut EQ thumb + clean empty vertical grooves
        ex1, ey1, ex2, ey2 = rect_px(layout["eq"], W, H)
        col_w = (ex2 - ex1) / 5.0
        best_eq_rgba = None
        for i in range(5):
            cx1 = int(round(ex1 + i * col_w))
            cx2 = int(round(ex1 + (i + 1) * col_w))
            abs_cy = ey1 + find_eq_thumb_y(orig_bgr[ey1:ey2, cx1:cx2])
            if i == 2:
                th = max(16, int((ey2 - ey1) * 0.36))
                tw = max(16, int((cx2 - cx1) * 0.72))
                tx1 = max(0, (cx1 + cx2) // 2 - tw // 2)
                tx2 = min(W, tx1 + tw)
                ty1 = max(0, abs_cy - th // 2)
                ty2 = min(H, ty1 + th)
                best_eq_rgba = grabcut_extract_rgba(orig_bgr[ty1:ty2, tx1:tx2], protect_center_frac=0.42)
            clean_bgr = clean_eq_column(clean_bgr, cx1, ey1, cx2, ey2, abs_cy)
        if best_eq_rgba is not None:
            save_rgba_webp(best_eq_rgba, deck_dir / "eq_thumb.webp")
            assets["eq_thumb"] = f"{RAW_BASE}/{slug}/eq_thumb.webp"
            cutouts["eq_thumb"] = best_eq_rgba

        # 3. GrabCut Seekbar thumb + clean empty groove
        sx1, sy1, sx2, sy2 = rect_px(layout["seek"], W, H)
        abs_sx = sx1 + find_horiz_thumb_x(orig_bgr[sy1:sy2, sx1:sx2])
        sh = sy2 - sy1
        tsz = max(18, int(sh * 0.90))
        tx1 = max(0, abs_sx - tsz // 2)
        tx2 = min(W, tx1 + tsz)
        ty1 = max(0, sy1 + int(sh * 0.35) - tsz // 2)
        ty2 = min(H, ty1 + tsz)
        seek_rgba = grabcut_extract_rgba(orig_bgr[ty1:ty2, tx1:tx2], protect_center_frac=0.40)
        save_rgba_webp(seek_rgba, deck_dir / "seek_thumb.webp")
        assets["seek_thumb"] = f"{RAW_BASE}/{slug}/seek_thumb.webp"
        cutouts["seek_thumb"] = seek_rgba
        clean_bgr = clean_horiz_bar(clean_bgr, sx1, sy1, sx2, sy2)

        # 4. GrabCut Volume thumb + clean empty groove (if present)
        if layout.get("volume"):
            vx1, vy1, vx2, vy2 = rect_px(layout["volume"], W, H)
            abs_vx = vx1 + find_horiz_thumb_x(orig_bgr[vy1:vy2, vx1:vx2])
            vh = vy2 - vy1
            vsz = max(18, int(vh * 0.95))
            tx1 = max(0, abs_vx - vsz // 2)
            tx2 = min(W, tx1 + vsz)
            ty1 = max(0, (vy1 + vy2) // 2 - vsz // 2)
            ty2 = min(H, ty1 + vsz)
            vol_rgba = grabcut_extract_rgba(orig_bgr[ty1:ty2, tx1:tx2], protect_center_frac=0.40)
            save_rgba_webp(vol_rgba, deck_dir / "vol_thumb.webp")
            assets["vol_thumb"] = f"{RAW_BASE}/{slug}/vol_thumb.webp"
            clean_bgr = clean_horiz_bar(clean_bgr, vx1, vy1, vx2, vy2)

        # Save clean chassis
        Image.fromarray(cv2.cvtColor(clean_bgr, cv2.COLOR_BGR2RGB), mode="RGB").save(
            deck_dir / "chassis.webp", format="WEBP", quality=92, method=5
        )
        pack["assets"] = assets
        pack["version"] = 5
        pack["minAppVersion"] = "2.16.0"

        # Build re-composited preview for Visual QA Gate
        if len(qa_rows) < args.qa_limit:
            recomp = Image.fromarray(cv2.cvtColor(clean_bgr, cv2.COLOR_BGR2RGB), mode="RGB")
            for btn_rgba, bx1, by1 in placed_buttons:
                btn_im = Image.fromarray(btn_rgba, mode="RGBA")
                recomp.paste(btn_im, (bx1, by1), btn_im)
            qa_rows.append({"slug": slug, "orig": orig_bgr, "clean": clean_bgr, "cutouts": cutouts, "recomp": recomp})

        print(f"Studio v2 decomposed {slug:28s}: {len(assets)} assets (S1+S2 buttons + thumbs + tight rects)")

    manifest_path.write_text(json.dumps(manifest, indent=2) + "\n")
    if args.qa_out:
        build_qa_sheet(qa_rows, args.qa_out)
        print(f"Saved Visual QA contact sheet -> {args.qa_out}")


if __name__ == "__main__":
    main()
