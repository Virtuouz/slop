"""Write separate stock and trial spacing runs, plus stationary-target camera takes.

    python3 mods/combat/art/trial/ultra/ranges.py build/film/r3

Stage the ordinary trial. Archive the stand output between runs. Only the spacing
runs reset the husk between strokes, while the previous stroke recovers.
"""
from pathlib import Path
import subprocess
import sys

import film
from reach import RANGES

MOVES = ("landing", "crouch", "haul2", "haul3", "haul4", "flip", "flip3", "flip4")
FINISHES = ("side_left", "side_right", "back")
LIGHTS = (8, 37, 67, 102, 140)


def take(group, name, distance, view, reset):
    source = "chain" if name == "hug" else name
    if name == "back":
        film.NEW[name] = 200, film.NEW["side_left"][1][:-1]+[(140, "back", 3)]
    if name == "lights":
        # The ordinary fifth is forward. Walking here would change the gap.
        film.NEW[name] = 200, [(t, "attack", 1) for t in LIGHTS]
    rows = film.new(source, view)[2:]
    start = next(int(r.split()[0]) for r in rows if " film " in r)
    length, keys = film.NEW[source]
    # Absolute integer coordinates spawn at block center. The two
    # float-width bodies overlap at exactly .6, so use the control gap.
    away = .6001 if distance == .6 else float(distance)
    out = []
    for line in rows:
        if " summon husk " in line:
            line = line.replace("-60 3.0 ", f"-60 {away} ")
        if " film " in line:
            line = f"{start} film r3/{group}/{distance}/{name}/{view} {length}"
        out.append(line)
    if reset:
        # No horizontal movement in the aerial. Leave its victim alone.
        for tick, key, _ in keys:
            if key == "attack" and tick >= 34:
                out.append(f"{start+tick-5} execute at @p run tp "
                           f"@e[type=husk,sort=nearest,limit=1] ~ -60 ~{away}")
    out.sort(key=lambda s: int(s.split()[0]))
    return out if group == "stock" else film.enable(out)


def main(dest):
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    for group in ("stock", "trial"):
        takes = [take(group, n, d, "side", True)
                 for d in RANGES for n in (*MOVES, "lights", *FINISHES)]
        film.write(dest/(group+".shots"), film.batch(takes, 10), revision)
    takes = [take("owner", n, .6 if n == "hug" else 3, v, False)
             for n in ("chain", "hug", "lights", "aerial", *MOVES, *FINISHES)
             for v in ("behind", "side", "own")]
    film.write(dest/"owner.shots", film.batch(takes, 5), revision)


if __name__ == "__main__":
    main(Path(sys.argv[1]))
