"""Build a disposable BossShots pack from Combat's own drawings and stance fixtures."""
import json
from pathlib import Path
import sys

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


if __name__ == "__main__":
    pack(Path(sys.argv[1]))
