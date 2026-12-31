"""After staging a hammer or sword slice, prepare the optional resource pack and print BossShots."""
import argparse
import json
from pathlib import Path
import subprocess
import sys


def shots(hammer, pin=False):
    packs = Path("testbed/run/shots/resourcepacks")
    clips = packs/"sketch/assets/sketch/slop_combat/clip"
    if not clips.is_dir():
        raise ValueError("stage the trial slice first")
    pack = packs/"overlap"
    # For the pin comparison both takes have identical springs.
    base = clips.parent/"overlap"
    if pin:
        base.mkdir(exist_ok=True)
    settings = pack/"assets/sketch/slop_combat/overlap"
    settings.mkdir(parents=True, exist_ok=True)
    (pack/"pack.mcmeta").write_text(json.dumps(
        dict(pack=dict(pack_format=34, description="Combat overlap study"))))
    for clip in clips.glob("*.clip"):
        values = dict(head=1, arm=1, torso=1, weapon=1 if hammer else .32)
        if pin:
            (base/(clip.stem+".json")).write_text(json.dumps(values))
            if clip.stem == ("s2_still" if hammer else "s1_still"):
                values["pin"] = dict(ticks=.8, release=2)
                if hammer:
                    values["pin"]["at"] = 11
        (settings/(clip.stem+".json")).write_text(json.dumps(values))

    if pin and not hammer:
        sys.path.insert(0, str(Path("testbed/film").resolve()))
        from combat import HUSK

    lines = []

    def add(tick, command):
        lines.append(f"{tick} {command}")

    add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    add(1, "packs file/sketch")
    for tick, command in enumerate([
            "gamerule sendCommandFeedback false", "gamerule doDaylightCycle false",
            "gamerule doMobSpawning false", "gamerule doWeatherCycle false",
            "time set 5000", "weather clear", "steady", "gui 1 1280 720",
            "gamemode survival @a", "effect give @a resistance infinite 9 true",
            "tp @a 0.0 -60 0.0 0 0", "kill @e[type=!player]",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}'], 2):
        add(tick, command.replace('"stop":0', '"stop":1') if pin else command)
    if pin and not hammer:
        add(15, 'config slop_mob_affixes {"enabled":false}')
    for z in range(-7, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(17, f"fill -12 -61 {z} 12 -61 {z} {block}")
    add(20, "pack sketch on")
    item = "mace" if hammer else "iron_sword"
    camera = "follow -4.6 1.7 1 0 1.68 0.45" if hammer else "follow 2.85 1.35 1.3 0 1 0.32"
    length = 42 if hammer else 38
    tick = 250
    for mode in ("off", "on"):
        add(tick, "pack overlap "+mode)
        tick += 230
        for view in ("side", "own"):
            add(tick, "item replace entity @a weapon.mainhand with air")
            if pin and not hammer:
                add(tick+1, "tp @e[type=!player] 0 -60 -40")
                add(tick+2, "kill @e[type=!player]")
            add(tick+2, "tp @a 0.0 -60 0.0 0 0")
            add(tick+8, f"item replace entity @a weapon.mainhand with {item}")
            if pin and not hammer:
                add(tick+9, f"summon husk 0 -60 1.5 {HUSK}")
            add(tick+10, "hud on" if view == "own" else "hud off")
            add(tick+11, "view own" if view == "own" else camera)
            if pin:
                tick += 25
            add(tick+33, "tick rate 3" if pin else "tick rate 5")
            tick += 37
            add(tick, f"film overlap/{item}/{mode}/{view} {length}")
            add(tick+5, "press key.attack 0")
            add(tick+(13 if hammer else 14), "press key.attack 0")
            tick += length+2
            add(tick, "tick rate 20")
            tick += 25
    add(tick, "config slop_combat_client {}")
    if pin and not hammer:
        add(tick, "config slop_mob_affixes {}")
    add(tick+1, "pack overlap off")
    add(tick+160, "pack sketch off")
    add(tick+240, "time set 5000")
    return ";\n".join(lines)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("trial", choices=["hammer", "sword"])
    parser.add_argument("--pin", action="store_true",
                        help="compare the same springs with and without a contact mark")
    args = parser.parse_args()
    print(shots(args.trial == "hammer", args.pin))
