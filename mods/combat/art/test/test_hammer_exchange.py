"""Exercise the converter without Blender or a Java classpath."""
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, mul
from kit import IDENTITY, ZERO
from kit.hammer_check import source_rows
from kit.hammer_exchange import JOINTS, PROBES, angle, branches, convert, timeline


def marks():
    return {"supports": [["left_heel", 0, 2, "pivot"]], "entries": {"catch": 0},
            "danger": [1, 2, 1.5], "yield": 3, "patches": {"edge": ["rim", 1, 2]},
            "markers": {"main_half_turn": 0, "launch": 2, "landing": 4}}


def sample(i):
    row = {name: [*ZERO, *IDENTITY] for name in JOINTS+PROBES}
    row["travel"][2] = i/4
    row["hips"][:3] = [0, i/8, i/4]
    row["arm_r"][3:] = Y(45)
    row["elbow_r"][3:] = mul(Y(45), X(-70))
    row["wrist_r"] = [*ZERO, *mul(row["elbow_r"][3:], Z(10))]
    row["hammer"] = [0, 1, i/4, *Z(90*i)]
    row["main"][:3] = [0, 1, i/4+i/16]
    row["off"][:3] = [.2, 1, i/4+.5]
    return row


class HammerExchangeTest(unittest.TestCase):
    def test_root_spin_grips_and_local_joints(self):
        rows = [sample(i) for i in range(5)]
        move, _, art = timeline(marks(), 1, lambda f: f/4)
        states = branches(rows, 4, art, move.leave)
        self.assertEqual(states["catch"]["support"], ["left_heel"])
        self.assertEqual(states["yield"]["velocity"]["travel"], [0, 0, 1])
        doc = convert(rows, 4, art)
        for i, row in enumerate(source_rows(doc, 4)):
            self.assertEqual(row["travel"][2], i/4)
            self.assertEqual(row["hips"][2], 0)
            self.assertAlmostEqual(row["hips"][1]*.9375, i/8)
            self.assertLess(angle(row["elbow_r"][3:], X(-70)), 1e-5)
            self.assertLess(angle(row["wrist_r"][3:], Z(10)), 1e-5)
            self.assertLess(angle(row["hammer"][3:], Z(i*90)), 1e-5)
            self.assertAlmostEqual(row["main"][2], i/16)
            self.assertAlmostEqual(row["off"][0], .2)

    def test_main_grip_is_also_a_path_track(self):
        rows = [sample(i) for i in range(5)]
        _, _, art = timeline(marks(), 1, lambda f: f/4)
        doc = convert(rows, 4, art, shaft_grip=True)
        for i, row in enumerate(source_rows(doc, 4)):
            self.assertAlmostEqual(row["track_main_grip"][2], i/16)
        rows[2]["main"][0] = .1
        with self.assertRaisesRegex(ValueError, "main fist off shaft"):
            convert(rows, 4, art, shaft_grip=True)

    def test_retime_every_event(self):
        move, _, art = timeline(marks(), 3, lambda f: .75*f)
        self.assertEqual(move.spans[0].mark, 1.125)
        self.assertEqual(move.leave, 2.25)
        self.assertEqual(art["cosmetic"]["free_edge"], 1.5)
        self.assertEqual(art["spans"][-1]["mode"], "release")
        self.assertEqual(art["spans"][-1]["to"], 3)
        for change in ({"yield": 1}, {"danger": [1, 2, 3]}, {"entries": {"catch": 5}},
                       {"patches": {"edge": ["bad", 1, 2]}}):
            with self.assertRaises(ValueError):
                timeline(marks() | change, 3, lambda f: .75*f)

    def test_bad_axes_and_undersampling(self):
        for name, q in (("travel", Y(1)), ("knee_r", Z(10)), ("hammer", Z(180))):
            rows = [sample(i) for i in range(5)]
            rows[1][name][3:] = q
            with self.assertRaisesRegex(ValueError, name):
                convert(rows, 4, {})
