"""The playable hammer continues from the catch or returns with one press."""
import json
from math import dist
from pathlib import Path
import sys
import unittest
from tempfile import TemporaryDirectory

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from bake import apply
from kit.hammer import HAMMER
from kit.hammer_check import source_rows
from kit.hammer_exchange import add, angle
from trial.hammer.main import pack


class MainTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.parts = {}
        for name in ("main", "main_slam"):
            clip = json.loads((pack.HERE/(name+".gltf")).read_text())
            cls.parts[name] = list(source_rows(clip, 4))
        cls.start, cls.finish = cls.parts.values()

    def test_patch(self):
        # The planted corner has given way to a drag. Check every quarter tick.
        center = (0, 0, sum(HAMMER.head[:2])/2)
        base = HAMMER.head[1]
        corners = [(base*x*d/2, base*(offset+y*w/2), base*z)
                   for a, b, w, d, _, offset in HAMMER.parts[4:]
                   for x in (-1, 1) for y in (-1, 1) for z in (a, b)]

        def clearance(row):
            h = row["hammer"]
            return h[1]+min(apply(h[3:], p)[1] for p in corners)

        # At the slam the rim follows the floor from tick 63.5 through 69.
        for row in self.finish[82:105]:
            self.assertLess(abs(clearance(row)), .0001)
        path = []
        for row in self.finish[:21]:
            h = row["hammer"]
            self.assertLess(abs(clearance(row)), .009)
            path.append(add(add(row["travel"], h[:3]), apply(h[3:], center)))
        for i, (a, b) in enumerate(zip(path, path[1:])):
            self.assertLess(b[2], a[2])
            self.assertGreater(dist(a, b)*80, 1 if i >= 18 else 2.5)
            self.assertLess(dist(a, b)*80, 3.1)

    def test_join_and_returns(self):
        self.assertEqual((len(self.start), len(self.finish)), (249, 165))
        for a, b in [(self.start[172+i], self.finish[i]) for i in range(21)] + [
                (self.start[0], self.start[-1]), (self.start[0], self.finish[-1])]:
            for key in ("hips", "hammer", "main", "off", "left_toe", "right_toe"):
                self.assertLess(dist(a[key][:3], b[key][:3]), 1e-5, key)
            for key in ("hips", "hammer", "chest"):
                # Fast ends a third of a degree off the opening drum orientation.
                tolerance = .34 if b is self.finish[-1] and key == "hammer" else .001
                self.assertLess(angle(a[key][3:], b[key][3:]), tolerance, key)
        self.assertAlmostEqual(self.start[172]["travel"][2]+self.finish[-1]["travel"][2], 1.13)
        self.assertAlmostEqual(self.start[-1]["travel"][2], .77)

    def test_spin_response(self):
        graph = {}
        with TemporaryDirectory() as directory:
            folder = Path(directory)
            (folder/"source/sketch").mkdir(parents=True)
            pack.add_special(folder, {"nodes": {}}, graph, {})
        blows = graph["nodes"]["special"]["blows"]
        self.assertEqual(len(blows), 5)
        curve = blows[0]["speed_response"]
        self.assertTrue(all(b["speed_response"] == curve for b in blows))
        for key in ("blocks_per_second", "push", "ticks", "boss_points"):
            self.assertTrue(all(a[key] < b[key] for a, b in zip(curve, curve[1:])))
        self.assertTrue(all(b["carry_limit"] > 0 for b in blows[:-1]))
        self.assertNotIn("carry_limit", blows[-1])

    def test_route(self):
        graph, profile = {"nodes": {}}, {"nodes": {}}
        with TemporaryDirectory() as directory:
            folder = Path(directory)
            (folder/"source/sketch").mkdir(parents=True)
            pack.add_main(folder, graph, profile)
            for name in self.parts:
                out = folder/"source/sketch"
                data = json.loads((out/(name+".gltf")).read_text())
                body, eye = data["animations"]
                self.assertEqual((eye["name"], len(eye["channels"])), ("own", 8))
                self.assertTrue(all("swing" not in b for b in graph["nodes"][name]["blows"]))
                for way in ("forward", "back", "left", "right"):
                    step = json.loads((out/(name+"_"+way+".gltf")).read_text())
                    self.assertEqual(len(step["animations"][0]["channels"]), len(body["channels"]))
        rules = profile["nodes"]
        for name, end in (("main", 62), ("main_slam", 41)):
            self.assertEqual(rules[name]["momentum"],
                             dict(decay=0, curve=[[0, 0, 0], [end, end/1.5, end/1.5]]))
        first, = rules["main"]["exits"]
        self.assertEqual(first["target"]["node"], "main_slam")
        self.assertEqual((first["open"], first["yield_at"], first["late"], rules["main"]["buffer"]),
                         (0, 43, 0, 0))
        again, = rules["main_slam"]["exits"]
        self.assertEqual(again["target"]["node"], "main")
        self.assertEqual(again["yield_at"]+first["yield_at"], 83)
        self.assertEqual(sum(rules[n]['budget']['stagger'] for n in ('main','main_slam')), 40)
        slam, haft = graph['nodes']['main_slam']['blows']
        self.assertEqual((slam['stagger_ticks'], haft['stagger_ticks']), (20, 10))
        self.assertEqual((slam['stagger'], haft['stagger']), (24, 12))
        windows = []
        damage = []
        impacts = []
        for name, offset in (("main", 0), ("main_slam", first["yield_at"])):
            rule = rules[name]
            for blow in graph["nodes"][name]["blows"]:
                key = blow["id"]
                if key.startswith("haft_"):
                    head = key.removeprefix("haft_")
                    self.assertEqual(rule["blows"][key]["group"], head)
                    for channel in ("damage", "push", "stagger"):
                        self.assertEqual(rule["blows"][key]["share"][channel]*2,
                                         rule["blows"][head]["share"][channel])
                    continue
                push = rule["budget"]["push"]*rule["blows"][key]["share"]["push"]
                impacts.append((round(push, 6), blow.get("push_direction"), blow["hit_stop"]))
                windows.append((key, *[t+offset for t in blow["at"]], blow["contact"]+offset))
                self.assertEqual((blow["edge"], blow["radius"]), (HAMMER.surface, HAMMER.radius))
                damage.append(rule["budget"]["damage"]*rule["blows"][key]["share"]["damage"])
        self.assertEqual(impacts, [(.02, None, .2), (.19, [1, 0, 0], .6),
                                   (3.7, None, 1.2)])
        self.assertEqual(windows, [("sweep", 11, 14, 12), ("cross", 31, 33.5, 32),
                                   ("slam", 61, 64, 62)])
        self.assertAlmostEqual(damage[0]*2, damage[1])
        self.assertAlmostEqual(damage[0]*3, damage[2])
        self.assertAlmostEqual(sum(damage)/83, 3/34, delta=.0001)
