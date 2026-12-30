"""Write a BossShots rehearsal of the dagger slice. Stage daggers.py first.

python3 -B mods/combat/art/trial/daggers/film_daggers.py > build/film/daggers.shots"""
import argparse
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/"testbed/film"))
from combat import HERE, HUSK, camera, read

DAGGER = read(HERE/"combat.json")["moves"]["dagger"]["main"]

# Length, target distance, taps and held keys (tick, key, duration). A tap of 7 is the heavy.
TRIAL = {
    "ground": (44, 1.3, [5, 12, 19], []),
    # Let the landing link expire before the three standing presses.
    # Sprint, hop, corkscrew on the way up, catch, hook, cross, finisher, slip left, dash.
    "chain": (92, 4.15, [8, 17, 31, 38, 45, 59, 68], [
        (2, "forward", 6), (2, "sprint", 6), (5, "jump", 2),
        (58, "left", 3), (64, "forward", 6), (64, "sprint", 6)]),
    **{key: (28, gap, [6], [(6, key, 0 if key in ("back", "left", "right") else 4)]) for key, gap in
       [("forward", 2.0), ("left", 1.32), ("right", 1.32), ("back", .61), ("sneak", 1.6)]},
    "hop": (30, .9, [7], [(4, "jump", 2)]),
    "landing": (34, 1.4, [16], [(4, "jump", 2)]),
    # The dive: attack past the top of a jump, on the way down.
    "dive": (34, 1.4, [11], [(4, "jump", 2)]),
    "dash": (32, 5.6, [6], [(2, "forward", 6), (2, "sprint", 6)]),
    "reversal": (36, 2.8, [15], [(4, "forward", 3), (5, "slop_combat.roll", 1)]),
    "dodge": (38, 1.1, [], [(6, "slop_combat.roll", 1)]),
    "sword": (38, 1.6, [5], []),
    "heavy": (40, 1.2, [5], []),
}
HEAVY = {"heavy"}


def shots(stock=False, views=("shoulder", "side", "own"), takes=()):
    series = "stock" if stock else "daggers"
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
            "difficulty normal", "tp @a 0.0 -60 0.0 0 0",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}'], 2):
        add(tick, line)
    for z in range(-7, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(17, f"fill -12 -61 {z} 12 -61 {z} {block}")
    add(20, "pack sketch off" if stock else "pack sketch on")
    t = 112
    for view in views:
        for name, (length, gap, presses, keys) in TRIAL.items():
            if takes and name not in takes:
                continue
            add(t, "tick rate 20")
            add(t+1, "tp @e[type=!player] 0 -60 -40")
            add(t+2, "kill @e[type=!player]")
            for hand in ("mainhand", "offhand"):
                add(t+3, f"item replace entity @a weapon.{hand} with air")
            add(t+4, "tp @a 0.0 -60 0.0 0 0")
            if name == "sword":
                add(t+10, "item replace entity @a weapon.mainhand with iron_sword")
            else:
                for hand in ("mainhand", "offhand"):
                    add(t+10, f"item replace entity @a weapon.{hand} with {DAGGER}")
            add(t+11, f"summon husk 0.0 -60 {gap:.2f} {HUSK}")
            add(t+12, "hud on" if view == "own" else "hud off")
            eye = 3 if name in ("left", "chain") else -3
            side = camera("side", 1)
            if name in ("left", "right", "chain"):
                side = f"follow {eye} 1.7 1.1 0 1 0.35"
            elif name == "dodge":
                side = "view -5 -58.4 -1 0 -59 -1"
            add(t+13, {"shoulder": f"follow {eye} 3.35 -2.75 0 1.05 0.8", "side": side,
                       "own": "view own"}[view])
            add(t+33, "tick rate 5")
            t += 37
            add(t, f"film {series}/{view}/{name} {length}")
            if name == "dodge":
                # A hostile arrow crosses the roll. There is no attack key or resistance effect.
                add(t+7, 'summon arrow 0 -58.95 0.65 {Motion:[0d,0d,-1.5d],LeftOwner:1b}')
                add(t+7, "data modify entity @e[type=arrow,limit=1] Owner set from entity @e[type=husk,limit=1] UUID")
            for offset, key, duration in keys:
                add(t+offset, f"press key.{key} {duration}")
            for offset in presses:
                add(t+offset, f"press key.attack {7 if name in HEAVY else 1}")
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
    parser.add_argument("--views", nargs="+", default=["shoulder", "side", "own"])
    parser.add_argument("--takes", nargs="+", choices=TRIAL)
    args = parser.parse_args()
    print(shots(args.stock, args.views, args.takes))
