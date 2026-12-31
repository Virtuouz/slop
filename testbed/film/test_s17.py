"""Check the two handles and the uninterrupted turn in the stage drawing."""
import json
from math import cos, dist, radians, sin
from pathlib import Path
import unittest

from s17 import PIXELS, knight, runner, tick
from bake import apply


class InterruptedClimb(unittest.TestCase):
    def test_climb_and_exit(self):
        scene = json.loads((Path(__file__).resolve().parents[1] /
                            'src/main/resources/stage/s17.json').read_text())
        self.assertEqual(60, scene['end']*scene['fps']/20)
        poses = runner().tracks
        self.assertEqual([tick(n) for n in range(1470, 1530)], [q[0] for q in poses['hips']])
        height = [-q[2]/PIXELS for q in poses['hips']]
        self.assertGreater(min(height[23:32]), 2.5)
        self.assertGreater(height[41]-height[44], 1.5)
        self.assertGreater((poses['hips'][58][3]-poses['hips'][41][3])/PIXELS, 3)
        self.assertEqual(1, len(knight().tracks['support']))

    def test_turn(self):
        drawing = runner()
        edge = [apply(q[4:], (0, 0, 1)) for q in drawing.tracks['blade_r']]
        # Model negative X is screen right from behind. Keep turning on frame 1500.
        self.assertLess(edge[30][0], -.7)
        self.assertGreater(dist(edge[29], edge[30]), .1)
        self.assertLess(dist(edge[29], edge[30]), 1)

        def rise(direction):
            # View from the crane at yaw 17 and pitch 37.
            x, y, z = direction
            depth = -x*sin(radians(17)) - z*cos(radians(17))
            return depth*sin(radians(37)) - y*cos(radians(37))

        self.assertGreater(rise(edge[29]), .45)
        self.assertLess(abs(rise(edge[30])), .15)


if __name__ == '__main__':
    unittest.main()
