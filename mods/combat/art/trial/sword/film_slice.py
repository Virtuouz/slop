"""Write a BossShots rehearsal. Run stock separately in a world without the data pack."""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/"testbed/film"))
from combat import HUSK, camera

# Length, target distance, taps and held keys (tick, key, duration).
TRIAL = {
    "chain": (56, 4.54, [8, 17, 26, 41], [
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


def shots(stock):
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
    for z in range(-7, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(17, f"fill -12 -61 {z} 12 -61 {z} {block}")
    add(20, "pack sketch off" if stock else "pack sketch on")
    t = 112
    for view in ("shoulder", "side", "own"):
        for name, (length, gap, presses, keys) in (STOCK if stock else TRIAL).items():
            add(t, "tick rate 20")
            add(t+1, "tp @e[type=!player] 0 -60 -40")
            add(t+2, "kill @e[type=!player]")
            add(t+3, "item replace entity @a weapon.mainhand with air")
            add(t+4, "tp @a 0.0 -60 0.0 0 0")
            add(t+10, "item replace entity @a weapon.mainhand with iron_sword")
            add(t+11, f"summon husk 0.0 -60 {gap:.2f} {HUSK}")
            add(t+12, "hud on" if view == "own" else "hud off")
            # Look across the orbit from the outside on either flank.
            eye = 3 if name == "right" else -3
            rear = f"follow {eye} 3.35 -2.75 0 1.05 0.8"
            side = camera("side", 1)
            if name in ("left", "right"):
                # A broadside view puts one body directly behind the other at contact.
                side = f"follow {-2.5 if name == 'left' else 2.5} 1.7 -1.9 0 1 0.35"
            add(t+13, {"shoulder": rear, "side": side, "own": "view own"}[view])
            add(t+33, "tick rate 5")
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
    print(shots(parser.parse_args().stock))
