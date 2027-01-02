"""The vault's clip must still be the vault: a rim that holds, an arch, a cap that lands flat,
and a head that nothing turns about its haft."""
import json
from math import atan2, degrees, dist, sqrt
from pathlib import Path
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply, mul
from kit.hammer import HAMMER
from kit.hammer_check import source_rows
from kit.hammer_exchange import POINTS, add, inv

FOLDER = ART/"trial/hammer/polevault"


class VaultTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.spec = json.loads((FOLDER/"cut.json").read_text())
        cls.rows = list(source_rows(json.loads((FOLDER/"vault.gltf").read_text()), 4))
        throw = cls.spec["throw"]
        cls.launch, cls.landing = throw["launch"][0], throw["landing"]

    def flown(self, tick):
        _, _, up, ahead = self.spec["throw"]["launch"]
        a = max(0, min(tick, self.landing)-self.launch)
        return 0, max(0, up*a-.5*self.spec["throw"]["gravity"]*a*a), ahead*a

    def world(self, tick, name):
        """A point in the world: the clip leaves the throw to the game."""
        row = self.rows[round(tick*4)]
        if name in POINTS:
            local = add(row["hammer"][:3], apply(row["hammer"][3:], POINTS[name]))
        else:
            local = row[name][:3]
        return add(add(row["travel"], local), self.flown(tick))

    def test_throw(self):
        throw = self.spec["throw"]
        air = 2*throw["launch"][2]/throw["gravity"]
        self.assertEqual(throw["gravity"], .0390625)
        self.assertEqual(air, 20)
        self.assertAlmostEqual(self.flown(throw["apex"])[1], 1.953125)
        self.assertEqual(throw["fall"], self.landing-6)
        self.assertAlmostEqual(self.landing-self.launch, air)
        self.assertAlmostEqual(throw["apex"]-self.launch, air/2)
        self.assertEqual(self.spec["events"]["markers"]["landing"], self.landing*4)
        self.assertEqual(self.spec["frames"][1], len(self.rows)-1)

    def test_footprint_and_carry(self):
        end = self.spec["frames"][1]/4
        for tick in (self.landing, end):
            forward = self.rows[round(tick*4)]["travel"][2]+self.flown(tick)[2]
            self.assertAlmostEqual(forward, 5, places=5)
        for name in ("hips", "main", "off", "face_a", "face_b", "left_toe", "right_toe"):
            self.assertLess(dist(add(self.world(0, name), (0, 0, 5)), self.world(end, name)), .01, name)

    def test_rim_holds(self):
        """The body goes up over a head that stays where it bit."""
        first = self.world(self.launch+.75, "a_tip")
        self.assertLess(abs(first[1]), .01)
        for quarter in range(3, 13):
            at = self.world(self.launch+quarter/4, "a_tip")
            self.assertLess(dist(at, first), .01, quarter)
        self.assertGreater(self.world(self.launch+3, "hips")[1], 1.5)

    def test_arch(self):
        """Legs back, hands back with the hammer, its head behind. Forward is +z."""
        for tick in range(int(self.launch)+7, int(self.launch)+11):
            hips = self.world(tick, "hips")
            for toe in ("left_toe", "right_toe"):
                self.assertLess(self.world(tick, toe)[2], hips[2]-.3, tick)
            for hand in ("main", "off"):
                at = self.world(tick, hand)
                self.assertLess(at[2], hips[2]+.15, tick)
                self.assertGreater(at[1], hips[1]+.45, tick)
            for face in ("face_a", "face_b"):
                self.assertLess(self.world(tick, face)[2], hips[2]-.8, tick)

    def test_tuck(self):
        tick = self.landing-6
        hips = self.world(tick, "hips")
        for toe in ("left_toe", "right_toe"):
            at = self.world(tick, toe)
            self.assertGreater(at[2], hips[2], toe)
            self.assertLess(dist(at, hips), .55, toe)

    def test_slam(self):
        """A cap comes down flat and stands there with the feet on the ground."""
        start, stop, contact = (f/4 for f in self.spec["events"]["danger"])
        self.assertEqual((start, contact, stop), (25, 26, 28.25))
        self.assertLess(start, contact)
        self.assertLess(contact, stop)
        for tick in (self.landing, self.landing+2, self.landing+4):
            cap, top = sorted((self.world(tick, "face_a"), self.world(tick, "face_b")),
                              key=lambda p: p[1])
            self.assertLess(abs(cap[1]), .01, tick)
            self.assertAlmostEqual(top[1]-cap[1], 1.4875, delta=.001, msg=tick)
            self.assertLess(dist(top[::2], cap[::2]), .02, tick)
            for toe in ("left_toe", "right_toe"):
                self.assertLess(abs(self.world(tick, toe)[1]), .01, tick)
        self.assertGreater(self.world(self.landing, "face_a")[2], self.world(self.landing, "hips")[2]+1.5)

    def test_descent_reaches_near_and_far(self):
        # The last stride varied by a tick in the stand. Measure from touchdown.
        landing = self.rows[round(self.landing*4)]["travel"][2]+self.flown(self.landing)[2]
        for tick, gap in ((self.landing-2.5, .94), (self.landing, 2.92)):
            row = self.rows[round(tick*4)]
            prop = row["hammer"]
            root = add(row["travel"], self.flown(tick))
            face = HAMMER.calibration["sections"]["head"]
            x, y, z = min((add(root, add(prop[:3], apply(prop[3:], p))) for p in face),
                          key=lambda point: point[1])
            self.assertLess(abs(x), .3)
            self.assertLess(y, 1.95)
            self.assertLess(abs(z-landing-gap), .3+HAMMER.radius)

    def test_no_twirl(self):
        """Both caps are equally good. Only the haft's own path may turn the head, so from one
        quarter tick to the next it never turns about the haft."""
        total = 0
        for before, after in zip(self.rows, self.rows[1:]):
            q0, q1 = before["hammer"][3:], after["hammer"][3:]
            x, y, z, w = mul(q1, inv(q0))
            size = sqrt(x*x+y*y+z*z)
            if size < 1e-12:
                continue
            angle = 2*atan2(size, abs(w))*(1 if w >= 0 else -1)
            haft = apply(q0, (0, 0, 1))
            total += abs(degrees(angle)*sum(a*b for a, b in zip((x/size, y/size, z/size), haft)))
        self.assertLess(total, 2)


if __name__ == "__main__":
    unittest.main()
