"""The wheel is one path of the head: out and up, once round in the air, down behind with the fall
and through at knee height."""
import json
from math import atan2, degrees, hypot
from pathlib import Path
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply
from kit.hammer import CENTER
from kit.hammer_check import source_rows
from kit.hammer_exchange import add

FOLDER = ART/"trial/hammer/wheel"


class WheelTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = json.loads((FOLDER/"cuts.json").read_text())["wheel"]
        cls.clip = json.loads((FOLDER/"wheel.gltf").read_text())
        cls.rows = list(source_rows(cls.clip, 4))

    def head(self, row):
        grip = row["hammer"]
        return add(add(row["travel"], grip[:3]), apply(grip[3:], (0, 0, CENTER)))

    def test_marks(self):
        events, flight = self.spec["events"], self.spec["flight"]
        first, last, contact = events["danger"]
        landing = events["markers"]["landing"]
        self.assertEqual(landing, round(flight["landing"]*4))
        self.assertLess(flight["apex"], flight["fall"])
        self.assertLess(flight["fall"], flight["landing"])
        # The blow belongs to the landing: it cannot land before the feet.
        self.assertLessEqual(landing, first)
        self.assertTrue(first <= contact <= last)
        self.assertGreater(events["yield"], last)

    def test_node_carries_the_fighter(self):
        for row in self.clip["extras"]["slop_support"]["root"]:
            self.assertFalse(any(row[1:4]))

    def test_one_way_round(self):
        """The head never turns back, and passes the front twice: once high, once at the knee."""
        turn, before, heights = 0, None, []
        for row in self.rows:
            across, up, forward = self.head(row)
            angle = degrees(atan2(across, forward))
            if before is not None:
                step = (angle-before+180) % 360-180
                self.assertGreater(step, -.5)
                if (turn+step) // 360 > turn // 360 or (turn < 0 <= turn+step):
                    heights.append(up)
                turn += step
            else:
                turn = angle
            before = angle
            self.assertLess(up, 2.6)
            self.assertGreater(hypot(across, forward), 1.0)
        self.assertEqual(len(heights), 2)
        self.assertGreater(heights[0], 1.2)
        self.assertLess(heights[1], .8)

    def test_sweep_is_low_at_contact(self):
        contact = self.spec["events"]["danger"][2]
        _, up, forward = self.head(self.rows[contact])
        self.assertLess(up, .8)
        self.assertGreater(forward, 1.0)
        for row in self.rows[contact:]:
            self.assertLess(self.head(row)[1], 1.0)


if __name__ == "__main__":
    unittest.main()
