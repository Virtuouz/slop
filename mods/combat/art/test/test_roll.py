"""The roll kit: planted hands and feet hold, mirrors are mirrors, the files say what was drawn."""
import sys
from math import hypot
from pathlib import Path
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from kit.roll import BASE, NEAR, PER_TICK, export, report, solved  # noqa: E402
from rolls import dagger, daggers, sword  # noqa: E402

ALL = dagger.rolls | sword.rolls | daggers.rolls


class RollTest(unittest.TestCase):
    def test_a_planted_hand_stays_where_it_came_down(self):
        s = solved(sword.FORWARD)
        spots = [s.named(i/PER_TICK, "hand_l") for i in range(2*PER_TICK, round(2.5*PER_TICK)+1)]
        for x, y, z in spots:
            self.assertAlmostEqual(x, spots[0][0], places=6)
            self.assertAlmostEqual(z, spots[0][2], places=6)
            self.assertLess(abs(y), 2.6)

    def test_a_brushing_hand_holds_nothing_and_stays_over_the_floor(self):
        s = solved(dagger.LEFT)
        self.assertTrue(all(d is None for d in s.drivers[round(3.5*PER_TICK):round(4.75*PER_TICK)]))
        self.assertGreater(min(s.named(t/PER_TICK, "hand_l")[1] for t in range(28, 39)), 0)
        self.assertGreater(max(h[1] for h in s.hips), 24)

    def test_nothing_goes_under_the_floor_by_more_than_the_known_keys(self):
        for name, roll in ALL.items():
            rows = [words for ok, words in report(solved(roll)) if "lowest corner" in words]
            self.assertGreater(float(rows[0].split()[2]), -2.5, name)

    def test_every_roll_is_near_the_base_and_goes_its_way(self):
        for name, roll in ALL.items():
            s = solved(roll)
            self.assertLessEqual(abs(roll.end/BASE["ticks"]-1), NEAR, name)
            self.assertLessEqual(abs(hypot(*s.travel())/BASE["distance"]-1), NEAR, name)
            ok, words = report(s)[1]
            self.assertTrue(ok, name+": "+words)

    def test_left_and_right_of_a_pair_are_mirrors(self):
        left, right = (solved(daggers.rolls[name]) for name in ("daggers left", "daggers right"))
        for a, b in zip(left.hips, right.hips):
            self.assertAlmostEqual(a[0], -b[0], places=6)
            self.assertAlmostEqual(a[1], b[1], places=6)

    def test_the_file_says_what_was_drawn(self):
        s = solved(dagger.LEFT)
        drawing, data = export(s, "slop_combat:roll/dagger_left")
        self.assertEqual(data["ticks"], 9)
        self.assertEqual(data["step"][0][1:], [0, 0, 0])
        self.assertEqual(len(data["step"]), 37)
        self.assertEqual(data["air"], [[2.125, 6.0]])
        self.assertEqual(data["brushes"], [{"point": "hand_l", "from": 3.5, "to": 4.75}])
        self.assertEqual(data["strokes"][0]["at"], [3, 5.5])
        self.assertEqual({a["name"] for a in drawing["animations"]}, {"body", "own"})
        self.assertIn("blade_r", [n["name"] for n in drawing["nodes"]])
        self.assertNotIn("blade_l", [n["name"] for n in drawing["nodes"]])

    def test_a_backward_tumble_is_the_forward_one_run_backwards(self):
        s = solved(sword.rolls["sword back"])
        self.assertLess(s.travel()[1], -2.5)


if __name__ == "__main__":
    unittest.main()
