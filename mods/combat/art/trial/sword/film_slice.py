"""Write a BossShots rehearsal. Run stock separately in a world without the data pack."""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/"testbed/film"))
from combat import HUSK, camera

# Length, target distance, taps and held keys (tick, key, duration).
TRIAL = {
    "chain": (56, 4.2, [8, 17, 26, 41], [
        (2, "forward", 6), (2, "sprint", 6), (5, "jump", 2),
        (23, "sneak", 8), (38, "jump", 2)]),
    "ground": (47, 1.5, [5, 14, 24], []),
    **{key: (28, gap, [6], [(6, key, 0 if key == "back" else 4)]) for key, gap in
       [("forward", 2.45), ("left", 1.2), ("right", 1.2), ("back", .64), ("sneak", 1.35)]},
    "fall": (34, 1.4, [9], [(4, "jump", 2)]),
    "flip": (36, 1.45, [4], [(4, "jump", 2)]),
    "draw": (36, 1.4, [5], [(3, "sneak", 27)]),
    "link": (46, 1.4, [5, 14], [(12, "sneak", 27)]),
}
STOCK = {"stock": (56, 2, [5, 15, 28], [])}
GAIT = [(40, "forward", 50), (65, "sprint", 25)]

# Leave the first cut to settle. The circle is step three, via a second light.
ARMS = {"arms": (208, None, [106, 120, 130, 164, 174, 184], GAIT + [
    (164, "forward", 4), (181, "sneak", 8)])}


def shots(stock, arms=False):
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
            'config slop_mob_affixes {"enabled":false}', "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0.0 -60 0.0 0 0",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}'], 2):
        add(tick, line)
    for z in range(-7, 23):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(17, f"fill -12 -61 {z} 12 -61 {z} {block}")
    add(20, "pack sketch off" if stock else "pack sketch on")
    # Leave time for the pack reload before the first take on a cold client.
    t = 412
    views = ("shoulder", "side") if arms else ("shoulder", "side", "own")
    takes = ARMS if arms else STOCK if stock else TRIAL
    for view in views:
        sequence = dict(takes)
        if stock and not arms and view == "side":
            sequence["arms"] = (106, None, [], GAIT)
        for name, (length, gap, presses, keys) in sequence.items():
            add(t, "tick rate 20")
            add(t+1, "tp @e[type=!player] 0 -60 -40")
            add(t+2, "kill @e[type=!player]")
            add(t+3, "item replace entity @a weapon.mainhand with air")
            add(t+4, "tp @a 0.0 -60 0.0 0 0")
            add(t+10, "item replace entity @a weapon.mainhand with iron_sword")
            if gap is not None:
                add(t+11, f"summon husk 0.0 -60 {gap:.2f} {HUSK}")
            add(t+12, "hud on" if view == "own" else "hud off")
            # Look across the orbit from the outside on either flank.
            eye = 3 if name == "right" else -3
            rear = f"follow {eye} 3.35 -2.75 0 1.05 0.8"
            side = camera("side", 1)
            if name == "arms":
                rear = "follow 1.65 1.68 -1.72 0 0.95 0"
                side = "follow 2.45 1.3 0 0 0.95 0"
            if name in ("left", "right"):
                # A broadside view puts one body directly behind the other at contact.
                side = f"follow {-2.5 if name == 'left' else 2.5} 1.7 -1.9 0 1 0.35"
            add(t+13, {"shoulder": rear, "side": side, "own": "view own"}[view])
            add(t+33, "tick rate 5" if stock or arms else "tick rate 3")
            t += 37
            add(t, f"film slice/{view}/{name} {length}")
            for offset, key, duration in keys:
                add(t+offset, f"press key.{key} {duration}")
            for offset in presses:
                hold = name in ("draw", "flip") or (name == "link" and offset == presses[-1])
                add(t+offset, f"press key.attack {7 if hold else 1}")
            t += length+2
    add(t, "tick rate 20")
    add(t+2, "kill @e[type=!player]")
    add(t+4, "config slop_combat_client {}")
    add(t+6, "pack sketch off")
    add(t+64, "time set 5000")
    return ";\n".join(f"{i} {s}" for i, s in sorted(commands, key=lambda pair: pair[0]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stock", action="store_true")
    parser.add_argument("--arms", action="store_true")
    args = parser.parse_args()
    print(shots(args.stock, args.arms))
