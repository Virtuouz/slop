"""Check the signed slide and the catch before and after the clip compiler."""
import json
import os
from math import hypot
from pathlib import Path
import runpy
import sys
import tempfile
import unittest
from unittest.mock import patch

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit import Motion, Move, PIXEL, draw
from kit.export import CLASSPATH, DATA, export, java
from kit.hammer import HAMMER, STYLE, hold


@patch.dict(os.environ)
class GripTest(unittest.TestCase):
    def setUp(self):
        self.move = runpy.run_path(str(ART/"trial/grips/draw.py"))["move"]

    def test_slide_release_catch(self):
        gltf = draw(self.move, Motion())
        sockets = gltf["extras"]["slop_support"]["sockets"]
        main, off = (sockets[k]["offset"] for k in ("main", "off"))
        self.assertEqual(sockets["off"]["track"], "main")
        for t, slide, spread in [(0, 6, -13), (12, 1, -8.5), (17, -3, -5), (42, -1, -7)]:
            self.assertAlmostEqual(main[t*4][3]/PIXEL, slide)
            self.assertEqual(off[t*4][1:3], [0, 0])
            self.assertAlmostEqual(off[t*4][3]/PIXEL, slide+spread)
        self.assertGreater(hypot(*off[29*4][1:3]), 6*PIXEL)
        self.assertEqual(off[0][1:], off[-1][1:])

    def test_old_hold_needs_no_slide_track(self):
        move = Move((hold(0), hold(2), hold(4)), (1, 3), {"still": Motion()},
                    weapon=HAMMER, style=STYLE)
        gltf = draw(move, Motion())
        self.assertNotIn("track_main_grip", [n["name"] for n in gltf["nodes"]])
        main = gltf["extras"]["slop_support"]["sockets"]["main"]
        self.assertTrue(all(row[1:4] == [0, 0, 0] for row in main["offset"]))

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_packed_sockets(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            export(folder, self.move, Motion())
            # Preview checks the packed joints against both moving sockets.
            java("Preview", folder, "true", "", "1")
            path = json.loads((folder/DATA/"path/cut.json").read_text())["tracks"]
            self.assertAlmostEqual(path["main_grip"][0][3], 6*PIXEL, places=4)
            self.assertNotIn("off", path)

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_haft_through_chest_is_reported(self):
        keys = tuple(hold(t, grip=(6, 4, 0), blade=(-90, 0), spread=12, twist=0, lean=0)
                     for t in (0, 2, 4))
        move = Move(keys, (1, 3), {"still": Motion()}, weapon=HAMMER, style=STYLE)
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            export(folder, move, Motion())
            java("Preview", folder, "false", "", "1")
            self.assertLess(float((folder/"clearance.txt").read_text().split()[6]), 0)
