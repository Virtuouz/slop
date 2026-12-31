"""One overview of the guard clips: python3 -B mods/combat/art/trial/guard/sheet.py

Writes build/review/912.png and 912.txt. Needs the kit's compiled tools and FFMPEG, as
sketch.py does. Per clip a row of its keys from the side and from the rear, then the ready
stance beside each guard, the black shapes and the own view."""
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path[:0] = [str(HERE.parents[1]), str(HERE)]
from kit import CALIBRATION, ROOT, off_hand_faults  # noqa: E402
from kit.export import export, java, prepare  # noqa: E402
import review  # noqa: E402

W, H = 360, 272
SWORD = ["sword_raise", "sword_hold", "sword_walk", "sword_release", "sword_recoil_light",
         "sword_recoil_heavy", "sword_perfect", "sword_counter", "sword_counter_held",
         "sword_broken"]
SHIELD = ["shield_raise", "shield_hold", "shield_walk", "shield_release", "shield_recoil_light",
          "shield_recoil_heavy", "shield_perfect", "shield_shove", "shield_shove_held"]
# Clip, tick and caption of the pictures above the rows.
CONTRAST = [("sword_raise", 0, "READY, SWORD"), ("sword_raise", 5, "GUARD, SWORD"),
            ("shield_raise", 0, "READY, SHIELD"), ("shield_raise", 5, "GUARD, SHIELD")]
SHAPES = [("sword_raise", 0, "ready"), ("sword_raise", 5, "guard"), ("sword_perfect", 1, "perfect block"),
          ("sword_counter", 1, "counter, first live"), ("sword_counter", 3, "counter, end"),
          ("shield_raise", 0, "ready, shield"), ("shield_raise", 5, "guard, shield"),
          ("shield_perfect", 1, "perfect block, shield"),
          ("shield_shove", 1.5, "shove"), ("shield_shove", 2.25, "shove, end")]
OWN = [("sword_raise", 0, "ready"), ("sword_raise", 5, "guard"), ("sword_perfect", 1, "perfect block"),
       ("sword_counter", 1, "counter, first live"), ("sword_counter", 1.5, "counter, middle"),
       ("sword_counter", 3, "counter, end"), ("shield_raise", 5, "guard, shield"),
       ("shield_perfect", 1, "perfect block, shield"), ("shield_shove", 1.5, "shove")]


def main():
    prepare(None)
    base = ROOT/"build/review/912"
    extra = {}
    for name, tick, _ in CONTRAST+SHAPES+OWN:
        extra.setdefault(name, set()).add(tick)
    sheets, report = {}, []
    for name in SWORD+SHIELD:
        spec = runpy.run_path(str(HERE/f"{name}.py"))
        move = spec["move"]
        context, motion = next(iter(move.versions.items()))
        folder = base/name
        if folder.exists():
            shutil.rmtree(folder)
        folder.mkdir(parents=True)
        times = sorted(set(spec["beats"]) | extra.get(name, set()))
        export(folder, move, motion)
        java("Preview", folder, "false", name.upper(), str(CALIBRATION["base"]), *map(str, times))
        sheets[name] = folder/"sheet.png", times, spec["beats"]
        numbers, notes = review.measure(folder, move, motion)
        review.illustrate(folder, notes, move)
        end = move.keys[-1].tick
        if move.quiet:
            # A guard clip has no cut to count. Its arm and its own view still have rules.
            notes = [n for n in notes if "off hand" in n or "own view" in n or "floor" in n
                     or "forearm" in n]
            numbers = f"total {end:g}, the beat it is about {move.live[0]:g} to {move.live[1]:g}" \
                      + numbers[numbers.index(", travel"):numbers.index(", tip in danger")]
        report.append("\n  ".join([f"{name}  ({context})  {spec['__doc__']}", numbers, *notes]))

    def cut(name, tick, view, x, y, w, h, crop=(70, 26, 230, 236)):
        sheet, times, _ = sheets[name]
        a, b, c, d = crop
        return f"paste {x} {y} {w} {h} {W*view+a} {H*times.index(tick)+b} {c} {d} {sheet}"

    rows, top = [], 34
    width = 2680
    rows.append("text 12 24 20 #912  GUARD, BLOCK RECOIL, PERFECT BLOCK AND ITS REPLIES: "
                "sword with an empty hand, sword with a shield")
    # The ready stance beside the guard, from the side, from the rear and as a shape.
    rows.append(f"text 12 {top+20} 16 READY BESIDE GUARD: side, rear three-quarter, shape")
    top += 28
    w, h = 190, 195
    for i, (name, tick, words) in enumerate(CONTRAST):
        for view in (0, 1, 3):
            rows.append(cut(name, tick, view, i*3*w+(0, 1, 2)[(0, 1, 3).index(view)]*w, top, w, h))
        rows.append(f"text {i*3*w+8} {top+h+16} 14 {words}")
    top += h+30
    rows.append(f"text 12 {top+20} 16 SHAPES from the rear three-quarter camera, the figure as "
                "tall as at four blocks in an 854 by 480 window")
    top += 28
    w, h = 228, 234
    for i, (name, tick, words) in enumerate(SHAPES):
        rows.append(cut(name, tick, 3, i*w, top, w, h))
        rows.append(f"text {i*w+8} {top+h+16} 14 {words}, tick {tick:g}")
    top += h+30
    rows.append(f"text 12 {top+20} 16 OWN VIEW: the cross is the aim")
    top += 28
    w, h = 250, 189
    for i, (name, tick, words) in enumerate(OWN):
        rows.append(cut(name, tick, 2, i*w, top, w, h, (0, 0, W, H)))
        rows.append(f"text {i*w+8} {top+h+16} 14 {words}, tick {tick:g}")
    top += h+34
    w, h = 190, 195
    for title, names in (("SWORD, EMPTY HAND", SWORD), ("SWORD AND SHIELD", SHIELD)):
        rows.append(f"text 12 {top+18} 18 {title}: each key from the side, then from the rear")
        top += 30
        for name in names:
            _, _, beats = sheets[name]
            rows.append(f"text 12 {top+12} 14 {name.upper()}   ticks "
                        + " / ".join(f"{t:g}" for t in beats))
            top += 18
            for i, tick in enumerate(beats):
                for view in (0, 1):
                    rows.append(cut(name, tick, view, (2*i+view)*w, top, w, h))
                rows.append(f"text {2*i*w+6} {top+14} 13 {tick:g}")
            top += h+8
    layout = base/"layout.txt"
    layout.write_text("\n".join([f"{width} {top+8}"]+rows)+"\n")
    out = ROOT/"build/review/912.png"
    java("Review", layout, out)
    out.with_suffix(".txt").write_text("\n".join(report)+"\n")
    print("\n".join(report))
    print(out)


if __name__ == "__main__":
    main()
