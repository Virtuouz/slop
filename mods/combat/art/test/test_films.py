"""The review stand must tell us what played even when the client missed a link."""
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from films import Take, VIEWS, labels, shots


class FilmsTest(unittest.TestCase):
    def test_camera_reset_and_keys(self):
        walk = Take(["s1_forward"], [("s1_forward", "0", "17")], 2.8)
        run = Take(["s1_sprint", "s2_still"],
                   [("s1_sprint", "0", "16.5"), ("s2_still", "0", "19.5")], 7.5)
        script = shots([walk, run], "minecraft:mace", 6, "takes")
        self.assertEqual(script.count("press key.sprint"), len(VIEWS))
        self.assertEqual(script.count("press key.forward"), 2*len(VIEWS))
        self.assertEqual(script.count("press key.attack"), 3*len(VIEWS))
        self.assertEqual(script.count("ortho 6"), 2)
        self.assertTrue(script.rindex("ortho 0") > script.rindex("ortho 6"))
        for view in VIEWS:
            self.assertIn(f"film takes/s1_sprint-s2_still/{view} 52 clip", script)

    def test_vault_supplies_its_own_landing(self):
        take = Take(["s1_sprint", "s2_landed"],
                    [("s1_sprint", "0", "16.5"), ("s2_landed", "0", "19.5")], 7.5, -.3)
        script = shots([take], "minecraft:mace", 5, "takes")
        self.assertNotIn("key.jump", script)
        self.assertIn("summon husk -0.3 -60 7.5", script)
        self.assertEqual(script.count("press key.attack"), 2*len(VIEWS))

    def test_actual_entry_and_doubled_pictures(self):
        take = Take(["s1_forward"], [("s1_forward", "0", "17")], 2.8)
        with tempfile.TemporaryDirectory() as name:
            folder = Path(name)
            (folder/"side").mkdir()
            trace = folder/"side/trace.jsonl"
            rows = [dict(pictures=2), dict(pictures=0), dict(damage=3),
                    dict(pictures=97, node="s1_forward", clipTick=1.5)]
            trace.write_text("\n".join(map(json.dumps, rows)))
            self.assertEqual(labels(folder, "side", take), take.nodes)
            text = (folder/"side.srt").read_text()
            self.assertIn("00:00:00,080 --> 00:00:03,960", text)
            self.assertIn("1.50 t", text)
            trace.write_text('{"pictures":98}')
            with self.assertRaisesRegex(ValueError, "incomplete"):
                labels(folder, "side", take)
