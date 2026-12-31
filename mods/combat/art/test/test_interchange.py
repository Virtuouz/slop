"""Exercise the object rig independently of any desktop editor."""
from math import dist
from pathlib import Path
from struct import pack_into
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, mul
from deviation import landmarks, roll, sword
from kit import Motion, Move, cut, draw, key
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

    def test_waist_carries_both_shoulders_and_wrist_turns_about_grip(self):
        move = Move((key(0, "guard"), key(4, "cross", waist=(15, 56, 0),
                                         wrist=(70, 12, 0), off_wrist=(8, 14, 30)),
                     key(8, "guard")), (3, 5), {})
        source = draw(move, Motion())
        rig = scene(source)
        restored = channels(flatten(source, rig))
        for name, (_, values, _) in channels(source).items():
            for a, b in zip(values, restored[name][1], strict=True):
                self.assertLess(dist(a, same_side(a, b) if len(a) == 4 else b), 1e-6, name)

        def edit(joint):
            data = buffer(rig)
            _, keys, offsets = channels(rig)[joint, "rotation"]
            pack_into("<4f", data, offsets[16], *mul(keys[16], X(35)))
            save(rig, data)
            return channels(flatten(source, rig))

        def change(before, after, joint):
            a = before[joint, "rotation"][1][16]
            b = after[joint, "rotation"][1][16]
            return dist(a, same_side(a, b))

        bent = edit("waist")
        for name in ("chest", "arm_r", "arm_l", "blade_r"):
            self.assertGreater(change(restored, bent, name), .25)
        for name in ("hips", "wrist_r", "wrist_l"):
            self.assertLess(change(restored, bent, name), 1e-6)
        hand, point = next(sword(rig, None, [4]))
        flexed = edit("wrist_r")
        self.assertGreater(change(bent, flexed, "blade_r"), .25)
        self.assertLess(change(bent, flexed, "elbow_r"), 1e-6)
        grip, tip = next(sword(rig, None, [4]))
        self.assertLess(dist(hand, grip), 1e-6)
        self.assertGreater(dist(point, tip), .05)

    def test_roll_moves_only_the_crossguard_probe(self):
        rig = scene(self.source)
        before = next(landmarks(rig, None, [4]))
        data = buffer(rig)
        _, values, offsets = channels(rig)["blade_r", "rotation"]
        pack_into("<4f", data, offsets[16], *mul(values[16], Z(90)))
        save(rig, data)
        after = next(landmarks(rig, None, [4]))
        for key in ("left", "right", "grip", "tip"):
            self.assertLess(dist(before[key], after[key]), 1e-6)
        self.assertGreater(dist(before["guard"], after["guard"]), .25)
        self.assertAlmostEqual(roll(before, after), 90, places=4)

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
