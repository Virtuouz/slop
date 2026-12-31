"""Check the remote cuts on the same keys that go to BossShots."""
import json
from pathlib import Path
import unittest

from s19 import CAGES, PIXELS, knight, runner, tick
from bake import apply


class RemoteCuts(unittest.TestCase):
    def test_only_the_knight_remains_in_the_high_shot(self):
        p = runner().tracks['hips']
        hidden = [q for q in p if tick(1577) <= q[0] <= tick(1616)]
        self.assertEqual([tick(1577), tick(1616)], [q[0] for q in hidden])
        # Linear translation between these marks stays above the high eye.
        self.assertTrue(all(-q[2]/PIXELS > 10 for q in hidden))
        s = knight().tracks['hips']
        self.assertTrue(all(1.7 < -q[2]/PIXELS < 2.1 for q in s[:-1]))
        self.assertEqual(1665, max(last for _, last, *_ in CAGES))

    def test_front_plant_and_cut(self):
        p = runner().tracks
        inverted = next(q for q in p['hips'] if q[0] == tick(1619))
        self.assertGreater(apply(inverted[4:], (0, -1, 0))[1], .4)
        planted = [q for q in p['hips'] if tick(1624) <= q[0] <= tick(1690)]
        self.assertEqual(tick(1624), planted[0][0])
        self.assertEqual(1, len({(q[1], q[3]) for q in planted}))
        chest = next(q for q in p['chest'] if q[0] == tick(1624))
        self.assertGreater(apply(chest[4:], (0, 0, -1))[2], .6)
        scene = json.loads((Path(__file__).resolve().parents[1] /
                            'src/main/resources/stage/s19.json').read_text())
        cuts = [k['t'] for k in scene['camera'] if k.get('cut')]
        self.assertEqual(1, len(cuts))
        self.assertAlmostEqual(tick(1691), cuts[0], places=5)
        self.assertAlmostEqual(tick(1692), scene['end'], places=5)


if __name__ == '__main__':
    unittest.main()
