"""Movement routing and the six full-body studies."""
from dataclasses import replace
import json
from pathlib import Path
import runpy
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import apply
from kit import (CALIBRATION, Move, corkscrew, cut, drag, draw, flip, low_sweep,
                 lunge, rotation, spin)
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
        self.assertIn("two left", errors)
        self.assertIn("two forward", errors)
        self.assertTrue(any("cycle" in line for line in lines))

    def test_turn(self):
        for kind in ("spin", "flip", "corkscrew"):
            self.assertAlmostEqual(abs(rotation(kind, 7, 6, 8)[3]), 1)
            axis = (0, 0, 1) if kind == "spin" else (0, 1, 0)
            self.assertLess(sum(a*b for a,b in zip(axis, apply(rotation(kind, 3.5, 6, 8), axis))), -.99)
        with self.assertRaisesRegex(ValueError, "late"):
            rotation("spin", 1, 1, 6)

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_bundle(self):
        _, cells, _ = table(SOURCE, self.steps)
        with tempfile.TemporaryDirectory() as d:
            compile_table(Path(d), list(self.steps), cells)
            data = Path(d)/DATA
            graph = json.loads((data/"graph/cut.json").read_text())["nodes"]
            rules = json.loads((data/"profile/cut.json").read_text())["rules"]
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
