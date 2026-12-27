"""Write a BossShots script for four targets and five directions, in both views."""
from pathlib import Path


def weapon(kind):
    blade, handle = {
        "sword": ("straight_blade", "short_grip"),
        "dagger": ("shiv_blade", "short_grip"),
        "hammer": ("maul_head", "long_handle"),
    }[kind]
    return (
        f"item replace entity @a weapon.mainhand with slop_weapons:{kind}"
        '[slop_weapons:weapon={base:{damage:1.0d,durability:1.07d},rarity:"slop_weapons:rare",'
        f'material:"slop_weapons:iron",blade:"slop_weapons:{blade}",handle:"slop_weapons:{handle}"}}]'
    )


def take(mob, direction, view):
    # On the two return cuts, keep the target out of reach of the opening swing.
    returning = direction in ("left", "below")
    kind = {"above": "hammer", "thrust": "dagger"}.get(direction, "sword")
    # A passive cow only takes a hit when aimed at. Keep the cut rising under its chin.
    pitch = {"right": 6, "left": 24, "above": 12, "below": 6 if mob == "cow" else -4,
             "thrust": 26 if mob == "spider" else 12}[direction]
    start = 29 if returning else 18
    target = f"@e[type={mob},limit=1]"
    yield 0, "tp @e[type=!player] 0 -60 -18"
    yield 0, "kill @e[type=!player]"
    yield 1, weapon(kind)
    yield 1, f"tp @a 0.5 -60 0.5 0 {pitch}"
    if view == "own":
        yield 2, "hud on"
        yield 2, "view own"
    else:
        yield 2, "hud off"
        yield 2, "view -3.75 -58.88 0.12 0.5 -59.04 1.89"
    if mob == "zombie":
        yield 0, "fill -8 -54 -7 8 -54 8 sea_lantern"
        yield 1, "config slop_mob_affixes {}"
        yield 2, "execute positioned 0.5 -60 6.5 run affix spawn zombie leather swift"
        yield 4, f"data merge entity {target} {{NoAI:1b,IsBaby:0b,Silent:1b,PersistenceRequired:1b,Fire:-300s}}"
    else:
        yield 3, f"summon {mob} 0.5 -60 6.5 {{Rotation:[180f,0f],NoAI:1b,Silent:1b,PersistenceRequired:1b}}"
    yield 5, f"tp @e[type={mob}] 0.5 -60 6.5 180 0"
    yield 7, f"attribute {target} minecraft:generic.max_health base set 140"
    yield 8, f"data merge entity {target} {{Health:140f}}"
    if returning:
        yield 14, "press key.attack 1"
    yield start - 7 if returning else 9, f"tp @e[type={mob}] 0.5 -60 2.33 180 0"
    yield start - 4, f"film r_{mob}_{direction}_{view} {35 if kind == 'hammer' else 26}"
    yield start, f"press key.attack {1 if kind == 'sword' else 10}"
    yield start + 18, f"execute as {target} run data get entity @s Health"


def script():
    # Use the same arena and camera size as the rank comparison.
    setup = Path(__file__).with_name("trails.shots").read_text().split("38 tick rate")[0]
    print(setup.rstrip())
    print("38 tick rate 4;\n39 steady;\n40 attribute @a[limit=1] minecraft:generic.attack_damage base set 9;")
    tick = 42
    for mob in ("husk", "spider", "cow", "zombie"):
        for direction in ("right", "left", "above", "below", "thrust"):
            for view in ("out", "own"):
                for delay, command in sorted(take(mob, direction, view), key=lambda row: row[0]):
                    print(f"{tick + delay} {command};")
                tick += {"left": 61, "below": 61, "above": 62}.get(direction, 50)
    print(f"{tick} tick rate 20")


if __name__ == "__main__":
    script()
