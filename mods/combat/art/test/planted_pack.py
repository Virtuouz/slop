"""Stage the P2 test data and resource packs after PlantedTest."""
import hashlib
import json
from pathlib import Path
import sys

mod = Path(__file__).resolve().parents[2]
main = mod / "src/main/resources"
shots = Path(sys.argv[1])
data = shots / "datapacks/p2"
assets = shots / "resourcepacks/p2"
source = main / "assets/slop_combat/slop_combat"
trial = "p2:sword"


def put(root, name, value):
    path = root / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(value if isinstance(value, bytes) else json.dumps(value).encode())


def load(kind):
    return json.loads((main / f"data/slop_combat/slop_combat/{kind}/sword.json").read_text())


def write(kind, value):
    put(data, f"data/p2/slop_combat/{kind}/sword.json", value)


for folder, version in [(data, 48), (assets, 34)]:
    put(folder, "pack.mcmeta", dict(pack=dict(pack_format=version, description="P2 sword replay")))

profile = json.loads((mod / "src/test/resources/planted-profile.json").read_text())
binding = profile["rules"]["binding"]
clip = (source / "clip/sword.clip").read_bytes()
stance = (source / "animation/sword.json").read_bytes()
support = (mod / "build/planted.json").read_bytes()
put(assets, "assets/p2/slop_combat/clip/sword.clip", clip)
put(assets, "assets/p2/slop_combat/animation/sword.json", stance)
put(assets, "assets/p2/slop_combat/support/sword.json", support)
write("support", support)
write("profile", profile)
bake = dict(clip=trial, sha256=hashlib.sha256(clip).hexdigest(), ticks=80,
            sockets=dict(main=binding["main"]), bridges=["middle", "wrath", "high"])
write("manifest", dict(revision="planted", stance=binding["stance"], rig=binding["rig"],
                       stance_sha256=hashlib.sha256(stance).hexdigest(), support={trial: bake}))

path = load("path")
path["tracks"]["stand"] = [[t, 0, 0, 0, 0, 0, 0, 1] for t in [0, 80]]
write("path", path)
graph = load("graph")
graph["edges"]["blade"] = [[0, 0, .3], [0, 0, .815]]
for node in graph["nodes"].values():
    node["clip"] = trial
    node["blows"][0]["radius"] = .01
write("graph", graph)
style = load("moveset")
style["moves"] = dict(light=trial)
del style["ability"]
write("moveset", style)
write("weapon", dict(items="slop_weapons:sword", moveset=trial, priority=1000))
