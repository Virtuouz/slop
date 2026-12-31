"""Check a tilted camera against independent room points."""
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit.lens import basis, fit, interpolate, project, room


class RotoTest(unittest.TestCase):
    def test_fit(self):
        size = [768, 576]
        key = [[1, 3, -5], [-1, .8, .5], 63, 17]
        camera = basis(key, size[1])
        points = [[x, z, *project(camera, size, [x, 0, z])]
                  for x, z in [(-2, -1), (2, 0), (1, 3), (-1, 4), (0, 1)]]
        for count in (4, 5):
            solved = fit(points[:count], size)
            self.assertAlmostEqual(solved[2], 63)
            self.assertAlmostEqual(solved[3], 17)
            test = basis(solved, size[1])
            for a, b in zip(test["eye"], key[0]):
                self.assertAlmostEqual(a, b)
            point = [0, 1.8, 2]
            for a, b in zip(project(camera, size, point), project(test, size, point)):
                self.assertAlmostEqual(a, b)

    def test_track(self):
        keys = {1: [[0, 2, -3], [0, 2, 0], 50, 0], 5: [[2, 2, -3], [2, 2, 0], 70, 0]}
        camera = basis(interpolate(keys, 3), 640)
        p = room(camera, [360, 640], [230, 300], 3)
        self.assertLess(p[0], 1)
        self.assertGreater(p[1], 2)
        self.assertEqual(p[2], 0)
        self.assertEqual(project(camera, [360, 640], p), [230, 300])

    def test_line(self):
        with self.assertRaises(ValueError):
            fit([[i, 0, i, 100] for i in range(4)], [360, 640])
