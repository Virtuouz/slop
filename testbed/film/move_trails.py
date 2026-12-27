#!/usr/bin/env python3
"""Films what moves leave in the air and do to whom they hit: Slop Combat's test moves on real weapons, from the side and
through the player's eyes, at full and at a quarter of the speed. Until weapons have moves, a data pack gives them some.

  move_trails.py                 all takes
  move_trails.py thrust throw    those whose name begins so
  move_trails.py --measure       thirty players at once with trails off and on, in the log as "measured"
"""
import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

import film

MOVES = film.ROOT / "mods/combat/src/gametest/resources/data/slop_combat_test/slop_combat"
PACK = "move_trails"
WIDE, HIGH, LEAD = 960, 540, 6
VIEWS = {"side": "view -4.1 -58.5 2.0 0.5 -58.95 1.9", "own": "view own"}
# A boss hides whoever stands behind its arm.
BESIDE_BOSS = "view -2.6 -58.0 -1.2 1.0 -59.0 3.2"
AIR, ZOMBIE, BOSS = None, "zombie", "boss"


def weapon(kind, rarity):
    blade = {"sword": "straight_blade", "dagger": "shiv_blade"}[kind]
    return (f'slop_weapons:{kind}[slop_weapons:weapon={{base:{{damage:1.0d,durability:1.07d}},rarity:"slop_weapons:{rarity}",'
            f'material:"slop_weapons:iron",blade:"slop_weapons:{blade}",handle:"slop_weapons:short_grip"}}]')


# What is held, the ticks of the presses, how long each is held, how long the film is, and whom it hits.
COMBO = ((0, 6, 18), 1, 52)
TAKES = {
    "combo_common": ("sword", "common", *COMBO, AIR), "combo_rare": ("sword", "rare", *COMBO, AIR),
    "combo_legendary": ("sword", "legendary", *COMBO, AIR),
    "thrust_common": ("dagger", "common", (0,), 1, 26, AIR), "thrust_rare": ("dagger", "rare", (0,), 1, 26, AIR),
    "thrust_legendary": ("dagger", "legendary", (0,), 1, 26, AIR),
    "throw_rare": ("sword", "rare", (0,), 12, 46, AIR), "throw_legendary": ("sword", "legendary", (0,), 12, 46, AIR),
    "zombie_rare": ("sword", "rare", *COMBO, ZOMBIE), "zombie_thrust": ("dagger", "legendary", (0,), 1, 30, ZOMBIE),
    "boss_rare": ("sword", "rare", *COMBO, BOSS),
}


def pack(to):
    """The test moves, and movesets that send Slop Weapons' sword and dagger through them."""
    shutil.rmtree(to, ignore_errors=True)
    for kind in ("graph", "path"):
        for file in MOVES.glob(f"{kind}/sword*.json"):
            target = to / "data/slop_combat_test/slop_combat" / kind / file.name
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(file, target)
    (to / "pack.mcmeta").write_text(json.dumps({"pack": {"pack_format": 48, "description": "Moves for the film stand"}}))
    today = {"shape": {"type": "arc", "reach": 3, "angle": 90}, "hit_at": 0.2, "duration": 1, "damage": 1}
    for kind, moves in (("sword", {"light": "slop_combat_test:sword", "heavy": "slop_combat_test:sword_throw"}),
                        ("dagger", {"light": "slop_combat_test:sword_thrust"})):
        moveset = {"light": [today], "moves": moves}
        if "heavy" in moves:
            moveset["heavy"] = today
        for folder, text in (("moveset", moveset), ("weapon", {"items": f"slop_weapons:{kind}", "moveset": f"film:{kind}", "priority": 1000})):
            file = to / "data/film/slop_combat" / folder / f"{kind}.json"
            file.parent.mkdir(parents=True, exist_ok=True)
            file.write_text(json.dumps(text))


def script(names, rate, measure):
    steps, tick = [], 1

    def step(line, wait=0):
        nonlocal tick
        steps.append(f"{tick} {line}")
        tick += wait

    step(f"packs file/{PACK}")
    for line in ("gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule doMobSpawning false", "gamerule doDaylightCycle false",
                 "gamerule mobGriefing false", "time set noon", "difficulty normal", 'config slop_mob_affixes {"enabled":false}', f"gui 1 {WIDE} {HIGH}",
                 "gamemode survival @a", "effect give @a resistance infinite 9 true", "tp @a 0.5 -60 0.5 0 5"):
        step(line, 1)
    step("fill -16 -61 -16 16 -61 24 deepslate_tiles", 1)
    step("fill 6 -60 -10 6 -54 24 polished_deepslate", 1)
    step("fill -12 -60 14 6 -54 14 polished_deepslate", 20)
    if measure:
        return ";".join(steps + measured(tick))
    for name in names:
        kind, rarity, presses, hold, ticks, whom = TAKES[name]
        for view, camera in VIEWS.items():
            step("tick rate 20", 1)
            step("tp @e[type=!player] 0 -60 -60", 1)
            step("kill @e[type=!player]", 1)
            step("config slop_mob_affixes " + ("{}" if whom == BOSS else '{"enabled":false}'), 1)
            step(f"item replace entity @a weapon.mainhand with {weapon(kind, rarity)}")
            step("tp @a 0.5 -60 0.5 0 5", 1)
            if whom == ZOMBIE:
                step("summon zombie 0.5 -60 2.5 {Rotation:[180f,0f],NoAI:1b,Silent:1b,PersistenceRequired:1b,Fire:-3000s,"
                     'Health:200f,attributes:[{id:"minecraft:generic.max_health",base:200.0d}],ArmorItems:[{},{},{},{id:"minecraft:stone_button"}]}')
            elif whom == BOSS:
                step("execute positioned 0.5 -60 4.2 run affix spawn zombie netherite gravelord", 120)
                step("execute as @e[type=zombie] run data merge entity @s {NoAI:1b,Silent:1b}", 1)
                step("tp @e[type=zombie] 0.5 -60 2.9 180 0", 6)
                step("tp @a 0.5 -60 0.5 0 5", 1)
            step("hud on" if view == "own" else "hud off")
            step(BESIDE_BOSS if whom == BOSS and view == "side" else camera, 30)
            step(f"tick rate {rate}", 3)
            step(f"film {name}/{view} {ticks}")
            for press in presses:
                steps.append(f"{tick + LEAD + press} press key.attack {hold}")
            tick += ticks + 2
    step("tick rate 20", 1)
    step("kill @e[type=!player]", 1)
    return ";".join(steps)


def measured(tick):
    """Thirty players who do the combo again and again, with trails off and on by turns."""
    steps = [f"{tick} item replace entity @a weapon.mainhand with {weapon('sword', 'legendary')}", f"{tick} players 29",
             f"{tick} hud off", f"{tick} view 0.5 -56 -9 0.5 -59 3", f"{tick} duels 30"]
    tick += 60
    for turn in range(12):
        on = turn % 2
        steps.append(f"{tick} config slop_combat_client " + ("{}" if on else '{"trail":0}'))
        steps.append(f"{tick + 20} measure {'on' if on else 'off'} 100")
        tick += 130
    return steps


def main():
    args = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    args.add_argument("takes", nargs="*")
    args.add_argument("--rate", type=float, default=4)
    args.add_argument("--measure", action="store_true")
    args.add_argument("--out", type=Path, default=film.ROOT / "testbed/build/film/move_trails")
    args = args.parse_args()
    names = [n for n in TAKES if not args.takes or any(n.startswith(t) for t in args.takes)]
    out = args.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    pack(film.ROOT / "testbed/run/shots/datapacks" / PACK)
    steps = out / "takes.shots"
    steps.write_text(script(names, args.rate, args.measure))
    game, log, folder = film.play(film.ROOT, f"@{steps}", out, {"slop_titles.json": '{"cards":false}'})
    failed = game.wait() != 0
    log.close()
    if failed:
        sys.exit(f"The game failed, see {log.name}")
    if args.measure:
        print("\n".join(line for line in Path(log.name).read_text(errors="replace").splitlines() if "measured" in line))
        return
    for name in names:
        for view in VIEWS:
            frames = folder / name / view
            for speed, slow in (("", 1), ("_quarter", 4)):
                subprocess.run([film.ffmpeg(), "-v", "error", "-y", "-framerate", "60", "-i", frames / "%05d.png", "-vf", f"setpts={slow}*PTS",
                                "-r", "60", "-crf", "17", "-pix_fmt", "yuv420p", out / f"{name}_{view}{speed}.mp4"], check=True)
        shutil.rmtree(folder / name)
    print(out)


if __name__ == "__main__":
    main()
