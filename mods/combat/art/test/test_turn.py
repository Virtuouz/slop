"""Run with unittest discovery from art."""
from math import dist
from pathlib import Path
import json
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, apply, files_axes, rot
from kit import Attitude, Motion, Move, Turn, draw, key
from kit.export import CLASSPATH, DATA, export


def still():
    return Move(tuple(key(t, "guard") for t in (0, 6, 12)), (4, 8), {})


class TurnTest(unittest.TestCase):
    def test_short_or_literal(self):
        short = Turn((Attitude(0, yaw=170), Attitude(8, yaw=-170)))
        self.assertAlmostEqual(apply(short.at(4)[0], (0, 0, 1))[2], -1)
        long = Turn((Attitude(0, yaw=170), Attitude(8, yaw=-170, winding=True)))
        self.assertAlmostEqual(apply(long.at(4)[0], (0, 0, 1))[2], 1)

    def test_corkscrew_and_reverse(self):
        turn = Turn((Attitude(0), Attitude(8, 74, 720, 40, winding=True)))
        for reverse in (True, False):
            sign = -1 if reverse else 1
            expected = rot(X(37), Z(sign*20), Y(sign*360))
            self.assertLess(dist(turn.at(4, reverse)[0], expected), 1e-8)

    def test_feet_and_own_hand(self):
        joints = dict(hips=(X(0), (0, .75, 0)), leg_r=X(0), leg_l=X(0),
                      knee_l=X(0), knee_r=X(0))
        Turn((Attitude(0, pitch=-90),), "feet").body(joints, 0)
        self.assertLess(dist(joints["hips"][1], (0, 0, -.75)), 1e-8)
        hands = dict(hand_r=(X(0), (-.3, 0, .8)), elbow_r=(X(0), (-.3, 0, .3)))
        own = Turn((Attitude(0, pitch=90),), "hand_r").own(hands, 0)
        self.assertEqual(own["hand_r"][1], hands["hand_r"][1])
        self.assertLess(dist(own["elbow_r"][1], (-.3, .5, .8)), 1e-8)
        self.assertEqual(own["hand_r"][0], files_axes(X(90)))

    def test_subdivision_keeps_support_clock(self):
        turn = Turn((Attitude(0), Attitude(.25, roll=720, winding=True)))
        gltf = draw(still(), Motion(turn=turn, step=(2, 0), travel=((0, 0, 0), (12, 1, 3))))
        root = gltf["extras"]["slop_support"]["root"]
        self.assertEqual(len(root), 49)
        self.assertEqual(root[-1][1:4], [2, 1, 3])
        self.assertGreater(gltf["accessors"][0]["count"], len(root))
        self.assertEqual([a["name"] for a in gltf["animations"]], ["body", "own"])

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    def test_packed_main_grip_stays_on_pivot_over_two_turns(self):
        turn = Turn((Attitude(0), Attitude(12, roll=-720, winding=True)), "hand_r")
        with tempfile.TemporaryDirectory() as temp:
            export(Path(temp), still(), Motion(turn=turn))
            path = json.loads((Path(temp)/DATA/"path/cut.json").read_text())["tracks"]["main"]
            for row in path:
                self.assertLess(dist(path[0][1:4], row[1:4]), .0001)
            self.assertGreaterEqual(len(path), 9)

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    def test_revolution_between_support_samples(self):
        for turns in (1, 2):
            turn = Turn((Attitude(0), Attitude(.25, yaw=360*turns, winding=True)))
            with self.subTest(turns=turns), tempfile.TemporaryDirectory() as temp:
                export(Path(temp), still(), Motion(turn=turn))
                path = Path(temp)/DATA/"support/cut.json"
                support = json.loads(path.read_text())
                self.assertEqual(len(support["art"]["root"]), 49)
                for track in (support["pelvis"], *support["feet"].values()):
                    self.assertGreater(len(track), 49)
                    middle = next(row for row in track if row[0] == .125)
                    dot = sum(x*y for x, y in zip(track[0][4:], middle[4:]))
                    self.assertAlmostEqual(abs(dot), turns-1, places=4)

    def test_invalid_keys(self):
        for keys in ((), (Attitude(-1),), (Attitude(0), Attitude(0)),
                     (Attitude(0, yaw=float("nan")),), (Attitude(13),)):
            with self.assertRaises(ValueError):
                Turn(keys).samples(12)
