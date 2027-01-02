"""Clock, handoffs and hit geometry of the combined scythe trial."""
import json
from math import dist
from pathlib import Path
import sys
import unittest
from tempfile import TemporaryDirectory

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from kit.interchange import buffer, tracks
from kit.hammer_exchange import angle
from trial.scythe.main import pack


class ScytheTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        with TemporaryDirectory() as tmp:
            cls.graph, policy = pack.attack(Path(tmp))
        cls.openers = policy['rules']['openers']
        cls.rules = policy['rules']['nodes']
        cls.clips = {name: json.loads((pack.HERE/(name+'.gltf')).read_text())
                     for name in cls.rules}

    def test_handle_is_only_a_secondary_section(self):
        self.assertEqual(self.graph["edges"]["haft"], pack.SECTIONS["haft"])
        for node in self.graph["nodes"].values():
            for blow in node["blows"]:
                self.assertNotEqual(blow["edge"], "haft")
                self.assertLessEqual(blow["radius"], .15)

    def test_press_windows(self):
        self.assertEqual(list(self.rules)[:3], ['reap', 'wheel', 'plant'])
        for name, close, dest in [('reap', 16, 'wheel'), ('wheel', 19.25, 'plant')]:
            rule = self.rules[name]
            link = rule['exits'][-1]
            self.assertEqual(rule['buffer'], 0)
            self.assertEqual(link, dict(on='light', when=[], open=0, yield_at=close,
                                        late=12 if name == 'wheel' else 0,
                                        target=dict(pack.target(dest), entry=0 if name == 'wheel' else 'catch')))
            self.assertEqual(self.graph['nodes'][name]['ticks'], close+10)
        self.assertEqual(self.rules['plant']['exits'][-1]['target'], pack.target('reap'))
        self.assertEqual(self.graph['nodes']['plant']['ticks']+35.25, 56)

    def test_direction_at_every_exit(self):
        # Match the first eligible row at or after down just as Order.due does.
        cases = [('sprint air rising forward', 'rising'), ('sprint air apex falling', 'apex'),
                 ('sprint air falling', 'falling'), ('air crouch', 'jump'),
                 ('sprint crouch', 'sprint'), ('crouch back', 'crouch'),
                 ('back left', 'back'), ('left forward', 'left'),
                 ('right forward', 'right'), ('forward', 'forward')]
        for keys, expected in cases:
            facts = set(keys.split()) | {'press'}
            def first(rows, down):
                return next(r for r in rows if r.get('yield_at', 0) >= down
                            and facts.issuperset(r['when']))
            self.assertEqual(first(self.openers, 0)['target'], pack.target(expected))
            for name, rule in self.rules.items():
                markers = self.clips[name]['extras']['slop_support']['cosmetic']
                down = 0
                for tick in sorted(t for k, t in markers.items() if k.startswith('exit_')):
                    for at in (down, tick-.01):
                        row = first(rule['exits'], at)
                        self.assertEqual(row['yield_at'], tick)
                        self.assertEqual(row['target']['node'], expected)
                        self.assertEqual(row['target']['entry'], 0 if row['late'] else 'catch')
                    down = tick+.01

    def test_marks(self):
        hits, exits, damage = [], [], 0
        for name, (start, *_) in pack.PARTS.items():
            if name in pack.DIRECTIONS:
                continue
            node = self.graph['nodes'][name]
            end = node['ticks']
            rule = self.rules[name]
            self.assertEqual(rule['momentum']['curve'], [[0, 0, 0], [end, end, end]])
            self.assertEqual(rule['roll'], [dict(open=0, close=end)])
            markers = self.clips[name]['extras']['slop_support']['cosmetic']
            self.assertNotIn('main_half_turn', markers)
            exits.extend(start+t for k, t in markers.items() if k.startswith('exit_'))
            for blow in node['blows']:
                self.assertTrue(blow['swing'])
                hits.append((start+blow['contact'], blow['edge']))
                paid = rule['budget']['damage']*rule['blows'][blow['id']]['share']['damage']
                self.assertAlmostEqual(paid, blow['damage'])
                damage += paid
        self.assertEqual(hits, [(5.5, 'edge'), (14.5, 'edge'), (23, 'edge'), (27.5, 'edge'),
                                (34.5, 'butt'), (42.5, 'point'), (47, 'point')])
        self.assertEqual(exits, [6.5, 16, 24.75, 30.5, 35.25, 43, 49])
        self.assertAlmostEqual(damage/7.32, .85, delta=.001)
        lift = self.graph['nodes']['wheel']['lift']
        self.assertEqual((lift[0][1], lift[-1][1]), (0, 0))
        self.assertAlmostEqual(max(h for _, h in lift), .92, delta=.003)

    def test_balance_reaches_the_graph_and_profile(self):
        balance = json.loads((pack.HERE/'balance.json').read_text())
        for name, rule in self.rules.items():
            for blow in self.graph['nodes'][name]['blows']:
                hit = blow['id']
                data = balance[hit.removeprefix(name+'_')]
                profile = rule['blows'][hit]
                self.assertEqual(blow['damage'], data['damage'])
                self.assertEqual(blow['hit_stop'], data['hit_stop'])
                self.assertEqual(blow.get('push_direction'), data.get('push_direction'))
                self.assertAlmostEqual(rule['budget']['push']*profile['share']['push'], data['push'])
                self.assertEqual(blow['edge'], profile['surface'])
                self.assertEqual(self.graph['edges'][blow['edge']], pack.SECTIONS[blow['edge']])

    def test_returns_and_joins(self):
        def pose(name, tick):
            doc = self.clips[name]
            data = tracks(doc, buffer(doc), doc['animations'][0])
            result = {}
            for key, (clock, values, _) in data.items():
                i = min(range(len(clock)), key=lambda i: abs(clock[i]*20-tick))
                self.assertAlmostEqual(clock[i]*20, tick, places=4)
                result[key] = values[i]
            return result

        for a, t, b in [('reap', 16, 'wheel'), ('wheel', 19.25, 'plant'),
                        ('reap', 26, 'reap'), ('wheel', 29.25, 'reap'), ('plant', 20.75, 'reap')]:
            before, after = pose(a, t), pose(b, 0)
            for key in before:
                error = angle if key[1] == 'rotation' else dist
                self.assertLess(error(before[key], after[key]), .001, (a, t, b, key))
