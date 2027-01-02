"""Check room contacts after packing, including both sockets on a sliding haft."""
from dataclasses import replace
import json
from math import dist
import os
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import apply
from kit import Anchor, Motion, PIXEL, draw
from kit.anchors import Anchors
from kit.export import CLASSPATH, DATA, export, java
from kit.hammer import CENTER, HAMMER
from trial.anchors.study import pole, sweep


def room(root, xyz):
    return tuple(sign*(a+b)/PIXEL for a, b, sign in zip(root[1:4], xyz, (-1, 1, 1)))


class AnchorsTest(unittest.TestCase):
    def test_bad_marks(self):
        head = Anchor("head", 1, 3, (0, 8, 20))
        for pins in ((head, replace(head, point="main")), (replace(head, end=5),),
                     (replace(head, point="leg"),), (replace(head, place=(0, 1)),)):
            with self.assertRaises(ValueError):
                Anchors(Motion(anchors=pins), HAMMER, 4)

    def test_between_samples(self):
        move = pole()
        pin = Anchor("main", .125, 2.625, (4, 17, 0), depart=3)
        gltf = draw(move, Motion(anchors=(pin,)))
        art = gltf["extras"]["slop_support"]
        self.assertEqual(gltf["accessors"][0]["count"], len(art["root"])+2)
        self.assertEqual(art["cosmetic"]["free_main_0"], 2.625)

    def test_other_side(self):
        move = sweep()
        motion = replace(move.versions["drawn"], reverse=True)
        art = draw(move, motion)["extras"]["slop_support"]
        self.assertIn(dict(point="left_toe", mode="plant", to=7, **{"from": 0}), art["spans"])

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    @patch.dict(os.environ)
    def test_grip_takes_over_at_head_release(self):
        move = pole()
        head = move.versions["drawn"].anchors[0]
        hand = Anchor("main", 4, 5, (5, 29, 5), depart=2)
        motion = replace(move.versions["drawn"], anchors=(replace(head, end=4, depart=0), hand))
        with tempfile.TemporaryDirectory() as tmp:
            export(Path(tmp), move, motion)
            data = Path(tmp)/DATA
            art = json.loads((data/"support/cut.json").read_text())["art"]
            track = json.loads((data/"path/cut.json").read_text())["tracks"]["main"]
            t, x, y, z, *q = next(row for row in track if row[0] == hand.start)
            i = round(t*4)
            offset = art["sockets"]["main"]["offset"][i][1:4]
            pos = [a+b for a, b in zip((x, y, z), apply(q, offset))]
            self.assertLess(dist(room(art["root"][i], pos), hand.place), .01)

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    @patch.dict(os.environ)
    def test_turn_and_steps(self):
        move = sweep()
        motion = move.versions["drawn"]
        with tempfile.TemporaryDirectory() as tmp:
            export(Path(tmp), move, motion)
            support = json.loads((Path(tmp)/DATA/"support/cut.json").read_text())
            for pin in motion.anchors:
                track = support["feet"][pin.point]
                for root, foot in zip(support["art"]["root"], track, strict=True):
                    if pin.start <= foot[0] <= pin.end:
                        self.assertLess(dist(room(root, foot[1:4]), pin.place), .03)
            self.assertGreater(support["feet"]["left_toe"][5*4][2], PIXEL)

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    @patch.dict(os.environ)
    def test_turn_about_a_slam_with_a_loaded_heel(self):
        move = pole()
        base = move.keys[0]
        keys = tuple(replace(base, tick=t, changes=base.changes | dict(face=yaw))
                     for t, yaw in ((0, 0), (3, 6), (6, 10)))
        heel = Anchor("right_heel", 0, 6, (0, 0, -9))
        head = Anchor("head", 0, 6, (5, 9.1, 26))
        with tempfile.TemporaryDirectory() as tmp:
            export(Path(tmp), replace(move, keys=keys, live=(2, 4)), Motion(anchors=(heel, head)))
            support = json.loads((Path(tmp)/DATA/"support/cut.json").read_text())
            for root, foot in zip(support["art"]["root"], support["feet"]["right_heel"], strict=True):
                self.assertLess(dist(room(root, foot[1:4]), heel.place), .03)
            self.assertGreater(dist(support["pelvis"][0][1:4], support["pelvis"][-1][1:4]), 4*PIXEL)

    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    @patch.dict(os.environ)
    def test_shared_haft_and_release(self):
        move = pole()
        for point in ("main", "off", "head"):
            pin = Anchor(point, 0, 12, (5, 9.1, 26), depart=5)
            motion = replace(move.versions["drawn"], anchors=(pin,))
            with self.subTest(point=point), tempfile.TemporaryDirectory() as tmp:
                folder = Path(tmp)
                export(folder, replace(move, quiet=False), motion)
                data = folder/DATA
                support = json.loads((data/"support/cut.json").read_text())
                art = support["art"]
                self.assertEqual(art["cosmetic"][f"free_{point}_0"], 12)
                track = json.loads((data/"path/cut.json").read_text())["tracks"]["main"]
                for t, x, y, z, *q in track:
                    i = round(t*4)
                    offset = ((0, 0, CENTER) if point == "head"
                              else art["sockets"][point]["offset"][i][1:4])
                    pos = [a+b for a, b in zip((x, y, z), apply(q, offset))]
                    error = dist(room(art["root"][i], pos), pin.place)
                    if t <= 12:
                        self.assertLess(error, .01)
                    if t == 17:
                        self.assertGreater(error, 1)
                if point == "head":
                    hips = support["pelvis"]
                    self.assertLess(room(art["root"][0], hips[0][1:4])[2], pin.place[2])
                    self.assertGreater(room(art["root"][48], hips[48][1:4])[2], pin.place[2])
                    java("Preview", folder, "true", "", "1")
                    rows = (folder/"floor.tsv").read_text().splitlines()[1:]
                    ticks = [float(row.split()[1]) for row in rows]
                    self.assertIn(12.875, ticks)
                    self.assertFalse(any(13 <= t < 16 for t in ticks))
                    self.assertIn(16, ticks)
