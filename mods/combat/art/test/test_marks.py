"""The same performance should give the same marks regardless of its hand-set windows."""
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit.marks import Frame, frames, propose
from marks import compare


def sample(x=0, y=1, z=1, hip=(0, .6, 0)):
    return Frame(hip, (x, y, z), (0, 1, 0), (0, 0, 0))


class MarksTest(unittest.TestCase):
    def test_two_passes_with_a_pause(self):
        samples = [sample(x) for x in (-1, -1, -.5, 0, .5, .5, .5, 0, -.5)]
        result = propose(samples)
        self.assertEqual(result["graph"]["blows"], [{"at": [.25, 1]}, {"at": [1.5, 2]}])
        self.assertEqual(result["contacts"], [.625, 1.625])
        self.assertEqual(result["speed_tier"], 3)
        self.assertNotIn("impact", result["graph"])
        self.assertEqual(result["profile"]["exits"][0]["yield_at"], 2)
        slower = propose([sample(), sample(.2)])
        self.assertEqual(slower["speed_tier"], 1)

    def test_rear_high_wide_slow_and_retracting(self):
        for pair in ([sample(z=-1), sample(z=-2)], [sample(y=4), sample(y=3)],
                     [sample(3), sample(4)], [sample(), sample(.01)], [sample(), sample(z=.3)]):
            result = propose(pair)
            self.assertEqual(result["contacts"], [])
            self.assertEqual(result["speed_tier"], 0)
        self.assertTrue(propose([sample(y=4), sample(y=3)], height=5)["contacts"])

    def test_chain_uses_next_pose_after_danger(self):
        samples = [sample(x) for x in (-1, 0, .5, .55, .6, .6)]
        first, second = compare([("a", samples, {"leave": 0}),
                                 ("b", [sample(.5), sample(1)], None)])
        self.assertEqual(first["draft"]["profile"]["exits"][0]["yield_at"], .5)
        self.assertEqual(second["draft"]["contacts"], [.125])
        self.assertEqual(propose(samples)["profile"]["exits"][0]["yield_at"], 1.25)

    def test_unmarked_path_root_and_hip(self):
        def row(t, x, y, sign=1):
            return [t, x, y, 0, 0, 0, 0, sign]

        path = dict(tracks=dict(main=[row(0, 0, 1), row(1, 0, 1, -1)]))
        head = dict(track="main", start=[0, 0, 1], end=[0, 0, 2])
        art = dict(strike=dict(head=head), root=[row(0, 0, 0), row(1, 1, 0)])
        support = dict(art=art, pelvis=[row(0, 0, .5), row(1, -.5, 4)])
        samples = list(frames(path, support))
        self.assertEqual(samples[2].head, (.5, 1, 1.5))
        draft = propose(samples)
        self.assertEqual(draft["graph"]["step"][-1], [1, .5, 3.5, 0])
        self.assertEqual(draft["lift"], [1, 3.5])
        self.assertEqual(draft["peak"], 1)

    def test_weaker_pass_is_available_for_review(self):
        samples = [sample(x) for x in (0, .2, .2, -.8)]
        draft = propose(samples)
        self.assertEqual(draft["contacts"], [.625])
        self.assertEqual(draft["weaker"][0]["contact"], .125)
        self.assertEqual(propose(samples, fraction=0)["contacts"], [.125, .625])

    def test_loaded_foot_keeps_the_rise_in_the_pose(self):
        from dataclasses import replace
        high = replace(sample(hip=(0, 1, 0)), grounded=True)
        draft = propose([sample(), high, high])
        self.assertEqual(draft["lift"], [0, 0])
        self.assertEqual(draft["profile"]["exits"][0]["yield_at"], .5)

    def test_reduced_turn_takes_the_same_arc_as_track(self):
        from bake import apply
        from kit.marks import pose
        keys = [[0, 0, 0, 0, 0, 0, 0, 1], [1, 0, 0, 0, 0, 1, 0, 0]]
        _, q = pose(keys, .25)
        self.assertAlmostEqual(apply(q, (0, 0, 1))[0], .5**.5)

    def test_pickup_does_not_outvote_a_later_cut(self):
        samples = [sample(x) for x in (-1, 0, 1, 1, .8)]
        for entry in (0, .25, .5):
            draft = propose(samples, entry=entry)
            self.assertEqual(draft["pickup"][0]["at"], [0, .5])
            self.assertEqual(draft["contacts"], [.875])
            self.assertEqual(draft["speed_tier"], 1)
        self.assertEqual(propose(samples)["contacts"], [.125])

    def test_lower_face_reaches_before_the_centre(self):
        from dataclasses import replace
        high = [replace(sample(x, 2.75), vertical=.6) for x in (0, .25)]
        self.assertEqual(propose(high)["contacts"], [.125])
        self.assertEqual(propose(high, bottom=3.5, height=5)["contacts"], [])
        self.assertEqual(propose(high, height=2)["contacts"], [])

    def test_author_windows_follow_the_selected_hand(self):
        from types import SimpleNamespace
        from kit import Move
        from marks import danger
        move = Move((), (3, 4.25), {}, kind=SimpleNamespace(pair=True),
                    blows=(("hook", "off", 3, 4.25, 1),))
        self.assertEqual(danger(move, "main", False), [])
        self.assertEqual(danger(move, "off", False), [(3, 4.25)])
        self.assertEqual(danger(move, "main", True), [(3, 4.25)])

    def test_multiple_windows_keep_the_gap_and_hand(self):
        from kit import Move
        from kit.spans import Span
        from marks import danger
        move = Move((), ((1, 2), Span("hook", 3, 4, hand="off"), (5, 6)), {})
        self.assertEqual(danger(move, "main", False), [(1, 2), (5, 6)])
        self.assertEqual(danger(move, "off", False), [(3, 4)])
