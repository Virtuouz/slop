"""Writes the BossShots rehearsals of the ultra's trial: a blind pair and the new cells.

The pair replays the control archive's own inputs, key for key: once as they are (stock) and
once with the trial packs on. Stage moves.py --preserve --stage for trial.shots,
then moves.py --stage for new.shots. Archive the output between orders.

    python3 mods/combat/art/trial/ultra/film.py OUT_FOLDER
"""
import os
from pathlib import Path
import subprocess
import sys

CONTROL = Path(os.environ.get("ULTRA_CONTROL", "../../combat/ultra-control"))
PAIR = [f"three/{way}/{view}" for way in ("forward", "back", "left", "right", "point", "hold")
        for view in ("side", "behind", "own")]
# New cells: film length, then (tick from the film's start, key, ticks held).
NEW = {
    "aerial": (60, [(6, "jump", 2), (8, "attack", 1)]),
    "landing": (60, [(6, "jump", 2), (18, "attack", 1)]),
    "crouch": (60, [(4, "sneak", 10), (8, "attack", 1)]),
    "flip": (90, [(8, "attack", 1), (34, "attack", 1), (36, "jump", 2)]),
    "side_left": (200, [(8, "attack", 1), (37, "attack", 1), (67, "attack", 1), (102, "attack", 1),
                        (140, "attack", 1), (140, "left", 3)]),
    "chain": (240, [(6, "jump", 2), (8, "attack", 1), (20, "attack", 1), (40, "attack", 1),
                    (75, "attack", 1), (112, "attack", 1), (112, "forward", 13),
                    (145, "attack", 1), (176, "attack", 1), (181, "jump", 2)]),
}


NEW["side_right"] = (200, NEW["side_left"][1][:-1]+[(140, "right", 3)])
NEW["haul2"] = (62, NEW["chain"][1][:3])
for row, end in ((3, 70), (4, 105)):
    taps = [(t, "attack", 1) for t in (8, 37, 67, 102)[:row]]
    NEW[f"flip{row}"] = (end+48, taps+[(end-4, "jump", 2)])
    NEW[f"haul{row}"] = (end+48, taps+[(end-13, "jump", 2)])


def lines(take):
    return [line.strip() for line in (CONTROL/take/"input.shots").read_text().split(";")
            if line.strip()]


def trial(take, name):
    """The control take with the trial packs switched on and its film under another name."""
    out = []
    for line in lines(take):
        tick, _, rest = line.partition(" ")
        if rest.startswith("film "):
            rest = rest.replace("ultra-control/", f"ultra-{name}/")
        out.append(f"{tick} {rest}")
    return enable(out)


def new(name, view="side"):
    """A new cell on the control stand: its setting up, then other presses."""
    length, keys = NEW[name]
    base = lines(f"three/forward/{view}")
    film = next(line for line in base if line.split()[1] == "film")
    start = int(film.split()[0])
    head = [line for line in base if int(line.split()[0]) < start]
    out = head
    out.append(f"{start} film ultra-trial/new/{name}/{view} {length}")
    out += [f"{start+tick} press key.{key} {held}" for tick, key, held in keys]
    out += [f"{start+length+3} tick rate 20", f"{start+length+4} kill @e[type=!player]"]
    return enable(out)


def enable(rows):
    return ["1 packs file/sketch", "20 pack sketch on"]+rows


def write(path, rows, revision):
    path.parent.mkdir(parents=True, exist_ok=True)
    rows = list(rows)
    if any(" packs " in line for line in rows):
        # The first take must wait for the reload splash to clear.
        rows = [f"{int(t)+(100 if int(t)>20 else 0)} {command}"
                for t, command in (line.split(" ", 1) for line in rows)]
        rows.append(f"{int(rows[-1].split()[0])+2} pack sketch off")
    path.write_text(";\n".join([f"1 revision {revision}", *rows])+"\n")


def batch(takes, rate):
    """Keep pack reloads outside the takes. Reset the stand between attacks."""
    out, offset = [], 0
    for take in takes:
        last = 0
        for line in take:
            tick, command = line.split(" ", 1)
            if offset and (int(tick) < 36 or command.startswith("pack ")):
                continue
            if command == "tick rate 3":
                command = f"tick rate {rate}"
            last = max(last, int(tick))
            out.append(f"{offset+int(tick)} {command}")
        # The ultra earns 12 seconds of extra damage for a full combo. Even if the
        # last node pays at recovery, the next fighter must begin without it.
        offset += last + (170 if any(" film " in s and int(s.split()[-1]) >= 200
                                    for s in take) else 0)
    return out


def main():
    folder = Path(sys.argv[1])
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    for kind in ("stock", "trial", "new"):
        takes = []
        if kind == "new":
            for name in NEW:
                for view in ("behind", "side", "own"):
                    rows = new(name, view)
                    write(folder/kind/f"{name}_{view}.shots", rows, revision)
                    takes.append(rows)
        else:
            for take in PAIR:
                rows = lines(take) if kind == "stock" else trial(take, kind)
                write(folder/kind/(take.replace("/", "_")+".shots"), rows, revision)
                takes.append(rows)
        write(folder/(kind+".shots"), batch(takes, 5), revision)
    print(folder)


if __name__ == "__main__":
    main()
