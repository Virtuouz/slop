"""Write a BossShots rehearsal of the hammer slice. The mace stands in for the large hammer
until that can be held: the staged pack gives it the hammer's reach, moves and study model.

python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/hammer/slice.py --stage
python3 -B mods/combat/art/trial/hammer/film_slice.py > shots.txt"""
import argparse
import json
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/"testbed/film"))
from combat import HERE, HUSK, camera

# Length, target distance, taps and held keys (tick, key, duration). Keys.tick releases
# below zero. A hold of zero gives one sample, one gives two and seven reaches heavy.
TRIAL = {
    # Measured on the integrated stand. The landing after the slam picks the standing
    # drop. Jump before the fourth press to ask for the wheel at the finisher's exit.
    "open": (92, None, [(8, 0), (25, 0), (38, 0), (51, 0)], [
        (2, "forward", 7), (2, "sprint", 7), (49, "jump", 2)]),
    "chain": (92, 8, [(8, 0), (25, 0), (38, 0), (51, 0)], [
        (2, "forward", 7), (2, "sprint", 7), (49, "jump", 2)]),
    "ground": (62, 1.9, [(5, 0), (13, 0), (27, 0)], []),
    "still": (26, 1.9, [(5, 0)], []),
    **{key: (28, gap, [6], [(5, key, 5)]) for key, gap in
       [("forward", 2.8), ("left", 1.9), ("right", 1.9), ("back", 1.4)]},
    "crouch": (30, 2, [8], [(3, "sneak", 9)]),
    "sprint": (40, 6.2, [8], [(2, "forward", 7), (2, "sprint", 7)]),
    "air": (32, 2, [7], [(4, "jump", 2)]),
    "landed": (44, 1.9, [17], [(4, "jump", 2)]),
    "orbit": (42, 1.6, [(6, 7)], [(4, "left", 10)]),
    "orbit_right": (42, 1.6, [(6, 7)], [(4, "right", 10)]),
}
# Give the stance time to settle before attacking, without a target hiding the carry.
CARRY = {
    "standing": (46, None, [22], []),
    "walking": (46, None, [22], [(2, "forward", 24)]),
    "running": (49, None, [22], [(2, "forward", 24), (2, "sprint", 24)]),
    "crouching": (50, None, [22], [(2, "sneak", 24)]),
    "jumping": (50, None, [22], [(16, "jump", 2)]),
}
STOCK = {
    "mace": TRIAL["still"],
    "stock": (62, 2, [(5, 0), 29], []),
    "chain": (92, 7.1, [8, 27, 41, 60], [
        (2, "forward", 23), (2, "sprint", 23), (58, "jump", 2)]),
    **{name: TRIAL[name] for name in ("forward", "crouch", "air", "orbit")},
}


def flow():
    """Single-sample taps from open ground. Release movement to ask for the standing link."""
    def taps(*times):
        return [(t, 0) for t in times]

    jump = [(4, "jump", 2)]
    takes = {
        "full": (74, *TRIAL["open"][1:]),
        "still": (60, None, taps(5, 13, 27, 40), []),
        "crouch": (60, None, taps(8, 18, 32, 45), [(3, "sneak", 8)]),
        "wheel": (60, None, taps(7, 17, 30, 43), jump),
        "landed": (72, None, taps(17, 30, 47, 60), jump),
    }
    for key in ("forward", "back", "left", "right"):
        takes[key] = (60, None, taps(6, 14, 28, 41), [(5, key, 4)])
        takes[key+"_held"] = (60, None, taps(6, 14, 28, 41), [(5, key, 37)])
    for key in ("left", "right"):
        takes["orbit_"+key] = (60, None, [(6, 7), *taps(27, 35, 49)], [(4, key, 10)])
    takes["ram"] = (60, None, [(8, 7), *taps(23, 32, 46)],
                    [(2, "forward", 15), (2, "sprint", 15)])
    return takes


def buffered():
    """Early downs for the matched links. Keep the last jump in the finisher."""
    takes = flow()
    for name, (length, gap, presses, keys) in takes.items():
        a = presses[0][0]
        if name == "full":
            times = (21, 34, 45)
            keys = keys[:2]+[(46, "jump", 2)]
        elif name == "wheel":
            times = (13, 26, 37)
        elif name == "landed":
            times = (27, 43, 54)
        elif name == "crouch":
            times = (15, 27, 39)
        elif name.startswith("orbit"):
            times = (24, 33, 42)
        elif name == "ram":
            times = (21, 31, 40)
        else:
            times = (a+6, a+15, a+24)
        takes[name] = length, gap, [presses[0], *((t, 0) for t in times)], keys
    return takes


def solos(vault_only):
    takes = {}
    for i, gap in enumerate((None, 8, None)):
        run = 18 if i == 2 else 7
        takes[f"vault{i}"] = (37, gap, [(8, 0)], [(2, "forward", run), (2, "sprint", run)])
        if not vault_only:
            takes[f"wheel{i}"] = (30, 2 if i == 1 else None, [7+i], [(4, "jump", 2)])
    return takes


def shots(stock=False, carry=False, grip=False, both=False, rate=5, study=None):
    commands = []

    def add(tick, line):
        commands.append((tick, line))

    add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    if not stock:
        add(1, "packs file/sketch")
    for tick, line in enumerate([
            "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
            "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
            "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
            'config slop_mob_affixes {"enabled":false}',
            "gui 1 1280 720" if study == "charge" else "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0.0 -60 0.0 0 0",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}'], 2):
        add(tick, line)
    for z in range(-7, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(17, f"fill -12 -61 {z} 12 -61 {z} {block}")
    add(20, "pack sketch off" if stock else "pack sketch on")
    # A cold resource reload took nine seconds on the film stand.
    t = 260
    takes = STOCK if stock else CARRY if carry else TRIAL
    if stock:
        hammer = json.loads((HERE/"combat.json").read_text())["moves"]["hammer"]["main"]
    if both:
        takes = CARRY | TRIAL
    if grip:
        takes = {key: TRIAL[key] for key in ("still", "ground", "orbit", "air")}
    views = ("behind", "shoulder", "side", "own")
    if study == "charge":
        takes = {f"level{i}": (held+45, None, [(6, held)], [(10, "forward", held-5)])
                 for i, held in enumerate((14, 34, 61), 1)}
        views = ("shoulder", "side")
    elif study == "momentum":
        takes = {"momentum": (157, None, [(6, 0), (25, 0), (68, 0), (112, 0)], [])}
        views = ("shoulder", "side")
    elif study:
        takes = buffered() if study == "buffered" else flow() if study == "flow" else solos(study == "vault")
        views = ("shoulder", "side", "own", "behind") if study == "solo" else ("shoulder", "side")
    for view in views:
        for name, (length, gap, presses, keys) in takes.items():
            if study == "buffered" and view != ("side" if name == "orbit_left" else "shoulder"):
                continue
            add(t, "tick rate 20")
            add(t+1, "tp @e[type=!player] 0 -60 -40")
            add(t+2, "kill @e[type=!player]")
            add(t+3, "item replace entity @a weapon.mainhand with air")
            add(t+4, "tp @a 0.0 -60 0.0 0 0")
            item = hammer if stock and name != "mace" else "minecraft:mace"
            add(t+10, f"item replace entity @a weapon.mainhand with {item}")
            if gap is not None:
                add(t+11, f"summon husk 0.0 -60 {gap:.2f} {HUSK}")
            add(t+12, "hud on" if view == "own" else "hud off")
            # Look across the orbit from the outside on either flank.
            eye = 3 if name in ("right", "orbit_right") else -3
            rear = f"follow {eye} 3.35 -2.75 0 1.05 0.8"
            # Leave room for the crown. Keep the target beyond the fighter on left drift.
            side = camera("side", 1) if name in CARRY else (
                f"follow {4.8 if name in ('left', 'orbit') else -4.8} 1.9 0.45 0 1.85 0.45")
            if study:
                rear = f"follow {eye} 3.45 -4.1 0 1.95 0.45"
                side = f"follow {5.6 if name in ('left', 'orbit') else -5.6} 1.9 0.45 0 2.05 0.45"
            if study == "charge":
                rear = "follow -3.5 3.4 -5.1 0 1.32 0.15"
                side = "follow -5.6 1.9 0.45 0 1.65 0.45"
            if study == "momentum":
                rear = "follow 3.6 3.25 -4.85 0 1.55 0.1"
            if study and (name.startswith("vault") or name == "full"):
                rear = f"follow {eye} 2.75 -4.5 0 1.15 0.1"
                if name.startswith("vault"):
                    side = "view -5.8 -58.5 4.5 0 -58.45 4.5"
            add(t+13, {"behind": "follow 0 1.62 -4 0 1.1 0", "shoulder": rear,
                       "side": side, "own": "view own"}[view])
            add(t+33, f"tick rate {rate}")
            t += 37
            add(t, f"film slice/{view}/{name} {length}")
            for offset, key, duration in keys:
                add(t+offset, f"press key.{key} {duration}")
            for press in presses:
                offset, held = press if isinstance(press, tuple) else (press, 1)
                add(t+offset, f"press key.attack {held}")
            t += length+2
    add(t, "tick rate 20")
    add(t+2, "kill @e[type=!player]")
    add(t+4, "config slop_combat_client {}")
    add(t+6, "pack sketch off")
    add(t+64, "time set 5000")
    return ";\n".join(f"{i} {s}" for i, s in sorted(commands, key=lambda pair: pair[0]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--study", choices=("solo", "vault", "flow", "buffered", "momentum", "charge"))
    mode.add_argument("--stock", action="store_true")
    mode.add_argument("--carry", action="store_true")
    mode.add_argument("--grip", action="store_true")
    mode.add_argument("--both", action="store_true", help="carry and attacks in one run")
    parser.add_argument("--rate", type=int, default=5, help="game ticks per second during a take")
    print(shots(**vars(parser.parse_args())))
