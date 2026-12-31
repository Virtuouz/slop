"""Exercise the shot comparison on known changes, independent of any footage."""
from pathlib import Path
import random
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from compare import align, energy, events, foreground, ground, score, timing


class CompareTest(unittest.TestCase):
    def test_delayed_and_stretched_pair(self):
        # The reference samples every sixth picture, the take every fifth.
        levels = [0]*61
        for index, delta in ((6, 20), (18, 65), (29, 7), (36, 50), (52, 25)):
            for i in range(index, len(levels)):
                levels[i] += delta
        take = [bytes([v]*12) for v in levels[::5]]
        # Interpolate at the reference clock as a linear fade between samples.
        ref = [bytes([int(take[i//5][0]*(1-i%5/5)+take[(i+4)//5][0]*(i%5/5))]*12)
               for i in range(0, 61, 6)]
        offset, speed, corr = align(energy(ref), energy([take[0]]*3+take+[take[-1]]*4),
                                    range(7), [i/100 for i in range(80, 121)], 0)
        self.assertEqual((offset, speed), (3, 1.2))
        self.assertGreater(corr, .99)

    def test_no_motion_or_short_take(self):
        self.assertEqual(align([0]*8, [0]*12, range(5), [.9, 1], 2), (2, 1, None))
        with self.assertRaisesRegex(ValueError, "no complete"):
            align([1]*10, [1]*8, range(2), [1], 0)
        still = (20, 20, [bytes(1200)]*4)
        self.assertIsNone(score(still, still, 30)["percent"])

    def test_mask_translation_and_uniform_scale(self):
        def box(x, size):
            frame = bytearray(40*40*3)
            for y in range(10, 10+size):
                start = (y*40+x)*3
                frame[start:start+size*3] = bytes([255, 0, 0])*size
            return foreground(frame, bytes(len(frame)), 40, 40)

        small, light = box(5, 4)
        large, _ = box(17, 8)
        self.assertEqual(light, [16*255, 0, 0])
        self.assertTrue(small)
        self.assertEqual(small, large)

    def test_too_few_ground_steps_do_not_earn_full_credit(self):
        rng = random.Random(1000)
        texture = bytes(rng.randrange(256) for _ in range(32*32*3))
        shot = (32, 32, [texture]*3+[bytes(len(texture))]*10)
        report = score(shot, shot, 30)
        self.assertEqual(report["tracked_steps"], 2)
        self.assertIsNone(report["parts"]["camera"])
        self.assertEqual(report["percent"], 100)

    def test_ground_and_cut(self):
        rng = random.Random(1000)
        texture = bytes(rng.randrange(256) for _ in range(64*64))
        self.assertEqual(ground(texture, texture[-2:]+texture[:-2], 64, 64), (2/64, 0))
        a = events([0, 0, 50, 0, 0, 0, 4, 0], 20)
        self.assertEqual(a, {"cuts": [3], "peaks": [7]})
        self.assertEqual(timing(a, a), 100)
        self.assertEqual(timing(a, {"cuts": [4], "peaks": []}), 37.5)
