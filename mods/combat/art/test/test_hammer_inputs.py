"""Check the eight packaged handoffs against the cached Blender markers."""
import json
from pathlib import Path
import unittest

INPUTS = Path(__file__).resolve().parents[1]/'trial/hammer/inputs'


class HammerInputs(unittest.TestCase):
    def test_link_after_window(self):
        for clip in INPUTS.glob('*.gltf'):
            with self.subTest(path=clip.stem):
                art = json.loads(clip.read_text())['extras']
                event = art['events']
                start, stop, hit = event['danger']
                root = art['slop_support']['root']
                self.assertLess(event['entries']['catch'], start)
                self.assertLess(start, hit)
                self.assertLess(hit, stop)
                self.assertLessEqual(stop, event['yield'])
                self.assertLess(event['yield'], root[-1][0])
                self.assertTrue(event['supports'])

    def test_source_inventory(self):
        self.assertEqual({p.stem for p in INPUTS.glob('*.gltf')},
                         set('forward back left right crouch jump sprint sprintjump'.split()))
