"""The stand uses the same clock for travel, echo and attack release."""
import sys
import unittest
from math import hypot
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from kit.roll import report
from trial.evade import bake_evades, drawings


class EvadeTest(unittest.TestCase):
    def test_rehearsal(self):
        files = {}
        bake_evades(Path(), files.__setitem__)
        targets = dict(back=(10, 3.5), forward=(18, 4.5), right=(8, 1.78), left=(6, 3.84))
        for m in drawings():
            way = m.roll.way
            with self.subTest(way=way):
                extra = files[Path("evade_"+way+".gltf")]["extras"]
                move, art = extra["slop_roll"], extra["slop_support"]
                leave, distance = targets.pop(way)
                self.assertEqual(move["leave"], leave)
                self.assertLess(art["cosmetic"]["afterimage"], leave)
                self.assertEqual(move["exits"], ["after roll"])
                self.assertEqual(move["step"], [r[:4] for r in art["root"]])
                self.assertAlmostEqual(hypot(*m.travel()), distance, delta=.02)
                for ok, note in report(m):
                    if note.startswith(("lowest corner", "main fist closed", "point of the blade")):
                        self.assertTrue(ok, note)
        self.assertFalse(targets)
