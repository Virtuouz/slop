import unittest

from test_combat_trace import replay
from timeline import events, mark


class TimelineTest(unittest.TestCase):
    def test_local_skip_and_server_refusal_stay_separate(self):
        rows = replay("R01")
        reply, key = rows[0], rows[3]
        reply["detail"]["result"] = "refused"
        reply["reason"] = "no_press"
        key["id"]["kind"] = "skip"
        key["reason"] = "outside_window"
        key["sample"]["nanos"] = 3000
        self.assertEqual([(3000, "owner", "danger", "outside_window"),
                          (4000, "server", "danger", "light / no_press")],
                         list(events([reply, key])))
        reply["id"]["kind"] = "gap"
        with self.assertRaisesRegex(ValueError, "Incomplete"):
            list(events([reply, key]))

    def test_label_names_the_destination_on_both_views(self):
        source = {"id": {"kind": "yield"}, "detail": {"node": "middle"}, "reason": "high"}
        choice = dict(source, detail={"request": "light", "node": "high"}, reason="")
        self.assertEqual(("node", "to high"), mark(source))
        self.assertEqual(mark(source), mark(choice))


if __name__ == "__main__":
    unittest.main()
