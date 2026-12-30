#!/usr/bin/env python3
"""Unit tests for Ultra-Amp Deck Studio CLI & BLUEPRINT_V5 contract."""

from __future__ import annotations

import copy
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import deck_studio_cli as cli  # noqa: E402


class DeckStudioCliTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.contract = cli.load_contract()

    def test_all_archetype_scaffolds_pass_contract_cleanly(self) -> None:
        for arch in ("SCIFI_CONSOLE", "KAWAII_DIORAMA", "ANALOG_HIFI", "CYBER_SYNTH"):
            spec = cli.build_scaffold_deck(f"test-{arch.lower()}", f"Test {arch}", arch)
            errors, warnings = cli.validate_deck_spec(spec, self.contract, source_label=arch)
            self.assertEqual(errors, [], f"{arch} scaffold errors: {errors}")
            self.assertEqual(warnings, [], f"{arch} scaffold warnings: {warnings}")

    def test_skin_1to1_is_permanently_rejected(self) -> None:
        spec = {"slug": "legacy", "name": "Legacy", "archetype": "SKIN_1TO1"}
        errors, _ = cli.validate_deck_spec(spec, self.contract)
        self.assertTrue(any("SKIN_1TO1" in e for e in errors))

    def test_animation_budgets_are_enforced(self) -> None:
        spec = cli.build_scaffold_deck("budget-fail", "Budget Fail", "SCIFI_CONSOLE")
        rig = spec["blueprintV4"]["motionRig"]
        rig["emitters"] = [
            {"id": f"e{i}", "preset": "SPARKS", "maxParticles": 40}
            for i in range(4)
        ]
        rig["shaders"] = [
            {"id": f"s{i}", "preset": "WARP_PLASMA_GL", "reactivitySignal": "BASS"}
            for i in range(3)
        ]
        errors, _ = cli.validate_deck_spec(spec, self.contract)
        self.assertTrue(any("emitter count" in e for e in errors), errors)
        self.assertTrue(any("total particles" in e for e in errors), errors)
        self.assertTrue(any("shader stage count" in e for e in errors), errors)

    def test_dangling_motion_references_and_dead_actions_fail(self) -> None:
        spec = cli.build_scaffold_deck("bad-refs", "Bad Refs", "CYBER_SYNTH")
        spec["blueprintV4"]["drawers"]["ORPHAN_PANEL"] = {
            "type": "QUEUE_DRAWER",
            "id": "orphan_node",
        }
        # Break emitterId and add a dead action
        vis_overlay = spec["blueprintV4"]["root"]["children"][1]["children"][1]
        vis_overlay["children"][2]["emitterId"] = "nonexistent_emitter"
        transport = spec["blueprintV4"]["root"]["children"][3]
        transport["controls"].append({"id": "bad_ctrl", "label": "X", "action": "FAKE_ACTION"})
        errors, _ = cli.validate_deck_spec(spec, self.contract)
        self.assertTrue(any("nonexistent_emitter" in e for e in errors), errors)
        self.assertTrue(any("FAKE_ACTION" in e for e in errors), errors)
        self.assertTrue(any("ORPHAN_PANEL" in e for e in errors), errors)

    def test_cli_init_preview_and_pack_round_trip(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            tmp_path = Path(tmp)
            deck_dir = tmp_path / "work" / "neon-pond"
            rc = cli.main(["init", "neon-pond", "--archetype", "KAWAII_DIORAMA", "--out", str(deck_dir)])
            self.assertEqual(rc, 0)
            deck_json = deck_dir / "deck.json"
            self.assertTrue(deck_json.exists())

            rc_val = cli.main(["validate", str(deck_json)])
            self.assertEqual(rc_val, 0)

            preview_html = tmp_path / "preview.html"
            rc_prev = cli.main(["preview", str(deck_json), "--out", str(preview_html)])
            self.assertEqual(rc_prev, 0)
            html_text = preview_html.read_text(encoding="utf-8")
            self.assertIn("DeckSignalBus Simulator", html_text)
            self.assertIn("10-Band Pro EQ Modal", html_text)
            self.assertIn("Playlist Queue Sheet", html_text)
            self.assertIn("Hitbox Wireframe", html_text)
            self.assertIn("neon-pond", html_text)

            fake_repo = tmp_path / "repo"
            rc_pack = cli.main(["pack", str(deck_dir), "--target", "bundled", "--repo-root", str(fake_repo)])
            self.assertEqual(rc_pack, 0)
            bundled = fake_repo / "app" / "src" / "main" / "assets" / "decks" / "neon-pond"
            self.assertTrue((bundled / "deck.json").exists())
            checksums = json.loads((bundled / "checksums.json").read_text(encoding="utf-8"))
            self.assertIn("deck.json", checksums)



    def test_spatial_occlusion_and_engine_branding_are_blocked(self) -> None:
        spec = cli.build_scaffold_deck("occluded-deck", "Occluded", "CYBER_SYNTH")
        spec["blueprintV4"]["root"]["children"][0]["subtitle"] = "ULTRA-AMP V5 ANIMATED DECK"
        # Place ACTOR_RIG on top of ROTARY_KNOB inside an OVERLAY
        spec["blueprintV4"]["root"]["children"][1] = {
            "type": "OVERLAY",
            "id": "bad_overlay",
            "weight": 1.0,
            "children": [
                {"type": "ROTARY_KNOB", "id": "knob_blocked", "title": "VOL"},
                {"type": "ACTOR_RIG", "id": "actor_blocker", "actorId": "mascot_actor"},
            ],
        }
        errors, _ = cli.validate_deck_spec(spec, self.contract)
        self.assertTrue(any("occludes touch/drag" in e for e in errors), errors)
        self.assertTrue(any("internal engine label" in e for e in errors), errors)

    def test_crowded_buttons_and_missing_core_features_are_blocked(self) -> None:
        spec = cli.build_scaffold_deck("crowded-deck", "Crowded", "ANALOG_HIFI")
        # Crowd 7 buttons into one TRANSPORT_DECK row (drops width < 52dp on 360dp phone)
        spec["blueprintV4"]["root"]["children"][3]["controls"].extend([
            {"id": "c6", "label": "MUTE", "action": "TOGGLE_MUTE"},
            {"id": "c7", "label": "STOP", "action": "STOP_STANDBY"},
        ])
        # Drop PRO EQ and VIS from feature bar
        spec["blueprintV4"]["root"]["children"][4]["controls"] = [
            {"id": "ctrl_queue", "label": "QUEUE", "action": "TOGGLE_DRAWER:QUEUE_DRAWER"},
            {"id": "ctrl_prefs", "label": "PREFS", "action": "OPEN_PREFS"},
        ]
        errors, _ = cli.validate_deck_spec(spec, self.contract)
        self.assertTrue(any("wide on 360dp screen" in e for e in errors), errors)
        self.assertTrue(any("OPEN_PRO_EQ" in e for e in errors), errors)
        self.assertTrue(any("OPEN_FULLSCREEN_VIS" in e for e in errors), errors)

    def test_all_layout_styles_pass_spatial_and_button_gates(self) -> None:
        for layout in ("SPLIT_GAUGE_STAGE", "HERO_VIS_TOP", "COMPACT_CONSOLE"):
            spec = cli.build_scaffold_deck(f"lay-{layout.lower()}", f"Deck {layout}", "SCIFI_CONSOLE", layout)
            errors, warnings = cli.validate_deck_spec(spec, self.contract, source_label=layout)
            self.assertEqual(errors, [], f"{layout} errors: {errors}")
            self.assertEqual(warnings, [], f"{layout} warnings: {warnings}")



    def test_anchored_hd_layout_scaffolds_validates_and_catches_bad_bounds(self):
        spec = cli.build_scaffold_deck("brass-hd-v5", "Brass HD", "ANALOG_HIFI", layout_style="ANCHORED_HD")
        errors, _ = cli.validate_deck_spec(spec, self.contract, "brass-hd-v5")
        self.assertEqual(errors, [])

        # Preview embeds ASSETS and renders cleanly
        html_out = cli.render_preview_html(spec)
        self.assertIn("const ASSETS =", html_out)

        # Out-of-bounds anchorRect and sub-44dp anchored knob must fail validation
        stage = spec["blueprintV4"]["root"]["children"][1]
        self.assertEqual(stage["type"], "ANCHORED_STAGE")
        stage["children"][2]["anchorRect"] = {"x": 0.05, "y": 0.05, "w": 0.05, "h": 0.05}
        errs_small, _ = cli.validate_deck_spec(spec, self.contract, "brass-hd-small")
        self.assertTrue(any("< 44dp min" in e for e in errs_small))

        stage["children"][2]["anchorRect"] = {"x": 0.9, "y": 0.1, "w": 0.3, "h": 0.2}
        errs_oob, _ = cli.validate_deck_spec(spec, self.contract, "brass-hd-oob")
        self.assertTrue(any("out of 0..1 bounds" in e for e in errs_oob))

    def test_slice_concept_art_exports_transparent_webp_and_checksums(self):
        try:
            from PIL import Image
        except ImportError:
            self.skipTest("Pillow not installed in this environment")

        with tempfile.TemporaryDirectory() as tmp:
            tmp_dir = Path(tmp)
            src_img = tmp_dir / "concept.png"
            Image.new("RGBA", (800, 600), (40, 120, 220, 255)).save(src_img)
            deck_dir = tmp_dir / "my-hd-deck"
            regions = [
                {"key": "chassis_hd", "x": 0.0, "y": 0.0, "w": 1.0, "h": 1.0, "mask": "none"},
                {"key": "knob_cap", "x": 0.1, "y": 0.2, "w": 0.2, "h": 0.25, "mask": "circle"},
                {"key": "btn_play_idle", "x": 0.4, "y": 0.7, "w": 0.2, "h": 0.15, "mask": "rounded"},
            ]
            written = cli.slice_concept_art(src_img, regions, deck_dir, self.contract)
            self.assertEqual(len(written), 3)
            for w in written:
                self.assertTrue(w.is_file())
                self.assertEqual(w.suffix, ".webp")
            # Circle mask corners should be transparent (alpha == 0)
            knob_img = Image.open(deck_dir / "assets" / "knob_cap.webp").convert("RGBA")
            self.assertEqual(knob_img.getpixel((0, 0))[3], 0)
            checksums = json.loads((deck_dir / "checksums.json").read_text(encoding="utf-8"))
            self.assertIn("assets/chassis_hd.webp", checksums)
            self.assertIn("assets/knob_cap.webp", checksums)

if __name__ == "__main__":
    unittest.main()
