"""Exercise the object rig independently of any desktop editor."""
from math import dist
from pathlib import Path
from struct import pack_into
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import Y, mul
from kit import Motion, Move, cut, draw
from kit.interchange import buffer, flatten, same_side, sample, save, scene, tracks


def channels(doc, index=0):
    return tracks(doc, buffer(doc), doc["animations"][index])


class ExchangeTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        motion = Motion((0, 1.35), lean=6)
        move = Move(cut(4, 5.5, 14, lean=32, blade=(-6, 0)), (4, 7),
                    {"forward": motion}, {"rush": 4})
        cls.source = draw(move, motion)

    def test_round_trip(self):
        rig = scene(self.source)
        self.assertEqual(len(rig["meshes"]), 12)
        self.assertEqual(rig["scenes"][0]["nodes"], [0])
        restored = flatten(self.source, rig)
        self.assertEqual(restored["extras"], self.source["extras"])
        self.assertEqual(channels(restored, 1), channels(self.source, 1))
        after = channels(restored)
        for key, (clock, values, _) in channels(self.source).items():
            self.assertEqual(clock, after[key][0])
            for a, b in zip(values, after[key][1]):
                self.assertLess(dist(a, same_side(a, b) if len(a) == 4 else b), 1e-6, key)

    def test_blade_inherits_shoulder_edit(self):
        rig = scene(self.source)
        data = buffer(rig)
        _, values, offsets = channels(rig)["arm_r", "rotation"]
        pack_into("<4f", data, offsets[16], *mul(Y(40), values[16]))
        save(rig, data)
        after = channels(flatten(self.source, rig))
        for key, (_, old, _) in channels(self.source).items():
            a, b = old[16], after[key][1][16]
            change = dist(a, same_side(a, b) if len(a) == 4 else b)
            if key[0] in ("arm_r", "blade_r"):
                self.assertGreater(change, .3)
            else:
                self.assertLess(change, 1e-6)

    def test_short_arc_even_with_reversed_sign(self):
        q = sample(([0, 1], [Y(0), Y(-240)], []), .25, True)
        self.assertLess(dist(q, Y(30)), 1e-6)

    def test_refuse_changed_rig_and_unbaked_curve(self):
        rig = scene(self.source)
        rig["nodes"][-1]["translation"] = [0, 0, 0]
        with self.assertRaisesRegex(ValueError, "blade_r.*pivot"):
            flatten(self.source, rig)
        rig["animations"][0]["samplers"][0]["interpolation"] = "CUBICSPLINE"
        with self.assertRaisesRegex(ValueError, "LINEAR"):
            flatten(self.source, rig)
