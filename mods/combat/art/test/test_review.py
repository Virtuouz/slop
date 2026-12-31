"""Checks on packed samples must also catch a low point outside danger."""
import json
from math import asin, degrees
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import Motion, Move, cut
from kit.export import DATA
from review import effect_line, measure


class ReviewTest(unittest.TestCase):
    def test_study_keeps_first_example_per_guide(self):
        from study_notes import Notes
        notes = Notes()
        notes.check(True, "clear")
        notes.check(False, "aim covered", 3)
        notes.check(False, "aim covered", 4)
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)/"eye.png"
            notes.save(path)
            self.assertEqual(path.with_suffix(".txt").read_text(), "eye.png  aim covered  3\n")

    def test_effect_beat(self):
        cue = dict(tick=3.5, until=6, file="pack:ring", at="blade", point=.25, on="hit")
        self.assertEqual(effect_line(cue), "FX  3.5 to 6  pack:ring  at blade 0.25  on hit  strength 1")

    def test_empty_hand_keeps_close_unless_excused(self):
        from kit import OFF_HAND, full, held, off_hand, off_hand_faults, rest, swing
        from kit import OFF_REST, off_hand_peak
        fold, out, below, ahead = off_hand(OFF_HAND)
        self.assertEqual(OFF_HAND, OFF_REST["balance"])
        self.assertTrue(25 <= fold <= 45 and 4 < out < 7 and below > 2 and ahead < 3)
        load = full(hand=(70, -52, 80), blade=(152, 28), free=(-30, 30, -20, 80))
        low = full(hand=(-55, 64, 22), blade=(-100, -4), free=(-150, 40, 0, 18))
        keys = (rest(0), held(3, **load), *swing(5, 7, load, low, via=(5, 20), past=.05),
                rest(16))
        cocked = Move(keys, live=(5, 7), versions={"still": Motion()})
        faults = off_hand_faults(cocked)
        # The cocked fist held up in front breaks the rule before the cut. The rests keep it.
        self.assertLessEqual({3, 5}, {t for t, _ in faults})
        self.assertFalse({0, 16} & {t for t, _ in faults})
        self.assertTrue(any("elbow bent 80" in words for _, words in faults))
        self.assertTrue(any("held up in front" in words for _, words in faults))
        # The arm follows a beat behind the chest and swings past its end while the blade brakes.
        folds = {k.tick: k.changes["free"][3] for k in keys[2:-1]}
        self.assertGreater(folds[7], 18+.25*(80-18))
        self.assertLess(folds[8.5], 18)
        wide, bent = off_hand_peak(cocked)
        self.assertEqual(bent, 80)
        excused = Move(keys, live=(5, 7), versions={"still": Motion()},
                       off=((3, 8.5, "holds a lantern"),))
        self.assertFalse(off_hand_faults(excused))

    def test_trail_sets_the_blade_square_to_a_stretched_arm(self):
        from kit import aim, trail
        for hand, toward, lean in (((30, 14, 16), (-60, 0), 24), ((-12, 40, 12), (0, 30), 24),
                                   ((84, 46, 10), (150, -10), 0)):
            arm, blade = aim(hand[0], -hand[1]), aim(*trail(hand, toward, lean))
            along = degrees(asin(sum(a*b for a, b in zip(arm, blade))))
            self.assertAlmostEqual(along, lean, delta=.2)
        with self.assertRaises(ValueError):
            trail((0, 0, 10), (0, 0))

    def test_firm_is_loose_but_for_the_poses_that_name_it(self):
        import kit
        self.assertEqual(kit.OFF_REST["firm"], kit.OFF_REST["loose"])
        was = kit.OFF_STYLE
        try:
            kit.set_off("firm")
            style = kit.OFF_STYLE
            if style == "firm":  # SLOP_OFF in the environment wins
                self.assertEqual(kit.off(1, 2, 3), 1)
                self.assertEqual(kit.off(1, 2, 3, firm=4), 4)
        finally:
            kit.OFF_STYLE, kit.OFF_HAND = was, kit.OFF_REST[was]

    def test_loose_arm_keeps_the_shoulder_and_opens_the_elbow(self):
        from bake import apply, rot, sleeve
        from kit import OFF_REST, loose_fold, loose_tuple, loosen
        for free in (OFF_REST["armed"], (30, 30, -20, 40), (-14, -62, 0, 30), OFF_REST["loose"]):
            upper, bend = loosen(free)
            # The upper arm lies where the armed pass has it.
            for got, want in zip(apply(upper, (0, 1, 0)), apply(sleeve(*free)[0], (0, 1, 0))):
                self.assertAlmostEqual(got, want, places=5)
            self.assertTrue(10 <= loose_fold(free) <= 42)
            # The forearm hangs at least as low as the upper arm points.
            self.assertGreaterEqual(apply(rot(upper, bend), (0, 1, 0))[1]+1e-6,
                                    apply(upper, (0, 1, 0))[1])
        self.assertLess(loose_fold(OFF_REST["armed"]), 25)
        angles = loose_tuple(OFF_REST["loose"])
        for angle, limit in zip(angles, (180, 90, 180, 150)):
            self.assertLessEqual(abs(angle), limit)
        upper, _ = loosen(OFF_REST["loose"])
        for got, want in zip(apply(sleeve(*angles)[0], (0, 1, 0)), apply(upper, (0, 1, 0))):
            self.assertAlmostEqual(got, want, places=2)

    def test_tucked_feet_do_not_count_as_hip_travel(self):
        move = Move(cut(4, 5, 12), live=(4, 6), versions={},
                    off=((1, 3, "tuck"),))
        with tempfile.TemporaryDirectory() as d:
            data = Path(d)/DATA
            (data/"path").mkdir(parents=True)
            (data/"support").mkdir()
            root = [[i/4, 0, 0, 0] for i in range(49)]
            edge = dict(track="main", start=[0, 0, .3], end=[0, 0, .8], radius=.1)
            support = dict(art=dict(root=root, strike=dict(edge=edge)),
                           pelvis=[[0, 0, .5], [12, 0, .5]])
            (data/"support/cut.json").write_text(json.dumps(support))
            rows = [[t, 0, y, 0, 0, 0, 0, 1] for t, y in [(0, 1), (8, -.1), (12, 1)]]
            (data/"path/cut.json").write_text(json.dumps(dict(tracks=dict(main=rows))))
            numbers, notes = measure(Path(d), move, Motion(tuck=4))
            self.assertIn("total 12, leave 12", numbers)
            self.assertIn("off hand out", numbers)
            from dataclasses import replace
            gesture = replace(move, off=((0, 12, "gesture"),))
            summary, reasons = measure(Path(d), gesture, Motion(tuck=4))
            self.assertNotIn("off hand out", summary)
            self.assertIn("off hand excused 0 to 12: gesture", reasons)
            self.assertIn("edge nearest the player in plan view 0.20 blocks at tick 4", notes)
            self.assertIn("FLAG hips rise or sink 3 px", notes)
            self.assertIn("FLAG tip below flat floor by 0.10 blocks at tick 8", notes)
