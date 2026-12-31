"""The trial must use the drawn step and the right surface for each response."""
import json
from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"trial/guard"))
import stage
from kit.export import CLASSPATH


class GuardTest(unittest.TestCase):
    @unittest.skipUnless(CLASSPATH.exists(), "run prepareSketch first")
    def test_guard_trial(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            out = root/"trial"
            data = out/"data/guard/slop_combat"
            assets = out/"assets/guard/slop_combat"
            with patch.multiple(stage, ROOT=root, OUT=out, DATA=data, ASSETS=assets):
                stage.build()
            graph = json.loads((data/"graph/sword.json").read_text())
            self.assertEqual([p.name for p in (data/"moveset").iterdir()], ["sword.json"])
            self.assertEqual((assets/"clip/sword_counter.clip").read_bytes(),
                             (stage.RES/"assets/slop_combat/slop_combat/clip/counter_reply.clip").read_bytes())
            nodes = graph["nodes"]
            self.assertNotEqual(nodes["counter"]["clip"], nodes["shove"]["clip"])
            for node, hand, delay in (("counter", "main", 2), ("shove", "off", 0)):
                part = nodes[node]
                self.assertEqual(part["ticks"], 5+delay)
                self.assertEqual(part["blows"][0]["track"], hand)
                self.assertEqual(part["blows"][0]["at"], [1+delay, 2+delay])
                name = part["clip"].split(":")[1]
                file = f"support/{name}.json"
                self.assertEqual((data/file).read_bytes(), (assets/file).read_bytes())
                support = json.loads((data/file).read_text())
                self.assertEqual(part["step"], [row[:4] for row in support["art"]["root"]])
                self.assertAlmostEqual(part["step"][-1][3], .55)
