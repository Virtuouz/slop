#!/usr/bin/env python3
"""Print the BossShots script for Morwenna, Eclipsed. See README.md for the two commands."""
import json

from film import ROOT

ASSETS = ROOT / "mods/bosses/src/main/resources/assets/slop_bosses"
CLIPS = json.loads((ASSETS / "animations/entity/morwenna_beast.animation.json").read_text())["animations"]
BEAST = "@e[type=slop_bosses:morwenna_beast,limit=1]"
FRONT = "view 0.5 -58 9.5 0.5 -57 0.5"


def ticks(name):
    return round(CLIPS[name]["animation_length"] * 20)


def script():
    steps, tick = [], 1

    def step(command, wait=1):
        nonlocal tick
        steps.append(f"{tick} {command}")
        tick += wait

    for command in ("gamerule sendCommandFeedback false", "gamerule doMobSpawning false",
                    "gamerule doDaylightCycle false", "time set 5000", "weather clear", "gamemode creative @a",
                    "hud off", "gui 1 1280 720", "tp @a 0.5 -60 24.5 180 0"):
        step(command)
    step("tick rate 20", 40)
    step("fill -6 -61 -18 6 -61 18 minecraft:stone")
    for z in range(-18, 19, 2):
        step(f"fill -6 -61 {z} 6 -61 {z} minecraft:andesite")
    step("execute positioned 0.5 -60 0.5 rotated 180 0 run slop_bosses spawn morwenna_beast ~ ~ ~", 110)
    step("tick rate 3", 5)

    # Straight passes at scale one. Lock the clip clock to real time and move its origin by speed/20
    # every tick. Let the four blend ticks and the client's glide finish before the first picture.
    for name, speed in (("walk", 2.35), ("run", 7.2)):
        for angle, distance, duration in (("side", 10, ticks(name)//2), ("front", 10, ticks(name)//4),
                                          ("side", 15, ticks(name)//2), ("front", 15, ticks(name)//2)):
            x, z = (0.5-distance, 0.5) if angle == "side" else (0.5, 0.5+distance)
            step(f"view {x} -58 {z} 0.5 -57 0.5")
            start = 0.5 - (duration/2+10)*speed/20
            step(f"tp {BEAST} 0.5 -60 {start:.5f} 0 0", 8)
            step(f"slop_bosses play {name} true", 5)
            for i in range(duration+14):
                if i == 12:
                    step(f"film beast/{name}_{angle}_{distance} {duration}", 0)
                step(f"tp {BEAST} 0.5 -60 {start+(i+1)*speed/20:.5f} 0 0")

    step(f"tp {BEAST} 0.5 -60 0.5 0 0")
    step(FRONT)
    step("slop_bosses play idle true", 12)
    step("film beast/idle 48", 50)
    step("film beast/hurt 25", 5)
    step(f"damage {BEAST} 1 minecraft:generic", 24)
    step("film beast/prayer " + str(ticks("prayer")+10), 3)
    step("slop_bosses play prayer true", ticks("prayer")+10)
    step("slop_bosses play idle true", 12)
    # The weak loop plays weak_start itself. The command for a one-shot clears the loop.
    down = ticks("weak_start")+ticks("weak")+10
    step(f"film beast/weak {down+ticks('weak_end')+12}", 3)
    step("slop_bosses play weak true", down)
    step("slop_bosses play weak_end", ticks("weak_end")+12)

    for name in ("dive", "rise", "uppercut", "pool_swipe", "portal_dash", "volley",
                 *(key for key in CLIPS if key.startswith("swipe_")), "death"):
        step("view -8 -57 6.5 0.5 -57 0.5" if name in ("dive", "portal_dash") else FRONT, 5)
        step(f"film beast/{name} {ticks(name)+12}", 3)
        step(f"slop_bosses play {name}", ticks(name)+11)
    step("tick rate 20")
    step(f"kill {BEAST}")
    return ";\n".join(steps)


if __name__ == "__main__":
    print(script())
