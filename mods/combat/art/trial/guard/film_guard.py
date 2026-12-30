"""Write a BossShots rehearsal of one staged chain of guard clips.

python3 -B mods/combat/art/sketch.py set mods/combat/art/trial/guard/sword_set.py --stage
python3 -B mods/combat/art/trial/guard/film_guard.py sword_set > build/film/guard.shots

Each tap plays the next clip of the chain as an attack node. A tap inside a clip, after
its beat, is saved and starts the next one where the clip ends. Check ticks.jsonl before
labelling a take: the taps below are trial values."""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/"testbed/film"))
from combat import HUSK, camera  # noqa: E402

# Length, taps, held keys (tick, key, duration), and how far off a husk stands, if any.
CHAINS = {
    "sword_set": (72, [0, 3, 27, 48, 54], [], None),
    "sword_set_perfect": (56, [0, 10, 14, 19, 26], [(0, "forward", 10)], 2.6),
    "shield_set": (72, [0, 3, 27, 48, 54], [], None),
    "shield_set_perfect": (38, [0, 12, 16, 21], [(0, "forward", 12)], 2.0),
}


def shots(name):
    length, taps, keys, gap = CHAINS[name]
    commands = []

    def add(tick, line):
        commands.append((tick, line))

    add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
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
    add(20, "pack sketch on")
    t = 112
    for view in ("shoulder", "side", "own"):
        add(t, "tick rate 20")
        add(t+1, "tp @e[type=!player] 0 -60 -40")
        add(t+2, "kill @e[type=!player]")
        add(t+3, "item replace entity @a weapon.mainhand with air")
        add(t+4, "tp @a 0.0 -60 0.0 0 0")
        add(t+10, "item replace entity @a weapon.mainhand with iron_sword")
        add(t+10, "item replace entity @a weapon.offhand with "
            + ("shield" if name.startswith("shield") else "air"))
        if gap:
            add(t+11, f"summon husk 0.0 -60 {gap:.2f} {HUSK}")
        add(t+12, "hud on" if view == "own" else "hud off")
        # From behind at four blocks, where the player's own camera sits.
        add(t+13, {"shoulder": "follow 0 2.4 -4 0 1.2 0.6", "side": camera("side", 1),
                   "own": "view own"}[view])
        add(t+33, "tick rate 5")
        t += 37
        add(t, f"film guard/{name}/{view} {length}")
        for offset, key, duration in keys:
            add(t+offset, f"press key.{key} {duration}")
        for offset in taps:
            add(t+offset, "press key.attack 1")
        t += length+2
    add(t, "tick rate 20")
    add(t+2, "kill @e[type=!player]")
    add(t+4, "config slop_combat_client {}")
    add(t+6, "pack sketch off")
    add(t+64, "time set 5000")
    return ";\n".join(f"{i} {s}" for i, s in sorted(commands, key=lambda pair: pair[0]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("chain", choices=CHAINS)
    print(shots(parser.parse_args().chain))
