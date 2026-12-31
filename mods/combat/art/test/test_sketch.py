"""Run with unittest discovery from art."""
from dataclasses import replace
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import CONTEXTS, Motion, Move, contacts, cut, draw, key
from kit.export import fragments


class SketchTest(unittest.TestCase):
    def setUp(self):
        self.move = Move(cut(4, 6, 14), (4, 8), CONTEXTS, {"spark": 6})

    def test_impact(self):
        def node(move):
            graph, _ = fragments(move, {"root": []})
            return graph["nodes"]["cut"]

        self.assertNotIn("impact", node(self.move))
        for value in range(4):
            self.assertEqual(value, node(replace(self.move, impact=value))["impact"])
        for value in (-1, 4, True, 1.5, "2"):
            with self.assertRaisesRegex(ValueError, "impact"):
                replace(self.move, impact=value)

    def test_one_curve_for_graph_and_support(self):
        art = draw(self.move, CONTEXTS["side"])["extras"]["slop_support"]
        graph, profile = fragments(self.move, art)
        steps = graph["nodes"]["cut"]["step"]
        self.assertEqual(steps, [row[:4] for row in art["root"]])
        self.assertEqual(steps[-1][1:], [.48, 0, 0])
        rule = profile["rules"]["nodes"]["cut"]
        self.assertEqual(rule["exits"][0]["yield_at"], 14)
        self.assertEqual(art["entries"][rule["exits"][0]["target"]["entry"]], 0)
        self.assertEqual(art["cosmetic"], {"spark": 6})

    def test_ride_preserves_the_root_and_exports_height_once(self):
        motion = Motion((0, 2), lift=((2, 0), (4, 1), (10, 0)), inherit_speed=True)
        art = draw(self.move, motion)["extras"]["slop_support"]
        node = fragments(self.move, art, motion)[0]["nodes"]["cut"]
        self.assertTrue(node["inherit_speed"])
        self.assertEqual(node["lift"], motion.lift)
        self.assertEqual(max(row[2] for row in art["root"]), 1)
        self.assertTrue(all(row[2] == 0 for row in node["step"]))
        self.assertEqual(node["step"][-1][3], 2)

    def test_eased_vault_keeps_root_height_out_of_relative_poses(self):
        motion = Motion((0, 12), over=(0, 14), lift=((0, 0), (4, 5), (10, 5), (14, 0)),
                        ease_lift=True, cross_edges=True, relative=True)
        drawing = draw(self.move, motion)
        art = drawing["extras"]["slop_support"]
        node = fragments(self.move, art, motion)[0]["nodes"]["cut"]
        self.assertTrue(node["ease_lift"] and node["cross_edges"])
        self.assertEqual(node["lift"], motion.lift)
        self.assertEqual(art["root"][4][2], .78125)
        self.assertEqual(art["root"][32][2], 5)
        self.assertEqual(art["root"][52][2], .78125)
        level = draw(self.move, replace(motion, lift=(), ease_lift=False, cross_edges=False))
        self.assertEqual(drawing["buffers"], level["buffers"])

    def test_effects(self):
        from kit import fx

        ring = "slop_bosses:morwenna_halo"
        move = replace(self.move, impact=3, cues=[
            fx(6, ring, "ground"), fx(1, ring, "main", until=4),
            fx(4, ring, .75, strength=.6, on="hit")])
        support = draw(move, Motion())["extras"]["slop_support"]
        self.assertEqual(fragments(move, support)[0]["nodes"]["cut"]["impact"], 3)
        cues = support["cues"]
        self.assertEqual([c["tick"] for c in cues], [1, 4, 6])
        self.assertEqual(cues[1]["point"], .75)
        self.assertEqual(cues[2]["on"], "ground")
        self.assertNotIn("cues", draw(self.move, Motion())["extras"]["slop_support"])
        for bad in (fx(15, ring), fx(0, ring, until=15), fx(0, "missing:no_ring"),
                    fx(2, "pack:../escape")):
            with self.assertRaisesRegex(ValueError, "outside move|unknown effect"):
                replace(move, cues=[bad]).poses(Motion())
        with self.assertRaises(ValueError):
            fx(2, ring, at="ground", on="hit")
        with self.assertRaises(ValueError):
            fx(2, ring, at=1.1)

    def test_seven_distinct_versions_and_movement_edits(self):
        poses = self.move.poses(Motion(edits={6: dict(blade=(0, -15))}))
        self.assertEqual(poses[2].blade, (0, -15))
        self.assertEqual(len(set(CONTEXTS)), 7)
        self.assertEqual(self.move.poses(CONTEXTS["crouched"])[0].height, poses[0].height-2)
        spans = contacts(CONTEXTS["airborne"], 14, 4, 8)
        self.assertEqual([s["mode"] for s in spans], ["release", "release"])

    def test_back_step_starts_at_positive_zero(self):
        from math import copysign

        art = draw(self.move, CONTEXTS["back"])["extras"]["slop_support"]
        graph, _ = fragments(self.move, art)
        steps = graph["nodes"]["cut"]["step"]
        self.assertEqual(copysign(1, steps[0][3]), 1)
        self.assertLess(steps[-1][3], 0)

    def test_early_errors(self):
        replace(self.move, keys=cut(4, 6, 401)).poses(Motion())
        for message, move in [
                ("live interval", replace(self.move, live=(4, 15))),
                ("quarter", replace(self.move, keys=cut(4, 6, 14.1))),
                ("Graph.Node", replace(self.move, keys=cut(4, 6, 2**22+1))),
                ("increasing", replace(self.move, keys=cut(6, 6, 14)))]:
            with self.assertRaisesRegex(ValueError, message):
                move.poses(Motion())
        with self.assertRaisesRegex(ValueError, "overlap"):
            contacts(Motion(plants=(("left_toe", 0, 5), ("left_heel", 4, 8))), 14, 4, 8)

    def test_review_instead_of_rejecting_a_non_loop(self):
        from kit.observations import observations
        move = replace(self.move, keys=cut(4.1, 6, 14)[:-1]+(key(14, "coil"),), live=(0, 14))
        motion = Motion(edits={6: dict(arm=(2, 4, 8, 172))})
        art = draw(move, motion)["extras"]["slop_support"]
        self.assertTrue(all(s["mode"] == "release" for s in art["spans"]))
        notes = list(observations(Path(__file__).parent, move, motion))
        self.assertIn("elbow fold 172 degrees at tick 6", notes)
        self.assertIn("different exit pose at tick 14", notes)
        self.assertIn("between packed samples at tick 4.1", notes)
        self.assertIn("live through the last tick 14", notes)

    def test_repeat_meets_both_views(self):
        import base64
        import struct

        gltf = draw(self.move, CONTEXTS["forward"])
        data = base64.b64decode(gltf["buffers"][0]["uri"].split(",")[1])
        for view in gltf["animations"]:
            for sampler in view["samplers"]:
                track = gltf["accessors"][sampler["output"]]
                buf = gltf["bufferViews"][track["bufferView"]]
                offset = buf["byteOffset"]
                width = int(track["type"][-1])
                fmt = "<"+"f"*width
                first = struct.unpack_from(fmt, data, offset)
                last = struct.unpack_from(fmt, data, offset+buf["byteLength"]-width*4)
                if width == 4:
                    self.assertAlmostEqual(abs(sum(x*y for x,y in zip(first, last))), 1, places=5)
                else:
                    for a, b in zip(first, last):
                        self.assertAlmostEqual(a, b, places=5)

    def test_pair_rehearsal_keeps_the_clock(self):
        from kit.twin import DAGGER
        move = replace(self.move, kind=DAGGER, keys=cut(4, 6, 180))
        graph, profile = fragments(move, {"root": []})
        node = graph["nodes"]["cut"]
        self.assertEqual(node["ticks"], 180)
        self.assertEqual(node["blows"][0]["damage"], 10)
        self.assertEqual(profile["rules"]["nodes"]["cut"]["budget"]["damage"], 10)

    def test_preview_reports_torso_contact(self):
        import tempfile
        from kit.export import CLASSPATH, export, java
        from kit.observations import observations
        if not CLASSPATH.exists():
            self.skipTest("requires prepareSketch")
        keys = tuple(key(i*5, "guard", arm=(0, 55, 0, 45), blade=(yaw, 0), twist=0, lean=0)
                     for i, yaw in enumerate((-90, -160, -225, -280)))
        move, motion = Move(keys, (2, 12), {}), Motion(tuck=1)
        with tempfile.TemporaryDirectory() as d:
            folder = Path(d)
            export(folder, move, motion)
            java("Preview", folder, "false", "", "1")
            self.assertTrue(any("blade near torso at tick" in note
                                for note in observations(folder, move, motion)))

    def test_studies_with_compiler(self):
        import runpy
        import tempfile
        from kit.export import ASSETS, CLASSPATH, DATA, export, java

        if not CLASSPATH.exists():
            self.skipTest("run :mods:combat:prepareSketch to exercise the packed files")
        for name in ("dash", "hop", "sweep", "long_fall"):
            move = runpy.run_path(str(Path(__file__).with_name(name+".py")))["move"]
            for context, motion in move.versions.items():
                with self.subTest(name=name, context=context), tempfile.TemporaryDirectory() as d:
                    folder = Path(d)
                    export(folder, move, motion)
                    if name == "long_fall":
                        import json
                        java("Preview", folder, "false", "", "1")
                        art = json.loads((folder/DATA/"support/cut.json").read_text())["art"]
                        self.assertEqual(art["root"][-1][:4], [72, 0, 0, 12])
                        self.assertEqual(art["root"][144][2], 1.4)
                        self.assertTrue(all(s["mode"] == "release" for s in art["spans"]))
                    self.assertEqual((folder/ASSETS/"support/cut.json").read_bytes(),
                                     (folder/DATA/"support/cut.json").read_bytes())
                    self.assertTrue((folder/ASSETS/"clip/cut.clip").read_bytes().startswith(b"SLCP"))
