"""Write the four stress lanes for BossShots after staging stress.py."""
import subprocess

commands = []


def add(t, command):
    commands.append(f"{t} {command}")


add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
add(1, "packs file/sketch")
add(2, "gamerule doMobSpawning false")
add(3, "gamerule doDaylightCycle false")
add(4, "time set 5000")
add(5, "weather clear")
add(6, "steady")
add(7, "gui 1 1280 720")
add(8, "gamemode survival @a")
add(9, "tp @a 0 -60 0 0 0")
add(10, 'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}')
add(20, "pack sketch on")
t = 260
for lane in ("flat", "roof", "onto", "off"):
    y = -58 if lane == "off" else -60
    add(t, "tick rate 20")
    add(t+1, "item replace entity @a weapon.mainhand with air")
    add(t+2, "fill -2 -60 -2 2 -51 15 air")
    for z in range(-2, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(t+3, f"fill -2 -61 {z} 2 -61 {z} {block}")
    if lane == "roof":
        add(t+4, "fill -1 -57 -2 1 -57 15 stone_bricks")
    if lane == "onto":
        add(t+4, "fill -2 -60 8 2 -59 15 stone_bricks")
    if lane == "off":
        add(t+4, "fill -2 -60 -2 2 -59 5 stone_bricks")
    add(t+6, f"tp @a 0 {y} 0 0 0")
    add(t+8, "effect give @a instant_health 1 5 true")
    add(t+10, "item replace entity @a weapon.mainhand with minecraft:mace")
    add(t+12, "hud off")
    # Leave room for the last two blocks of falling and the weapon overhead.
    centre = y + {"off": 2.5, "roof": 1.65}.get(lane, 3.6)
    distance = 10.5 if lane == "off" else 9.5
    add(t+13, f"view -{distance} {centre} 6.5 0 {centre} 6.5")
    add(t+28, "tick rate 10")
    add(t+33, f"film flight/{lane} 61")
    add(t+38, "press key.attack 0")
    t += 99
add(t, "tick rate 20")
add(t+1, "config slop_combat_client {}")
add(t+2, "pack sketch off")
add(t+64, "time set 5000")
print(";\n".join(commands))
