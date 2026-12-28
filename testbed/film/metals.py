"""Films cobalt and bloodiron, from outside and through the player's eyes: a blow, a roll and the first two blows after it,
and a row of hits that grows and is lost to one. Then pictures of the tooltips.

python3 testbed/film/metals.py > testbed/build/metals.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/testbed/build/metals.shots"

With "nether" behind it films wraithsteel and wrathsteel instead: two rolls at once, a longer row, both upgrades at the
smithing table and the armor of both lines.

With places it takes pictures of ores in a saved world instead, from four sides each. runOreCounts of Slop Metals makes
such a world and names places in the open:

python3 testbed/film/metals.py cobalt:2208,130,4718 bloodiron:1718,-55,1682 > testbed/build/ores.shots
./gradlew :testbed:runBossShots -Pworld=ores -Pshots="@$PWD/testbed/build/ores.shots"
"""

import sys

QUIET = [
    (2, "gamerule sendCommandFeedback false"),
    (3, "gamerule announceAdvancements false"),
    (6, "gui 1 1280 720"),
    (10, "gamerule doMobSpawning false"),
    (10, "gamerule doDaylightCycle false"),
]


def ores(places):
    steps = QUIET + [(10, "time set 4000"), (10, "weather clear"), (11, "hud off")]
    steps.append((11, "gamemode spectator @a"))
    now = 20
    for place in places:
        metal, at = place.split(":")
        x, y, z = (int(part) for part in at.split(","))
        for side, (dx, dz) in enumerate(((3, 3), (3, -3), (-3, 3), (-3, -3))):
            eyes = f"{x + dx + 0.5} {y + 0.9} {z + dz + 0.5}"
            steps.append((now, f"tp @a {eyes} facing {x + 0.5} {y - 0.7} {z + 0.5}"))
            # The first time the land has to be loaded and drawn.
            now += 30 if side else 160
            steps.append((now, f"shot {metal}_{x}_{z}_{side}"))
            now += 5
    return steps


def weapon(metal):
    return (
        "slop_weapons:sword[slop_weapons:weapon={base:{damage:1.0d,durability:1.0d},"
        f'rarity:"slop_weapons:common",material:"{metal}",handle_material:"{metal}",'
        'blade:"slop_weapons:straight_blade",handle:"slop_weapons:short_grip"}]'
    )


def fights(nether):
    steps = QUIET + [
        (4, 'config slop_mob_affixes {"enabled":false}'),
        (5, "gamerule doMobLoot false"),
        (10, "difficulty normal"),
        (10, "time set 11500"),
        (10, "gamemode survival @a"),
        (11, "advancement grant @a only minecraft:adventure/kill_a_mob"),
        (13, "attribute @p minecraft:generic.knockback_resistance base set 1"),
        (25, "fill -16 -61 -16 16 -61 16 deepslate_tiles"),
        (26, "fill -12 -60 -10 12 -56 -10 polished_deepslate"),
        (27, "fill 9 -60 -10 9 -56 16 polished_deepslate"),
        (28, "fill -12 -60 12 12 -56 12 polished_deepslate"),
        (70, "tick rate 4"),
    ]
    now = 72

    def take(name, metal, view, start, actions, length):
        nonlocal now
        steps.extend(
            [
                (now, "tp @e[type=husk] 0 -60 -15"),
                (now, "kill @e[type=husk]"),
                (now, f"tp @a 0.5 -60 {start} 0 5"),
                (now, "effect give @a instant_health 1 5 true"),
                (now, "item replace entity @a weapon.mainhand with " + weapon(metal)),
                (
                    now + 1,
                    "summon husk 0.5 -60 2.5 {Rotation:[180f,0f],NoAI:1b,Silent:1b,"
                    "PersistenceRequired:1b,Health:900f,attributes:[{id:"
                    '"minecraft:generic.max_health",base:900.0d}]}',
                ),
                (now + 3, "hud on" if view == "own" else "hud off"),
                (now + 3, "view " + view),
            ]
        )
        # A weapon that was just taken up gains nothing for three seconds.
        begin = now + 70
        steps.append((begin - 6, f"film {name} {length}"))
        steps.extend((begin + tick, line) for tick, line in actions)
        now = begin + length + 12

    swing = "press key.attack 1"
    roll = [
        (0, "hold forward 1"),
        (1, "press key.slop_combat.roll 1"),
        (4, "hold forward 0"),
        (14, swing),
        (27, swing),
        (40, swing),
    ]
    hurt = "execute as @a run damage @s 3 minecraft:mob_attack by @e[type=husk,limit=1]"
    row = [(i * 13, swing) for i in range(10)] + [(112, hurt)]
    long_row = [(i * 13, swing) for i in range(17)] + [(210, hurt), (221, swing), (234, swing)]
    # The second roll goes back, as if a blow came after the first.
    twice = [
        (0, "hold forward 1"),
        (1, "press key.slop_combat.roll 1"),
        (5, "hold forward 0"),
        (6, "hold back 1"),
        (10, "press key.slop_combat.roll 1"),
        (13, "hold back 0"),
        (24, swing),
        (37, swing),
    ]
    if nether:
        view = "-4.6 -57.8 -1.6 0.5 -59.0 0.6"
        take("wraithsteel_out", "slop_metals:wraithsteel", view, -2, twice, 66)
        take("wraithsteel_own", "slop_metals:wraithsteel", "own", -2, twice, 66)
        near = "-1.9 -58.0 -0.9 0.5 -58.9 1.5"
        take("wrathsteel_out", "slop_metals:wrathsteel", near, 0.5, long_row, 262)
        take("wrathsteel_own", "slop_metals:wrathsteel", "own", 0.5, long_row, 262)
        return steps + upgrades(now + 5)
    # From outside each has its own place: the roll begins farther back.
    take("cobalt_out", "slop_metals:cobalt", "-4.6 -57.8 -1.6 0.5 -59.0 0.6", -3, roll, 66)
    take("cobalt_own", "slop_metals:cobalt", "own", -3, roll, 66)
    row_view = "-1.9 -58.0 -0.9 0.5 -58.9 1.5"
    take("bloodiron_out", "slop_metals:bloodiron", row_view, 0.5, row, 145)
    take("bloodiron_own", "slop_metals:bloodiron", "own", 0.5, row, 145)

    items = {
        "cobalt_sword": weapon("slop_metals:cobalt"),
        "bloodiron_sword": weapon("slop_metals:bloodiron"),
        "cobalt_bow": 'slop_weapons:short_bow[slop_weapons:weapon={base:{crafted:true},material:"slop_metals:cobalt",'
        'blade:"slop_weapons:short_limbs",handle:"slop_weapons:bow_grip"}]',
        "bloodiron_plate": "slop_armor:shell_chestplate[slop_armor:fit={cut:"
        '"slop_armor:plate",material:"slop_metals:bloodiron"}]',
        "cobalt_pickaxe": "slop_metals:cobalt_pickaxe",
    }
    return steps + tooltips(items, now + 5)


def tooltips(items, now):
    steps = []
    for name, item in items.items():
        steps.extend(
            [
                (now, "tick rate 20"),
                (now, "hud on"),
                (now, "gui 2 1280 720"),
                (now, "item replace entity @a hotbar.0 with " + item),
                (now + 20, "inventory"),
                (now + 30, "point -72 67"),
                (now + 45, "shot tooltip_" + name),
                (now + 50, "close"),
            ]
        )
        now += 60
    return steps


def armor(piece, metal):
    return f'slop_armor:shell_{piece}[slop_armor:fit={{cut:"slop_armor:plate",material:"{metal}"}}]'


def upgrades(now):
    """The smithing table with a worn, named find of each line, and all armor side by side."""
    steps = [
        (now, "tick rate 20"),
        (now, "kill @e[type=husk]"),
        (now, "hud on"),
        (now, "view own"),
        (now, "gamemode creative @a"),
        (now, "gui 3 1280 720"),
        (now + 1, "setblock 0 -59 3 smithing_table"),
        (now + 1, "tp @a 0.5 -60 1.2 0 5"),
    ]
    now += 5
    for old, new in (("cobalt", "wraithsteel"), ("bloodiron", "wrathsteel")):
        used = weapon(f"slop_metals:{old}")[:-1].replace("common", "epic")
        used += ",damage=400,enchantments={levels:{unbreaking:3}},custom_name='\"Old Friend\"']"
        sets = {"sword": used, "plate": armor("chestplate", f"slop_metals:{old}")}
        for name, item in sets.items():
            steps += [
                (now, "clear @a"),
                (now + 1, "item replace entity @a hotbar.0 with netherite_upgrade_smithing_template"),
                (now + 1, "item replace entity @a hotbar.1 with " + item),
                (now + 1, f"item replace entity @a hotbar.2 with slop_metals:{new}_ingot"),
                (now + 10, "menu 3"),
                (now + 20, "point 18 -28"),
                (now + 30, f"shot upgrade_{new}_{name}"),
                (now + 35, "close"),
            ]
            now += 45
    steps.append((now, "setblock 0 -59 3 air"))
    metals = ["slop_core:metal", "slop_metals:cobalt", "slop_metals:wraithsteel"]
    metals += ["slop_metals:bloodiron", "slop_metals:wrathsteel"]
    for i, metal in enumerate(metals):
        pieces = ",".join(
            f'{{id:"slop_armor:shell_{piece}",count:1,components:{{"slop_armor:fit":'
            f'{{cut:"slop_armor:plate",material:"{metal}"}}}}}}'
            for piece in ("boots", "leggings", "chestplate", "helmet")
        )
        steps.append(
            (
                now + 2,
                f"summon armor_stand {2.9 - 1.2 * i:.1f} -60 3 {{Rotation:[180f,0f],ShowArms:1b,"
                f"NoBasePlate:1b,ArmorItems:[{pieces}]}}",
            )
        )
    steps += [
        (now + 2, "tp @a 0.5 -60 -1.6 0 8"),
        (now + 2, "hud off"),
        (now + 40, "shot nether_armor"),
        (now + 45, "kill @e[type=armor_stand]"),
        # The creative inventory opens on blocks.
        (now + 46, "clear @a"),
        (now + 46, "gamemode survival @a"),
    ]
    items = {
        "wraithsteel_sword": weapon("slop_metals:wraithsteel"),
        "wrathsteel_sword": weapon("slop_metals:wrathsteel"),
        "wraithsteel_plate": armor("chestplate", "slop_metals:wraithsteel"),
        "wrathsteel_plate": armor("chestplate", "slop_metals:wrathsteel"),
        "wraithsteel_pickaxe": "slop_metals:wraithsteel_pickaxe",
    }
    return steps + tooltips(items, now + 50)


args = sys.argv[1:]
steps = ores(args) if args and args != ["nether"] else fights(bool(args))
steps.sort(key=lambda step: step[0])
print(";\n".join(f"{tick} {line}" for tick, line in steps))
