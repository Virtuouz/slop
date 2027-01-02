"""Keep the playable reel cuts tied to the same evaluated performance."""
from math import atan2, dist, pi, remainder
from pathlib import Path
import json
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply, mul
from kit.hammer import CENTER, HAMMER
from kit.hammer_check import source_rows
from kit.hammer_exchange import add, angle

REEL = ART/"trial/hammer/heavy"


def clip(name):
    return json.loads((REEL/"clips"/(name+".gltf")).read_text())


sys.path.insert(0, str(REEL))
import reel


def passes():
    """Ticks at which the shaft is back where the hold began."""
    out = []
    for turn in range(7):
        a, b = 0, 120
        for _ in range(40):
            mid = (a+b)/2
            a, b = (mid, b) if reel.heading(mid) < reel.heading(0)+360*turn else (a, mid)
        out.append(a)
    return out


class ReelTest(unittest.TestCase):
    def test_the_wheel_gathers_speed_then_holds_it(self):
        laps = [b-a for a, b in zip(passes(), passes()[1:])]
        self.assertGreater(laps[0], laps[1]+4)
        self.assertGreater(laps[1], laps[2]+2)
        for lap in laps[3:]:
            self.assertAlmostEqual(lap, reel.LAP, delta=.11)
        self.assertEqual([reel.level(t) for t in (0, 19.9, 20, 39.9, 40, 150)], [1, 1, 2, 2, 3, 3])

    def test_each_pickup_starts_its_own_distance_before_the_blow(self):
        rows = reel.thresholds()
        self.assertEqual(rows, sorted(rows))
        self.assertEqual(rows[0][0], 0)
        for tier in (1, 2, 3):
            for kind in reel.CLASSES:
                start = reel.release(tier, kind)
                self.assertEqual(start*4, int(start*4))
                self.assertEqual(reel.level(start), tier)
                self.assertLess(abs(reel.remaining(reel.heading(start))-kind), 46)

    def test_charge_keeps_its_preview_walk_and_its_top_lap_repeats(self):
        # The walk stays in the art's root so the feet can be planted against it.
        # pack.py takes it out of the node's step: the player drives the hold.
        lap = list(source_rows(clip("heavy_still"), 4))
        self.assertEqual(len(lap), 4*reel.END+1)
        for i in (40, 200, 600):
            self.assertAlmostEqual(max(map(abs, lap[i]["travel"][:3])), reel.WALK*i/4, places=4)
        step = int(4*reel.LAP)

        def local(row, name):
            return row[name][:3]  # already relative to the root

        for i in range(4*61, len(lap)-step, 7):
            for name in ("main", "off", "left_toe", "right_toe", "hammer", "hips"):
                self.assertLess(dist(local(lap[i], name), local(lap[i+step], name)), 1e-4)
            self.assertLess(angle(lap[i]["hammer"][3:], lap[i+step]["hammer"][3:]), .01)

    def test_the_hold_names_its_planted_feet(self):
        spans = clip("heavy_still")["extras"]["slop_support"]["spans"]
        for side in ("left", "right"):
            held = [s for s in spans if s["point"] == side+"_toe" and s["mode"] == "pivot"]
            self.assertGreater(len(held), 12)

    def test_held_opening_uses_the_same_flat_as_carry_a(self):
        # The pre-charge blend sees a directed flat even on a symmetric drum.
        first = next(iter(source_rows(clip("heavy_still"), 4)))
        self.assertGreater(apply(first["hammer"][3:], (1, 0, 0))[1], 0)

    def test_a_face_leads_each_crossing(self):
        for level in range(1, 4):
            for kind in reel.CLASSES:
                take = clip(f"heavy_{level}_{kind}")
                marks = take["extras"]["slop_support"]["cosmetic"]
                rows = [r["hammer"] for r in source_rows(take, 4)]

                def centre(row):
                    offset = apply(row[3:], (0, 0, CENTER))
                    return [a+b for a, b in zip(row[:3], offset)]

                self.assertEqual("face_a" in marks, level > 1)
                # The two faces are alike. Either may lead, but one of them does:
                # the drum meets its target end on.
                for name in ("face_b", "face_a"):
                    if name not in marks:
                        continue
                    i = int(marks[name]*4)
                    before, after = centre(rows[i-2]), centre(rows[i])
                    axis = apply(rows[i][3:], (0, 1, 0))
                    along = sum(n*(b-a) for n, a, b in zip(axis, before, after))
                    self.assertGreater(abs(along), .7*dist(before, after))

    def test_the_climb_keeps_the_nearer_face(self):
        for level in (2, 3):
            for kind in reel.CLASSES:
                name = f"heavy_{level}_{kind}"
                take = clip(name)
                marks = take["extras"]["slop_support"]["cosmetic"]
                start = int(4*(marks["face_b"]+2))  # end of the first hit window
                end = int(4*marks["face_a"])
                turns = [r["hammer"][3:] for r in source_rows(take, 4)][start:end+1]
                roll = 0
                for (x, y, z, w), following in zip(turns, turns[1:]):
                    # Only the twist around local Z counts. Ignore quaternion sign.
                    dz, dw = mul((-x, -y, -z, w), following)[2:]
                    roll += remainder(2*atan2(dz, dw), 2*pi)
                # Beyond a quarter turn the other face was nearer.
                self.assertLessEqual(abs(roll), pi/2, name)

    def test_the_drum_is_checked_by_the_target_and_carries_through(self):
        for level in range(1, 4):
            take = clip(f"heavy_{level}_396")
            rows = [r["hammer"] for r in source_rows(take, 4)]
            i = int(take["extras"]["slop_support"]["cosmetic"]["face_b"]*4)

            def centre(row):
                offset = apply(row[3:], (0, 0, CENTER))
                return [a+b for a, b in zip(row[:3], offset)]

            before = dist(centre(rows[i-4]), centre(rows[i]))
            after = dist(centre(rows[i]), centre(rows[i+4]))
            # The hit takes about half its speed. It goes on through.
            self.assertLess(after, .6*before)
            self.assertGreater(after, .25*before)

    def test_smash_lands_on_the_floor_and_reaches_the_offset_husk(self):
        corners = [(x*d/2, offset+y*w/2, z)
                   for a, b, w, d, _, offset in HAMMER.parts[4:]
                   for x in (-1, 1) for y in (-1, 1) for z in (a, b)]
        for tier in (2, 3):
            for kind in reel.CLASSES:
                take = clip(f"heavy_{tier}_{kind}")
                art = take["extras"]["slop_support"]
                mark = round(4*art["cosmetic"]["face_a"])
                rows = list(source_rows(take, 4))
                for row in rows[mark:mark+17]:
                    prop = row["hammer"]
                    bottom = prop[1]+HAMMER.length*min(apply(prop[3:], p)[1] for p in corners)
                    self.assertAlmostEqual(bottom, 0, delta=.01)

                # The middle of the strike capsule alone reaches both distances
                # at the mark, including the side take after the first push.
                prop = rows[mark]["hammer"]
                x, y, z = add(prop[:3], apply(prop[3:], (0, 0, CENTER)))
                for side in (0, -.19, -.65):
                    for ahead in (2.1, 2.5):
                        gap = (max(0, abs(x-side)-.3), max(0, -y, y-1.95), max(0, abs(z-ahead)-.3))
                        self.assertLess(dist(gap, (0, 0, 0)), HAMMER.radius)

    def test_long_hold_release_either_side_of_the_boundary(self):
        # A 139-tick press landed on both sides of the same pickup threshold.
        def travel(kind, mark):
            art = clip(f"heavy_3_{kind}")["extras"]["slop_support"]
            return art["root"][round(4*art["cosmetic"][mark])][3]

        for mark in ("face_b", "face_a"):
            self.assertAlmostEqual(travel(306, mark), travel(396, mark), places=4)

    def test_four_pickups_share_the_blow_and_recovery(self):
        for level in range(1, 4):
            master = clip(f"heavy_{level}_396")
            base = master["extras"]["slop_support"]["cosmetic"]
            source = list(source_rows(master, 4))[int(4*base["face_b"]):]
            for kind in reel.CLASSES[:3]:
                cut = clip(f"heavy_{level}_{kind}")
                marks = cut["extras"]["slop_support"]["cosmetic"]
                if level > 1:
                    self.assertEqual(marks["face_a"]-marks["face_b"], base["face_a"]-base["face_b"])
                tail = list(source_rows(cut, 4))[int(4*marks["face_b"]):]
                self.assertEqual(len(tail), len(source))
                for x, y in zip(tail, source):
                    for k in ("main", "off", "hips", "hammer"):
                        # The hands settle from wherever the hold left them.
                        self.assertLess(dist(x[k][:3], y[k][:3]), .1)
                    self.assertLess(angle(x["hammer"][3:], y["hammer"][3:]), 3)


if __name__ == "__main__":
    unittest.main()
