"""Where the haft lies in the chest, cell by cell, without rendering.

python3 -B mods/combat/art/trial/hammer/depth.py [word ...]"""
from pathlib import Path
import runpy
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from kit import draw
from kit.hammer import HAMMER
from kit.table import table

spec = runpy.run_path(str(HERE/"slice.py"))
lines, resolved, errors = table(HERE/"slice.py", spec["steps"], spec["dash"], spec["heavy"])
seen = set()
for cell, (origin, move, motion) in resolved.items():
    name = " ".join(cell)
    if (id(move), repr(motion)) in seen or (sys.argv[1:] and not any(w in name for w in sys.argv[1:])):
        continue
    seen.add((id(move), repr(motion)))
    HAMMER.notes.clear()
    try:
        draw(move, motion)
    except ValueError as error:
        print(name, "FAILED", error)
        continue
    deep = sorted((float(w.split()[1]), t, w) for t, w, _ in HAMMER.notes if w.startswith("haft"))
    spans, last = [], None
    for t in sorted(t for _, t, _ in deep):
        if last is None or t-last > .25:
            spans.append([t, t])
        spans[-1][1] = last = t
    print(name, "clear" if not deep else f"worst {deep[-1][0]} at {deep[-1][1]:g} ({deep[-1][2].split(', ')[1]}); spans "
          + " ".join(f"{a:g}-{b:g}" for a, b in spans))
