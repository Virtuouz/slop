"""The drawing has a height. The support path starts where the fighter is."""
from dataclasses import replace
from pathlib import Path
import runpy
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit import draw
from kit.export import fragments


class ArcTest(unittest.TestCase):
    def test_arc_roots(self):
        move = runpy.run_path(str(ART/"trial/arcs/wheel.py"))["move"]
        drop = move.versions["drop"]
        travel = replace(drop, lift=(), relative=False,
                         travel=((0, 1.25, 0), (4, .45, 1), (17.25, .25, 4)))
        for motion in (drop, travel, move.versions["hop"]):
            art = draw(move, motion)["extras"]["slop_support"]
            graph, _ = fragments(move, art, motion)
            node = graph["nodes"]["cut"]
            lift = motion.lift or tuple((t, y) for t, y, _ in motion.travel)
            self.assertEqual(node["lift"], lift)
            self.assertTrue(all(y == 0 for t, x, y, z in node["step"]))
            heights = {t: y for t, x, y, *_ in art["root"]}
            for tick, height in lift:
                self.assertAlmostEqual(heights[tick], height-lift[0][1])
            self.assertAlmostEqual(heights[17.25], lift[-1][1]-lift[0][1])
