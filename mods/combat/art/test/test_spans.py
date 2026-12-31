"""The same head crosses a target twice and then comes down on it."""
from dataclasses import replace
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit import Motion, Move, Span, cut, draw, off_hand_phase
from kit.export import fragments
from kit.hammer import HAMMER


class SpansTest(unittest.TestCase):
    def setUp(self):
        self.move = Move(cut(4, 6, 90), (
            Span("low", 29.5, 33, 31, sound="test:low"),
            Span("high", 41.5, 45, 43, cue="test:high"),
            Span("slam", 53.5, 56.5, 56.5, 2, "test:boom", "test:dust")),
            {"still": Motion()}, leave=56.5)

    def test_one_step_and_three_blows(self):
        art = draw(self.move, Motion())["extras"]["slop_support"]
        graph, profile = fragments(replace(self.move, weapon=HAMMER), art)
        blows = graph["nodes"]["cut"]["blows"]
        rule = profile["rules"]["nodes"]["cut"]
        self.assertEqual([b["id"] for b in blows], ["low", "high", "slam"])
        self.assertEqual([b["contact"] for b in blows], [31, 43, 56.5])
        self.assertEqual([b["at"] for b in blows], [(29.5, 33), (41.5, 45), (53.5, 56.5)])
        self.assertEqual([b["damage"] for b in blows], [.25, .25, .5])
        self.assertEqual([b["stagger"] for b in blows], [6, 6, 12])
        self.assertEqual(blows[2]["cue"], "test:dust")
        self.assertEqual(blows[2]["sound"], "test:boom")
        for b in blows:
            self.assertEqual(b["damage"], rule["blows"][b["id"]]["share"]["damage"])
        self.assertEqual(rule["exits"][0]["open"], 56.5)
        self.assertEqual(off_hand_phase(self.move, 38), "between")
        self.assertEqual(off_hand_phase(self.move, 42), "counter")

    def test_old_pair_and_many_intervals(self):
        def blows(**kw):
            move = replace(self.move, **kw)
            return fragments(move, {"root": []})[0]["nodes"]["cut"]["blows"]

        self.assertNotIn("contact", blows(live=(1, 2))[0])
        pair = blows(live=(1, 3), blows=(("a", "main", 1, 3, 1), ("b", "off", 1, 2, 2)))
        self.assertEqual([b["track"] for b in pair], ["main", "off"])
        rows = blows(live=tuple((i, i+.25) for i in range(1, 50)))
        self.assertEqual(len(set(b["id"] for b in rows)), 49)
        self.assertEqual(rows[-1]["contact"], 49.125)

    def test_invalid_pass(self):
        for bad in (Span("low", 4, 5), Span("b", 4, 3), Span("b", 4, 5, 6),
                    Span("b", 4, 5, weight=0), Span("b", 4, 5, weight=float("inf"))):
            with self.assertRaises(ValueError):
                replace(self.move, live=(self.move.live[0], bad)).poses(Motion())
        with self.assertRaisesRegex(ValueError, "leave"):
            replace(self.move, leave=91).poses(Motion())

    def test_boundary_spans_and_early_link(self):
        from kit.observations import observations
        from tempfile import TemporaryDirectory
        from review import beats

        move = replace(self.move, live=((0, 3), (41, 45), (70, 90)), leave=42)
        with TemporaryDirectory() as folder:
            notes = list(observations(Path(folder), move, Motion()))
        self.assertIn("link opens during danger at tick 42", notes)
        self.assertEqual(beats(move)[:3], [0, 0, 43])
        _, profile = fragments(move, {"root": []})
        link = profile["rules"]["nodes"]["cut"]["exits"][0]
        self.assertEqual((link["open"], link["yield_at"], link["late"]), (42, 42, 48))
