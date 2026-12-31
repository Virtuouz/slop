"""The middle joint is optional throughout a drawing."""
from math import radians, sin
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z
from kit import Motion, Move, draw, key
from kit.spine import down


class SpineTest(unittest.TestCase):
    def test_a_bank_moves_both_shoulders(self):
        for side in (-1, 1):
            x, y, z = down(X(0), Z(side*60), Y(0))
            self.assertAlmostEqual(x, -side*2*sum(
                sin(radians(a)) for a in (7.5, 22.5, 37.5, 52.5)))
            self.assertLess(y, 12)
            self.assertEqual(z, 0)
        self.assertEqual(down(Y(0), Y(90), Y(-30)), (0, 12, 0))

    def test_only_opted_in_moves_get_a_waist(self):
        move = Move((key(0, "guard"), key(2, "cross"), key(4, "guard")), (1, 3), {})

        def names(motion):
            return [node["name"] for node in draw(move, motion)["nodes"]]

        self.assertNotIn("waist", names(Motion()))
        edit = {2: dict(waist=(32, -24, 8))}
        self.assertEqual(names(Motion(reverse=True, edits=edit)).count("waist"), 1)
        with self.assertRaisesRegex(ValueError, "waist needs 3"):
            names(Motion(edits={2: dict(waist=(1, 2))}))

    def test_turn_keeps_the_grip_on_a_bent_trunk(self):
        from math import dist
        from kit import Attitude, Turn
        from kit.turn import _pivot

        joints = dict(hips=(Y(20), (0, 0, 0)), waist=Z(32), chest=X(-41),
                      arm_r=X(-80), elbow_r=X(-32), wrist_r=Y(40))
        before = _pivot(joints, "hand_r")
        Turn((Attitude(0, pitch=90),), "hand_r").body(joints, 0)
        x, y, z = joints["hips"][1]
        after = _pivot(joints, "hand_r")
        self.assertLess(dist(before, (after[0]+16*x, after[1]-16*y, after[2]-16*z)), 1e-6)
        self.assertEqual(joints["wrist_r"], Y(40))
