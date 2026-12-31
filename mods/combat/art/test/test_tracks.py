"""Independent action tracks leave one shared support and gameplay clock."""
from dataclasses import replace
from pathlib import Path
import runpy
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit import Motion, draw
from kit.export import fragments
from kit.twin import body, hand, phrase


class Tracks(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.demo = runpy.run_path(str(ART/"trial/tracks/crossing.py"))
        cls.move = cls.demo["move"]
        cls.motion = cls.demo["motion"]

    def test_union_and_ownership(self):
        rear, lead = self.demo["rear"], self.demo["lead"]
        keys = phrase(2, [body(0), body(2, "pass", twist=20)],
                      [hand(0, *rear), hand(.6, rear[0], (66, 2)), hand(2, *rear)],
                      [hand(0, *lead), hand(2, *lead)], self.demo["guard"],
                      legs=[body(0), body(1, "wind", height=5), body(2)])
        at = {k.tick: k.changes for k in keys}
        self.assertEqual((66, 2), at[.6]["blade"])
        self.assertEqual(lead[1], at[.6]["twin"])
        self.assertEqual(6, at[.6]["twist"])
        self.assertEqual(8.75, at[.5]["height"])

    def test_route_through_the_air_and_mirror(self):
        for reverse in (False, True):
            motion = replace(self.motion, reverse=reverse)
            art = draw(self.move, motion)["extras"]["slop_support"]
            graph, _ = fragments(self.move, art, motion)
            node = graph["nodes"]["cut"]
            heights = dict(node["lift"])
            self.assertEqual(.3, heights[23])
            self.assertEqual(-1 if reverse else 1, node["step"][76][1])
            for row, (tick, x, y, z) in zip(art["root"], node["step"], strict=True):
                self.assertEqual(0, y)
                self.assertEqual(row[:4], [tick, x, heights.get(tick, 0), z])
            self.assertEqual("main" if reverse else "off", node["blows"][0]["track"])

    def test_reject_conflicting_or_incomplete_route(self):
        for motion in (replace(self.motion, lift=((0, 1),)),
                       Motion(route=self.motion.route[:-1])):
            with self.assertRaisesRegex(ValueError, "route"):
                draw(self.move, motion)
