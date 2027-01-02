"""Run with python3 testbed/film/test_duel.py."""
import csv
import tempfile
import unittest
from pathlib import Path

from duel import Link, cases
from duel_report import report, summary


class DuelTest(unittest.TestCase):
    def test_clock_chain_uses_the_staged_mace_and_single_tick_taps(self):
        import duel
        from unittest.mock import patch
        with tempfile.TemporaryDirectory() as tmp, patch.object(duel, "OUT", Path(tmp)):
            duel.prepare(1, "clock_hammer")
            self.assertIn("minecraft:mace", (duel.OUT/"1.commands").read_text())
            self.assertEqual((duel.OUT/"1.Red").read_text().splitlines(),
                             [f"{t} press key.attack 0" for t in (0, 8, 22)])
            duel.prepare(2, "sword")
            self.assertEqual((duel.OUT/"2.Red").read_text().splitlines(),
                             [f"{t} press key.attack 1" for t in (0, 10, 23)])

    def test_motion_pairs(self):
        self.assertEqual(list(cases("duel 150 0,30 0 motion")),
                         [(150, 0, 0, "motion"), (150, 30, 0, "motion")])

    def test_matrix(self):
        rows = list(cases("duel 50,150,300 10 0,5 sword,ultra,roll,guard"))
        self.assertEqual(len(set(rows)), 24)
        self.assertIn((300, 10, 5, "roll"), rows)
        with self.assertRaises(ValueError):
            list(cases("duel 50 0 101 guard"))

    def test_retry_holds_later_bytes(self):
        link = Link(908)
        stats = [0, 0]
        link.profile = 150, 0, 100, stats
        first = link.arrival(1)
        self.assertAlmostEqual(first, 1.275)
        link.profile = 150, 0, 0, stats
        self.assertEqual(link.arrival(1.01), first)
        self.assertAlmostEqual(link.arrival(2), 2.075)
        self.assertEqual(stats, [3, 1])

    def test_jitter(self):
        link = Link(909)
        link.profile = 100, 10, 0, [0, 0]
        offsets = [link.arrival(t)-t for t in range(50)]
        self.assertGreater(max(offsets), .05)
        self.assertLess(min(offsets), .05)
        self.assertTrue(all(.04 <= value <= .06 for value in offsets))

    def test_next_setup_can_arrive_before_client_changes_row(self):
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            (folder / "request").write_text("1")
            (folder / "1.start").write_text("9000")
            (folder / "1.json").write_text('[50, 10, 0, "sword", []]')
            for side in ("server", "Red", "Blue"):
                (folder / f"{side}.tsv").write_text(
                    "row\tms\ttick\tevent\tdetail\n"
                    "1\t-1600\t1\tsnap\t3.0\n"
                    "1\t500\t43\tsnap\t0.25\n"
                    "1\t3819\t109\tsnap\t1.97\n")
            self.assertEqual(report(folder), [(9000, "sword", 50, 0)])
            with (folder / "table.tsv").open() as f:
                rows = list(csv.DictReader(f, delimiter="\t"))
            self.assertEqual([row["snap_blocks"] for row in rows], ["0.25"] * 3)

    def test_estimate_is_not_a_confirmation(self):
        events = [dict(event=kind, ms=str(t), detail=".25") for t, kind in enumerate(
            ["input", "move", "estimate", "correction", "correction", "snap", "perfect"])]
        self.assertEqual(summary(events)[:8], ["0", "1", "-", "2", "-", "-", .5, .25])

    def test_late_restart_and_missing_high(self):
        from duel_compare import metrics
        server = dict(case="sword", moves="1/20/wrath/300,1/21/wrath/322",
                      contacts="1/20/wrath/2/true")
        red = dict(server, moves="1/20/wrath/30,1/21/middle/45,1/22/high/58,1/21/wrath/63",
                   sweep_estimates="20/wrath/wrath,21/middle/middle,22/high/high", mend_blocks=".7")
        self.assertEqual(metrics([server, red, server]), (2, 0, 2, ".7", "-", 0))

    def test_server_span_is_independent_of_pose(self):
        from duel_compare import metrics
        server = dict(case="roll", moves="-", contacts="-", server_span="387..393")
        red = dict(server, pose_inference="625..993", sweep_estimates="-", mend_blocks="0")
        blue = dict(server, pose_inference="312..610")
        self.assertEqual(metrics([server, red, blue])[-2], "0")
        blue["server_span"] = "387..394"
        self.assertEqual(metrics([server, red, blue])[-2], "1")
        del blue["server_span"]
        self.assertEqual(metrics([server, red, blue])[-2], "?")


if __name__ == "__main__":
    unittest.main()
