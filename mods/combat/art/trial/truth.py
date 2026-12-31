"""Write a BossShots range and elevation study for one staged standing chain."""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[4]/"testbed/film"))
from combat import HERE, HUSK, read

CHAINS = {
    "hammer": ("minecraft:mace", (5, 11, 20), 58),
    "sword": ("minecraft:iron_sword", (5, 14, 24), 50),
    "daggers": (read(HERE/"combat.json")["moves"]["dagger"]["main"], (5, 12, 19), 44),
}


def shots(family):
    item, taps, length = CHAINS[family]
    yield 0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    yield 1, "packs file/sketch"
    yield from enumerate([
        "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
        "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
        "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
        'config slop_mob_affixes {"enabled":false}', "gui 1 1280 720", "gamemode survival @a",
        "difficulty normal", "tp @a 0.0 -60 0.0 0 0", "hud off",
        'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}',
        "fill -12 -61 -8 12 -61 14 smooth_stone"], 2)
    yield 20, "pack sketch on"
    t = 260
    target = HUSK.replace("{NoAI", "{NoGravity:1b,NoAI")
    for rise in (0, 1.25):
        for gap in (1.1, 1.8, 2.6):
            yield t, "tick rate 20"
            yield t+1, "tp @e[type=!player] 0 -60 -40"
            yield t+2, "kill @e[type=!player]"
            yield t+3, "item replace entity @a weapon.mainhand with air"
            yield t+4, "tp @a 0.0 -60 0.0 0 0"
            yield t+10, "item replace entity @a weapon.mainhand with "+item
            if family == "daggers":
                yield t+10, "item replace entity @a weapon.offhand with "+item
            yield t+11, f"summon husk 0.0 {rise-60} {gap} {target}"
            yield t+13, "follow -4.6 1.9 0.65 0 1.65 0.65"
            yield t+33, "tick rate 5"
            t += 37
            yield t, f"film truth/{family}/{gap}_{rise} {length}"
            for tap in taps:
                yield t+tap, f"press key.attack {0 if family == 'hammer' else 1}"
            t += length+2
    yield t, "tick rate 20"
    yield t+2, "kill @e[type=!player]"
    yield t+4, "config slop_combat_client {}"
    yield t+6, "pack sketch off"
    yield t+64, "time set 5000"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("family", choices=CHAINS)
    print(";\n".join(f"{t} {line}" for t, line in shots(parser.parse_args().family)))
