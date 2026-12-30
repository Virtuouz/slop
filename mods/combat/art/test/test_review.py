"""Checks on packed samples must also catch a low point outside danger."""
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import Motion, Move, cut
from kit.export import DATA
from review import effect_line, measure


class ReviewTest(unittest.TestCase):
    def test_effect_beat(self):
        cue = dict(tick=3.5, until=6, file="pack:ring", at="blade", point=.25, on="hit")
        self.assertEqual(effect_line(cue), "FX  3.5 to 6  pack:ring  at blade 0.25  on hit  strength 1")

    def test_empty_hand_keeps_close_unless_excused(self):
        from kit import OFF_HAND, full, held, off_hand, off_hand_faults, rest, swing
        fold, out, below = off_hand(OFF_HAND)
        self.assertTrue(10 <= fold <= 35 and out < 6.5 and below > 2)
        load = full(hand=(70, -52, 80), blade=(152, 28), free=(-30, 30, -20, 80))
        low = full(hand=(-55, 64, 22), blade=(-100, -4), free=(-150, 40, 0, 18))
        keys = (rest(0), held(3, **load), *swing(5, 7, load, low, via=(5, 20)), rest(16))
        cocked = Move(keys, live=(5, 7), versions={"still": Motion()})
        faults = off_hand_faults(cocked)
        # The fist held up in front breaks both limits before the cut. The finish and the
        # rests keep the rule.
        self.assertLessEqual({3, 5}, {t for t, _ in faults})
        self.assertFalse({0, 7, 16} & {t for t, _ in faults})
        self.assertTrue(any("elbow bent 80" in words for _, words in faults))
        self.assertTrue(any("out from the shoulder" in words for _, words in faults))
        excused = Move(keys, live=(5, 7), versions={"still": Motion()},
                       off=((3, 6.5, "holds a lantern"),))
        self.assertFalse(off_hand_faults(excused))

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
