"""The trial mace uses a fixed clock for the entire four-turn special."""
import json
from math import dist
from pathlib import Path
import sys
from tempfile import TemporaryDirectory
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit.hammer_check import source_rows
from trial.hammer.main import pack


class SpecialTest(unittest.TestCase):
    def test_clock_and_binding(self):
        graph, profile = {'nodes': {}}, {'nodes': {}}
        strong, rules = {}, {}
        with TemporaryDirectory() as temp:
            folder = Path(temp)
            (folder/'source/sketch').mkdir(parents=True)
            pack.add_main(folder, graph, profile)
            pack.add_special(folder, profile, strong, rules)
            clip = json.loads((folder/'source/sketch/special.gltf').read_text())
            special = list(source_rows(clip, 4))
            main = list(source_rows(json.loads((folder/'source/sketch/main.gltf').read_text()), 4))
        self.assertEqual(clip['extras']['slop_support']['cosmetic']['blend_end'], 2.25)
        original = json.loads((pack.HERE.parent/'special/special.gltf').read_text())
        self.assertEqual(clip['buffers'], original['buffers'])
        self.assertEqual(len(special), 581)
        for endpoint in (special[0], special[-1]):
            for key in ('hips', 'chest', 'left_toe', 'right_toe', 'main', 'off', 'hammer'):
                self.assertLess(dist(endpoint[key][:3], main[0][key][:3]), .03, key)
        self.assertAlmostEqual(special[-1]['travel'][2], 4.81, places=5)
        self.assertEqual(list(strong['nodes']), ['special'])
        rule = rules['nodes']['special']
        self.assertNotIn('charge', rule)
        node = strong["nodes"]["special"]
        for key, path in node["steer"].items():
            self.assertEqual(path[:185], node["step"][:185], key)
            self.assertAlmostEqual(dist(path[-1], node["step"][-1]), .36, places=5)
        self.assertEqual(rule['roll'], [dict(open=46, close=100)])
        self.assertEqual(rule['momentum']['curve'], [[0, 0, 0], [145, 145/1.5, 145/1.5]])
        self.assertEqual(rule['exits'][0]['target']['node'], 'main')
        for node, end in [('main', 62), ('main_slam', 41)]:
            link, = [e for e in profile['nodes'][node]['exits'] if e['target']['node'] == 'special']
            self.assertEqual(link['yield_at'], end)
            self.assertEqual(link['open'], end-12)
        blows = strong['nodes']['special']['blows']
        self.assertEqual([b['swing'] for b in blows], ['right', 'left']*2+['rise_right'])
        self.assertEqual([b['at'] for b in blows], [(46, 63), (63, 77), (77, 89), (89, 100), (113, 117)])
        self.assertEqual(len({b['id'] for b in blows}), 5)
        self.assertEqual(blows[-1]['contact'], 115)
        self.assertEqual(blows[-1]['hit_stop'], 2)
        self.assertGreater(blows[-1]['damage'], graph['nodes']['main_slam']['blows'][0]['damage'])
