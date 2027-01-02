import json
import tarfile
import tempfile
import unittest
from pathlib import Path

from import_weapon import JOINTS, package, face_origin
from install import graph, local


class GamePackageTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.game = Path(tmp.name)
        self.out = self.game/'result'
        self.rows = []
        for i in range(5):
            tracks = {k: [i/4, 0, 1, 1, 0, 0, 0] for k in JOINTS + ['hammer','blade']}
            tracks['tip'] = [i/4+17/32,0,1,1,0,0,0]
            self.rows.append(dict(tick=i/4, tracks=tracks))
        self.hit = dict(start=0,contact=.5,end=1,damage=1,stagger='middle')
        self.move = dict(name='main',input='main',world='main.world.json',
                         ticks=dict(end=1),hitWindows=[self.hit])
        (self.game/'kit.md').write_text('Test')

    def export(self):
        (self.game/'main.world.json').write_text(json.dumps(self.rows))
        (self.game/'moves.json').write_text(json.dumps(dict(moves=[self.move])))
        package(self.game,self.out)
        return {p.name:p.read_bytes() for p in self.out.iterdir()}

    def test_packed_drawings_reproduce_every_resource(self):
        expected = self.export()
        with tarfile.open(self.game/'drawings.tar.xz', 'w:xz') as bundle:
            for source in self.game.glob('*.json'):
                bundle.add(source, arcname=source.name)
                source.unlink()
        packed = self.game/'packed'
        package(self.game, packed)
        self.assertEqual(expected, {p.name:p.read_bytes() for p in packed.iterdir()})

    def test_aliases_write_identical_resources(self):
        first = self.export()
        self.move['file'] = self.move.pop('world')
        self.move['windows'] = self.move.pop('hitWindows')
        self.assertEqual(first,self.export())
        self.hit['tick'] = self.hit.pop('contact')
        self.hit['window'] = [self.hit.pop('start'),self.hit.pop('end')]
        self.assertEqual(first,self.export())
        self.assertEqual(b'SLCP\x02',first['main.clip'][:5])

    def test_point_contact_uses_one_sample(self):
        self.hit.update(start=1, stop=1, contact=1, end=1)
        hit = json.loads(self.export()['main.move.json'])['windows'][0]
        self.assertEqual((.75,1), (hit['start'],hit['end']))

    def test_bad_timing(self):
        self.rows[1]['tick'] = .33
        with self.assertRaisesRegex(ValueError, '0.25'):
            self.export()

    def test_missing_joint(self):
        del self.rows[2]['tracks']['ankle.r']
        with self.assertRaisesRegex(ValueError,'ankle.r'):
            self.export()

    def test_orbit_faces_origin_and_preserves_curvature(self):
        rows = [dict(tracks={'hips': [-2,y,1,1,0,0,0], 'tip': [0,0,1,1,0,0,0]}) for y in [0,1]]
        face_origin(rows)
        first, second = [r['tracks']['hips'] for r in rows]
        self.assertAlmostEqual(0,first[0])
        self.assertAlmostEqual(2,first[1])
        self.assertAlmostEqual(1,second[0])
        self.assertAlmostEqual(2,second[1])
        self.assertAlmostEqual(-2**-.5,second[6])

    def test_bad_window(self):
        self.hit['contact'] = 2
        with self.assertRaisesRegex(ValueError,'bad hit interval'):
            self.export()

    def test_measured_edges(self):
        # Turn the bit through 90 degrees in Blender's XY plane.
        for row in self.rows:
            root = row['tracks']['hammer']
            root[3:] = [2**-.5,0,0,2**-.5]
            row['tracks']['tip'][:2] = [root[0],17/32]
        path = json.loads(self.export()['main.path.json'])['tracks']
        for main, tip in zip(path['main'], path['tip']):
            self.assertEqual([.53125,0,0],local(main,tip))

    def test_projectile_with_cable_returns_on_seating_cue(self):
        self.move.update(projectileTrack='tip', sounds=[dict(cue='seat',tick=.75)])
        self.move['ticks']['release'] = .25
        for row in self.rows:
            row['cable'] = [[0,0,0], [0,.5,.1], [0,1,0]]
        out = self.export()
        flight = json.loads(out['main.move.json'])['throw']
        self.assertEqual((.25,.75), (flight['leave'],flight['back']))
        tracks = json.loads(out['main.path.json'])['tracks']
        self.assertEqual(5,len(tracks['flying']))
        self.assertGreater(tracks['chain_length'][0][1],1)

    def test_orbit_sweep(self):
        self.hit.pop('contact')
        self.hit['shape'] = 'orbit'
        self.assertEqual(1,json.loads(self.export()['main.move.json'])['windows'][0]['contact'])

    def test_thrown_equipment_is_not_the_weapon(self):
        self.move['thrown'] = dict(track='gear', source='contacted slot', catch=.25, release=.5, impact=.75)
        move = json.loads(self.export()['main.move.json'])
        self.assertEqual(.75, move['equipment']['impact'])
        self.assertNotIn('throw', move)
        self.move['thrown']['source'] = 'ground'
        move = json.loads(self.export()['main.move.json'])
        with self.assertRaisesRegex(ValueError, 'retired equipment pickup'):
            graph('test', {'main': (move,{})}, [[None,'main']], {})

    def test_full_body_and_chain(self):
        self.move['hitWindows'].append(dict(self.hit, line=['toe.l','toe.r']))
        for row in self.rows:
            row['chain'] = [[0,0,0],[0,1,0]]
        tracks = json.loads(self.export()['main.path.json'])['tracks']
        self.assertEqual(9, len(tracks))
        self.assertIn('toe_l', tracks)

    def test_empty_cable(self):
        for row in self.rows:
            row['cable'] = []
        path = json.loads(self.export()['main.path.json'])['tracks']
        self.assertEqual([0,0,0],path['chain_length'][0][1:4])


if __name__ == '__main__':
    unittest.main()
