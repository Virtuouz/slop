"""Run with python3 testbed/film/test_contact_rows.py."""
import json
import unittest

import combat_measure
from contact_rows import contact_rows


def trace(hurts):
    frames = [{"t": t, "targets": [{"id": 11}, {"id": 22}]} for t in (0, 5, 12)]
    return combat_measure.Trace(json.dumps(row) for row in [*frames, *hurts])


class ContactRowsTest(unittest.TestCase):
    hurts = [
        {"hurt": 11, "t": 5, "serverTick": 6, "damage": 4},
        {"hurt": 11, "t": 7, "serverTick": 8, "damage": 2, "node": "wrath", "age": 7},
        {"hurt": 11, "t": 7, "serverTick": 8, "damage": 2, "node": "wrath", "age": 7},
        {"hurt": 22, "t": 7, "serverTick": 8, "damage": 1},
    ]
    expected = [(11, 5), (11, 7), (11, 7), (22, 7)]

    def test_nearby_hits_and_second_victim(self):
        take = trace(self.hurts)
        # T3 will check every contact before the film groups hits for display.
        self.assertEqual([5], combat_measure.blows(take, 4))
        self.assertEqual(self.hurts, contact_rows(take, self.expected))

    def test_only_second_victim_hurt(self):
        take = trace([self.hurts[-1]])
        # T3 will include other victims even when the first one escaped.
        self.assertEqual([], combat_measure.blows(take, 1))
        self.assertEqual([self.hurts[-1]], contact_rows(take, [(22, 7)]))

    def test_missing_row(self):
        for index in range(len(self.hurts)):
            with self.subTest(index=index), self.assertRaisesRegex(ValueError, "missing"):
                contact_rows(trace(self.hurts[:index] + self.hurts[index + 1:]), self.expected)

    def test_same_count_wrong_victim(self):
        with self.assertRaisesRegex(ValueError, "22, 7"):
            contact_rows(trace(self.hurts[:3] + [self.hurts[1]]), self.expected)

    def test_extra_spaced_hit(self):
        take = trace([self.hurts[0], {"hurt": 11, "t": 10, "serverTick": 11, "damage": 1}])
        # T3 will reject extras even when the film stops at the expected count.
        self.assertEqual([5], combat_measure.blows(take, 1))
        self.assertEqual([5, 10], combat_measure.blows(take, 2))
        with self.assertRaisesRegex(ValueError, "unexpected"):
            contact_rows(take, [(11, 5)])

    def test_no_contact(self):
        take = trace([])
        self.assertEqual([], combat_measure.blows(take, 1))
        self.assertEqual([], contact_rows(take, []))
        with self.assertRaisesRegex(ValueError, "missing"):
            contact_rows(take, [(11, 5)])


if __name__ == "__main__":
    unittest.main()
