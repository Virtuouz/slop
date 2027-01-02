"""A press in the flow must join the next clip in the pose the last one yields in."""
import json
from math import dist
from pathlib import Path
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply
from kit.hammer_check import source_rows
from kit.hammer_exchange import POINTS, add, angle

FOLDER = ART/"trial/hammer/light"


class LightTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = json.loads((FOLDER/"cuts.json").read_text())
        cls.rows = {k: list(source_rows(json.loads((FOLDER/(k+".gltf")).read_text()), 4))
                    for k in cls.spec}

    def test_pickups(self):
        for source, target in (("single", "stop"), ("single", "stopf"), ("stop", "travel"),
                               ("stopf", "travel"), ("stop", "plant"), ("stopf", "plant"),
                               ("stop", "miss"), ("stopf", "miss")):
            mark = self.spec[source]["events"]["yield"]
            entries = self.spec[target]["events"]["entries"]
            self.assertEqual(entries["rest"], 0)
            self.assertGreater(self.spec[target]["events"]["markers"]["blend_end"], entries["catch"])
            outgoing = self.rows[source][mark]
            incoming = self.rows[target][entries["catch"]]
            for name in ("hips", "hammer", "main", "off", "left_toe", "right_toe"):
                self.assertLess(dist(outgoing[name][:3], incoming[name][:3]), 1e-5, (target, name))
            for name in ("hips", "chest", "hammer"):
                self.assertLess(angle(outgoing[name][3:], incoming[name][3:]), .001, (target, name))

    def test_contact_directions(self):
        def strike(name, face):
            spec = self.spec[name]
            i = spec["events"]["danger"][2]-spec["frames"][0]
            path = []
            for row in self.rows[name][i-1:i+1]:
                grip = row["hammer"]
                path.append(add(add(row["travel"], grip[:3]), apply(grip[3:], POINTS[face])))
            return [b-a for a, b in zip(*path)]

        # Track the same point through each blow. Either cap can lead.
        self.assertGreater(strike("single", "face_a")[1], 0)
        across, up, forward = strike("stop", "face_a")
        self.assertLess(up, -abs(across))
        self.assertGreater(forward, 0)
        # The cross goes to the left and away, level.
        across, up, forward = strike("travel", "face_a")
        self.assertGreater(across, abs(up))
        self.assertGreater(forward, abs(up))
        self.assertGreater(strike("miss", "face_a")[0], 0)

    def test_rests(self):
        """A late press starts each later clip from the pose every tail comes home to."""
        home = self.rows["single"][-1]
        for name in ("stop", "stopf", "travel", "plant", "miss"):
            for row in (self.rows[name][0], self.rows[name][-1]):
                # A half-turn leaves the grips in place but swaps the ends of the cage.
                self.assertLess(angle(home["hammer"][3:], row["hammer"][3:]), 90, name)
                for part in ("hips", "hammer", "main", "off"):
                    self.assertLess(dist(home[part][:3], row[part][:3]), .02, (name, part))
