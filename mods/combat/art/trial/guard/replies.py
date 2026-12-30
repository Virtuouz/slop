"""Bake the two replies as the engine's guard reply bundle wants them:

python3 -B mods/combat/art/trial/guard/replies.py

Writes build/guard/source/slop_combat/guard_reply.gltf (the counter cut) and guard_shove.gltf
(the shield shove), and compiles both into build/guard as a check. Each has a track and a
socket for either hand and both entries at tick zero, as one bundle binds a straight sword
and a shield. Copy the two drawings to mods/combat/art/clips/slop_combat/ on a branch that
has the guard replies, point the shove node at guard_shove, and run compileClips there."""
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parents[1]), str(HERE)]
from bake import write  # noqa: E402
from kit import ROOT, draw  # noqa: E402
from kit.export import java, prepare  # noqa: E402

REPLIES = {"guard_reply": "sword_counter.py", "guard_shove": "shield_shove.py"}


def main():
    prepare(None)
    out = ROOT/"build/guard"
    if out.exists():
        shutil.rmtree(out)
    for name, source in REPLIES.items():
        move = runpy.run_path(str(HERE/source))["move"]
        gltf = draw(move, next(iter(move.versions.values())), off=True,
                    entries={"counter": 0, "shove": 0})
        gltf["extras"].pop("slop_shield", None)
        write(out/"source/slop_combat"/f"{name}.gltf", gltf)
        rows = gltf["extras"]["slop_support"]["root"]
        print(name, "step", [[row[0], *(round(v, 3) for v in row[1:4])] for row in rows[::4]])
    java("ClipCompiler", out/"source", out)
    print(out)


if __name__ == "__main__":
    main()
