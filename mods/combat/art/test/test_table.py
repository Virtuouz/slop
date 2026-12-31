"""Movement routing and the six full-body studies."""
from dataclasses import replace
from hashlib import sha256
import json
from pathlib import Path
import runpy
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import apply
from kit import (OFF_HAND, CALIBRATION, Move, corkscrew, cut, drag, draw, flip, low_sweep,
                 lunge, rotation, spin)
from kit.chain import route
from kit.export import CLASSPATH, DATA, export, java, stage_stance
from kit.table import COLUMNS, compile_table, table

SOURCE = Path(__file__).with_name("phrase.py")


class TableTest(unittest.TestCase):
    def setUp(self):
        self.steps = runpy.run_path(str(SOURCE))["steps"]

    def test_stance_binding(self):
        loops = json.loads(Path(__file__).with_name("stances").joinpath("sword.json").read_text())
        rows = loops.pop("rows")
        drawing = dict(light=[[dict(at=1)]], locomotion=loops)
        with tempfile.TemporaryDirectory() as d:
            binding = {}
            data = stage_stance(Path(d), binding, "trial:load", drawing, rows)
            self.assertEqual(data, (Path(d)/"assets/trial/slop_combat/animation/load.json").read_bytes())
            self.assertEqual(binding["stance"], dict(animation="trial:load", rows=rows))
            for name, bad in (("trial:load", [dict(pose="missing")]), ("trial:../load", rows)):
                with self.assertRaises(ValueError):
                    stage_stance(Path(d), binding, name, drawing, bad)

    def test_coverage(self):
        lines, cells, errors = table(SOURCE, self.steps)
        self.assertFalse(errors)
        self.assertEqual(len(lines), len(COLUMNS)*2)
        self.assertEqual(cells["two", "rising"][0], ("one", "rising"))
        self.assertTrue(cells["one", "right"][2].reverse)
        for col, step in dict(forward=(0,.8), back=(0,-.8), left=(.8,0), right=(-.8,0)).items():
            _, move, motion = cells["one", col]
            art = draw(move, motion)["extras"]["slop_support"]
            root = art["root"][int(move.live[0]*4)]
            self.assertEqual((root[1], root[3]), step)
            self.assertEqual(root, [root[0], *art["root"][-1][1:]])

    def test_errors_still_list_every_cell(self):
        del self.steps["one"]["back"]
        self.steps["one"]["still"] = "fallback one landed"
        self.steps["two"]["forward"] = "absent.py"
        self.steps["two"]["left"] = "fallback two still"
        lines, _, errors = table(SOURCE, self.steps)
        self.assertEqual(len(lines), 2*len(COLUMNS))
        self.assertIn("two back", errors)
        self.assertNotIn("two left", errors)
        self.assertTrue(any("two left  fallback  two still (stationary)" in line for line in lines))
        self.assertIn("two forward", errors)
        self.assertTrue(any("cycle" in line for line in lines))

    def test_turn(self):
        for kind in ("spin", "flip", "corkscrew"):
            self.assertAlmostEqual(abs(rotation(kind, 7, 6, 8)[3]), 1)
            axis = (0, 0, 1) if kind == "spin" else (0, 1, 0)
            self.assertLess(sum(a*b for a,b in zip(axis, apply(rotation(kind, 3.5, 6, 8), axis))), -.99)
        early = rotation("spin", 1, 1, 6)
        self.assertAlmostEqual(sum(v*v for v in early), 1)

    def test_long_carry(self):
        lines, cells, errors = table(SOURCE, self.steps, dash=12)
        self.assertFalse(errors)
        self.assertEqual(cells["one", "forward"][2].step, (0, 12))
        self.assertTrue(any("outside old" in line for line in lines))

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_daggers(self):
        source = SOURCE.parents[1]/"trial/daggers/daggers.py"
        spec = runpy.run_path(str(source))
        steps = spec["steps"]
        _, cells, errors = table(source, steps, spec["dash"], spec["heavy"])
        self.assertFalse(errors)
        with tempfile.TemporaryDirectory() as d:
            compile_table(Path(d), [*steps, "heavy"], cells, responses=spec["responses"])
            data = Path(d)/DATA

            def read(name):
                return json.loads((data/(name+".json")).read_text())

            pair = read("dual/cut")
            self.assertFalse((data/"weapon").exists())
            for side in ("main", "off"):
                self.assertEqual(pair[side], {"moveset": "slop_combat:dagger"})
            calibration = read("calibration/dagger")
            self.assertEqual(calibration["base"], .55)
            for graph in ("cut", "heavy"):
                rules = read("profile/"+graph)["rules"]
                binding = rules["binding"]
                self.assertEqual(binding["main"], "sketch:dagger")
                self.assertEqual(binding["off"], binding["main"])
                self.assertEqual(binding["responses"]["perfect_dodge"]["node"], "heavy_roll")
                for key, node in read("graph/"+graph)["nodes"].items():
                    strokes = rules["nodes"][key]["blows"]
                    self.assertEqual(set(strokes), {b["id"] for b in node["blows"]})
                    for channel in rules["nodes"][key]["budget"]:
                        self.assertAlmostEqual(sum(b["share"][channel] for b in strokes.values()), 1)
                    if key != "tuck":
                        self.assertAlmostEqual(sum(b["damage"] for b in node["blows"]),
                                               min(10, node["ticks"]/12.5))
                    for blow in node["blows"]:
                        stroke = strokes[blow["id"]]
                        self.assertEqual(blow["track"], stroke["hand"])
                        self.assertIn(stroke["surface"], calibration["sections"])
            for side, key in (("right", "heavy_roll"), ("left", "heavy_roll_left")):
                self.assertEqual(binding["responses"]["perfect_dodge_"+side]["node"], key)
                dash = read("graph/heavy")["nodes"][key]
                self.assertEqual(dash["pass"]["side"], side)
                self.assertEqual(dash["pass"]["beside"], dict(offset=.7, tick=3, lane=.3))
                self.assertEqual(dash["blows"][0]["track"], "main" if side == "right" else "off")
                # A solid touching the floor ends its sweep even when the edge clears it.
                tracks = read("path/"+key)["tracks"]
                self.assertTrue({"hurt_pelvis", "hurt_chest", "hurt_head"} <= tracks.keys())
                for hand in ("main", "off"):
                    for t, x, y, z, *rotation in tracks[hand]:
                        if 1.25 <= t <= 5:
                            tip = apply(rotation, (0, 0, calibration["base"]))
                            self.assertGreater(min(y, y+tip[1]), .105, (key, hand, t))
                self.assertEqual({e["yield_at"] for e in rules["nodes"][key]["exits"]}, {6})
            light = read("graph/cut")["nodes"]
            for key, hands in (("left", ["main", "off"]), ("right", ["off", "main"])):
                self.assertEqual([b["track"] for b in light["s1_"+key]["blows"]], hands)
            self.assertEqual(len(light["s3_still"]["blows"]), 4)
            self.assertEqual(binding["responses"]["roll"]["node"], "tuck")
            self.assertEqual(light["tuck"]["ticks"], 8)
            self.assertEqual(read("manifest/cut")["support"]["sketch:dagger_placeholder"]["ticks"], 12)

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_sword_slice(self):
        source = SOURCE.parents[1]/"trial/sword/slice.py"
        spec = runpy.run_path(str(source))
        steps = spec["steps"]
        _, cells, errors = table(source, steps, spec["dash"], spec["heavy"])
        self.assertFalse(errors)
        with tempfile.TemporaryDirectory() as d:
            compile_table(Path(d), [*steps, "heavy"], cells, spec.get("landing", "landed"),
                          spec["tap"], balance=spec["balance"])
            data = Path(d)/DATA
            graph = json.loads((data/"graph/cut.json").read_text())["nodes"]
            rules = json.loads((data/"profile/cut.json").read_text())["rules"]
            self.assertEqual(len(graph), 33)
            stance = (Path(d)/"assets/sketch/slop_combat/animation/cut.json").read_bytes()
            manifest = json.loads((data/"manifest/cut.json").read_text())
            self.assertEqual(manifest["stance_sha256"], sha256(stance).hexdigest())
            self.assertEqual(manifest["stance"], "sketch:cut")
            self.assertEqual(rules["binding"]["stance"], manifest["stance"])
            for pose in ("ready", "fight", "sprint", "block", "perfect"):
                self.assertEqual(json.loads(stance)[pose]["empty_arm"], list(OFF_HAND))
                self.assertEqual(json.loads(stance)[pose]["empty_swing"], [3, 10, 18])
            visits = list(route(Path(d), ["s1_still", "s2_still", "heavy_rising"]))
            self.assertEqual(float(visits[0][1]), 2)
            self.assertEqual(float(visits[0][2]), 10)
            self.assertEqual(float(visits[1][1]), 0)
            self.assertEqual(float(visits[1][2]), 9)
            with self.assertRaisesRegex(ValueError, "no exit"):
                list(route(Path(d), ["s1_still", "s3_still"]))
            with self.assertRaisesRegex(ValueError, "cannot skip the first standing cut"):
                compile_table(Path(d), [*steps, "heavy"], cells, tap=5.75)
            self.assertEqual(rules["openers"][-1]["target"]["entry"], "tap")
            art = json.loads((data/"support/s1_still.json").read_text())["art"]
            self.assertEqual(art["entries"], {"catch": 0, "tap": 2})
            self.assertTrue(all(e["target"]["entry"] == "catch"
                                for node in rules["nodes"].values() for e in node["exits"]))
            # The held press has its own graph. It answers by column and ends the phrase.
            strong = json.loads((data/"graph/heavy.json").read_text())["nodes"]
            held = json.loads((data/"profile/heavy.json").read_text())["rules"]
            style = json.loads((data/"moveset/cut.json").read_text())["moves"]
            self.assertEqual(style, dict(light="sketch:cut", heavy="sketch:heavy"))
            self.assertEqual(len(strong), 11)
            self.assertEqual(held["binding"]["stance"], manifest["stance"])
            self.assertEqual(held["binding"]["required"], ["sketch:cut", "sketch:heavy"])
            for when, clip in (("rising", "heavy_rising"), ("crouch", "heavy_crouch")):
                target = next(c for c in held["openers"] if c["when"] == [when])["target"]
                self.assertEqual(target["graph"], "sketch:heavy")
                self.assertEqual(strong[target["node"]]["clip"], "sketch:"+clip)
            after = held["nodes"]["heavy_crouch"]["exits"]
            self.assertEqual({e["target"]["node"] for e in after if e["on"] == "light"},
                             {"s1_"+c for c in COLUMNS})
            cross = [e for e in rules["nodes"]["s2_still"]["exits"] if e["on"] == "heavy"]
            self.assertEqual(next(e for e in cross if e["when"] == ["rising"])["target"],
                             dict(graph="sketch:heavy", node="heavy_rising", entry="catch"))
            choices = rules["openers"]
            for when, node, clip, leave in [
                    ("rising", "s1_rising", "s1_rising", 6.75),
                    ("landed", "s2_landed", "s1_landed", 7.75),
                    ("crouch", "s3_crouch", "s3_crouch", 8.5),
                    ("rising", "s1_rising", "s1_rising", 6.75)]:
                target = next(c for c in choices if c["when"] == [when])
                self.assertEqual(target["target"]["node"], node)
                self.assertEqual(graph[node]["clip"], "sketch:"+clip)
                choices = [e for e in rules["nodes"][node]["exits"] if e["on"] == "light"]
                for choice in choices:
                    self.assertEqual(choice["open"], graph[node]["blows"][0]["at"][1])
                    self.assertEqual(choice["yield_at"], leave)
                    self.assertLess(leave, graph[node]["ticks"])

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_bundle(self):
        _, cells, _ = table(SOURCE, self.steps)
        with tempfile.TemporaryDirectory() as d:
            compile_table(Path(d), list(self.steps), cells,
                          entries={("s1_forward", "s2_forward"): 3, ("s2_forward", "s1_still"): 1.5})
            visits = list(route(Path(d), ["s1_forward", "s2_forward", "s1_still"]))
            self.assertEqual([float(start) for _, start, _ in visits], [0, 3, 1.5])
            data = Path(d)/DATA
            graph = json.loads((data/"graph/cut.json").read_text())["nodes"]
            rules = json.loads((data/"profile/cut.json").read_text())["rules"]
            self.assertEqual(rules["openers"][-1]["target"]["entry"], "catch")
            self.assertEqual(graph["s1_rising"]["clip"], graph["s2_rising"]["clip"])
            self.assertNotEqual(graph["s1_left"]["clip"], graph["s1_right"]["clip"])
            for row, choices in [(1, rules["openers"]), (2, rules["nodes"]["s1_left"]["exits"]),
                                 (1, rules["nodes"]["s2_rising"]["exits"])]:
                self.assertEqual([c["target"]["node"] for c in choices],
                                 [f"s{row}_{col}" for col in COLUMNS])
                self.assertEqual([c["when"] for c in choices], [[c] for c in COLUMNS[:-1]]+[[]])

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_helpers(self):
        move = Move(cut(6, 7, 14), (6, 8), {})
        low = replace(move, keys=cut(6, 7, 14, "coil", "reap"))
        samples = [(move, motion) for motion in (spin(), flip(), corkscrew(), lunge(), drag(6))]
        for sample, motion in samples+[(low, low_sweep(6, 7))]:
            with self.subTest(motion=motion), tempfile.TemporaryDirectory() as d:
                export(Path(d), sample, motion)
                java("Preview", d, "false", "", str(CALIBRATION["base"]))
