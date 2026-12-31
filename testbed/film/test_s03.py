"""Check the crossing on the exported tracks and stage camera."""
import json
from math import atan2, cos, degrees, radians, sin
from pathlib import Path
import unittest

from s03 import PIXELS, knight, runner, tick


class PassBehind(unittest.TestCase):
    def test_camera_crosses_while_the_hips_stay_on_the_far_side(self):
        scene = json.loads((Path(__file__).resolve().parents[1] /
                            'src/main/resources/stage/s03.json').read_text())
        views = {254 + round(k['t']*1.5): k for k in scene['camera']}

        def screen_side(frame, x, z):
            camera = views[frame]
            yaw = radians(camera['angles'][0])
            u, _, v = camera['eye']
            return -(x-u)*cos(yaw) - (z-v)*sin(yaw)

        self.assertLess(views[263]['angles'][0], 5)
        self.assertEqual(180, views[278]['angles'][0])
        self.assertGreater(screen_side(269, .5, .5), 0)
        self.assertLess(screen_side(278, .5, .5), 0)
        self.assertGreater(screen_side(343, .5, .5), 0)

        hips = runner().tracks['hips']
        turn = [degrees(2*atan2(q[5], q[7])) for q in hips if tick(263) <= q[0] <= tick(281)]
        self.assertLess(max(turn)-min(turn), 15)
        self.assertLess(-hips[0][3]/PIXELS, 3.8)
        self.assertTrue(all(-q[3]/PIXELS > 3.8 for q in hips if q[0] >= tick(263)))

    def test_hold_keeps_both_grips_and_the_wheel_still(self):
        for actor in runner(), knight():
            for track in actor.tracks.values():
                if len(track) == 1:
                    continue
                hold = [q[1:] for q in track if tick(322) <= q[0] <= tick(333)]
                self.assertEqual(2, len(hold))
                self.assertEqual(*hold)


if __name__ == '__main__':
    unittest.main()
