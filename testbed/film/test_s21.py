import unittest

from s21 import ECHOES, HOOK, STEPS, curve, drawing, knight, runner, tick
from kit import PIXEL
from kit.haft import nearest, slerp
from math import dist


class TwoSlips(unittest.TestCase):
    def test_two_origins_survive_the_whips(self):
        clip = drawing(runner(), echoes=ECHOES)["clip"]
        a, b = clip["remnants"]
        self.assertLess(b["start"], a["end"])
        hips = clip["tracks"]["hips"]
        for frame, x, z in ((1926, 0, 0), (1950, 3.5, 1.25), (1967, .45, -1.25)):
            row = min(hips, key=lambda k: abs(k[0]-tick(frame)))
            self.assertAlmostEqual(dist((0, 0), (x, z)), dist((0, 0), row[1:4:2])*PIXEL, places=3)
        for frame in (1927, 1951):
            self.assertGreater(dist(curve(frame-1, STEPS)[:2], curve(frame, STEPS)[:2]), 3)

    def test_packed_sweep_preserves_the_hook(self):
        figure, props = knight()
        source = figure.tracks["blade_r"]
        keys = drawing((figure, props))["clip"]["tracks"]["blade_r"]
        i = 0
        for key in source:
            while i+2 < len(keys) and keys[i+1][0] < key[0]:
                i += 1
            a, b = keys[i:i+2]
            q = slerp(a[4:], nearest(a[4:], b[4:], False), (key[0]-a[0])/(b[0]-a[0]))
            self.assertLess(dist(q, nearest(q, key[4:], False)), .0041)
        self.assertGreater(curve(1931, HOOK)[0]-curve(1927, HOOK)[0], 180)
        self.assertLess(curve(1956, HOOK)[0]-curve(1952, HOOK)[0], -180)


if __name__ == "__main__":
    unittest.main()
