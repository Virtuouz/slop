"""T3 replay fixtures. These are synthetic views, independent of the network and sampler."""
import copy
import unittest
from uuid import UUID

from contact_rows import event_id, join, overlays


def actor(number):
    return dict(uuid=str(UUID(int=number)), life=1)


def replay(case, hit=False):
    rows = []
    for index, view in enumerate(("server", "owner", "remote")):
        source = []
        visit = dict(actor=actor(1), generation=2, action=7, visit=1)
        frame = (-1, 65, 113)[index]

        def add(kind, detail, occurrence=1, reason="", **identity):
            sample = dict(take=str(UUID(int=772)), view=view, observer=actor(index)["uuid"],
                          row=len(source) + 1, frame=frame, sequence=11 if case == "R01" else -1,
                          equipment=3, revision="trial" if case == "R01" else "legacy", tick=4 + index, nanos=4000 + index,
                          phase=4, clip=4)
            key = dict(kind=kind, visit=visit, blow="wrath", occurrence=occurrence)
            key.update(identity)
            source.append(dict(sample=sample, id=key, reason=reason, detail=detail))

        if case == "R01":
            visit = dict(visit, visit=2)
            tap = dict(command="light", steering=0, slot=-1, received=5, due=8,
                       dispatched=8, acknowledged=11, rawJump=False, jump=False)
            if view == "owner":
                pending = dict(visit, action=0, visit=0)
                add("key", dict(tap, received=-1, due=-1, dispatched=-1), 0, visit=pending, blow="")
            elif view == "server":
                add("disposition", tap, blow="")

        # Deliberately offset the remote tip for R05. This is a diagnostic control.
        tip = [-.277, .894, 1.638] if case == "R05" and index == 2 else [-.291, .853, 1.463]
        sweep = dict(hand="main", surface="blade", edge=[[0, 1, .6], tip], radius=.05,
                     box=dict(min=[-.287, .884, 1.628], max=[-.267, .904, 1.648]), history=3)
        blow = "middle" if case == "R01" else "wrath"
        add("active", sweep, blow=blow)
        if hit:
            add("contact", dict(sweep, contact=11.95 if case == "R01" else 3.95),
                victim=actor(7), part=actor(8), blow=blow)
            add("defense", dict(defense="guard", healthBefore=20, healthAfter=20,
                                absorptionBefore=0, absorptionAfter=0, staggerBefore=0,
                                staggerAfter=0, interrupt=False, impulse=[0, 0, 0], reaction=""),
                reason="blocked", victim=actor(7), part=actor(8), blow=blow)
        else:
            add("miss", sweep, blow=blow)
        if case == "R01":
            for row in source:
                if row["id"]["blow"]:
                    row["sample"].update(tick=12 + index, clip=12)
                else:
                    row["sample"].update(tick=5, phase=5, clip=5)
        rows.extend(source)
    return rows


class CombatTraceTest(unittest.TestCase):
    def test_r01_pending_tap_disposition_and_middle(self):
        rows = replay("R01", True)
        joined = join(rows, [event_id(rows[2])])
        self.assertEqual(1, len(joined.inputs))
        self.assertEqual(rows, joined.visits[event_id(rows[2])[:2]])
        self.assertEqual(3, len(joined.events[event_id(rows[3])]))
        owner, remote = next(overlays(joined))
        self.assertEqual("middle", owner["id"]["blow"])
        self.assertEqual(2, remote["id"]["visit"]["visit"])
        rows[0]["sample"]["sequence"] += 1
        with self.assertRaisesRegex(ValueError, "prediction"):
            join(rows)

    def test_refused_tap_has_no_blow(self):
        rows = replay("R01")
        refusal, key = rows[0], rows[3]
        refusal["reason"] = "expired"
        refusal["id"]["visit"] = key["id"]["visit"]
        joined = join([key, refusal], [])
        self.assertEqual([key, refusal], next(iter(joined.inputs.values())))
        self.assertFalse(joined.phases)
        with self.assertRaisesRegex(ValueError, "inconclusive"):
            join([], [])

    def test_r05_miss_and_discrepancy(self):
        rows = replay("R05")
        joined = join(rows, [event_id(rows[1])])
        self.assertEqual(3, len(joined.events[event_id(rows[1])]))
        [(owner, remote)] = overlays(joined)
        self.assertNotEqual(owner["sample"]["frame"], remote["sample"]["frame"])
        self.assertNotEqual(owner["detail"]["edge"], remote["detail"]["edge"])
        with self.assertRaisesRegex(ValueError, "unexpected"):
            join(rows, [])

    def test_repeated_node_and_two_remotes(self):
        first = replay("R05")
        second = copy.deepcopy(first)
        for row in second:
            row["id"]["visit"]["visit"] = 3
            row["sample"]["row"] += 2
        other = copy.deepcopy(first[-2:] + second[-2:])
        for row in other:
            row["sample"]["observer"] = actor(12)["uuid"]
        rows = first + second + other
        joined = join(rows)
        self.assertEqual(4, len(list(overlays(joined))))
        self.assertEqual(2, len(joined.phases))
        with self.assertRaisesRegex(ValueError, "observer"):
            join(rows[:-1])

    def test_local_frames_join_only_at_the_same_phase(self):
        rows = replay("R01")
        for index in (8, 6):
            frame = copy.deepcopy(rows[index - 2])
            frame["sample"].update(row=frame["sample"]["row"] + 2, phase=4.5)
            frame["sample"]["frame"] += 1
            frame["id"].update(kind="frame", occurrence=0)
            frame["detail"] = dict(name="grip", points=[[0, 1, .6]], weight=1)
            if index == 6:
                frame["id"]["visit"].update(action=0, visit=0)
            rows.insert(index, frame)
        joined = join(rows)
        self.assertEqual(2, len(joined.phases))
        rows[-1]["sample"]["phase"] += .01
        with self.assertRaisesRegex(ValueError, "phase"):
            join(rows)

    def test_incomplete_evidence(self):
        for field, value in [("occurrence", 2), ("part", actor(10)), ("victim", actor(11)),
                             ("blow", "other"), ("kind", "gap")]:
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "inconclusive"):
                rows = replay("R05", True)
                rows[-2]["id"][field] = value
                join(rows)
        for field in ("phase", "frame", "row", "take"):
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, "inconclusive"):
                rows = replay("R05")
                rows[-2]["sample"][field] = 0
                join(rows)
        for index in range(6):
            with self.subTest(index=index), self.assertRaisesRegex(ValueError, "inconclusive"):
                rows = replay("R05")
                del rows[index]
                join(rows)

    def test_duplicate_and_extra_attempts(self):
        rows = replay("R05", True)
        for index in (9, 6, 3):
            extra = copy.deepcopy(rows[index-2])
            extra["sample"]["row"] = 4
            rows.insert(index, extra)
        with self.assertRaisesRegex(ValueError, "unexpected"):
            join(rows)
        for index in (3, 7, 11):
            rows[index]["id"]["occurrence"] = 2
        self.assertEqual(3, len(join(rows).events[event_id(rows[3])]))
        with self.assertRaisesRegex(ValueError, "unexpected"):
            join(rows, [event_id(rows[1])])


if __name__ == "__main__":
    unittest.main()
