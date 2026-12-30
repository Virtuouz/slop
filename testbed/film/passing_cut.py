#!/usr/bin/env python3
"""Films Passing Cut, the sword's ability, in the real game: alone and out of each blow of the phrase, against one, a
row of three, a wall or a drop behind the enemy and somebody too wide to pass. Each from the left, from above behind and
in the own view, at full speed and at a quarter, with one sheet of single pictures and a table of what the game did.

  passing_cut.py                 all of them, into testbed/build/film/passing_cut
  passing_cut.py alone after2    only these
  passing_cut.py --out <folder>

The cameras stand still, or the glide would not show. SLOP_GRADLE and FFMPEG are read as film.py reads them."""
import argparse
import json
import math
import re
import shutil
import subprocess
import sys
from pathlib import Path

import combat
import film

GROUND, LEAD, TAIL, LASTS = -60, 6, 14, 22
# The phrase: when each blow begins, and when the whole is over.
BLOWS, PHRASE = [0, 8, 21], 40
# Eye and what it looks at. The player begins at 0 0 and looks along z; left is +x.
VIEWS = {"left": "5.2 1.5 0.6 0 0.9 1.7", "above": "0.0 5.7 -0.2 0.0 0.7 1.7", "own": None}
HUSK = combat.HUSK
WALL = [f"fill -4 {GROUND} 3 4 {GROUND + 3} 3 stone_bricks"]
PIT = [f"fill -5 {GROUND - 3} 3 5 {GROUND - 1} 9 air"]
# Whom it meets where (to the left, ahead), what is built for it, and after which blow of the phrase it is pressed.
CASES = {
    "alone": {"targets": [("husk", 0, 2)], "after": 0},
    "nobody": {"targets": [], "after": 0},
    "after1": {"targets": [("husk", 0, 2)], "after": 1},
    "after2": {"targets": [("husk", 0, 2)], "after": 2},
    "after3": {"targets": [("husk", 0, 2)], "after": 3},
    "three": {"targets": [("husk", 0, 2), ("husk", 1.6, 2.6), ("husk", -1.6, 2.6)], "after": 0},
    "row": {"targets": [("husk", 0, 2), ("husk", 0.7, 2), ("husk", -0.7, 2)], "after": 0},
    "mouse": {"targets": [("husk", 0, 2)], "after": 0},
    "fixed": {"targets": [("husk", 0, 2)], "after": 0},
    "boss": {"targets": [("slop_bosses:morwenna_beast", 0, 2.6)], "after": 0},
    "wide": {"targets": [("ravager", 0, 2.6)], "after": 0},
    "wall": {"targets": [("husk", 0, 2)], "after": 0, "built": WALL},
    "drop": {"targets": [("husk", 0, 2)], "after": 0, "built": PIT},
}


def presses(after):
    """When the attack key and the ability's are pressed, in ticks from the first, and how long it all takes."""
    # The stand holds the key through the next tick. The first tap starts on release,
    # three ticks after the script command. Pressing again at 7 misses wrath's window.
    attack = [0, 9, 21][:after]
    begins = (3 + [*BLOWS, PHRASE][after]) if after else 0
    ability = BLOWS[after - 1] + 7 if after else 0
    # The blow that would have come anyway, pressed while the ability still runs.
    attack.append(begins + LASTS - 3)
    length = begins + LASTS + [8, 13, 19][after % 3]
    return attack, ability, begins, length


def floor(step):
    # Stripes show whether a foot stands or slides.
    for z in range(-6, 30):
        step(f"fill -12 {GROUND - 1} {z} 12 {GROUND - 1} {z} {'smooth_stone' if z % 2 else 'polished_andesite'}")
    step(f"fill -12 {GROUND - 3} -6 12 {GROUND - 2} 29 dirt")
    step(f"fill -12 {GROUND} -6 12 {GROUND + 4} 29 air")


def script(names, rate):
    steps, tick = [], 1

    def step(line, wait=0):
        nonlocal tick
        steps.append(f"{tick} {line}")
        tick += wait

    for line in ("gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                 "gamerule announceAdvancements false", "gamerule doMobSpawning false", "time set 5000", "weather clear", "steady",
                 'config slop_mob_affixes {"enabled":false}', f"gui 1 {combat.WIDE} {combat.HIGH}", "gamemode survival @a",
                 "effect give @a resistance infinite 9 true", f"tp @a 0.0 {GROUND} 0.0 0 0"):
        step(line, 1)
    skins = ["slim alex", "wide steve", "wide alex", "slim steve"]
    for name in names:
        step(f"skin {skins[list(CASES).index(name) % len(skins)]}")
        case = CASES[name]
        attack, ability, _, length = presses(case["after"])
        ticks = LEAD + length + TAIL
        floor(step)
        tick += 1
        for line in case.get("built", []):
            step(line, 1)
        for view, where in VIEWS.items():
            step("tick rate 20", 1)
            if name == "fixed":
                step('config slop_combat_client {"turn_look":false}')
            step("tp @e[type=!player] 0 -60 -40", 1)
            step("kill @e[type=!player]", 1)
            step("item replace entity @a weapon.mainhand with air")
            step(f"tp @a 0.0 {GROUND} 0.0 0 0", 6)
            step("item replace entity @a weapon.mainhand with iron_sword", 1)
            for kind, x, z in case["targets"]:
                step(f"summon {kind} {x:.1f} {GROUND} {z:.1f} {HUSK}")
            step("hud off" if where else "hud on")
            step(f"view {' '.join(f'{float(n) + (GROUND if i % 3 == 1 else 0):.2f}' for i, n in enumerate(where.split()))}" if where else "view own", 30)
            step(f"tick rate {rate}", 4)
            begin = tick
            step(f"film {name}/{view} {ticks}")
            for at in attack:
                steps.append(f"{begin + LEAD + at} press key.attack {1 if at == 0 else 0}")
            steps.append(f"{begin + LEAD + ability} ability 1")
            if name == "mouse":
                for t in range(9, 15):
                    steps.append(f"{begin + LEAD + t} mouse -40 0")
            tick = begin + ticks + 2
            if name == "fixed":
                step('config slop_combat_client {"turn_look":true}')
            # The cooldown of 8 seconds runs out before the next take.
            step("tick rate 20", 170)
    floor(step)
    step("kill @e[type=!player]", 1)
    return ";".join(steps)


def pictures(lines):
    """Film.drawn saves the first render at or after each third of a tick, repeating it if late."""
    frames = []
    for line in lines:
        if "pictures" in line:
            frames.extend([line] * line["pictures"])
        elif "at" in line:
            while len(frames) / 3 <= line["t"]:
                frames.append(line)
    return frames


def table(name, traces):
    """Check both clocks and measure the actual pictures of every take."""
    after = CASES[name]["after"]
    expected = ["wrath", "middle", "high"][:after] + ["pass", ["wrath", "middle", "high"][after % 3]]
    out = []
    for view in VIEWS:
        ticks = [json.loads(line) for line in (traces / f"{view}.ticks.jsonl").read_text().splitlines()]
        for side in ("client", "server"):
            nodes = []
            for tick in ticks:
                node = tick.get("node")
                if tick["side"] == side and node and (not nodes or nodes[-1] != node):
                    nodes.append(node)
            if nodes != expected:
                raise ValueError(f"{name}/{view} {side}: got {nodes}, expected {expected}")
        lines = [json.loads(line) for line in (traces / f"{view}.jsonl").read_text().splitlines()]
        count = 3 * (LEAD + presses(after)[3] + TAIL)
        frames = pictures(lines)[:count]
        if len(frames) != count:
            raise ValueError(f"{name}/{view}: only {len(frames)} of {count} pictures")
        hurts = [line["age"] for line in lines if "hurt" in line and line.get("node") == "pass"]
        if len(hurts) != {"nobody": 0, "row": 3}.get(name, 1):
            raise ValueError(f"{name}/{view}: unexpected number of hits {hurts}")
        if any(not 6 < t <= 10 for t in hurts):
            raise ValueError(f"{name}/{view}: hits outside the cut {hurts}")
        jump, turn, gap = (max(values) for values in zip(*(
            (math.dist(a["at"], b["at"]), abs((b["look"] - a["look"] + 180) % 360 - 180), b["t"] - a["t"])
            for a, b in zip(frames, frames[1:]))))
        if name in ("mouse", "fixed"):
            expected_yaw = 144 if name == "mouse" else 0
            if abs(frames[-1]["look"] - expected_yaw) > 0.1:
                raise ValueError(f"{name}/{view}: expected {expected_yaw} degrees")
        if gap >= 1:
            raise ValueError(f"{name}/{view}: missed {gap:.2f} ticks between pictures, film again slower")
        out.append(f"| {name} | {view} | {jump:.3f} | {turn:.1f} | {gap:.2f} | {', '.join(f'{t:g}' for t in hurts) or '–'} |")
    return "\n".join(out)


HEADER = """# Passing Cut

Largest changes between consecutive saved pictures. Hits are server ticks from the start of Passing Cut.

| Case | View | Blocks | Degrees | Elapsed ticks | Hits |
|---|---|---:|---:|---:|---|
"""


def sheet(names, out):
    """One sheet for all: a row of eight pictures of the move itself for every case from the left, and the own view of the first."""
    rows = [(name, "left") for name in names] + [(names[0], "own"), (names[0], "above")]
    ticks = [-1, 4, 6, 7.33, 8.67, 10, 13, 21]
    args, cells = [], []
    for name, view in rows:
        start = LEAD + presses(CASES[name]["after"])[2]
        folder = out / "frames" / name / view
        last = len(list(folder.glob("*.png"))) - 1
        for t in ticks:
            args += ["-i", str(folder / f"{max(0, min(last, round((start + t) * 3))):05d}.png")]
            near = "" if view == "own" else "crop=iw*0.8:ih*0.8:iw*0.1:ih*0.12,"
            cells.append(f"[{len(cells)}]{near}scale=320:180[c{len(cells)}]")
    places = "|".join(f"{(i % 8) * 324}_{(i // 8) * 184}" for i in range(len(cells)))
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", *args, "-filter_complex",
                    ";".join(cells) + ";" + "".join(f"[c{i}]" for i in range(len(cells))) + f"xstack=inputs={len(cells)}:layout={places}:fill=black",
                    "-frames:v", "1", str(out / "passing_cut_sheet.png")], check=True)


def main():
    parse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parse.add_argument("names", nargs="*", metavar="case")
    parse.add_argument("--rate", type=int, default=3, help="ticks a second while filming; lower if pictures are doubled")
    parse.add_argument("--out", type=Path, default=combat.ROOT / "testbed/build/film/passing_cut")
    parse.add_argument("--keep", action="store_true", help="keep the single pictures")
    options = parse.parse_args()
    names = options.names or list(CASES)
    for name in names:
        if name not in CASES:
            sys.exit(f"No case {name}. Known: {', '.join(CASES)}")
    film.ffmpeg()
    out = options.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    steps = out / "passing_cut.shots"
    steps.write_text(script(names, options.rate))
    game, log, folder = film.play(combat.ROOT, f"@{steps}", out, {"slop_titles.json": '{"cards":false}'})
    failed = game.wait() != 0
    log.close()
    said = Path(log.name).read_text(errors="replace")
    for line in sorted(set(re.findall(r".*(?:Unknown or incomplete|Incorrect argument|error:|Ignoring|[1-9]\d* of them doubled).*", said))):
        print(line[:220])
    if failed:
        sys.exit(f"The game failed, see {log.name}")
    told = [HEADER.rstrip()]
    for name in names:
        frames = out / "frames" / name
        shutil.rmtree(frames, ignore_errors=True)
        frames.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(folder / name, frames)
        traces = out / "traces" / name
        traces.mkdir(parents=True, exist_ok=True)
        for view in VIEWS:
            shutil.copyfile(frames / view / "ticks.jsonl", traces / f"{view}.ticks.jsonl")
            shutil.copyfile(frames / view / "trace.jsonl", traces / f"{view}.jsonl")
        told.append(table(name, traces))
        whole = out / f"{name}.mp4"
        combat.grid([(frames / view, f"passing cut {name} {view}") for view in VIEWS], None, f",pad={2 * combat.WIDE}:{2 * (combat.HIGH + 26)}",
                    ["-c:v", "libx264", "-crf", "20", "-pix_fmt", "yuv420p"], whole)
        subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", "-i", str(whole), "-vf", "setpts=4*PTS", "-r", "15", "-c:v", "libx264", "-crf", "20",
                        "-pix_fmt", "yuv420p", str(out / f"{name}_quarter.mp4")], check=True)
        film.recordings(name, {view: frames / view for view in VIEWS}, out)
    sheet(names, out)
    if not options.keep:
        shutil.rmtree(out / "frames")
    (out / "passing_cut.md").write_text("\n".join(told))
    print("\n".join(told))
    print(out)


if __name__ == "__main__":
    main()
