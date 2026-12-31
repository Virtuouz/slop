"""Bake the stock counter and the trial shove into build/guard for comparison.

Copy source/slop_combat/counter_reply.gltf to art/clips/slop_combat and run
compileClips to update the stock drawing. Keep the shield placeholders separate."""
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parents[1]), str(HERE)]
from bake import write  # noqa: E402
from kit import ROOT, draw  # noqa: E402
from kit.export import java, prepare  # noqa: E402

REPLIES = {"counter_reply": "sword_counter.py", "guard_shove": "shield_shove.py"}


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
