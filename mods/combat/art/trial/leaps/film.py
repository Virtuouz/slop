"""Side view of a level vault and a plunge. Stage leaps/plunge.py first."""
import subprocess

commands = []


def add(tick, command):
    commands.append(f"{tick} {command}")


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
add(10, 'config slop_combat_client {"trail":0,"stop":0,"shake":0}')
add(11, "fill -6 -61 -8 6 -61 27 smooth_stone")
for z in range(-4, 25):
    block = "polished_andesite" if z % 2 else "stone_bricks"
    add(12, f"fill -4 -61 {z} 4 -61 {z} {block}")
for y in range(15):
    block = "white_concrete" if y % 2 else "black_concrete"
    add(13, f"setblock 2 {-60+y} -5 {block}")
add(20, "pack sketch on")

t = 260
for name in ("vault", "plunge"):
    high = name == "plunge"
    if high:
        add(t, "fill -3 -60 -6 3 -54 1 stone_bricks")
    for hit in (False, True):
        add(t+1, "tick rate 20")
        add(t+2, "item replace entity @a weapon.mainhand with air")
        add(t+4, f"tp @a 0 {-53 if high else -60} 0 0 0")
        add(t+6, "effect give @a instant_health 1 5 true")
        add(t+10, "item replace entity @a weapon.mainhand with minecraft:mace")
        add(t+12, "hud off")
        y = -53 if high else -56.5
        z = 8 if high else 6
        add(t+13, f"view {-14 if high else -11} {y} {z} 0 {y} {z}")
        add(t+28, "tick rate 10")
        add(t+33, f"film ballistic/{name}{'_hit' if hit else ''} 84")
        add(t+38, "press key.attack 0")
        if hit:
            add(t+59, "damage @p 5 minecraft:generic")
        t += 126
add(t, "tick rate 20")
add(t+1, "config slop_combat_client {}")
add(t+2, "pack sketch off")
add(t+64, "time set 5000")
print(";\n".join(commands))
