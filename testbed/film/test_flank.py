"""Check the stand clock and lane independently of the film machine."""
import math
import unittest

import flank


class FlankTest(unittest.TestCase):
    def test_escape_clears_fixed_lane_and_stays_clear_through_recall(self):
        lead = flank.lead()["clip"]["tracks"]
        for t, x, _, _, *_ in lead["hips"]:
            if flank.tick(909) <= t <= flank.tick(985):
                self.assertGreater(x/flank.SCALE, 3)
        shaft, cloud = list(flank.markers())[-2:]
        self.assertEqual(shaft["clip"]["origin"], cloud["clip"]["origin"])
        for key in shaft["clip"]["tracks"]["hips"]:
            self.assertEqual(key[1], 0)
        self.assertLess(shaft["until"], flank.tick(1010))
        self.assertGreater(cloud["until"], flank.tick(1010))

    def test_each_white_frame_has_one_moving_card(self):
        cards = list(flank.markers())[:6]
        for frame in range(899, 1013):
            active = [c for c in cards if c["from"] <= flank.tick(frame) < c["until"]]
            self.assertEqual(len(active), int(903 <= frame <= 908))
        self.assertEqual(len({tuple(c["clip"]["origin"]) for c in cards}), 6)

    def test_exported_tracks_follow_figure_reader_contract(self):
        for drawing in (flank.lead(), flank.knight(), *flank.markers()):
            for keys in drawing["clip"]["tracks"].values():
                last = -1
                for key in keys:
                    self.assertGreater(key[0], last)
                    last = key[0]
                    self.assertEqual(len(key), 8)
                    self.assertTrue(all(map(math.isfinite, key)))
                    self.assertAlmostEqual(sum(v*v for v in key[4:]), 1, delta=.001)
