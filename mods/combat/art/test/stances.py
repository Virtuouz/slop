"""Build a disposable BossShots pack from Combat's own drawings and stance fixtures."""
import json
from pathlib import Path
import shutil
import sys
import tempfile

MOD = Path(__file__).resolve().parents[2]
RES = MOD/"src/main/resources"
ANIMATIONS = Path("assets/slop_combat/slop_combat/animation")


def loops(name):
    return json.loads(Path(__file__).with_name("stances").joinpath(name+".json").read_text())


def write(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2)+"\n")


def pack(folder):
    data = folder/"datapacks/stance921"
    assets = folder/"resourcepacks/stance921"
    for path, version in ((data, 48), (assets, 34)):
        write(path/"pack.mcmeta", dict(pack=dict(pack_format=version, description="Combat stance trials")))

    # Guard reply manifests pin the stock sword bytes. Give the same moves a new drawing.
    style = json.loads((RES/"data/slop_combat/slop_combat/moveset/sword.json").read_text())
    write(data/"data/stance_trial/slop_combat/moveset/sword.json", style)
    write(data/"data/stance_trial/slop_combat/weapon/sword.json",
          dict(items="minecraft:iron_sword", moveset="stance_trial:sword", priority=1000))
    sword = json.loads((RES/ANIMATIONS/"sword.json").read_text())
    sword["locomotion"] = loops("sword")
    write(assets/"assets/stance_trial/slop_combat/animation/sword.json", sword)

    hammer = json.loads((RES/ANIMATIONS/"hammer.json").read_text())
    hammer["locomotion"] = loops("hammer")
    write(assets/ANIMATIONS/"hammer.json", hammer)

    # Temporary light tracks for the stand, until the dagger drawing lands.
    daggers = json.loads((RES/ANIMATIONS/"sword.json").read_text())
    daggers["pair"]["locomotion"] = loops("daggers")
    write(assets/ANIMATIONS/"dagger.json", daggers)


def bound(folder):
    """Exercise the same sword poses through a compiled v2 light graph."""
    sys.path.insert(0, str(MOD/"art"))
    from bake import write as gltf
    from kit import CALIBRATION, Motion, Move, cut, draw
    from kit.export import bundle, fragments, java

    sword = json.loads((RES/ANIMATIONS/"sword.json").read_text())
    sword["locomotion"] = loops("sword")
    rows = sword["locomotion"].pop("rows")
    move = Move(cut(6, 7, 14), (6, 8), {})
    drawing = draw(move, Motion())
    graph, profile = fragments(move, drawing["extras"]["slop_support"])
    with tempfile.TemporaryDirectory() as d:
        root = Path(d)
        gltf(root/"source/sketch/cut.gltf", drawing)
        bundle(root, graph, profile, animation="stance_trial:load", drawing=sword, rows=rows)
        java("Preview", d, "false", "", str(CALIBRATION["base"]))
        for kind, slot, version in (("assets", "resourcepacks", 34), ("data", "datapacks", 48)):
            target = folder/slot/"bound921"
            shutil.copytree(root/kind, target/kind, dirs_exist_ok=True)
            write(target/"pack.mcmeta", dict(pack=dict(pack_format=version, description="Bound sword carry")))


if __name__ == "__main__":
    if sys.argv[2:] == ["--bound"]:
        bound(Path(sys.argv[1]))
    else:
        pack(Path(sys.argv[1]))
