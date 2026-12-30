"""Checks on packed samples must also catch a low point outside danger."""
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import Motion, Move, cut
from kit.export import DATA
from review import measure


class ReviewTest(unittest.TestCase):
    def test_tucked_feet_do_not_count_as_hip_travel(self):
        move = Move(cut(4, 5, 12), live=(4, 6), versions={})
        with tempfile.TemporaryDirectory() as d:
            data = Path(d)/DATA
            (data/"path").mkdir(parents=True)
            (data/"support").mkdir()
            root = [[i/4, 0, 0, 0] for i in range(49)]
            support = dict(art=dict(root=root), pelvis=[[0, 0, .5], [12, 0, .5]])
            (data/"support/cut.json").write_text(json.dumps(support))
            rows = [[t, 0, y, 0, 0, 0, 0, 1] for t, y in [(0, 1), (8, -.1), (12, 1)]]
            (data/"path/cut.json").write_text(json.dumps(dict(tracks=dict(main=rows))))
            _, notes = measure(Path(d), move, Motion(tuck=4))
            self.assertIn("FLAG hips rise or sink 3 px", notes)
            self.assertIn("FLAG tip below flat floor by 0.10 blocks at tick 8", notes)
