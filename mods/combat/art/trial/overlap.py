"""After staging a hammer or sword slice, prepare the optional resource pack and print BossShots."""
import argparse
import json
from pathlib import Path
import subprocess


def shots(hammer):
    packs = Path("testbed/run/shots/resourcepacks")
    clips = packs/"sketch/assets/sketch/slop_combat/clip"
    if not clips.is_dir():
        raise ValueError("stage the trial slice first")
    pack = packs/"overlap"
    settings = pack/"assets/sketch/slop_combat/overlap"
    settings.mkdir(parents=True, exist_ok=True)
    (pack/"pack.mcmeta").write_text(json.dumps(
        dict(pack=dict(pack_format=34, description="Combat overlap study"))))
    for clip in clips.glob("*.clip"):
        (settings/(clip.stem+".json")).write_text(json.dumps(
            dict(head=1, arm=1, torso=1, weapon=1 if hammer else .32)))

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
        add(tick, command)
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
            add(tick+2, "tp @a 0.0 -60 0.0 0 0")
            add(tick+8, f"item replace entity @a weapon.mainhand with {item}")
            add(tick+10, "hud on" if view == "own" else "hud off")
            add(tick+11, "view own" if view == "own" else camera)
            add(tick+33, "tick rate 5")
            tick += 37
            add(tick, f"film overlap/{item}/{mode}/{view} {length}")
            add(tick+5, "press key.attack 0")
            add(tick+(13 if hammer else 14), "press key.attack 0")
            tick += length+2
            add(tick, "tick rate 20")
            tick += 25
    add(tick, "config slop_combat_client {}")
    add(tick+1, "pack overlap off")
    add(tick+160, "pack sketch off")
    add(tick+240, "time set 5000")
    return ";\n".join(lines)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("trial", choices=["hammer", "sword"])
    print(shots(parser.parse_args().trial == "hammer"))
