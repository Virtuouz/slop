"""The speed track belongs to the whole performance, independent of spline point spacing."""
from math import dist
from pathlib import Path
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply
from kit import Move
from kit.hammer import HAMMER, REACH, STYLE
from kit.paths import Path as HeadPath, solve
from trial.paths.compare import samples, swing


class PathTest(unittest.TestCase):
    def test_distance_and_pause(self):
        path = HeadPath([(0, 0, 0), (3, 0, 0), (10, 0, 0)],
                        [(0, 0), (2, 1), (4, 0), (6, 0), (10, 1)])
        for tick, x in [(-1, 0), (1, .625), (2, 2.5), (4, 5), (5, 5), (6, 5), (15, 10)]:
            self.assertAlmostEqual(path(tick)[0], x)

    def test_bad_tracks(self):
        points = [(0, 0, 0), (2, 0, 1)]
        for speed in ([], [(0, 1), (0, 2)], [(0, 1), (2, -1)], [(0, 0), (1, 0)]):
            with self.assertRaises(ValueError):
                HeadPath(points, speed)
        with self.assertRaises(ValueError):
            HeadPath(points[:1]*2, [(0, 1), (1, 1)])

    def test_compiled_spacing(self):
        rows = [(0, 0, 0, 0, 0, 0, 0, 1), (1, 0, 2, 0, 0, 0, 0, -1),
                (1.5, 0, 2, 0, 0, 1, 0, 0)]
        frames = list(samples(rows))
        self.assertEqual(len(frames), 7)
        self.assertEqual(frames[2], (.5, 0, 1, 0, 0, 0, 0, 1))
        self.assertAlmostEqual(abs(frames[5][5]), 2**-.5)

    def test_two_blows(self):
        path = swing()
        keys, motion = solve(path)
        move = Move(keys, (29, 42), {"still": motion}, weapon=HAMMER, style=STYLE, open=True)
        poses = move.poses(motion)
        self.assertEqual(len(keys), 221)
        for k, pose in zip(keys, poses):
            # Before the kit adjusts for arm and leg reach.
            way = apply(HAMMER.line(pose, 0), (0, 0, -REACH))
            hips = -pose.shift[0], pose.height, pose.shift[1]
            point = tuple(a+b+c for a, b, c in zip(hips, pose.grip, way))
            self.assertLess(dist(point, path(k.tick)), .02)
        self.assertGreater(poses[0].twist, 0)
        self.assertLess(poses[34*4].twist, 0)
        self.assertGreater(poses[-1].twist, 0)
        self.assertNotEqual(poses[0].feet, poses[-1].feet)
        speeds = [dist(path(t), path(t+.25))*4 for t in range(31, 43)]
        self.assertGreater(min(speeds), 3)
        self.assertLess(max(speeds[1:]), speeds[0])
