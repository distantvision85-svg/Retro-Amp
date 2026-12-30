#!/usr/bin/env python3
"""
Ultra-Amp Deck Studio CLI (BLUEPRINT_V4 / BLUEPRINT_V5).

Single-source-of-truth authoring, validation, live HTML preview, and packaging
pipeline backed by `schemas/blueprint_v5.schema.json`.

Subcommands:
  init      Scaffold a new BLUEPRINT_V5 animated deck workspace
  validate  Validate one or more deck JSON files or all repo packs (--all)
  preview   Render a standalone interactive HTML5/Canvas motion previewer
  pack      Validate, budget-check, hash assets, and export to bundled or remote target
"""

from __future__ import annotations

import argparse
import base64
import hashlib
import html
import json
import os
import re
import shutil
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Set, Tuple

REPO_ROOT = Path(__file__).resolve().parent.parent
DEFAULT_SCHEMA_PATH = REPO_ROOT / "schemas" / "blueprint_v5.schema.json"
HEX_COLOR_RE = re.compile(r"^#([0-9A-Fa-f]{6}|[0-9A-Fa-f]{8})$")
SLUG_RE = re.compile(r"^[a-z0-9][a-z0-9_-]{1,63}$")


def load_contract(schema_path: Path = DEFAULT_SCHEMA_PATH) -> Dict[str, Any]:
    if not schema_path.exists():
        raise FileNotFoundError(f"Schema not found: {schema_path}")
    with schema_path.open("r", encoding="utf-8") as fh:
        schema = json.load(fh)
    contract = schema.get("x-ultraamp-contract")
    if not isinstance(contract, dict):
        raise ValueError("Schema missing x-ultraamp-contract metadata block")
    return contract


def _parse_rgb(hex_color: str) -> Optional[Tuple[float, float, float]]:
    if not isinstance(hex_color, str):
        return None
    cleaned = hex_color.strip().lstrip("#")
    if len(cleaned) == 8:
        cleaned = cleaned[2:]
    if len(cleaned) != 6:
        return None
    try:
        r = int(cleaned[0:2], 16) / 255.0
        g = int(cleaned[2:4], 16) / 255.0
        b = int(cleaned[4:6], 16) / 255.0
        return (r, g, b)
    except ValueError:
        return None


def _rel_luminance(rgb: Tuple[float, float, float]) -> float:
    def lin(c: float) -> float:
        return c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4

    r, g, b = rgb
    return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b)


def contrast_ratio(c1: str, c2: str) -> Optional[float]:
    rgb1 = _parse_rgb(c1)
    rgb2 = _parse_rgb(c2)
    if rgb1 is None or rgb2 is None:
        return None
    l1 = _rel_luminance(rgb1)
    l2 = _rel_luminance(rgb2)
    lighter, darker = max(l1, l2), min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)


def validate_deck_spec(
    spec: Dict[str, Any],
    contract: Dict[str, Any],
    source_label: str = "deck.json",
    asset_dir: Optional[Path] = None,
) -> Tuple[List[str], List[str]]:
    """
    Validate a BLUEPRINT_V4 / BLUEPRINT_V5 deck JSON object against the contract.
    Returns (errors, warnings).
    """
    errors: List[str] = []
    warnings: List[str] = []

    if not isinstance(spec, dict):
        return ([f"{source_label}: root JSON must be an object"], warnings)

    archetype = str(spec.get("archetype") or "").strip().upper()
    if archetype == "SKIN_1TO1":
        errors.append(
            f"{source_label}: SKIN_1TO1 is permanently retired. Use BLUEPRINT_V4 or BLUEPRINT_V5."
        )
        return (errors, warnings)

    if archetype not in ("BLUEPRINT_V4", "BLUEPRINT_V5"):
        errors.append(
            f"{source_label}: unsupported archetype '{archetype}' (expected BLUEPRINT_V4 or BLUEPRINT_V5)"
        )

    slug = spec.get("slug", "")
    if not isinstance(slug, str) or not SLUG_RE.match(slug):
        errors.append(f"{source_label}: invalid or missing slug '{slug}'")

    name = spec.get("name", "")
    if not isinstance(name, str) or not name.strip():
        errors.append(f"{source_label}: missing non-empty deck 'name'")

    # Palette + WCAG contrast advisories
    palette = spec.get("palette")
    if not isinstance(palette, dict):
        errors.append(f"{source_label}: missing 'palette' object")
    else:
        for req_key in ("shellBg", "panelBg", "screenBg", "accent", "accent2", "textPrimary"):
            val = palette.get(req_key, "")
            if not isinstance(val, str) or not HEX_COLOR_RE.match(val):
                errors.append(f"{source_label}: palette.{req_key} must be #RRGGBB or #AARRGGBB")
        shell_ratio = contrast_ratio(palette.get("shellBg", ""), palette.get("textPrimary", ""))
        min_shell = float(contract.get("wcagMinShellContrast", 4.5))
        if shell_ratio is not None and shell_ratio < min_shell:
            warnings.append(
                f"{source_label}: WCAG advisory — shellBg vs textPrimary contrast is {shell_ratio:.2f}:1 (< {min_shell}:1)"
            )
        screen_ratio = contrast_ratio(palette.get("screenBg", ""), palette.get("accent", ""))
        min_screen = float(contract.get("wcagMinScreenContrast", 3.0))
        if screen_ratio is not None and screen_ratio < min_screen:
            warnings.append(
                f"{source_label}: WCAG advisory — screenBg vs accent contrast is {screen_ratio:.2f}:1 (< {min_screen}:1)"
            )

    bp = spec.get("blueprintV4")
    if not isinstance(bp, dict):
        errors.append(f"{source_label}: missing 'blueprintV4' specification block")
        return (errors, warnings)

    # Lighting rig validation
    lighting = bp.get("lighting")
    if isinstance(lighting, dict):
        mat = str(lighting.get("material", "OBSIDIAN_STEEL")).upper()
        if mat not in set(contract["materials"]):
            errors.append(f"{source_label}: unknown lighting.material '{mat}'")
        bezel = str(lighting.get("bezelProfile", "CHAMFERED_BULKHEAD")).upper()
        if bezel not in set(contract["bezelProfiles"]):
            errors.append(f"{source_label}: unknown lighting.bezelProfile '{bezel}'")

    # Motion rig validation (BLUEPRINT_V5)
    emitter_ids: Set[str] = set()
    shader_ids: Set[str] = set()
    actor_ids: Set[str] = set()
    motion_rig = bp.get("motionRig")
    if motion_rig is not None:
        if not isinstance(motion_rig, dict):
            errors.append(f"{source_label}: blueprintV4.motionRig must be an object")
        else:
            emitters = motion_rig.get("emitters", [])
            if not isinstance(emitters, list):
                errors.append(f"{source_label}: motionRig.emitters must be an array")
            else:
                if len(emitters) > int(contract["maxParticleEmitters"]):
                    errors.append(
                        f"{source_label}: emitter count {len(emitters)} exceeds budget ({contract['maxParticleEmitters']})"
                    )
                total_particles = 0
                for em in emitters:
                    if not isinstance(em, dict):
                        errors.append(f"{source_label}: emitter entry must be an object")
                        continue
                    eid = str(em.get("id", "")).strip()
                    if not eid:
                        errors.append(f"{source_label}: emitter missing 'id'")
                    elif eid in emitter_ids:
                        errors.append(f"{source_label}: duplicate emitter id '{eid}'")
                    else:
                        emitter_ids.add(eid)
                    preset = str(em.get("preset", "")).upper()
                    if preset not in set(contract["particlePresets"]):
                        errors.append(f"{source_label}: emitter '{eid}' unknown preset '{preset}'")
                    mp = int(em.get("maxParticles", 24))
                    if mp < 1 or mp > 64:
                        errors.append(f"{source_label}: emitter '{eid}' maxParticles {mp} out of 1..64")
                    total_particles += max(0, mp)
                if total_particles > int(contract["maxTotalParticles"]):
                    errors.append(
                        f"{source_label}: total particles {total_particles} exceeds budget ({contract['maxTotalParticles']})"
                    )

            shaders = motion_rig.get("shaders", [])
            if not isinstance(shaders, list):
                errors.append(f"{source_label}: motionRig.shaders must be an array")
            else:
                if len(shaders) > int(contract["maxShaderStages"]):
                    errors.append(
                        f"{source_label}: shader stage count {len(shaders)} exceeds budget ({contract['maxShaderStages']})"
                    )
                for sh in shaders:
                    if not isinstance(sh, dict):
                        errors.append(f"{source_label}: shader entry must be an object")
                        continue
                    sid = str(sh.get("id", "")).strip()
                    if not sid:
                        errors.append(f"{source_label}: shader missing 'id'")
                    elif sid in shader_ids:
                        errors.append(f"{source_label}: duplicate shader id '{sid}'")
                    else:
                        shader_ids.add(sid)
                    preset = str(sh.get("preset", "")).upper()
                    if preset not in set(contract["shaderPresets"]):
                        errors.append(f"{source_label}: shader '{sid}' unknown preset '{preset}'")
                    sig = str(sh.get("reactivitySignal", "BASS")).upper()
                    if sig not in set(contract["signalSources"]):
                        errors.append(f"{source_label}: shader '{sid}' unknown signal '{sig}'")

            actors = motion_rig.get("actors", [])
            if not isinstance(actors, list):
                errors.append(f"{source_label}: motionRig.actors must be an array")
            else:
                if len(actors) > int(contract["maxActorRigs"]):
                    errors.append(
                        f"{source_label}: actor rig count {len(actors)} exceeds budget ({contract['maxActorRigs']})"
                    )
                for ac in actors:
                    if not isinstance(ac, dict):
                        errors.append(f"{source_label}: actor entry must be an object")
                        continue
                    aid = str(ac.get("id", "")).strip()
                    if not aid:
                        errors.append(f"{source_label}: actor missing 'id'")
                    elif aid in actor_ids:
                        errors.append(f"{source_label}: duplicate actor id '{aid}'")
                    else:
                        actor_ids.add(aid)
                    mode = str(ac.get("playMode", "STATE_DRIVEN")).upper()
                    if mode not in set(contract["actorPlayModes"]):
                        errors.append(f"{source_label}: actor '{aid}' unknown playMode '{mode}'")
                    state = str(ac.get("defaultState", "IDLE")).upper()
                    if state not in set(contract["actorStateTags"]):
                        errors.append(f"{source_label}: actor '{aid}' unknown defaultState '{state}'")
                    if not str(ac.get("assetKey", "")).strip():
                        errors.append(f"{source_label}: actor '{aid}' missing assetKey")
                    scols = int(ac.get("spriteColumns", 1))
                    srows = int(ac.get("spriteRows", 1))
                    fcount = int(ac.get("frameCount", 1))
                    if scols < 1 or scols > 32 or srows < 1 or srows > 32:
                        errors.append(f"{source_label}: actor '{aid}' sprite grid {scols}x{srows} out of 1..32")
                    if fcount < 1 or fcount > scols * srows:
                        errors.append(f"{source_label}: actor '{aid}' frameCount {fcount} exceeds grid {scols * srows}")

    # Tree traversal & contract checks
    containers = set(contract["containerTypes"])
    leaves = set(contract["leafTypes"])
    valid_actions = set(contract["validActions"])
    valid_vis = set(contract["visualizerVariants"])
    valid_telemetry = set(contract["telemetryKeys"])
    valid_signals = set(contract["signalSources"])
    valid_curves = set(contract["motionCurves"])
    valid_props = set(contract["kineticProperties"])
    max_depth = int(contract["maxTreeDepth"])
    max_controls = int(contract["maxControlsPerTransportDeck"])
    max_kinetic = int(contract["maxKineticBindings"])

    drawers = bp.get("drawers") or {}
    if not isinstance(drawers, dict):
        errors.append(f"{source_label}: blueprintV4.drawers must be an object")
        drawers = {}
    drawer_keys = {str(k).upper() for k in drawers.keys()}

    seen_node_ids: Set[str] = set()
    seen_control_ids: Set[str] = set()
    discovered_actions: Set[str] = set()
    referenced_drawers: Set[str] = set()
    kinetic_count = 0

    def walk(node: Any, depth: int, ctx: str) -> None:
        nonlocal kinetic_count
        if not isinstance(node, dict):
            errors.append(f"{source_label}: {ctx} must be an object")
            return
        if depth > max_depth:
            errors.append(f"{source_label}: {ctx} exceeds max tree depth {max_depth}")
            return

        ntype = str(node.get("type", "")).upper()
        nid = str(node.get("id", "")).strip()
        if not nid:
            errors.append(f"{source_label}: {ctx} missing node 'id'")
        elif nid in seen_node_ids:
            errors.append(f"{source_label}: duplicate node id '{nid}'")
        else:
            seen_node_ids.add(nid)

        if ntype not in containers and ntype not in leaves:
            errors.append(f"{source_label}: node '{nid}' has unknown type '{ntype}'")

        if ntype == "VISUALIZER_WELL":
            variant = str(node.get("variant", "DEFAULT")).upper()
            if variant and variant not in valid_vis:
                errors.append(f"{source_label}: VISUALIZER_WELL '{nid}' unknown variant '{variant}'")

        if ntype == "ANCHORED_STAGE":
            ar = node.get("aspectRatio")
            if ar is not None:
                try:
                    ar_val = float(ar)
                    if ar_val < 0.35 or ar_val > 2.5:
                        errors.append(f"{source_label}: ANCHORED_STAGE '{nid}' aspectRatio {ar_val} out of 0.35..2.5")
                except (TypeError, ValueError):
                    errors.append(f"{source_label}: ANCHORED_STAGE '{nid}' invalid aspectRatio '{ar}'")

        arect = node.get("anchorRect")
        if arect is not None:
            if not isinstance(arect, dict):
                errors.append(f"{source_label}: node '{nid}' anchorRect must be an object")
            else:
                try:
                    rx = float(arect["x"])
                    ry = float(arect["y"])
                    rw = float(arect["w"])
                    rh = float(arect["h"])
                    if rx < 0 or ry < 0 or rw <= 0 or rh <= 0 or (rx + rw) > 1.001 or (ry + rh) > 1.001:
                        errors.append(
                            f"{source_label}: node '{nid}' anchorRect ({rx}, {ry}, {rw}, {rh}) out of 0..1 bounds"
                        )
                except (KeyError, TypeError, ValueError):
                    errors.append(f"{source_label}: node '{nid}' anchorRect must define numeric x, y, w, h")

        if ntype == "PARTICLE_EMITTER":
            eid = str(node.get("emitterId", "")).strip()
            if eid and eid not in emitter_ids:
                errors.append(f"{source_label}: PARTICLE_EMITTER '{nid}' references unknown emitterId '{eid}'")

        if ntype == "SHADER_STAGE":
            sid = str(node.get("shaderId", "")).strip()
            if sid and sid not in shader_ids:
                errors.append(f"{source_label}: SHADER_STAGE '{nid}' references unknown shaderId '{sid}'")

        if ntype == "ACTOR_RIG":
            aid = str(node.get("actorId", "")).strip()
            if aid and aid not in actor_ids:
                errors.append(f"{source_label}: ACTOR_RIG '{nid}' references unknown actorId '{aid}'")

        for tk in node.get("telemetryKeys", []) or []:
            tku = str(tk).upper()
            if tku not in valid_telemetry:
                errors.append(f"{source_label}: node '{nid}' unknown telemetryKey '{tku}'")

        controls = node.get("controls", []) or []
        if ntype == "TRANSPORT_DECK" and len(controls) > max_controls:
            errors.append(
                f"{source_label}: TRANSPORT_DECK '{nid}' has {len(controls)} controls (max {max_controls})"
            )
        for ctrl in controls:
            if not isinstance(ctrl, dict):
                errors.append(f"{source_label}: control in '{nid}' must be an object")
                continue
            cid = str(ctrl.get("id", "")).strip()
            if not cid:
                errors.append(f"{source_label}: control in '{nid}' missing 'id'")
            elif cid in seen_control_ids:
                errors.append(f"{source_label}: duplicate control id '{cid}'")
            else:
                seen_control_ids.add(cid)

            raw_act = str(ctrl.get("action", "")).strip().upper()
            if raw_act.startswith("OPEN_DRAWER:") or raw_act.startswith("TOGGLE_DRAWER:"):
                target_drawer = raw_act.split(":", 1)[1].strip()
                if target_drawer not in drawer_keys:
                    errors.append(
                        f"{source_label}: control '{cid}' targets missing drawer '{target_drawer}'"
                    )
                else:
                    referenced_drawers.add(target_drawer)
            elif raw_act not in valid_actions:
                errors.append(f"{source_label}: control '{cid}' has dead/unknown action '{raw_act}'")
            else:
                discovered_actions.add(raw_act)

        for kb in node.get("motion", []) or []:
            kinetic_count += 1
            if not isinstance(kb, dict):
                errors.append(f"{source_label}: kinetic binding in '{nid}' must be an object")
                continue
            prop = str(kb.get("property", "")).upper()
            sig = str(kb.get("signal", "")).upper()
            curve = str(kb.get("curve", "SPRING_TIGHT")).upper()
            if prop not in valid_props:
                errors.append(f"{source_label}: node '{nid}' unknown kinetic property '{prop}'")
            if sig not in valid_signals:
                errors.append(f"{source_label}: node '{nid}' unknown kinetic signal '{sig}'")
            if curve not in valid_curves:
                errors.append(f"{source_label}: node '{nid}' unknown kinetic curve '{curve}'")

        children = node.get("children", []) or []
        if ntype in containers and not children:
            warnings.append(f"{source_label}: container '{nid}' ({ntype}) has no children")
        for idx, child in enumerate(children):
            walk(child, depth + 1, f"{nid}.children[{idx}]")

    root_node = bp.get("root")
    if root_node is None:
        errors.append(f"{source_label}: blueprintV4.root is required")
    else:
        walk(root_node, 1, "root")

    for dkey, dnode in drawers.items():
        walk(dnode, 1, f"drawers.{dkey}")

    if kinetic_count > max_kinetic:
        errors.append(
            f"{source_label}: kinetic binding count {kinetic_count} exceeds budget ({max_kinetic})"
        )

    for req_act in contract["requiredTransportActions"]:
        if req_act not in discovered_actions:
            errors.append(f"{source_label}: missing required transport action '{req_act}'")

    orphan_drawers = drawer_keys - referenced_drawers
    for od in sorted(orphan_drawers):
        errors.append(f"{source_label}: orphan drawer '{od}' is never referenced by any control")

    # Optional asset budget check
    if asset_dir is not None and asset_dir.exists():
        total_bytes = sum(p.stat().st_size for p in asset_dir.rglob("*") if p.is_file())
        max_bytes = int(contract["maxPackSizeBytes"])
        if total_bytes > max_bytes:
            errors.append(
                f"{source_label}: pack assets {total_bytes} bytes exceed max budget ({max_bytes} bytes)"
            )

    sp_err, sp_warn = analyze_spatial_layout(spec, contract, source_label)
    errors.extend(sp_err)
    warnings.extend(sp_warn)
    bt_err, bt_warn = analyze_buttons_and_actions(spec, contract, source_label)
    errors.extend(bt_err)
    warnings.extend(bt_warn)

    return (errors, warnings)



INTERACTIVE_NODE_TYPES = {
    "ROTARY_KNOB",
    "TRANSPORT_DECK",
    "NOW_PLAYING_CONSOLE",
    "ENGINEERING_BEZEL",
    "AUDIO_COIL_MATRIX",
    "QUEUE_DRAWER",
}
BRANDING_JARGON_SUBSTRINGS = (
    "ULTRA-AMP V5 ANIMATED DECK",
    "BLUEPRINT_V5",
    "BLUEPRINT_V4",
)


def _contains_interactive(node: Any) -> bool:
    if not isinstance(node, dict):
        return False
    ntype = str(node.get("type", "")).upper()
    if ntype in INTERACTIVE_NODE_TYPES:
        return True
    if node.get("controls"):
        return True
    return any(_contains_interactive(c) for c in (node.get("children") or []))


def analyze_spatial_layout(
    spec: Dict[str, Any],
    contract: Dict[str, Any],
    source_label: str = "deck.json",
) -> Tuple[List[str], List[str]]:
    """
    Step A QA Gate: Simulates compact (360x740dp) and standard (390x844dp) phone
    viewports to catch Z-order occlusion, crowding, overflow, dead whitespace,
    and unwanted internal engine branding on the faceplate.
    """
    errors: List[str] = []
    warnings: List[str] = []
    bp = spec.get("blueprintV4")
    if not isinstance(bp, dict) or not isinstance(bp.get("root"), dict):
        return (errors, warnings)

    min_spacing = int(contract.get("minInteractiveSpacingDp", 6))

    def inspect(node: Any) -> None:
        if not isinstance(node, dict):
            return
        ntype = str(node.get("type", "")).upper()
        nid = str(node.get("id", "")).strip() or ntype

        # Reject internal engine jargon on visible deck faceplate
        for field in ("title", "subtitle"):
            val = str(node.get(field, "") or "").upper()
            for jargon in BRANDING_JARGON_SUBSTRINGS:
                if jargon in val:
                    errors.append(
                        f"{source_label}: node '{nid}' {field} contains internal engine label '{jargon}'"
                    )

        children = node.get("children") or []
        if ntype in ("COLUMN", "ROW") and len(children) >= 2:
            if "spacingDp" in node and int(node.get("spacingDp", min_spacing)) < min_spacing:
                errors.append(
                    f"{source_label}: {ntype} '{nid}' spacingDp ({node.get('spacingDp')}) < {min_spacing}dp"
                )
        if ntype == "ROW" and len(children) > 4:
            errors.append(
                f"{source_label}: ROW '{nid}' has {len(children)} horizontal children (crowded on 360dp phone)"
            )

        # Z-order anti-occlusion check inside OVERLAY containers
        if ntype == "OVERLAY" and len(children) >= 2:
            seen_interactive = False
            for child in children:
                if not isinstance(child, dict):
                    continue
                ctype = str(child.get("type", "")).upper()
                cid = str(child.get("id", "")).strip() or ctype
                if seen_interactive and ctype in ("ACTOR_RIG", "PARTICLE_EMITTER", "SHADER_STAGE"):
                    errors.append(
                        f"{source_label}: OVERLAY '{nid}' places {ctype} '{cid}' on top of interactive controls (occludes touch/drag)"
                    )
                if _contains_interactive(child):
                    seen_interactive = True

        # Dead-space / oversized gauge stage check
        if ntype in ("OVERLAY", "SPLIT_STAGE", "ROW") and float(node.get("weight", 0.0) or 0.0) > 1.25:
            has_knob = any(
                isinstance(c, dict) and str(c.get("type", "")).upper() == "ROTARY_KNOB"
                for c in children
            )
            if has_knob:
                errors.append(
                    f"{source_label}: stage '{nid}' weight {node.get('weight')} > 1.25 with fixed-size ROTARY_KNOB leaves excessive empty space"
                )

        for child in children:
            inspect(child)

    inspect(bp["root"])
    return (errors, warnings)


def analyze_buttons_and_actions(
    spec: Dict[str, Any],
    contract: Dict[str, Any],
    source_label: str = "deck.json",
) -> Tuple[List[str], List[str]]:
    """
    Step B QA Gate: Checks touch-target dimensions on 360dp compact screens
    (width >= 52dp, height >= 48dp/44dp, max 5 controls per row) and verifies
    functional reachability of advanced deck controls (Pro EQ, Visualizer, Queue, Prefs).
    """
    errors: List[str] = []
    warnings: List[str] = []
    bp = spec.get("blueprintV4")
    if not isinstance(bp, dict) or not isinstance(bp.get("root"), dict):
        return (errors, warnings)

    min_btn_w = float(contract.get("minButtonWidthDp", 52))
    compact_avail_w = 360.0 - 24.0  # 360dp phone minus 12dp horizontal margins
    found_actions: Set[str] = set()

    def inspect_btns(node: Any) -> None:
        if not isinstance(node, dict):
            return
        ntype = str(node.get("type", "")).upper()
        nid = str(node.get("id", "")).strip() or ntype
        if ntype == "TRANSPORT_DECK":
            ctrls = node.get("controls") or []
            n = len(ctrls)
            if n > 0:
                gap = 6.0
                btn_w = (compact_avail_w - gap * (n - 1)) / n
                if btn_w < min_btn_w:
                    errors.append(
                        f"{source_label}: TRANSPORT_DECK '{nid}' buttons average {btn_w:.1f}dp wide on 360dp screen (< {min_btn_w:.0f}dp min)"
                    )
            row_actions: Set[str] = set()
            for ctrl in ctrls:
                if not isinstance(ctrl, dict):
                    continue
                lbl = str(ctrl.get("label", "") or "").strip()
                act = str(ctrl.get("action", "") or "").strip().upper()
                if not lbl:
                    errors.append(f"{source_label}: button '{ctrl.get('id')}' in '{nid}' has empty label")
                if act in row_actions:
                    warnings.append(f"{source_label}: duplicate action '{act}' in TRANSPORT_DECK '{nid}'")
                row_actions.add(act)
                found_actions.add(act)
        if ntype == "ANCHORED_STAGE":
            ar_val = float(node.get("aspectRatio") or 0.72)
            stage_w = compact_avail_w
            stage_h = stage_w / max(0.35, ar_val)
            for child in (node.get("children") or []):
                if not isinstance(child, dict):
                    continue
                ctype = str(child.get("type", "")).upper()
                cid = str(child.get("id", "")).strip() or ctype
                crect = child.get("anchorRect")
                if ctype in ("ROTARY_KNOB", "TRANSPORT_DECK") and isinstance(crect, dict):
                    try:
                        cw = float(crect.get("w", 0)) * stage_w
                        ch = float(crect.get("h", 0)) * stage_h
                        if cw < 44.0 or ch < 44.0:
                            errors.append(
                                f"{source_label}: anchored interactive node '{cid}' is {cw:.1f}x{ch:.1f}dp on 360dp screen (< 44dp min)"
                            )
                    except (TypeError, ValueError):
                        pass
        for child in (node.get("children") or []):
            inspect_btns(child)

    inspect_btns(bp["root"])

    if str(spec.get("archetype", "")).upper() == "BLUEPRINT_V5":
        for req in ("OPEN_PRO_EQ", "OPEN_FULLSCREEN_VIS", "OPEN_PREFS"):
            if req not in found_actions:
                errors.append(
                    f"{source_label}: BLUEPRINT_V5 deck missing main feature button action '{req}'"
                )
        has_queue_btn = any(
            a.startswith("TOGGLE_DRAWER:QUEUE") or a.startswith("OPEN_DRAWER:QUEUE")
            for a in found_actions
        )
        if not has_queue_btn:
            errors.append(
                f"{source_label}: BLUEPRINT_V5 deck missing Queue drawer button (TOGGLE_DRAWER:QUEUE_DRAWER)"
            )

    return (errors, warnings)


def build_scaffold_deck(
    slug: str,
    name: str,
    archetype_preset: str,
    layout_style: str = "SPLIT_GAUGE_STAGE",
) -> Dict[str, Any]:
    presets = {
        "SCIFI_CONSOLE": {
            "palette": {
                "shellBg": "#0A101A",
                "panelBg": "#121C2D",
                "screenBg": "#050A12",
                "accent": "#38BDF8",
                "accent2": "#F59E0B",
                "textPrimary": "#E2E8F0",
                "textMuted": "#94A3B8",
            },
            "material": "OBSIDIAN_STEEL",
            "bezelProfile": "CHAMFERED_BULKHEAD",
            "visVariant": "WARP_PLASMA",
            "shaderPreset": "WARP_PLASMA_GL",
            "particlePreset": "PLASMA_ARCS",
            "tagline": "RESONANCE CONSOLE",
        },
        "KAWAII_DIORAMA": {
            "palette": {
                "shellBg": "#183328",
                "panelBg": "#214738",
                "screenBg": "#0E221A",
                "accent": "#6EE7B7",
                "accent2": "#F472B6",
                "textPrimary": "#F0FDF4",
                "textMuted": "#A7F3D0",
            },
            "material": "PORCELAIN_GLOSS",
            "bezelProfile": "ROUNDED_PORCELAIN",
            "visVariant": "RADIAL_RING",
            "shaderPreset": "POND_RIPPLE_GL",
            "particlePreset": "FIREFLIES",
            "tagline": "STUDIO DIORAMA",
        },
        "ANALOG_HIFI": {
            "palette": {
                "shellBg": "#1F1712",
                "panelBg": "#2D2119",
                "screenBg": "#140F0B",
                "accent": "#F59E0B",
                "accent2": "#FB923C",
                "textPrimary": "#FEF3C7",
                "textMuted": "#D6B88D",
            },
            "material": "WALNUT_BRASS",
            "bezelProfile": "TWIN_RACK",
            "visVariant": "OSCILLOSCOPE",
            "shaderPreset": "CRT_PHOSPHOR_GL",
            "particlePreset": "SPARKS",
            "tagline": "REFERENCE HI-FI",
        },
        "CYBER_SYNTH": {
            "palette": {
                "shellBg": "#110B1E",
                "panelBg": "#1C1233",
                "screenBg": "#090512",
                "accent": "#E879F9",
                "accent2": "#22D3EE",
                "textPrimary": "#F5F3FF",
                "textMuted": "#C4B5FD",
            },
            "material": "CYBER_ACRYLIC",
            "bezelProfile": "LCARS_ELBOW",
            "visVariant": "SPECTRUM_BARS",
            "shaderPreset": "NEON_GRID_GL",
            "particlePreset": "NOTES",
            "tagline": "SYNTHWAVE DECK",
        },
    }
    cfg = presets[archetype_preset]

    # Visualizer well with non-occluding shader + particles + bounded actor strictly scoped to the display
    vis_display = {
        "type": "OVERLAY",
        "id": f"{slug}_vis_overlay",
        "weight": 1.6 if layout_style == "SPLIT_GAUGE_STAGE" else 1.0,
        "children": [
            {
                "type": "SHADER_STAGE",
                "id": f"{slug}_shader",
                "shaderId": "stage_shader_bg",
            },
            {
                "type": "VISUALIZER_WELL",
                "id": f"{slug}_vis_well",
                "variant": cfg["visVariant"],
                "beatReactive": True,
                "motion": [
                    {
                        "property": "SCALE",
                        "signal": "SUB_BASS",
                        "curve": "SPRING_BOUNCY",
                        "minValue": 1.0,
                        "maxValue": 1.04,
                    },
                    {
                        "property": "GLOW_ALPHA",
                        "signal": "RMS",
                        "curve": "EASE_OUT",
                        "minValue": 0.45,
                        "maxValue": 1.0,
                    },
                ],
            },
            {
                "type": "PARTICLE_EMITTER",
                "id": f"{slug}_emitter_overlay",
                "emitterId": "beat_particles",
            },
            {
                "type": "ACTOR_RIG",
                "id": f"{slug}_actor_overlay",
                "actorId": "mascot_actor",
                "motion": [
                    {
                        "property": "TRANSLATE_Y_DP",
                        "signal": "BEAT_IMPULSE",
                        "curve": "SPRING_BOUNCY",
                        "minValue": 0.0,
                        "maxValue": -8.0,
                    }
                ],
            },
        ],
    }

    if layout_style == "HERO_VIS_TOP":
        stage_node: Dict[str, Any] = {
            "type": "COLUMN",
            "id": f"{slug}_hero_stage",
            "weight": 1.0,
            "spacingDp": 8,
            "children": [
                vis_display,
                {
                    "type": "ROW",
                    "id": f"{slug}_gauge_strip",
                    "spacingDp": 8,
                    "children": [
                        {
                            "type": "ROTARY_KNOB",
                            "id": f"{slug}_vol_knob",
                            "title": "VOLUME",
                            "weight": 0.9,
                        },
                        {
                            "type": "ANALOG_VU",
                            "id": f"{slug}_vu",
                            "variant": "STACKED",
                            "weight": 1.4,
                        },
                    ],
                },
            ],
        }
    elif layout_style == "COMPACT_CONSOLE":
        stage_node = {
            "type": "ROW",
            "id": f"{slug}_hero_stage",
            "weight": 0.95,
            "spacingDp": 8,
            "children": [
                vis_display,
                {
                    "type": "ROTARY_KNOB",
                    "id": f"{slug}_vol_knob",
                    "title": "VOLUME",
                    "weight": 0.65,
                },
            ],
        }
    elif layout_style.upper() == "ANCHORED_HD":
        # ANCHORED_HD: aspect-locked 1:1 concept-art chassis with normalized anchorRect overlays
        stage_node = {
            "type": "ANCHORED_STAGE",
            "id": f"{slug}_anchored_stage",
            "weight": 1.0,
            "aspectRatio": 1.28,
            "baseAssetKey": "chassis_hd",
            "children": [
                {
                    "type": "SHADER_STAGE",
                    "id": f"{slug}_shader_bg",
                    "shaderId": "stage_shader_bg",
                },
                {
                    "type": "VISUALIZER_WELL",
                    "id": f"{slug}_vis",
                    "variant": cfg["visVariant"],
                    "beatReactive": True,
                    "anchorRect": {"x": 0.24, "y": 0.08, "w": 0.52, "h": 0.54},
                },
                {
                    "type": "ROTARY_KNOB",
                    "id": f"{slug}_vol_knob",
                    "title": "GAIN",
                    "baseAssetKey": "knob_base",
                    "capAssetKey": "knob_cap",
                    "anchorRect": {"x": 0.03, "y": 0.16, "w": 0.18, "h": 0.42},
                },
                {
                    "type": "ANALOG_VU",
                    "id": f"{slug}_vu",
                    "variant": "STACKED",
                    "baseAssetKey": "vu_faceplate",
                    "anchorRect": {"x": 0.79, "y": 0.12, "w": 0.18, "h": 0.48},
                },
                {
                    "type": "PARTICLE_EMITTER",
                    "id": f"{slug}_particles",
                    "emitterId": "beat_particles",
                },
                {
                    "type": "ACTOR_RIG",
                    "id": f"{slug}_actor",
                    "actorId": "mascot_actor",
                    "anchorRect": {"x": 0.74, "y": 0.64, "w": 0.22, "h": 0.30},
                },
            ],
        }
    else:
        # SPLIT_GAUGE_STAGE: unobstructed Gain/Volume knob on left, animated visualizer center, VU meter right
        stage_node = {
            "type": "ROW",
            "id": f"{slug}_hero_stage",
            "weight": 1.0,
            "spacingDp": 8,
            "children": [
                {
                    "type": "ROTARY_KNOB",
                    "id": f"{slug}_vol_knob",
                    "title": "VOLUME",
                    "weight": 0.7,
                },
                vis_display,
                {
                    "type": "ANALOG_VU",
                    "id": f"{slug}_vu",
                    "variant": "STACKED",
                    "weight": 0.7,
                },
            ],
        }

    return {
        "slug": slug,
        "name": name,
        "shortLabel": name[:10].upper(),
        "category": archetype_preset.replace("_", " "),
        "description": f"{name} — {cfg['tagline']}.",
        "archetype": "BLUEPRINT_V5",
        "schemaVersion": "5.0",
        "palette": cfg["palette"],
        "blueprintV4": {
            "schemaVersion": "5.0",
            "lighting": {
                "material": cfg["material"],
                "bezelProfile": cfg["bezelProfile"],
                "keyLightDeg": 315.0,
                "specularStrength": 0.78,
                "recessDepth": 0.82,
                "ambientBloom": 0.80,
                "audioReactiveGlow": True,
            },
            "motionRig": {
                "smoothingAttack": 0.45,
                "smoothingDecay": 0.14,
                "beatThreshold": 0.58,
                "reduceMotionFallback": True,
                "shaders": [
                    {
                        "id": "stage_shader_bg",
                        "preset": cfg["shaderPreset"],
                        "reactivitySignal": "BASS",
                        "speed": 1.0,
                        "turbulence": 0.65,
                        "opacity": 0.85,
                    }
                ],
                "emitters": [
                    {
                        "id": "beat_particles",
                        "preset": cfg["particlePreset"],
                        "maxParticles": 28,
                        "spawnRate": 6.0,
                        "gravity": -0.25,
                        "burstSignal": "BEAT_IMPULSE",
                        "burstCount": 8,
                        "colorHex": cfg["palette"]["accent"],
                    }
                ],
                "actors": [
                    {
                        "id": "mascot_actor",
                        "assetKey": "mascot_idle",
                        "playMode": "STATE_DRIVEN",
                        "bassBounce": True,
                        "idleBreath": True,
                        "beatTilt": True,
                        "tapJump": True,
                        "sparkleHalo": True,
                        "defaultState": "IDLE",
                    }
                ],
            },
            "root": {
                "type": "COLUMN",
                "id": f"{slug}_root",
                "spacingDp": 8,
                "paddingDp": 10,
                "children": [
                    {
                        "type": "BULKHEAD_HEADER",
                        "id": f"{slug}_header",
                        "title": name.upper(),
                        "subtitle": cfg["tagline"],
                        "telemetryKeys": ["BITRATE", "RESONANCE"],
                    },
                    stage_node,
                    {
                        "type": "NOW_PLAYING_CONSOLE",
                        "id": f"{slug}_now_playing",
                    },
                    {
                        "type": "TRANSPORT_DECK",
                        "id": f"{slug}_transport_primary",
                        "variant": "PRIMARY_PILLS",
                        "controls": [
                            {"id": "ctrl_shuf", "label": "SHUF", "action": "SHUFFLE"},
                            {"id": "ctrl_prev", "label": "PREV", "action": "PREV"},
                            {
                                "id": "ctrl_play",
                                "label": "PLAY",
                                "action": "PLAY_PAUSE",
                                "style": "HERO",
                            },
                            {"id": "ctrl_next", "label": "NEXT", "action": "NEXT"},
                            {"id": "ctrl_rep", "label": "REP", "action": "REPEAT"},
                        ],
                    },
                    {
                        "type": "TRANSPORT_DECK",
                        "id": f"{slug}_feature_bar",
                        "controls": [
                            {"id": "ctrl_eq", "label": "PRO EQ", "action": "OPEN_PRO_EQ"},
                            {"id": "ctrl_vis", "label": "VIS", "action": "OPEN_FULLSCREEN_VIS"},
                            {
                                "id": "ctrl_queue",
                                "label": "QUEUE",
                                "action": "TOGGLE_DRAWER:QUEUE_DRAWER",
                            },
                            {"id": "ctrl_prefs", "label": "PREFS", "action": "OPEN_PREFS"},
                        ],
                    },
                ],
            },
            "drawers": {
                "QUEUE_DRAWER": {
                    "type": "QUEUE_DRAWER",
                    "id": f"{slug}_queue_drawer",
                    "title": "PLAYLIST QUEUE",
                },
            },
        },
    }


def _collect_preview_assets(asset_dir: Optional[Path]) -> Dict[str, str]:
    assets: Dict[str, str] = {}
    if not asset_dir or not asset_dir.is_dir():
        return assets
    for f in sorted(asset_dir.iterdir()):
        if not f.is_file():
            continue
        ext = f.suffix.lower()
        if ext not in (".webp", ".png"):
            continue
        mime = "image/webp" if ext == ".webp" else "image/png"
        b64 = base64.b64encode(f.read_bytes()).decode("ascii")
        assets[f.stem.lower()] = f"data:{mime};base64,{b64}"
    return assets


def render_preview_html(spec: Dict[str, Any], asset_dir: Optional[Path] = None) -> str:
    """Generate a 4-panel interactive HTML5/Canvas workbench (Main Deck + Hitbox Wireframe, Pro EQ, Queue, Prefs)."""
    deck_json = json.dumps(spec).replace("</", "<\/")
    assets_json = json.dumps(_collect_preview_assets(asset_dir)).replace("</", "<\/")
    title = html.escape(str(spec.get("name", spec.get("slug", "Ultra-Amp Deck"))))
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1" />
<title>{title} — Ultra-Amp Deck Studio 4-Panel Workbench</title>
<style>
  :root {{ color-scheme: dark; }}
  body {{ margin: 0; font-family: system-ui, -apple-system, sans-serif; background: #070b12; color: #e2e8f0; padding: 20px; }}
  .toolbar {{ display: flex; flex-wrap: wrap; gap: 10px; align-items: center; justify-content: center; margin-bottom: 18px; }}
  .grid {{ display: flex; flex-wrap: wrap; gap: 18px; justify-content: center; align-items: flex-start; }}
  .phone {{ width: 360px; min-height: 700px; border-radius: 28px; padding: 12px; box-shadow: 0 24px 60px rgba(0,0,0,0.65); border: 2px solid rgba(255,255,255,0.12); display: flex; flex-direction: column; gap: 8px; transition: width 160ms ease; }}
  .phone.std {{ width: 390px; }}
  .panel {{ width: 310px; border-radius: 18px; padding: 14px; border: 1px solid rgba(255,255,255,0.14); display: flex; flex-direction: column; gap: 10px; }}
  .panel h3 {{ margin: 0; font-size: 13px; letter-spacing: 0.06em; text-transform: uppercase; }}
  .row {{ display: flex; justify-content: space-between; align-items: center; gap: 8px; font-size: 12px; }}
  .row input[type=range] {{ flex: 1; }}
  .btn {{ background: #2563eb; color: #fff; border: 0; border-radius: 8px; padding: 7px 12px; font-weight: 600; font-size: 12px; cursor: pointer; }}
  .btn.secondary {{ background: #334155; }}
  canvas#stage {{ width: 100%; height: 220px; border-radius: 16px; display: block; }}
  .header-bar {{ display: flex; justify-content: space-between; align-items: center; padding: 8px 12px; border-radius: 12px; font-weight: 700; letter-spacing: 0.05em; font-size: 13px; }}
  .now-playing {{ padding: 12px; border-radius: 14px; display: flex; flex-direction: column; gap: 6px; }}
  .transport {{ display: grid; gap: 6px; }}
  .tbtn {{ min-height: 48px; border-radius: 14px; border: 1.4px solid rgba(255,255,255,0.18); font-weight: 700; font-size: 11px; text-align: center; cursor: pointer; position: relative; }}
  .tbtn.sec {{ min-height: 44px; }}
  .hitboxes .tbtn::after {{ content: attr(data-size); position: absolute; bottom: 2px; right: 4px; font-size: 9px; opacity: 0.85; color: #fde047; }}
  .hitboxes .tbtn, .hitboxes #stage, .hitboxes .now-playing {{ outline: 1.5px dashed #fde047; outline-offset: -1px; }}
  .eq-bars {{ display: grid; grid-template-columns: repeat(10, 1fr); gap: 6px; height: 110px; align-items: end; padding: 8px; border-radius: 10px; }}
  .eq-bar {{ border-radius: 4px; }}
  .q-row {{ padding: 8px 10px; border-radius: 8px; font-size: 12px; display: flex; justify-content: space-between; }}
  .tabs {{ display: grid; grid-template-columns: repeat(5, 1fr); gap: 4px; }}
  .tab {{ padding: 6px 2px; border-radius: 6px; text-align: center; font-size: 10px; font-weight: 700; }}
</style>
</head>
<body>
  <div class="toolbar">
    <button id="vpBtn" class="btn secondary">Viewport: 360dp Compact</button>
    <button id="hbBtn" class="btn secondary">Hitbox Wireframe: OFF</button>
    <button id="playToggle" class="btn">Auto-Pulse: ON</button>
    <button id="tapBtn" class="btn secondary">Trigger Tap</button>
  </div>
  <div class="grid">
    <div id="phone" class="phone">
      <div id="hdr" class="header-bar"></div>
      <canvas id="stage" width="336" height="220"></canvas>
      <div id="np" class="now-playing">
        <div style="font-weight:700;font-size:14px;">Nightcall (Studio Preview)</div>
        <div style="font-size:11px;opacity:0.78;">Kavinsky — 320 kbps FLAC</div>
        <div style="height:6px;border-radius:99px;background:rgba(255,255,255,0.14);overflow:hidden;margin-top:4px;">
          <div id="prog" style="height:100%;width:44%;"></div>
        </div>
      </div>
      <div id="trPrimary" class="transport"></div>
      <div id="trFeature" class="transport"></div>
    </div>

    <div style="display:flex;flex-direction:column;gap:14px;">
      <div id="pEq" class="panel">
        <h3>10-Band Pro EQ Modal</h3>
        <div id="eqBars" class="eq-bars"></div>
      </div>
      <div id="pQueue" class="panel">
        <h3>Playlist Queue Sheet</h3>
        <div id="qList" style="display:flex;flex-direction:column;gap:6px;"></div>
      </div>
      <div id="pPrefs" class="panel">
        <h3>Settings / Preferences</h3>
        <div id="prefTabs" class="tabs"></div>
        <div id="prefCard" style="padding:10px;border-radius:10px;font-size:12px;"></div>
      </div>
      <div class="panel" style="background:#111827;">
        <h3>DeckSignalBus Simulator</h3>
        <div class="row"><label>Sub-Bass</label><input id="sSub" type="range" min="0" max="1" step="0.01" value="0.55" /></div>
        <div class="row"><label>Bass</label><input id="sBass" type="range" min="0" max="1" step="0.01" value="0.62" /></div>
        <div class="row"><label>RMS</label><input id="sRms" type="range" min="0" max="1" step="0.01" value="0.50" /></div>
        <div id="meta" style="font-size:11px;opacity:0.8;line-height:1.45;"></div>
      </div>
    </div>
  </div>

<script>
const DECK = {deck_json};
const ASSETS = {assets_json};
const pal = DECK.palette || {{}};
const bp = DECK.blueprintV4 || {{}};
const rig = bp.motionRig || {{}};
const shell = pal.shellBg || '#0A101A';
const panel = pal.panelBg || '#121C2D';
const screen = pal.screenBg || '#050A12';
const accent = pal.accent || '#38BDF8';
const accent2 = pal.accent2 || '#F59E0B';
const textP = pal.textPrimary || '#E2E8F0';
const textM = pal.textMuted || '#94A3B8';

const phone = document.getElementById('phone');
phone.style.background = shell; phone.style.color = textP;
const hdr = document.getElementById('hdr');
hdr.style.background = panel;
hdr.innerHTML = `<span>${{DECK.name || DECK.slug}}</span><span style="color:${{accent}};font-size:11px;">CFG</span>`;
const np = document.getElementById('np');
np.style.background = panel;
document.getElementById('prog').style.background = accent;

function collectTransports(node, out = []) {{
  if (!node) return out;
  if (node.type === 'TRANSPORT_DECK') out.push(node);
  for (const c of (node.children || [])) collectTransports(c, out);
  return out;
}}
const tRows = collectTransports(bp.root);
function renderRow(el, rowNode, isSec) {{
  if (!rowNode) return;
  const ctrls = rowNode.controls || [];
  el.style.gridTemplateColumns = `repeat(${{Math.max(1, ctrls.length)}}, 1fr)`;
  ctrls.forEach(c => {{
    const b = document.createElement('button');
    b.className = 'tbtn' + (isSec ? ' sec' : '');
    b.textContent = c.label || c.action;
    b.dataset.size = isSec ? '44dp' : '48dp';
    b.style.background = c.style === 'HERO' ? accent : panel;
    b.style.color = c.style === 'HERO' ? screen : textP;
    b.style.borderColor = c.style === 'HERO' ? accent : accent2;
    b.onclick = () => {{ tapImpulse = 1.0; }};
    el.appendChild(b);
  }});
}}
renderRow(document.getElementById('trPrimary'), tRows[0], false);
renderRow(document.getElementById('trFeature'), tRows[1], true);

// Panel 2: Pro EQ Modal
const pEq = document.getElementById('pEq');
pEq.style.background = panel; pEq.style.color = textP; pEq.style.borderColor = accent;
const eqBars = document.getElementById('eqBars');
eqBars.style.background = screen;
[62, 74, 58, 48, 52, 66, 78, 70, 60, 68].forEach((h, i) => {{
  const bar = document.createElement('div');
  bar.className = 'eq-bar';
  bar.style.height = h + '%';
  bar.style.background = i % 2 === 0 ? accent : accent2;
  eqBars.appendChild(bar);
}});

// Panel 3: Queue Sheet
const pQ = document.getElementById('pQueue');
pQ.style.background = panel; pQ.style.color = textP; pQ.style.borderColor = accent2;
const qList = document.getElementById('qList');
[['01 Nightcall', '4:18', true], ['02 Midnight City', '4:03', false], ['03 Resonance', '3:32', false]].forEach(([t, dur, active]) => {{
  const r = document.createElement('div');
  r.className = 'q-row';
  r.style.background = active ? accent : screen;
  r.style.color = active ? screen : textP;
  r.innerHTML = `<span style="font-weight:${{active ? 700 : 500}}">${{t}}</span><span style="opacity:0.8">${{dur}}</span>`;
  qList.appendChild(r);
}});

// Panel 4: Settings / Prefs
const pPrefs = document.getElementById('pPrefs');
pPrefs.style.background = shell; pPrefs.style.color = textP; pPrefs.style.borderColor = accent;
const prefTabs = document.getElementById('prefTabs');
['DECK', 'AUDIO', 'VIDEO', 'VIS', 'SYS'].forEach((lbl, idx) => {{
  const tb = document.createElement('div');
  tb.className = 'tab';
  tb.textContent = lbl;
  tb.style.background = idx === 0 ? accent : panel;
  tb.style.color = idx === 0 ? screen : textM;
  prefTabs.appendChild(tb);
}});
const prefCard = document.getElementById('prefCard');
prefCard.style.background = panel;
prefCard.innerHTML = `<div style="font-weight:700;color:${{textP}}">${{DECK.name || DECK.slug}}</div><div style="color:${{textM}};font-size:11px;margin-top:2px;">Active Deck Theme · Sub-Menus Synced</div>`;

document.getElementById('meta').innerHTML =
  `Material: <b>${{(bp.lighting||{{}}).material || 'OBSIDIAN_STEEL'}}</b><br>` +
  `Emitters: <b>${{(rig.emitters||[]).length}}</b> | Shaders: <b>${{(rig.shaders||[]).length}}</b> | Actors: <b>${{(rig.actors||[]).length}}</b>`;

let autoPulse = true, tapImpulse = 0, t = 0, stdVp = false, showHb = false;
document.getElementById('vpBtn').onclick = (e) => {{
  stdVp = !stdVp; phone.classList.toggle('std', stdVp);
  e.target.textContent = stdVp ? 'Viewport: 390dp Standard' : 'Viewport: 360dp Compact';
}};
document.getElementById('hbBtn').onclick = (e) => {{
  showHb = !showHb; phone.classList.toggle('hitboxes', showHb);
  e.target.textContent = showHb ? 'Hitbox Wireframe: ON' : 'Hitbox Wireframe: OFF';
}};
document.getElementById('playToggle').onclick = (e) => {{
  autoPulse = !autoPulse; e.target.textContent = autoPulse ? 'Auto-Pulse: ON' : 'Auto-Pulse: OFF';
}};
document.getElementById('tapBtn').onclick = () => {{ tapImpulse = 1.0; }};

const canvas = document.getElementById('stage');
const ctx = canvas.getContext('2d');
const particles = Array.from({{length: 24}}, () => ({{
  x: Math.random() * canvas.width, y: Math.random() * canvas.height,
  vx: (Math.random() - 0.5) * 1.4, vy: -0.4 - Math.random() * 1.1, r: 2 + Math.random() * 2.5
}}));
function tick() {{
  t += 0.035; tapImpulse *= 0.9;
  const sub = autoPulse ? (0.45 + 0.45 * Math.abs(Math.sin(t * 2.1))) : +document.getElementById('sSub').value;
  const bass = autoPulse ? (0.5 + 0.4 * Math.abs(Math.sin(t * 1.6 + 0.4))) : +document.getElementById('sBass').value;
  const rms = autoPulse ? (0.4 + 0.4 * Math.abs(Math.cos(t * 1.2))) : +document.getElementById('sRms').value;
  ctx.fillStyle = screen; ctx.fillRect(0, 0, canvas.width, canvas.height);
  const grad = ctx.createRadialGradient(168, 110, 10, 168, 110, 90 + bass * 50);
  grad.addColorStop(0, accent); grad.addColorStop(0.5, accent2); grad.addColorStop(1, 'rgba(0,0,0,0)');
  ctx.globalAlpha = 0.25 + rms * 0.45; ctx.fillStyle = grad; ctx.fillRect(0, 0, canvas.width, canvas.height); ctx.globalAlpha = 1;
  ctx.strokeStyle = accent; ctx.lineWidth = 3.5;
  ctx.beginPath(); ctx.arc(168, 110 - tapImpulse * 10, 42 + sub * 16 + tapImpulse * 10, 0, Math.PI * 2); ctx.stroke();
  ctx.fillStyle = accent2;
  particles.forEach(p => {{
    p.x += p.vx; p.y += p.vy;
    if (p.y < -8) {{ p.y = canvas.height + 8; p.x = Math.random() * canvas.width; }}
    if (p.x < 0 || p.x > canvas.width) p.vx *= -1;
    ctx.beginPath(); ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2); ctx.fill();
  }});
  requestAnimationFrame(tick);
}}
tick();
</script>
</body>
</html>
"""


def cmd_init(args: argparse.Namespace, contract: Dict[str, Any]) -> int:
    slug = args.slug.strip().lower()
    if not SLUG_RE.match(slug):
        print(f"ERROR: invalid slug '{slug}' (use lowercase letters, digits, hyphens, underscores)", file=sys.stderr)
        return 1
    out_dir = Path(args.out).resolve() if args.out else (REPO_ROOT / "player-packs" / slug)
    out_dir.mkdir(parents=True, exist_ok=True)
    (out_dir / "assets").mkdir(exist_ok=True)

    deck_name = args.name or slug.replace("-", " ").replace("_", " ").title()
    spec = build_scaffold_deck(slug, deck_name, args.archetype, getattr(args, 'layout', 'SPLIT_GAUGE_STAGE'))
    errors, warnings = validate_deck_spec(spec, contract, source_label=f"{slug}/deck.json")
    if errors:
        for e in errors:
            print(f"ERROR: {e}", file=sys.stderr)
        return 1

    deck_path = out_dir / "deck.json"
    deck_path.write_text(json.dumps(spec, indent=2) + "\n", encoding="utf-8")
    print(f"Scaffolded BLUEPRINT_V5 deck ({args.archetype}) at {deck_path}")
    for w in warnings:
        print(f"WARN: {w}")
    return 0


def discover_repo_decks(repo_root: Path) -> List[Path]:
    found: List[Path] = []
    for base in (repo_root / "player-packs", repo_root / "app" / "src" / "main" / "assets" / "decks"):
        if not base.exists():
            continue
        for p in sorted(base.rglob("*.json")):
            if p.name in ("manifest.json", "checksums.json"):
                continue
            found.append(p)
    return found


def cmd_validate(args: argparse.Namespace, contract: Dict[str, Any]) -> int:
    targets: List[Path] = []
    if args.all:
        manifest_path = REPO_ROOT / "player-packs" / "manifest.json"
        if manifest_path.exists():
            try:
                manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
                if not isinstance(manifest.get("packs"), list):
                    print("ERROR: player-packs/manifest.json missing 'packs' list", file=sys.stderr)
                    return 1
            except json.JSONDecodeError as exc:
                print(f"ERROR: player-packs/manifest.json invalid JSON: {exc}", file=sys.stderr)
                return 1
        targets = discover_repo_decks(REPO_ROOT)
    else:
        for raw in args.paths:
            p = Path(raw)
            if p.is_dir():
                targets.extend(sorted(p.rglob("*.json")))
            else:
                targets.append(p)

    if not targets:
        print("OK: No deck JSON files found to validate (manifest valid).")
        return 0

    total_errors = 0
    for path in targets:
        try:
            spec = json.loads(path.read_text(encoding="utf-8"))
        except Exception as exc:
            print(f"ERROR: {path}: failed to parse JSON ({exc})", file=sys.stderr)
            total_errors += 1
            continue
        asset_dir = path.parent / "assets"
        errors, warnings = validate_deck_spec(
            spec,
            contract,
            source_label=str(path),
            asset_dir=asset_dir if asset_dir.exists() else None,
        )
        for w in warnings:
            print(f"WARN: {w}")
        if errors:
            for e in errors:
                print(f"ERROR: {e}", file=sys.stderr)
            total_errors += len(errors)
        else:
            print(f"PASS: {path}")

    return 1 if total_errors else 0


def cmd_preview(args: argparse.Namespace, contract: Dict[str, Any]) -> int:
    deck_path = Path(args.deck).resolve()
    spec = json.loads(deck_path.read_text(encoding="utf-8"))
    errors, warnings = validate_deck_spec(spec, contract, source_label=str(deck_path))
    for w in warnings:
        print(f"WARN: {w}")
    if errors:
        for e in errors:
            print(f"ERROR: {e}", file=sys.stderr)
        return 1
    out_path = Path(args.out).resolve() if args.out else deck_path.with_suffix(".preview.html")
    out_path.write_text(render_preview_html(spec, asset_dir=deck_path.parent / "assets"), encoding="utf-8")
    print(f"Generated interactive Deck Studio preview: {out_path}")
    return 0


def cmd_pack(args: argparse.Namespace, contract: Dict[str, Any]) -> int:
    deck_dir = Path(args.deck_dir).resolve()
    deck_json = deck_dir / "deck.json"
    if not deck_json.exists():
        print(f"ERROR: missing {deck_json}", file=sys.stderr)
        return 1
    spec = json.loads(deck_json.read_text(encoding="utf-8"))
    asset_dir = deck_dir / "assets"
    errors, warnings = validate_deck_spec(
        spec,
        contract,
        source_label=str(deck_json),
        asset_dir=asset_dir if asset_dir.exists() else None,
    )
    for w in warnings:
        print(f"WARN: {w}")
    if errors:
        for e in errors:
            print(f"ERROR: {e}", file=sys.stderr)
        return 1

    slug = spec["slug"]
    repo_root = Path(args.repo_root).resolve() if args.repo_root else REPO_ROOT
    if args.target == "bundled":
        dest = repo_root / "app" / "src" / "main" / "assets" / "decks" / slug
    else:
        dest = repo_root / "player-packs" / slug

    dest.mkdir(parents=True, exist_ok=True)
    if deck_json.resolve() != (dest / "deck.json").resolve():
        shutil.copy2(deck_json, dest / "deck.json")
    if asset_dir.exists() and asset_dir.resolve() != (dest / "assets").resolve():
        if (dest / "assets").exists():
            shutil.rmtree(dest / "assets")
        shutil.copytree(asset_dir, dest / "assets")

    checksums: Dict[str, str] = {}
    for f in sorted(dest.rglob("*")):
        if f.is_file() and f.name != "checksums.json":
            rel = f.relative_to(dest).as_posix()
            checksums[rel] = hashlib.sha256(f.read_bytes()).hexdigest()
    (dest / "checksums.json").write_text(json.dumps(checksums, indent=2) + "\n", encoding="utf-8")
    print(f"Packed '{slug}' -> {dest} ({len(checksums)} files hashed)")
    return 0



def slice_concept_art(
    image_path: Path,
    regions: List[Dict[str, Any]],
    out_dir: Path,
    contract: Dict[str, Any],
    quality: int = 88,
) -> List[Path]:
    """
    Slice normalized (0..1) regions from an HD concept-art image into clean,
    resolution-budgeted transparent WebP assets inside `<out_dir>/assets/`.
    Supports masks: 'none', 'circle', 'rounded'.
    """
    try:
        from PIL import Image, ImageChops, ImageDraw
    except ImportError as exc:
        raise RuntimeError("Pillow (PIL) is required for 'slice'. Install with: pip install Pillow") from exc

    img = Image.open(image_path).convert("RGBA")
    img_w, img_h = img.size
    assets_dir = out_dir / "assets"
    assets_dir.mkdir(parents=True, exist_ok=True)
    max_sprite_px = int(contract.get("maxSpriteFramePx", 512))
    max_chassis_px = int(contract.get("maxChassisDimPx", 1440))
    written: List[Path] = []

    for reg in regions:
        key = str(reg.get("key", "")).strip().lower()
        if not key or not re.match(r"^[a-z0-9][a-z0-9_-]{0,63}$", key):
            raise ValueError(f"Invalid asset key '{key}'")
        rx = float(reg.get("x", 0.0))
        ry = float(reg.get("y", 0.0))
        rw = float(reg.get("w", 1.0))
        rh = float(reg.get("h", 1.0))
        if rx < 0 or ry < 0 or rw <= 0 or rh <= 0 or rx + rw > 1.001 or ry + rh > 1.001:
            raise ValueError(f"Region '{key}' rect ({rx}, {ry}, {rw}, {rh}) out of 0..1 bounds")

        x0 = max(0, int(round(rx * img_w)))
        y0 = max(0, int(round(ry * img_h)))
        x1 = min(img_w, max(x0 + 1, int(round((rx + rw) * img_w))))
        y1 = min(img_h, max(y0 + 1, int(round((ry + rh) * img_h))))
        crop = img.crop((x0, y0, x1, y1))

        default_cap = max_chassis_px if "chassis" in key or "backdrop" in key else max_sprite_px
        max_px = int(reg.get("maxPx", default_cap))
        if crop.width > max_px or crop.height > max_px:
            crop.thumbnail((max_px, max_px), Image.Resampling.LANCZOS)

        mask_mode = str(reg.get("mask", "none")).strip().lower()
        if mask_mode in ("circle", "rounded"):
            scale = 4
            mw, mh = crop.width * scale, crop.height * scale
            mask = Image.new("L", (mw, mh), 0)
            draw = ImageDraw.Draw(mask)
            if mask_mode == "circle":
                draw.ellipse((0, 0, mw - 1, mh - 1), fill=255)
            else:
                rad = max(4, int(min(mw, mh) * float(reg.get("cornerFraction", 0.18))))
                draw.rounded_rectangle((0, 0, mw - 1, mh - 1), radius=rad, fill=255)
            mask = mask.resize((crop.width, crop.height), Image.Resampling.LANCZOS)
            r_ch, g_ch, b_ch, a_ch = crop.split()
            merged_alpha = ImageChops.multiply(a_ch, mask)
            crop = Image.merge("RGBA", (r_ch, g_ch, b_ch, merged_alpha))

        out_path = assets_dir / f"{key}.webp"
        crop.save(out_path, format="WEBP", quality=quality, method=6)
        written.append(out_path)

    checksums: Dict[str, str] = {}
    for f in sorted(out_dir.rglob("*")):
        if f.is_file() and f.name != "checksums.json":
            rel = f.relative_to(out_dir).as_posix()
            checksums[rel] = hashlib.sha256(f.read_bytes()).hexdigest()
    (out_dir / "checksums.json").write_text(json.dumps(checksums, indent=2) + "\n", encoding="utf-8")
    return written


def cmd_slice(args: argparse.Namespace, contract: Dict[str, Any]) -> int:
    image_path = Path(args.image)
    regions_path = Path(args.regions)
    out_dir = Path(args.out_dir)
    if not image_path.is_file():
        print(f"ERROR: Concept art image not found: {image_path}", file=sys.stderr)
        return 1
    if not regions_path.is_file():
        print(f"ERROR: Regions JSON not found: {regions_path}", file=sys.stderr)
        return 1
    raw_regions = json.loads(regions_path.read_text(encoding="utf-8"))
    regions = raw_regions.get("regions", raw_regions) if isinstance(raw_regions, dict) else raw_regions
    if not isinstance(regions, list) or not regions:
        print("ERROR: Regions JSON must contain a non-empty list of region objects", file=sys.stderr)
        return 1
    written = slice_concept_art(image_path, regions, out_dir, contract, quality=int(args.quality))
    total_kb = sum(w.stat().st_size for w in written) / 1024.0
    print(f"Sliced {len(written)} HD WebP asset(s) ({total_kb:.1f} KB total) -> {out_dir / 'assets'}")
    return 0


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(description="Ultra-Amp Deck Studio CLI (BLUEPRINT_V5)")
    sub = parser.add_subparsers(dest="command", required=True)

    p_init = sub.add_parser("init", help="Scaffold a BLUEPRINT_V5 animated deck workspace")
    p_init.add_argument("slug", help="Lowercase slug (e.g. neon-warp-v5)")
    p_init.add_argument("--name", default="", help="Display name")
    p_init.add_argument(
        "--archetype",
        default="SCIFI_CONSOLE",
        choices=["SCIFI_CONSOLE", "KAWAII_DIORAMA", "ANALOG_HIFI", "CYBER_SYNTH"],
    )
    p_init.add_argument(
        "--layout",
        default="SPLIT_GAUGE_STAGE",
        choices=["SPLIT_GAUGE_STAGE", "HERO_VIS_TOP", "COMPACT_CONSOLE", "ANCHORED_HD"],
    )
    p_init.add_argument("--out", default="", help="Optional output directory")

    p_val = sub.add_parser("validate", help="Validate deck JSON files against blueprint_v5.schema.json")
    p_val.add_argument("paths", nargs="*", help="Deck JSON file(s) or directories")
    p_val.add_argument("--all", action="store_true", help="Validate all decks in repo and manifest.json")

    p_prev = sub.add_parser("preview", help="Generate a standalone interactive HTML5 motion preview")
    p_prev.add_argument("deck", help="Path to deck.json")
    p_prev.add_argument("--out", default="", help="Optional output .html path")

    p_pack = sub.add_parser("pack", help="Validate, budget-check, and export a deck workspace")
    p_pack.add_argument("deck_dir", help="Deck workspace directory containing deck.json")
    p_pack.add_argument("--target", choices=["bundled", "remote"], default="bundled")
    p_pack.add_argument("--repo-root", default="", help="Optional repo root override")

    p_slice = sub.add_parser("slice", help="Slice HD concept art into transparent WebP deck assets")
    p_slice.add_argument("--image", required=True, help="Path to source concept-art PNG/JPG/WebP")
    p_slice.add_argument("--regions", required=True, help="Path to JSON list of normalized crop regions")
    p_slice.add_argument("--out-dir", required=True, help="Target deck workspace directory")
    p_slice.add_argument("--quality", type=int, default=88, help="WebP quality (1-100, default 88)")

    return parser


def main(argv: Optional[List[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    contract = load_contract()
    if args.command == "init":
        return cmd_init(args, contract)
    if args.command == "validate":
        return cmd_validate(args, contract)
    if args.command == "preview":
        return cmd_preview(args, contract)
    if args.command == "pack":
        return cmd_pack(args, contract)
    if args.command == "slice":
        return cmd_slice(args, contract)
    return 1


if __name__ == "__main__":
    sys.exit(main())
