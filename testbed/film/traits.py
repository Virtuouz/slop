"""Films two metals with traits, from outside and through the player's eyes: a streak that grows and
is lost to a hit, and a full combo that lets go of what it stored. Then two pictures of tooltips. The metals are those of the core's
tests, as enderite is in no game yet. For cobalt and bloodiron see metals.py.

python3 testbed/film/traits.py > testbed/build/traits.shots
./gradlew :testbed:runBossShots -Pshots="@$PWD/testbed/build/traits.shots"
"""

import json
import pathlib
import shutil

ROOT = pathlib.Path(__file__).resolve().parents[2]
TRAITS = ROOT / "core/src/gametest/traits/data"
PACK = ROOT / "testbed/run/shots/datapacks/traits"

shutil.rmtree(PACK, ignore_errors=True)
shutil.copytree(TRAITS, PACK / "data")
(PACK / "pack.mcmeta").write_text(
    json.dumps({"pack": {"pack_format": 48, "description": "Metals with traits"}})
)
materials = PACK / "data/slop_trait_test/slop_weapons/material"
materials.mkdir(parents=True)
for metal in ("bloodiron", "enderite"):
    trait = f"slop_trait_test:{metal}"
    color = json.loads(
        (TRAITS / f"slop_trait_test/slop_core/trait/{metal}.json").read_text()
    )["color"]
    (materials / f"{metal}.json").write_text(
        json.dumps(
            {
                "items": "minecraft:netherite_ingot",
                "level": 8,
                "durability": 1800,
                "color": color,
                "trait": trait,
            }
        )
    )

# Their texts, for the tooltip.
texts = ROOT / "testbed/run/shots/resourcepacks/traits"
shutil.rmtree(texts, ignore_errors=True)
(texts / "assets/slop_trait_test/lang").mkdir(parents=True)
(texts / "pack.mcmeta").write_text(
    json.dumps({"pack": {"pack_format": 34, "description": "Metals with traits"}})
)
(texts / "assets/slop_trait_test/lang/en_us.json").write_text(
    json.dumps(
        {
            "trait.slop_trait_test.bloodiron.gain": "Each hit in a row makes the next harder",
            "trait.slop_trait_test.bloodiron.price": "Being hit ends the row, and it begins weak",
            "trait.slop_trait_test.enderite.gain": "A full combo returns more than it stored",
            "trait.slop_trait_test.enderite.price": "Stores 30% of each blow, lost if the combo breaks",
        }
    )
)

steps = [
    (1, "packs file/traits"),
    (2, "gamerule sendCommandFeedback false"),
    (3, "gamerule announceAdvancements false"),
    (4, 'config slop_mob_affixes {"enabled":false}'),
    (5, "gamerule doMobLoot false"),
    (6, "gui 1 1280 720"),
    (10, "gamerule doMobSpawning false"),
    (10, "difficulty normal"),
    (10, "time set 11500"),
    (10, "gamerule doDaylightCycle false"),
    (10, "gamemode survival @a"),
    (12, "pack traits on"),
    (13, "attribute @p minecraft:generic.knockback_resistance base set 1"),
    (11, "advancement grant @a only minecraft:adventure/kill_a_mob"),
    (25, "fill -16 -61 -16 16 -61 16 deepslate_tiles"),
    (26, "fill -12 -60 -10 12 -56 -10 polished_deepslate"),
    (27, "fill 9 -60 -10 9 -56 16 polished_deepslate"),
    (28, "fill -12 -60 12 12 -56 12 polished_deepslate"),
    (70, "tick rate 4"),
]
now = 72


def weapon(metal, handle=None):
    material = f"slop_trait_test:{metal}"
    grip = f"slop_trait_test:{handle or metal}"
    return (
        "slop_weapons:sword[slop_weapons:weapon={base:{damage:1.0d,durability:1.0d},"
        f'rarity:"slop_weapons:common",material:"{material}",handle_material:"{grip}",'
        'blade:"slop_weapons:straight_blade",handle:"slop_weapons:short_grip"}]'
    )


def take(name, metal, view, swings, length, more=()):
    """One film of so many swings, a sword's worth of time apart."""
    global now
    steps.extend(
        [
            (now, "tp @e[type=husk] 0 -60 -15"),
            (now, "kill @e[type=husk]"),
            (now, "tp @a 0.5 -60 0.5 0 5"),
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
    start = now + 70
    steps.append((start - 6, f"film {name} {length}"))
    for swing in range(swings):
        steps.append((start + swing * 13, "press key.attack 1"))
    steps.extend((start + tick, line) for tick, line in more)
    now = start + length + 12


hit = (
    116,
    "execute as @a run damage @s 3 minecraft:mob_attack by @e[type=husk,limit=1]",
)
for where, view in (("out", "-1.9 -58.0 -0.9 0.5 -58.9 1.5"), ("own", "own")):
    take(f"streak_{where}", "bloodiron", view, 8, 150, [hit])
    take(f"store_{where}", "enderite", view, 3, 80)

now += 5
for name, handle in (("tooltip_whole", None), ("tooltip_mixed", "enderite")):
    steps.extend(
        [
            (now, "tick rate 20"),
            (now, "hud on"),
            (now, "gui 2 1280 720"),
            (now, "item replace entity @a hotbar.0 with " + weapon("bloodiron", handle)),
            (now + 20, "inventory"),
            (now + 30, "point -72 67"),
            (now + 45, "shot " + name),
            (now + 50, "close"),
        ]
    )
    now += 60

steps.sort(key=lambda step: step[0])
print(";\n".join(f"{tick} {line}" for tick, line in steps))
