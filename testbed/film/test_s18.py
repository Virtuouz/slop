"""Checks for the two handles, disappearing runner and camera clock."""
import json
from pathlib import Path
import unittest

import s18


class VanishingLeap(unittest.TestCase):
    def test_clock(self):
        path = Path(__file__).parents[1] / 'src/main/resources/stage/s18.json'
        scene = json.loads(path.read_text())
        self.assertEqual(scene['fps'], 30)
        self.assertAlmostEqual(scene['end'], s18.tick(1578), places=5)
        camera = scene['camera']
        self.assertEqual(camera[0]['t'], 0)
        self.assertAlmostEqual(camera[-1]['t'], s18.tick(1577), places=5)
        self.assertGreater(camera[1]['angles'][1], camera[0]['angles'][1])
        self.assertGreater(camera[-1]['angles'][1], camera[1]['angles'][1])

    def test_sections(self):
        original = s18.runner()
        sections = s18.cast()[1:]
        for n in range(1528, 1578):
            t = s18.tick(n)
            visible = []
            for section in sections:
                keys = section.tracks['hips']
                a = next((k for k in reversed(keys) if k[0] <= t), keys[0])
                b = next((k for k in keys if k[0] >= t), keys[-1])
                if min(a[2], b[2]) > -800:
                    visible.append(section)
            hidden = 1550 <= n <= 1552 or n == 1577
            self.assertEqual(len(visible), 0 if hidden else 1, n)
            if visible:
                self.assertEqual(visible[0].colors != original.colors, 1529 <= n <= 1542)
                for joint in ('blade_l', 'blade_r', 'chest'):
                    track = visible[0].tracks[joint]
                    self.assertTrue(track[0][0] <= t <= track[-1][0])
                    self.assertTrue(all(k in original.tracks[joint] for k in track))

    def test_sockets(self):
        figures = {'runner': s18.runner(), 'knight': s18.knight()}
        for start, end, actor, joint, effect in s18.MARKS:
            self.assertLessEqual(start, end, effect)
            self.assertIn(joint, figures[actor].parents.keys() | figures[actor].colors.keys()
                          | figures[actor].tracks.keys(), effect)
        self.assertEqual(figures['runner'].parents['cyan'], 'blade_l')
        self.assertEqual(figures['runner'].parents['second'], 'blade_r')
        self.assertEqual(figures['knight'].parents['hook'], 'blade_r')

    def test_exit_in_air(self):
        exit_keys = [k for k in s18.PASS if k[0] >= 1573]
        self.assertTrue(all(k[2] > 3 for k in exit_keys))
        self.assertGreater(exit_keys[-2][3], 9)
        self.assertGreater(exit_keys[0][4] - exit_keys[-2][4], 150)


if __name__ == '__main__':
    unittest.main()
