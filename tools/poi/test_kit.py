"""Tests of the kit. Run: python3 -B -m unittest discover -s tools/poi"""

import json
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build  # noqa: E402
import poi_kit as kit  # noqa: E402


class KitTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.folder = Path(self.temp.name) / "ninth_tollhouse"
        shutil.copytree(kit.FAMILIES / "ninth_tollhouse", self.folder)

    def files(self):
        return {f.relative_to(self.folder): f.read_bytes() for f in self.folder.rglob("*") if f.is_file()}

    def fails(self, code, call):
        with self.assertRaises(kit.KitError) as caught:
            call()
        self.assertTrue(str(caught.exception).startswith(code), caught.exception)

    def test_same_bytes_each_time(self):
        before = self.files()
        shutil.rmtree(self.folder / "pack")
        build.build(self.folder, False)
        self.assertEqual(before, self.files())
        build.build(self.folder, True)

    def test_an_edit_by_hand_stops_the_build(self):
        style = self.folder / "pack/data/slop_places/slop_poi/style/ninth_tollhouse/toll_timber.json"
        style.write_text(style.read_text().replace("calcite", "stone"))
        self.fails("K-204", lambda: build.build(self.folder, False))
        self.assertIn("minecraft:stone\"", style.read_text())

    def test_an_old_pack_is_noticed(self):
        source = self.folder / "family.py"
        source.write_text(source.read_text().replace('of("calcite")', 'of("stone")'))
        self.fails("K-207", lambda: build.build(self.folder, True))

    def test_mistakes(self):
        family = kit.Family(self.folder)
        block = kit.v({"s": "stone"}, ["s"])
        self.fails("K-205", lambda: family.scene("a", block, "#x:dry", size=0))
        self.fails("K-206", lambda: family.scene("a", block, "#minecraft:is_overworld"))
        self.fails("K-203", lambda: family.piece("b", "wall", kit.v({"s": "stone"}, ["s" * 12])))
        self.fails("K-208", lambda: family.style("d", {"path": kit.of("gravel")}))
        family.shape("c")
        self.fails("K-202", lambda: family.shape("c"))

    def test_a_newer_brief_is_refused(self):
        brief = self.folder / "brief.json"
        brief.write_text(json.dumps(json.loads(brief.read_text()) | {"schema": 2}))
        self.fails("K-201", lambda: kit.Family(self.folder))


if __name__ == "__main__":
    unittest.main()
