import json
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest

from seek import check


class SeekTest(unittest.TestCase):
    def setUp(self):
        temp = TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.scene = dict(fps=30, aspect="4:3", actors=[dict(
            name="A", type="player", gear={"mainhand": 'costume:"runner"'},
            actions=[dict(op="move")])])
        skin = "slop_testbed:textures/props/runner.png"
        self.row = dict(actor="A", uuid="a", id=-1, skin=skin, costume=skin,
                        main="arc", off="-", requested="move", shown="move",
                        owned=True, excluded=True, mark=[0, 1], feet=[0, 1],
                        head=[0, .5], right=[0, 0], panelMount=[0, .8])

    def take(self, late, **changes):
        folder = self.root / ("probe-late" if late else "probe-full")
        folder.mkdir()
        with (folder / "audit.jsonl").open("w") as audit:
            for frame in range(3):
                index = frame - int(late)
                row = dict(self.row, time=frame * 2 / 3, frame=frame, saved=index,
                           hurt=int(frame == 0 and len(self.scene["actors"][0]["actions"]) > 1),
                           starts=[] if frame else [1])
                if frame == 1:
                    row.update(changes)
                print(json.dumps(row), file=audit)
                if index >= 0:
                    (folder / f"{index:05}.png").write_bytes(b"held" if frame else b"start")

    def report(self):
        return check(self.root, self.scene, "probe", 100, 1, 3)

    def test_held_image_is_not_a_second_event(self):
        self.take(False)
        self.take(True)
        report = self.report()
        self.assertEqual([], report["errors"])
        self.assertEqual([], report["differentImages"])
        self.assertEqual([[101, 102]], report["lateDuplicates"])

    def test_extra_flash_frame_outside_the_cue(self):
        self.scene["actors"][0]["actions"].append(dict(op="hit", t=0, duration=.5))
        self.take(False, hurt=1)
        self.take(True, hurt=1)
        self.assertIn((101, "A", "flash"), self.report()["errors"])

    def test_tip_in_projected_heights(self):
        self.take(False)
        self.take(True, right=[.375, 0])
        report = self.report()
        self.assertEqual([(101, "A", ["right"])], report["errors"])
        self.assertEqual(1, report["maxBodyHeights"]["right"])

    def test_repeated_failures_are_still_failures(self):
        self.row.update(skin="wrong", costume="wrong", owned=False, excluded=False)
        self.take(False, starts=[1])
        self.take(True, starts=[1])
        errors = self.report()["errors"]
        self.assertIn(("A", "wrong costume"), errors)
        self.assertIn(("A", "visits", [1, 1]), errors)
        self.assertIn((101, "A", "identity or route"), errors)
        self.assertIn((101, "A", "mirror or skin"), errors)
