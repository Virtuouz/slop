"""The trial must not replace a broken jump with the standing attack."""
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"trial/ultra"))
import moves
from check import compare
from coulter import heavy, lights, scene, server_steps
from bake import write
from kit.drawn import CLASSPATH, drawing, java


class UltraTest(unittest.TestCase):
    def test_reject_mixed_control(self):
        with tempfile.TemporaryDirectory() as folder:
            take = Path(folder)
            (take/"recording.json").write_text('{"route":"Moves[light=sketch:cut]","packs":[]}')
            with self.assertRaisesRegex(ValueError, "own session"):
                compare(take, take)

    def test_edge_starts_at_blade(self):
        stock = moves.CALIBRATION["sections"]
        trial = moves.COULTER.calibration["sections"]
        self.assertEqual(trial["edge"][1:], stock["edge"])
        self.assertEqual(trial["edge"][0][2], stock["blade"][0][2])
        self.assertEqual(trial["edge"][0][1], round(moves.COULTER.outline[0][1], 4))
        self.assertEqual(trial["blade"], stock["blade"])

    def test_side_control(self):
        control, heavy = moves.table(True)
        trial, held = moves.table()
        self.assertEqual(heavy, held)
        for side in ("left", "right"):
            self.assertEqual(control["s5"][side], "s5_"+side)
            self.assertEqual(trial["s5"][side], "s5_"+side+"_fix")
            trial["s5"][side] = control["s5"][side]
        self.assertEqual(control, trial)
        self.assertEqual(trial["s3"]["rising"], "flip3")
        self.assertEqual(trial["s3"]["falling"], "flip3")

    def test_server_step_clock(self):
        first = server_steps(scene("first", lights(0))[1])
        self.assertEqual(first[2], (0, 0, 0))
        self.assertEqual(first[3][2], .0394287109375)
        self.assertEqual(first[-1][2], .5)
        point = server_steps(scene("point", [heavy()])[1])
        self.assertEqual(point[12][2], 1.5)
        self.assertEqual(point[14][2], 1.5089646122488494)
        self.assertEqual(point[14], point[-1])
        back = server_steps(scene("back", lights(4, "back"))[1])
        self.assertAlmostEqual(back[7][1], .24)
        self.assertEqual(back[7][1], back[8][1])
        self.assertEqual(back[11][1], 0)
        self.assertAlmostEqual(back[11][2], -2.049504)
        self.assertAlmostEqual(back[12][2], -2.094552644)

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_third_flip_keeps_main_grip(self):
        clips = moves.cells()
        self.assertEqual(clips["s4_still"].leave, 38)
        self.assertEqual(clips["s5_back"].leave, 32)
        clip = clips["flip3"]
        clip.loose = True  # the support hand follows its drawn arm
        with tempfile.TemporaryDirectory(dir=moves.ROOT/"build") as folder:
            root = Path(folder)
            write(root/"source/sketch/flip3.gltf", drawing(clip, moves.COULTER))
            java("ClipCompiler", root/"source", root)
            self.assertTrue((root/"assets/sketch/slop_combat/clip/flip3.clip").is_file())
