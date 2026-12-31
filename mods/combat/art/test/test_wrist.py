"""Third-person wrist tracks and the arm directions that opt into them."""
from pathlib import Path
import runpy
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply, arm, mul
from kit import Motion, Move, draw, held, key


class WristTest(unittest.TestCase):
    def test_contact(self):
        move = runpy.run_path(str(ART/"test/wrist_cut.py"))["move"]
        hit = move.poses(Motion())[3]
        upper, elbow, sword = arm(14, [(14, *hit.arm, *hit.blade, 0)], wrist=hit.wrist)
        along = apply(mul(upper, elbow), (0, 1, 0))
        for a, b in zip(along, apply(sword, (0, 0, 1))):
            self.assertAlmostEqual(a, b)
        self.assertEqual(hit.arm, held(14, hand=(0, 0, 0), plane=0,
                                       blade=hit.blade, wrist=hit.wrist).changes["arm"])

    def test_optional_per_hand(self):
        def tracks(**changes):
            move = Move((key(0, "guard"), key(4, "cross", **changes), key(9, "guard")),
                        (3, 5), {"still": Motion()})
            return {n["name"] for n in draw(move, Motion())["nodes"] if "wrist" in n["name"]}

        self.assertEqual(tracks(), set())
        self.assertEqual(tracks(wrist=(90, 0, 0)), {"wrist_r"})
        self.assertEqual(tracks(off_wrist=(0, 50, 10)), {"wrist_l"})
        with self.assertRaisesRegex(ValueError, "wrist needs"):
            tracks(wrist=(0, float("nan"), 0))
