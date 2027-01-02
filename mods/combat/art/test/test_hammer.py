"""Checks for the two carry studies and the grip trial."""
from dataclasses import replace
import json
from math import hypot
import os
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit import draw, fx
from kit.export import ASSETS, CLASSPATH, DATA, export, java
from kit.hammer import hammer


class HammerTest(unittest.TestCase):
    def test_vault_step(self):
        move = runpy.run_path(str(ART/"trial/hammer/vault.py"))["move"]
        cue = fx(10, "slop_bosses:morwenna_halo", "main")
        move = replace(move, cues=(cue,))
        art = draw(move, move.versions["sprinting"])["extras"]["slop_support"]
        self.assertEqual(art["cues"], [cue])
        path = {t: (y, z) for t, x, y, z, *_ in art["root"]}
        self.assertEqual(path[0], (0, 0))
        for t, y, z in move.versions["sprinting"].travel:
            if t*4 % 1 == 0:
                self.assertAlmostEqual(path[t][0], y)
                self.assertAlmostEqual(path[t][1], z)

    def test_strike_fits_inside_calibrated_reach(self):
        # Calibration.check includes Sweep's extra 1/64 block at the tip.
        for shift in (0, 6, 7):
            h = hammer(shift)
            for point in h.calibration["sections"][h.surface]:
                self.assertLessEqual(hypot(*point)+h.radius+1/64, h.length)

    def test_grip_keeps_dimensions(self):
        for shift in (0, 6, 7):
            h = hammer(shift)
            butt = h.calibration["sections"]["haft"][0][2]
            self.assertEqual(h.length-butt, 2.3375)
            self.assertAlmostEqual(h.parts[0][0]*h.length, butt)
            self.assertAlmostEqual(max((part[2]+2*part[5])*h.length for part in h.parts), 1.4875)
            self.assertAlmostEqual(h.calibration["sections"]["head"][0][2], h.length-.31875)
        with self.assertRaises(ValueError):
            hammer(-60)

    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    def test_bounce_from_both_carries(self):
        for carry, yaw, pitch in (("A", 171, -4), ("B", 168, 6)):
            with tempfile.TemporaryDirectory() as tmp:
                # Load the drawing afresh, just as sketch.py does for each pack.
                env = dict(os.environ, SLOP_HAMMER_CARRY=carry, SLOP_HAMMER_GRIP="0")
                subprocess.run([sys.executable, "-B", str(Path(__file__).resolve()), "--bake"],
                               check=True, cwd=tmp, env=env)
                data = Path(tmp)/DATA
                ready = json.loads((Path(tmp)/ASSETS/"animation/cut.json").read_text())["ready"]
                self.assertEqual(ready["blade"], [yaw, pitch])
                self.assertTrue((Path(tmp)/"assets/minecraft/models/item/mace.json").exists())
                self.assertTrue((data/"calibration/great_hammer.json").exists())
                art = json.loads((data/"support/cut.json").read_text())["art"]
                self.assertEqual(art["sockets"]["off"]["track"], "main")
                self.assertTrue(all(v[3] < 0 for v in art["sockets"]["off"]["offset"]))


if __name__ == "__main__":
    if sys.argv[1:] == ["--bake"]:
        move = runpy.run_path(str(ART/"trial/hammer/finisher.py"))["move"]
        export(Path.cwd(), move, move.versions["bounce"])
        java("Preview", Path.cwd(), "false", "", "1")
    else:
        unittest.main()
