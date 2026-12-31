"""Check the recovery pack with the real compiler and the quiet-node preview."""
import json
import os
from pathlib import Path
import runpy
import sys
import tempfile
import unittest
from unittest.mock import patch

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit.export import CLASSPATH, DATA


class RecoveryTest(unittest.TestCase):
    @unittest.skipUnless(CLASSPATH.exists(), "requires prepareSketch")
    @patch.dict(os.environ)
    def test_recovery(self):
        study = runpy.run_path(str(ART/"trial/recover/recover.py"))
        with tempfile.TemporaryDirectory() as tmp:
            study["build"](Path(tmp))
            data = Path(tmp)/DATA
            graph = json.loads((data/"graph/cut.json").read_text())["nodes"]
            nodes = json.loads((data/"profile/cut.json").read_text())["rules"]["nodes"]
            self.assertEqual(nodes["slam"]["body"][-1]["state"], "prone")
            wait = json.loads((data/"path/wait.json").read_text())["tracks"]
            for part in ("hurt_pelvis", "hurt_chest", "hurt_head"):
                self.assertLess(max(row[2] for row in wait[part]) + .25 + .3, 1.55)
            for name in ("wait", "stunned", "rise"):
                self.assertEqual(graph[name]["blows"], [])
                self.assertEqual(nodes[name]["blows"], {})
                self.assertEqual(nodes[name]["roll"], [dict(open=0, close=graph[name]["ticks"])])
                exits = nodes[name]["exits"]
                self.assertEqual(exits[0]["when"], ["prone"])
                self.assertEqual(exits[0]["target"]["node"], "counter")
                self.assertEqual(exits[1]["when"], ["kneeling"])
                self.assertEqual(exits[1]["target"]["entry"], "knee")
            idle = [e for e in nodes["wait"]["exits"] if e["on"] == "auto"]
            self.assertEqual([(e["when"], e["target"]["node"]) for e in idle],
                             [(["struck_prone"], "stunned"), ([], "rise")])
            self.assertEqual(study["RISE"][:3], study["COUNTER"][:3])
