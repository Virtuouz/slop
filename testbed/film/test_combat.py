#!/usr/bin/env python3
"""Checks the measures of combat.py with movements whose numbers are known. python3 testbed/film/test_combat.py"""
import json
import math
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import combat
import combat_measure as measure
import passing_cut

P = measure.PIXEL


def frame(t, forward=0.0, blade=0.0, lift=0.0, foot=None):
    """Somebody who stands upright and looks along z. The blade points `blade` degrees to the left of forward, at chest height."""
    a = math.radians(blade)
    at = [0, 0, forward]
    body = {"crown": [0, 32 * P, forward], "neck": [0, 24 * P, forward]}
    for side, x in (("right", -1), ("left", 1)):
        body[f"{side}_shoulder"] = [x * 5 * P, 22 * P, forward]
        body[f"{side}_elbow"] = [x * 6 * P, 18 * P, forward]
        body[f"{side}_fist"] = [x * 6 * P, 18 * P, forward + 5 * P]
        body[f"{side}_hip"] = [x * 2 * P, 12 * P, forward]
        body[f"{side}_knee"] = [x * 2 * P, 6 * P, forward]
        stands = forward if foot is None else foot
        for i in range(4):
            body[f"{side}_sole{i}"] = [(x * 2 + (i % 2 * 4 - 2)) * P, lift, stands + (i // 2 * 4 - 2) * P]
    grip = body["right_fist"]
    body["right_grip"] = grip
    body["right_tip"] = [grip[0] + 30 * P * math.sin(a), grip[1], grip[2] + 30 * P * math.cos(a)]
    return {"t": t, "at": at, "body": body, "targets": [{"id": 7, "at": [0, 0, 2], "height": 1.95, "red": 0}]}


def swing(t, hit):
    """From 90 degrees at the right to 90 at the left within 4 ticks around the hit."""
    return -90 + 180 * max(0, min(1, (t - hit + 2) / 4))


def trace(frames, hits=(20,)):
    return measure.Trace([json.dumps(f) for f in [*frames, *({"hurt": 7, "t": t, "damage": 1} for t in hits)]])


TIMES = [i / 5 for i in range(200)]


class PassingCut(unittest.TestCase):
    def test_second_press_waits_for_the_first_cuts_window(self):
        attacks, ability, start, _ = passing_cut.presses(3)
        # The first tap releases at 3. Wrath opens after 6.5 ticks, middle after 9.
        self.assertGreaterEqual(attacks[1] + 1, 3 + 6.5)
        self.assertGreaterEqual(attacks[2] + 1, 3 + 8 + 9)
        self.assertTrue(attacks[2] + 3 < ability < start)
        self.assertEqual(start, 3 + 40)

    def test_saved_pictures_include_repeats_and_skip_unused_renders(self):
        frames = passing_cut.pictures([frame(0), frame(0.1), {"hurt": 7}, frame(0.35), frame(1.01)])
        self.assertEqual([p["t"] for p in frames], [0, 0.35, 1.01, 1.01])


class Measures(unittest.TestCase):
    def one(self, frames):
        found = trace(frames)
        return measure.body(found, measure.blows(found, 1), 6)

    def test_a_level_cut_is_seen_where_and_when_it_passes(self):
        blows, _ = self.one([frame(t, blade=swing(t, 20)) for t in TIMES])
        blow = blows[0]
        self.assertEqual("left", blow["way"])
        self.assertAlmostEqual(4, blow["strike"], delta=0.4)
        self.assertGreater(blow["meets"], 0.7)
        self.assertEqual(0, blow["miss"])
        self.assertLess(abs(blow["contact"]), 1)
        self.assertAlmostEqual(0, blow["hip_drop"], delta=0.01)
        self.assertAlmostEqual(0, blow["contact_slide"], delta=0.01)
        self.assertEqual(0, blow["jump"])

    def test_a_late_picture_is_late(self):
        blows, _ = self.one([frame(t, blade=swing(t, 21)) for t in TIMES])
        self.assertGreater(blows[0]["contact"], 0.7)

    def test_a_blade_that_is_too_short_misses(self):
        blows, _ = self.one([frame(t, forward=-1, blade=swing(t, 20)) for t in TIMES])
        # From the fist at -1 block and 5 pixels, 30 pixels forward, to the body's front.
        self.assertAlmostEqual((3 - 2 * P) / P - 35, blows[0]["miss"], delta=2.5)

    def test_a_foot_that_goes_along_with_a_pushed_body_slides(self):
        far = lambda t: max(0, min(1, (t - 18) / 4)) * 8 * P
        slides, _ = self.one([frame(t, forward=far(t), blade=swing(t, 20)) for t in TIMES])
        stands, _ = self.one([frame(t, forward=far(t), blade=swing(t, 20), foot=0) for t in TIMES])
        air, _ = self.one([frame(t, forward=far(t), blade=swing(t, 20), lift=2 * P if t > 7 else 0) for t in TIMES])
        self.assertAlmostEqual(8, slides[0]["slide"], delta=0.8)
        self.assertAlmostEqual(6, slides[0]["contact_slide"], delta=0.5)
        self.assertEqual(0, stands[0]["slide"])
        self.assertEqual(0, air[0]["slide"])

    def test_a_jump_is_found_where_it_is(self):
        frames = [frame(t, blade=swing(t, 20)) for t in TIMES]
        for f in frames:
            if f["t"] > 12:
                f["body"]["left_fist"] = [x + 6 * P for x in f["body"]["left_fist"]]
        blows, _ = self.one(frames)
        self.assertGreater(blows[0]["jump"], 5)
        self.assertEqual("left_fist", blows[0]["jump_at"][0])
        self.assertAlmostEqual(12, blows[0]["jump_at"][1], delta=0.7)

    def test_an_elbow_across_the_body_is_found(self):
        frames = [frame(t, blade=swing(t, 20)) for t in TIMES]
        frames[100]["body"]["right_elbow"] = [3 * P, 18 * P, 0]
        blows, _ = self.one(frames)
        self.assertAlmostEqual(-3, blows[0]["elbow"], delta=0.1)

    def test_a_turn_goes_on_after_a_whole_circle(self):
        around = lambda t, x: [x * math.cos(t), 0, x * math.sin(t)]
        times = [i * 0.1 for i in range(100)]
        track = measure.turned([around(t, 1) for t in times], [around(t, -1) for t in times])
        self.assertAlmostEqual(math.degrees(9.9), abs(track[-1][0] - track[0][0]), delta=0.01)

    def test_an_edge_that_arrives_well_after_the_servers_word_is_measured_there(self):
        found = trace([frame(t, blade=swing(t, 22.3)) for t in TIMES])
        blow = measure.body(found, measure.blows(found, 1), 6)[0][0]
        self.assertGreater(blow["passes"], 21)
        self.assertGreater(blow["contact"], 1)
        self.assertEqual(0, blow["miss"])

    def test_the_own_view(self):
        held = lambda tilt, x=0.4: {"right_fist": [x, -0.4, -0.8], "right_forearm": [0, 0, -1], "right_grip": [x, -0.4, -0.8],
                                    "right_tip": [x, -0.4 + math.cos(math.radians(tilt)), -0.8 - math.sin(math.radians(tilt))]}
        frames = [frame(t) | {"own": held(40 if 14 < t < 15 else 10)} for t in TIMES]
        found = trace(frames)
        seen = measure.own(found, [20], 6)[0]
        self.assertAlmostEqual(40, seen["wrist"], delta=0.1)
        self.assertEqual(0, seen["unseen"])
        self.assertEqual(0, seen["stray"])
        self.assertAlmostEqual(0, seen["jump"], delta=0.1)
        # Another pose for two ticks after the click, before the move begins.
        flash = trace([frame(t) | {"own": held(10, 0.1 if 7 < t < 9 else 0.4)} for t in TIMES])
        self.assertGreater(measure.own(flash, [20], 6)[0]["jump"], 1.5)
        away = trace([frame(t) | {"own": held(10, 3 if 10 < t < 15 else 0.4)} for t in TIMES])
        self.assertAlmostEqual(5, measure.own(away, [20], 6)[0]["unseen"], delta=0.5)
        # An empty hand beside it holds nothing, but the second hand on a haft does, also behind the first.
        along = {"left_forearm": [0, 1, 0]}
        free = trace([frame(t) | {"own": held(10) | along | {"left_fist": [-0.5, -0.4, -0.7]}} for t in TIMES])
        self.assertAlmostEqual(10, measure.own(free, [20], 6)[0]["wrist"], delta=0.1)
        both = trace([frame(t) | {"own": held(10) | along | {"left_fist": [0.4, -0.8, -0.73]}} for t in TIMES])
        self.assertAlmostEqual(80, measure.own(both, [20], 6)[0]["wrist"], delta=0.1)
        self.assertGreater(measure.strays(1, [-0.3, -0.3, -0.8], [0, 0, -1]), 0.1)


class Bar(unittest.TestCase):
    known = combat.read(combat.HERE / "combat.json")

    def test_every_measure_of_the_bar_exists_and_has_a_reason(self):
        for weight in ("light", "middle", "heavy"):
            self.assertEqual(set(self.known["bar"]["light"]), set(self.known["bar"][weight]))
        self.assertLessEqual(set(self.known["bar"]["light"]), set(combat.ROWS))
        self.assertEqual(set(self.known["bar"]["light"]), set(self.known["why"]))

    def test_the_page_has_the_bar(self):
        self.assertIn(combat.bar_table(self.known), (combat.ROOT / "docs/combat-bar.md").read_text())

    def test_what_is_outside_counts_by_how_far(self):
        self.assertEqual(0, combat.off(2, [1, 3]))
        self.assertEqual(1, combat.off(5, [1, 3]))
        self.assertEqual(0.5, combat.off(3, [None, 2]))
        self.assertEqual(0, combat.off(None, [None, 2]))

    def test_every_move_is_whole(self):
        for name, move in self.known["moves"].items():
            blows, length = combat.combo(move)
            self.assertEqual(sorted(b["hit"] for b in blows), [b["hit"] for b in blows], name)
            self.assertTrue(all(b["press"] < b["hit"] < length for b in blows), name)
            self.assertIn(move["class"], self.known["bar"])

    def test_one_press_can_have_three_hits(self):
        move = dict(main="minecraft:mace", presses=[0], hits=[31, 43, 56.5], length=89.5)
        blows, _ = combat.combo(move)
        self.assertEqual([b["hit"] for b in blows], move["hits"])
        script = combat.script([("three", move)], ["stand/side"], 10)
        self.assertEqual(script.count("press key.attack"), 1)

    def test_four_close_hits_reach_the_table(self):
        hits = [12, 14, 16, 18]
        move = {"class": "light", "presses": [0, 2, 4, 6], "hits": hits, "length": 30}
        with TemporaryDirectory() as folder:
            out = Path(folder)
            take = out / "traces/probe/stand_side.jsonl"
            take.parent.mkdir(parents=True)
            rows = [frame(t, blade=t * 12) for t in TIMES] + [{"t": t, "hurt": 7} for t in hits]
            take.write_text("\n".join(map(json.dumps, rows)))
            _, report = combat.verdict("probe", move, out, self.known["bar"])
            stand = report["takes"]["stand"]
            self.assertEqual(hits, [b["hit"] for b in stand["blows"]])
            self.assertEqual(rows[-4:], stand["contacts"])

    def test_repeated_blow_names_keep_visits_and_empty_rows(self):
        events = [{"event": "STRIKE", "visit": 1, "name": "cut", "t": 12},
                  {"event": "CONTACT", "visit": 1, "blow": "cut", "hurt": 7, "t": 12},
                  {"event": "CONTACT", "visit": 1, "blow": "cut", "hurt": 8, "t": 12},
                  {"event": "STRIKE", "visit": 2, "name": "cut", "t": 14}]
        first, second = combat.strikes(events)
        self.assertEqual(events[1:3], first["contacts"])
        self.assertEqual([], second["contacts"])
        with self.assertRaisesRegex(ValueError, "unexpected"):
            combat.contacts(trace([frame(t) for t in TIMES], [12, 14, 16, 18]), [[7, 12], [7, 16]])

    def test_data_passes_the_profile_and_context(self):
        move = {"profile": "trial:cut", "version": 2, "length": 25, "speed": 1.6, "main": "minecraft:iron_sword",
                "datapack": "data-pack", "resourcepack": "art-pack",
                "inputs": [{"tick": 6, "input": "light", "context": "side crouch"}]}
        with TemporaryDirectory() as folder, patch.object(combat.subprocess, "check_output", return_value="test"), \
                patch.object(combat.subprocess, "run") as run:
            run.return_value.returncode = 0
            combat.data([("probe", move)], Path(folder))
            job, = combat.read(Path(folder) / "samples.json")["jobs"]
            for key in ("profile", "version", "inputs"):
                self.assertEqual(move[key], job[key])
            for key in ("datapack", "resourcepack"):
                self.assertEqual(str(Path(move[key]).resolve()), job[key])

    def test_graph_events_do_not_create_frames_or_hits(self):
        trace = measure.Trace([frame(1), {"event": "STRIKE", "t": 1.5}, frame(2),
                               {"event": "CONTACT", "t": 2.1, "hurt": 7}, {"event": "ROLLED", "t": 2.2}, frame(3)])
        self.assertEqual(3, len(trace.frames))
        self.assertEqual(3, len(trace.events))
        self.assertEqual([2.1], measure.blows(trace, 3))

    def test_a_script_films_every_take(self):
        jobs = [(n, m) for n, m in self.known["moves"].items()]
        steps = combat.script(jobs, combat.TAKES, 5).split(";")
        self.assertEqual(len(jobs) * len(combat.TAKES), sum(" film " in s for s in steps))
        times = [int(s.split(" ", 1)[0]) for s in steps if " film " in s]
        self.assertEqual(sorted(times), times)


if __name__ == "__main__":
    unittest.main()
