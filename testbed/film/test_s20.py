"""Check the actual figure keys handed to the stage."""
import math
import unittest

import s20


class HighDive(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.keys = {joint: {1690+round(1.5*k[0]): k[1:] for k in track}
                    for joint, track in s20.knight().tracks.items()}

    def test_reveal(self):
        for name, first in (('left_bud', 1766), ('right_bud', 1766),
                            ('left', 1768), ('right', 1768), ('hook', 1851)):
            keys = self.keys[name]
            self.assertGreater(math.hypot(*keys[first-1][:3]), 8*s20.PIXELS)
            self.assertLess(math.hypot(*keys[first][:3]), 3*s20.PIXELS)

    def test_float_flanks_and_cutting_end(self):
        # Resolve each jaw from the moving belt and project onto camera right.
        belt = self.keys['hips'][1894][3:]
        view = s20.Y(37)
        for name, sign in (('left', 1), ('right', -1)):
            jaw = self.keys[name][1894][:3]
            x, _, _ = s20.apply(s20.rot(view, belt), jaw)
            self.assertGreater(-sign*x/s20.PIXELS, 1.4)
        blade = self.keys['blade_r'][1894][3:]
        mount = self.keys['hook'][1851][3:]
        x, y, _ = s20.apply(s20.rot(view, blade, mount), (0, 1, 0))
        self.assertAlmostEqual(math.degrees(math.atan2(-y, -x)), -115, delta=3)

    def test_turn_and_carry(self):
        hips = self.keys['hips']
        # The model's positive Y points from belt to soles.
        self.assertLess(s20.apply(hips[1825][3:], (0, 1, 0))[1], -.9)
        for n in range(1827, 1839):
            a, b = hips[n][:3], hips[n+1][:3]
            self.assertGreater(math.dist(a, b)/s20.PIXELS, .25)
            self.assertGreater(-a[1]/s20.PIXELS, .8)
        self.assertGreater(hips[1831][1], hips[1827][1])
        self.assertLess(hips[1838][1], hips[1834][1])


if __name__ == '__main__':
    unittest.main()
