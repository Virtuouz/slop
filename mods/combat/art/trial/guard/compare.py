"""BossShots comparisons. Run stage.py first, then redirect stdout to a .shots file."""
import subprocess
import sys

from film_guard import HUSK

VIEWS = {"side": "follow -3.3 1.32 0.42 0 1 0.42",
         "rear": "follow 0 2.4 -4 0 1.2 0.6", "own": "view own"}


def shots(views, styles):
    commands = []

    def add(at, step):
        commands.append((at, step))

    add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    add(1, "packs file/guard")
    for i, step in enumerate([
            "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
            "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
            "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
            'config slop_mob_affixes {"enabled":false}', "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0.0 -60 0.0 0 0",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}',
            "pack guard on"], 2):
        add(i, step)
    for z in range(-8, 16):
        block = "smooth_stone" if z % 2 else "polished_andesite"
        add(20, f"fill -12 -61 {z} 12 -61 {z} {block}")
    t = 120
    for style in styles:
        if style not in ("stock", "sword"):
            raise ValueError("choose stock or sword")
        for view in views:
            for scene in ("guard", "shield", "counter", "shove", "break", "stance"):
                reply = scene in ("counter", "shove")
                plate = scene in ("shield", "shove")
                add(t, "tick rate 20")
                add(t+1, "tp @e[type=!player] 0 -60 -40")
                add(t+2, "kill @e[type=!player]")
                add(t+3, "item replace entity @a weapon.mainhand with air")
                add(t+4, "tp @a 0.0 -60 0.0 0 0")
                name = "slop_combat:sword" if style == "stock" else "guard:sword"
                add(t+6, "trial minecraft:iron_sword "+name)
                add(t+10, "item replace entity @a weapon.mainhand with iron_sword")
                add(t+10, "item replace entity @a weapon.offhand with "+("shield" if plate else "air"))
                for x in ((0, -.62, .62) if scene == "shove" else (0,)):
                    z = 1.18 if scene == "shove" else 1.45 if reply else 4
                    add(t+11, f"summon husk {x:.2f} -60 {z:.2f} "+HUSK.replace("base:1.0d", "base:0.0d"))
                if scene == "shove":
                    # NoAI husks take the impulse but cannot travel. Keep these on their marks.
                    for attr in ("movement_speed", "follow_range", "attack_damage"):
                        add(t+12, "execute as @e[type=husk] run attribute @s minecraft:generic."
                            + attr+" base set 0")
                    add(t+14, "execute as @e[type=husk] run data merge entity @s {NoAI:0b}")
                add(t+12, "hud on" if view == "own" else "hud off")
                add(t+13, VIEWS[view])
                t += 122 if scene == "break" else 38
                add(t-52 if scene == "break" else t-5, "tick rate 3")
                length = 24 if reply else 33 if scene == "break" else 44 if scene == "stance" else 68
                add(t, f"film g919/{style}/{scene}/{view} {length}")
                if scene not in ("break","stance"):
                    add(t+2, f"press key.use {16 if reply else length-12}")
                if reply:
                    hits = [(6 if plate else 5, 4)]
                elif scene == "break":
                    add(t-45, "press key.use 66")
                    hits = [(-31, 60), (-11, 60), (10, 60)]
                elif scene == "stance":
                    hits = []
                    add(t, "press key.forward 9")
                    add(t, "press key.sprint 8")
                    add(t+7, "press key.use 8")
                    add(t+22, "press key.sneak 15")
                    add(t+26, "press key.use 8")
                else:
                    add(t+15, "press key.forward 14")
                    hits = [(32, 4), (45, 12)]
                for offset, damage in hits:
                    add(t+offset, f"damage @p {damage} minecraft:mob_attack by @e[type=husk,sort=nearest,limit=1]")
                t += length+2
    for i, step in enumerate(["tick rate 20", "kill @e[type=!player]", "trial none",
                              "config slop_combat_client {}", "pack guard off"], t):
        add(i, step)
    add(t+64, "time set 5000")
    return ";\n".join(f"{i} {s}" for i, s in sorted(commands, key=lambda pair: pair[0]))


if __name__ == "__main__":
    print(shots(sys.argv[1].split(",") if len(sys.argv)>1 else VIEWS,
                sys.argv[2:] or ("stock", "sword")))
