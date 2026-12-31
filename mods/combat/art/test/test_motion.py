"""Motion is descriptive. Check units and frames, never the quality of a drawing."""
from pathlib import Path
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import X, Y, Z, mul
from motion import above, change, measure, twist, visits


class MotionTest(unittest.TestCase):
    def test_roll_follows_the_moving_haft(self):
        q = mul(X(135), Y(70))
        self.assertAlmostEqual(twist(q, mul(q, X(80))), 0)
        end = mul(q, mul(Y(40), Z(-85)))
        self.assertAlmostEqual(twist(q, end), -85)
        self.assertAlmostEqual(twist(q, tuple(-x for x in end)), -85)
        self.assertAlmostEqual(twist(Z(179), Z(-179)), 2)

    def test_stationary_direction_and_floor_crossing(self):
        self.assertEqual(change((0, 0, 0), (0, 2, 0)), (2, None))
        self.assertEqual(above(0, 0), 0)
        self.assertEqual(above(-1, 3), .75)
        self.assertEqual(above(2, 0), 1)

    def test_speed_does_not_include_join_gap(self):
        def point(t, x, y, z, reach):
            return [t, x+reach, y+1, z, x, y+.6, z, x, y, z, *Z(0)]
        first = [point(0, 0, 0, 0, 1), point(.125, .125, 0, 0, 1)]
        second = [point(3, 0, 0, 2, 4), point(3.125, 0, .25, 2, 4)]
        plant = [dict(mode="plant", **{"from": 0, "to": .125})]
        (_, a), (_, b) = measure([("a", (first, plant)), ("b", (second, []))])
        self.assertEqual(b[0]["free"], .125)
        self.assertEqual(a[0]["accel"], 8)
        self.assertEqual(b[0]["head_gap"], 3)
        self.assertEqual(b[0]["head_delta"], 1)
        self.assertEqual(b[0]["head_angle"], 90)
        self.assertEqual(b[0]["hips_angle"], 90)
        self.assertEqual(b[0]["travel"], .125)
        self.assertEqual(b[0]["hang"], .125)
        self.assertEqual(b[0]["tick"], .25)

    def test_pickups_and_last_recovery(self):
        source = ART/"trial/hammer/slice.py"
        a, b, c = visits(source, ["one still", "two still@3", "three still@1.5"])
        self.assertEqual(a.stop, a.move.leave)
        self.assertEqual((b.start, c.start), (3, 1.5))
        self.assertEqual(c.stop, c.move.keys[-1].tick)
        with self.assertRaises(ValueError):
            list(visits(source, ["one still@1.1"]))

    def test_default_entries_follow_the_route(self):
        source = ART/"trial/hammer/slice.py"
        chain = ["one still", "two still", "three still"]
        self.assertEqual([v.start for v in visits(source, chain)], [0, 3, 1.5])
        self.assertEqual(list(visits(source, ["one sprint", "two still"]))[1].start, 0)
        self.assertEqual(list(visits(source, ["one still", "two still@0"]))[1].start, 0)
        self.assertEqual(next(visits(ART/"trial/sword/slice.py", ["one still"])).start, 2)
