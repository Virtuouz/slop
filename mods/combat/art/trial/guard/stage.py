"""Stage an iron sword with drawn guards for BossShots."""
from hashlib import sha256
import json
import runpy
import shutil
import sys

from replies import HERE, ROOT, draw, java, prepare, write
from kit import RES

OUT = ROOT/"build/guard_trial"
STOCK = RES/"data/slop_combat/slop_combat"
DATA = OUT/"data/guard/slop_combat"
ASSETS = OUT/"assets/guard/slop_combat"


def save(file, obj):
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(obj, indent=2)+"\n")


def bake(name, reply=False):
    move = runpy.run_path(str(HERE/f"{name}.py"))["move"]
    drawing = draw(move, next(iter(move.versions.values())),
                   off=reply or name.startswith("shield"),
                   entries={"counter": 0, "shove": 0} if reply else None)
    drawing["extras"].pop("slop_shield", None)
    write(OUT/"source/guard"/f"{name}.gltf", drawing)


def build():
    if OUT.exists():
        shutil.rmtree(OUT)
    animation = json.loads((RES/"assets/slop_combat/slop_combat/animation/sword.json").read_text())
    animation["guard"] = {}
    for hand, prefix in (("empty", "sword"), ("shield", "shield")):
        slots = animation["guard"][hand] = {}
        for slot in ("raise", "hold", "walk", "release", "recoil_light", "recoil_heavy",
                     "perfect", "broken"):
            name = prefix+"_"+slot
            if (HERE/f"{name}.py").exists():
                bake(name)
                slots[slot] = "guard:"+name
    replies = dict(counter="sword_counter", shove="shield_shove")
    for name in replies.values():
        bake(name, True)
    java("ClipCompiler", OUT/"source", OUT)
    (ASSETS/"support").mkdir()
    style = "sword"
    key = "guard:"+style
    weapon = json.loads((STOCK/"moveset/sword.json").read_text())
    weapon["moves"]["guard"] = key
    save(DATA/f"moveset/{style}.json", weapon)
    stance = ASSETS/f"animation/{style}.json"
    save(stance, animation)
    graph, profile, manifest = (json.loads((STOCK/k/"guard_reply.json").read_text())
                                for k in ("graph", "profile", "manifest"))
    binding = profile["rules"]["binding"]
    binding.update(stance=key, manifest=key, required=[key])
    for target in binding["responses"].values():
        target["graph"] = key
    manifest.update(stance=key, stance_sha256=sha256(stance.read_bytes()).hexdigest())
    templates = manifest.pop("support")
    manifest["support"] = {}
    for node, name in replies.items():
        clip = "guard:"+name
        part = graph["nodes"][node]
        path = DATA/f"support/{name}.json"
        shutil.copy(path, ASSETS/"support")
        support = json.loads(path.read_text())
        step = [row[:4] for row in support["art"]["root"]]
        template = templates[part["clip"]]
        part.update(clip=clip, step=step)
        profile["rules"]["nodes"][node]["motion"]["support"] = clip
        digest = sha256((ASSETS/f"clip/{name}.clip").read_bytes()).hexdigest()
        manifest["support"][clip] = dict(template, clip=clip, sha256=digest)
    manifest["revision"] = sha256(json.dumps([manifest, graph, profile]).encode()).hexdigest()[:16]
    for kind, obj in (("graph", graph), ("profile", profile), ("manifest", manifest)):
        save(DATA/kind/f"{style}.json", obj)
    save(DATA/"weapon/sword.json", dict(items="minecraft:iron_sword", moveset="guard:sword", priority=1000))
    for kind, target, version in (("data", "datapacks", 48), ("assets", "resourcepacks", 34)):
        pack = ROOT/"testbed/run/shots"/target/"guard"
        if pack.exists():
            shutil.rmtree(pack)
        save(pack/"pack.mcmeta", dict(pack=dict(pack_format=version, description="Guard trial")))
        shutil.copytree(OUT/kind, pack/kind)
        print(pack)


if __name__ == "__main__":
    prepare(sys.argv[1] if len(sys.argv) > 1 else None)
    build()
