"""Check the flurry before recording it with BossShots."""
from bisect import bisect_right
from math import dist
import unittest

from s04 import FANS, knight, nearest, pack, runner, slerp, tick


class FlurryTest(unittest.TestCase):
    def test_brace_and_overlap(self):
        figure, _ = runner()
        for joint in ("hips", "leg_r", "leg_l", "knee_r", "knee_l"):
            poses = {tuple(k[1:]) for k in figure.tracks[joint] if tick(345) <= k[0] <= tick(375)}
            self.assertEqual(1, len(poses), joint)
        active = [(side, plane) for start, peak, end, side, plane, *_ in FANS
                  if peak <= 364 < end]
        self.assertEqual([("l", -41), ("l", -94), ("r", 53)], active)

    def test_packed_position_and_rotation(self):
        for figure, _ in (runner(), knight()):
            for name, track in figure.tracks.items():
                keys = pack(track)
                times = [k[0] for k in keys]
                for t, *pose in track[:-1]:
                    i = bisect_right(times, t)
                    a, b = keys[i-1:i+1]
                    u = (t-a[0])/(b[0]-a[0])
                    at = [x+(y-x)*u for x, y in zip(a[1:4], b[1:4])]
                    turn = slerp(a[4:], nearest(a[4:], b[4:], False), u)
                    self.assertLessEqual(dist(at, pose[:3]), .04, name)
                    self.assertLessEqual(dist(turn, nearest(turn, pose[3:], False)), .004, name)


if __name__ == "__main__":
    unittest.main()
