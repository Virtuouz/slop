"""Check the long guard on the tracks consumed by the stage."""
import json
from pathlib import Path
import unittest

from s14 import EFFECTS, PIXELS, knight, runner, tick


class LongGuard(unittest.TestCase):
    def test_sweeps_leave_an_empty_lane(self):
        # Hips to grip bounded by spine, shoulder and arm. Include the full
        # arc and the hook diagonal even when both point along the lane.
        p, s = runner(), knight()
        last = max(p.origin[2] - k[3]/PIXELS for k in p.tracks['hips'])
        first = min(s.origin[2] - k[3]/PIXELS for k in s.tracks['hips'])
        self.assertGreater((first-last)*PIXELS, 2*(12+6+12)+26+30)
        self.assertEqual('blade_r', p.parents['cyan'])
        self.assertEqual('blade_l', p.parents['second'])
        self.assertEqual('blade_r', s.parents['hook'])

    def test_effect_mounts(self):
        actors = {"P": runner(), "S": knight()}
        for start, end, actor, mount, _ in EFFECTS:
            self.assertLessEqual(start, end)
            self.assertIn(mount, actors[actor].tracks)

    def test_handles_and_late_retreat(self):
        scene = json.loads((Path(__file__).resolve().parents[1] /
                            'src/main/resources/stage/s14.json').read_text())
        self.assertEqual(76, round(scene['end']*scene['fps']/20))
        views = scene['camera']
        self.assertEqual(views[0]['eye'], views[1]['eye'])
        self.assertAlmostEqual(tick(1311), views[1]['t'], places=5)
        self.assertAlmostEqual(tick(1317), views[-1]['t'], places=5)
        for actor in runner(), knight():
            keys = actor.tracks['hips']
            self.assertEqual(tick(1264), keys[0][0])
            self.assertEqual(tick(1339), keys[-1][0])
        depth = {k[0]: k[3]/PIXELS for k in runner().tracks['hips']}
        self.assertGreater(depth[tick(1311)]-depth[tick(1308)], 2)
        self.assertEqual(depth[tick(1317)], depth[tick(1338)])
