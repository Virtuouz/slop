"""The stand takes kit poses and independent joint keys, without a gameplay graph."""
import json
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, rot
from kit import Pose
from trial.figure.figure import Figure


class FigureTest(unittest.TestCase):
    def test_turn_and_local_offsets(self):
        f = Figure()
        p = Pose(12, 0, 0, (0, 90, 0, 0), (0, 0), (), wrist=(20, 0, 0), slide=3)
        f.player(2, p, overall=Z(45), pelvis=(0, 10, 0), neck=(1, 0, -1),
                 shoulders=((1, -1, 2), (0, 0, 0)), ankles=((0, 15, 0), (0, 0, 0)))
        tracks = json.loads(f.command().split(" ", 1)[1])["tracks"]
        self.assertEqual(tracks["shoulder_r"][0][:4], [2, 1, -1, 2])
        self.assertEqual(tracks["head"][0][1:4], [1, 0, -1])
        self.assertEqual(tracks["blade_r"][0][1:4], [0, 0, -3])
        for name, expected in (("hips", rot(Z(45), X(10))), ("ankle_r", X(15)),
                               ("wrist_r", X(20)), ("blade_r", rot(Z(45), Y(180)))):
            for a, b in zip(tracks[name][0][4:], expected, strict=True):
                self.assertAlmostEqual(a, b, places=5)

    def test_duplicate_key(self):
        f = Figure()
        f.key("hem", 3)
        with self.assertRaises(ValueError):
            f.key("hem", 3)

    def test_targets_include_shrug_and_spine(self):
        p = Pose(12, 0, 0, (0, 90, 0, 0), (0, 0), ())
        target = ((-5, -10, -10), (0, 1, 0))
        with self.assertRaisesRegex(ValueError, "short"):
            Figure().player(0, p, targets=(target, None))
        f = Figure()
        f.player(0, p, targets=(target, None), shoulders=((0, 0, -2), (0, 0, 0)))
        self.assertLess(f.tracks["elbow_r"][0][4], 0)

    def test_stand_examples(self):
        from trial.figure.stills import flourish, poses

        stills = list(poses())
        self.assertEqual(6, len(stills))
        for f in [flourish(), *(figure for figure, _ in stills)]:
            joints = set(f.colors) | {"hips", "blade_r", "blade_l", "hand_r", "hand_l"}
            for name, parent in f.parents.items():
                self.assertIn(parent, joints)
                joints.add(name)
            for box in f.boxes:
                self.assertIn(box["joint"], joints)
            json.loads(f.command().removeprefix("figure "))
