"""One crossing between renders. A hit can be absent, or on another clock."""
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import Move
from kit.observed import axis, crossing, record


class ObservedTest(unittest.TestCase):
    def test_chord(self):
        self.assertEqual(crossing((-1, 0, 0), (1, 0, 0), 1, 2), .25)
        self.assertEqual(crossing((1, 2, 0), (-1, 2, 0), 1, 2), .25)
        self.assertIsNone(crossing((-1, 2.1, 0), (1, 2.1, 0), 1, 2))
        self.assertEqual(crossing((0, 0, 0), (-1, 0, 0), 1, 2), 0)

    def test_paired_hand_and_moving_target(self):
        body = dict(left_tip=[0, 1, 3], left_grip=[0, 1, 0])
        self.assertEqual(axis(body, "left", 1.5), (0, 1, 1.5))
        target = dict(id=1, width=1, height=2)
        frames = [dict(t=t, body=body, targets=[dict(target, at=[x, 0, .6])])
                  for t, x in [(1, -1), (1.5, 1)]]
        hurt = dict(hurt=1, damage=2, serverTick=3)
        with TemporaryDirectory() as d:
            root = Path(d)
            (root/"ticks.jsonl").write_text(json.dumps(dict(side="client", tick=1, node="a")))
            (root/"trace.jsonl").write_text("\n".join(map(json.dumps, [*frames, hurt])))
            samples, hurts = record(root, Move((), (), {}), "off", root/"out.csv")
            self.assertEqual(samples[-1]["node"], "a")
            self.assertEqual(samples[-1]["crossing"], 1.125)
            self.assertEqual(samples[-1]["speed"], 0)
            self.assertEqual(hurts, [hurt])

    def test_compare_records_an_early_contact_and_a_miss(self):
        from kit.observed import compare_take, evidence

        def event(action, kind, clip, **detail):
            visit = dict(actor=dict(uuid="player"), generation=1, action=action, visit=1)
            return dict(id=dict(kind=kind, visit=visit, blow="cut"),
                        sample=dict(view="server", clip=clip), detail=detail)

        events = [event(1, "entry", 0, node="one", graph="sketch:cut"),
                  event(1, "contact", 4, surface="edge"),
                  event(1, "result", 4, healthBefore=9, healthAfter=7),
                  event(2, "entry", 3, node="two", graph="sketch:cut")]
        moves = [dict(hand=dict(node=node, entry=entry),
                      draft=dict(contacts=[5], graph=dict(blows=[dict(at=[4.5, 6])])))
                 for node, entry in [("one", None), ("two", 3)]]
        with TemporaryDirectory() as d:
            root = Path(d)
            (root/"events.jsonl").write_text("\n".join(map(json.dumps, events)))
            take = compare_take(root, moves, "edge")
            evidence([take], moves)
            self.assertEqual(moves[0]["observed"]["outside"], 1)
            self.assertIsNone(moves[1]["observed"]["range"])
            hit = take["visits"][0]["contacts"][0]
            self.assertEqual((hit["health_loss"], hit["cue_delta"]), (2, -1))
            self.assertEqual(compare_take(root, moves, "off_edge")["visits"][0]["contacts"], [])
            with self.assertRaises(ValueError):
                compare_take(root, moves[::-1], "edge")
