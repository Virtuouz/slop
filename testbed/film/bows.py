#!/usr/bin/env python3
"""Writes the BossShots steps that film each bow: standing, drawing, and on a target that walks.

    python3 testbed/film/bows.py > testbed/build/film/bows.shots
    python3 testbed/film/bows.py long jaw_bite > testbed/build/film/bows.shots    only takes that begin so
"""
import sys

# The item and its limbs, the ticks to a full draw, the arrow's speed and how far the target is.
BOWS = {
    'long': ('long_bow', 'long_limbs', 25, 3.8, 27),
    'jaw': ('short_bow', 'jaw_limbs', 16, 3.0, 11),
    'horn': ('short_bow', 'horn_limbs', 18, 3.0, 11),
    'sickle': ('short_bow', 'sickle_limbs', 16, 3.0, 11),
    'wish': ('short_bow', 'wishbone_limbs', 16, 3.0, 11),
    'ribs': ('long_bow', 'ribcage_limbs', 26, 3.0, 8),
    'harp': ('long_bow', 'harp_limbs', 32, 3.0, 11),
    'spine': ('long_bow', 'spine_limbs', 28, 3.6, 11),
    'gallows': ('long_bow', 'gallows_limbs', 38, 3.4, 11),
}
FOUND = [('bone', 'rare'), ('amethyst', 'epic')]

steps = []
now = 0


def wanted(name):
    return len(sys.argv) < 2 or any(name.startswith(a) for a in sys.argv[1:])


def do(line, wait=0):
    global now
    now += wait
    steps.append(f'{now} {line}')


def hold(bow, material='iron', rarity='common'):
    item, limbs = BOWS[bow][:2]
    do('item replace entity @a weapon.mainhand with slop_weapons:%s[slop_weapons:weapon={base:{damage:1.0d},'
       'rarity:"slop_weapons:%s",material:"slop_weapons:%s",blade:"slop_weapons:%s",'
       'handle:"slop_weapons:bow_grip"}]' % (item, rarity, material, limbs))


def reset():
    do('tp @e[type=husk] 0 -300 0', 4)
    do('kill @e[type=arrow]')
    do('tp @a 0.5 -60 0.5 0 0')
    do('give @a arrow 16')


def take(name, ticks, presses, after=10):
    """Films while the use key is held from each tick for so many ticks."""
    global now
    do(f'film {name} {ticks}', after)
    start = now
    for at, long in presses:
        now = start + at
        do(f'press key.use {long}')
    now = start + ticks + 8


CAMERAS = {
    'side': ('view -2.5 -58.9 0.2 0.5 -58.9 0.7', 'hud off'),
    'front': ('view 0.1 -58.9 3.6 0.5 -58.9 0.5', 'hud off'),
    'back': ('view 3.4 -58.6 -0.6 0.4 -59 0.9', 'hud off'),
    'own': ('view own', 'hud on'),
}


def walker(z, side=1):
    do('tag @e[tag=walker] remove walker')
    do('summon husk %s -60 %s {Tags:["walker"],PersistenceRequired:1b,Health:300f,attributes:['
       '{id:"minecraft:generic.max_health",base:300},{id:"minecraft:generic.follow_range",base:8}]}'
       % (6.5 * side, z), 2)


# What each of the found shapes is for: who stands where, and when the string is held for how long.
SHOW = 180
ROOTED = ('PersistenceRequired:1b,Health:300f,attributes:[{id:"minecraft:generic.max_health",base:300},'
          '{id:"minecraft:generic.movement_speed",base:0},'
          '{id:"minecraft:generic.knockback_resistance",base:1},{id:"minecraft:generic.follow_range",base:1}]')
STAGE = {
    'horn': [('husk', 0.5, 9.5)],
    'sickle': [('husk', 0.5, 8.5)],
    'wish': [('husk', -0.15, 9.5), ('husk', 1.15, 9.5)],
    'ribs': [('husk', -0.35, 6.5), ('husk', 0.5, 6.5), ('husk', 1.35, 6.5)],
    'spine': [('husk', 0.5, z) for z in (5.5, 7.5, 9.5, 11.5)],
    'gallows': [('iron_golem', 0.5, 6.5)],
}


def show(bow):
    global now
    full, speed = BOWS[bow][2:4]
    for name, view in (('own', 'view own'), ('out', 'view -6.2 -56.6 3.6 0.6 -59.2 4.9')):
        if not wanted(f'{bow}_show_{name}'):
            continue
        reset()
        do('tp @e[type=iron_golem] 0 -300 0')
        do('tag @e[tag=walker] remove walker')
        do('hud on' if name == 'own' else 'hud off')
        do(view)
        if bow == 'harp':
            walker(10.5)
            do(f'aim {speed}', 2)
            do('walk -7 -60 10.5 0.4', 2)
        for who, x, z in STAGE.get(bow, []):
            tags = 'Tags:["walker"],' if bow == 'horn' else ''
            do('summon %s %s -60 %s {Rotation:[180f,0f],%s%s}' % (who, x, z, tags, ROOTED), 1)
        do('tp @a 0.5 -60 0.5 0 1.5', 2)
        if bow == 'horn':
            # From wherever the roll ends.
            do(f'aim {speed}')
            do(f'film {bow}_show_{name} {SHOW}', 10)
            start = now
            # First without a roll, then out of one to each side.
            now = start + 6
            do(f'press key.use {full}')
            for at, side in ((40, 'left'), (86, 'right'), (132, 'left')):
                now = start + at
                do(f'press key.{side} 6')
                now += 2
                do('press key.slop_combat.roll 1')
                now += 4
                do('press key.use 19')
            now = start + SHOW + 8
        else:
            again = full + 18
            # While it films, the server counts a little fewer ticks of the draw.
            take(f'{bow}_show_{name}', SHOW, [(8 + i * again, full + 2) for i in range((SHOW - 20) // again)])
        do('aim off')


def film(bow):
    full, speed, far = BOWS[bow][2:]
    hold(bow)
    if bow not in ('long', 'jaw'):
        show(bow)
    for name, (view, hud) in CAMERAS.items():
        if not wanted(f'{bow}_{name}'):
            continue
        reset()
        do(hud)
        do(view)
        # A perfect shot, one held long, and two in a row.
        first, second, third = 14, 14 + full + 22, 14 + 2 * full + 62
        take(f'{bow}_{name}', third + full + 24,
             [(first, full + 1), (second, full + 16), (third, full + 1)])
    for name in ('own', 'shoulder'):
        if not wanted(f'{bow}_moving_{name}'):
            continue
        reset()
        do('hud on' if name == 'own' else 'hud off')
        do('view own' if name == 'own' else 'view -1.3 -57.6 -3.2 0.2 -59 9')
        walker(far)
        do(f'aim {speed}', 2)
        do(f'walk -7 -60 {far} 0.85', 2)
        again = full + 9
        take(f'{bow}_moving_{name}', 4 * again + 34, [(8 + i * again, full + 1) for i in range(4)], 6)
        do('aim off')
    if bow == 'jaw' and wanted('jaw_bite'):
        reset()
        do('hud off')
        walker(far)
        do('track -2.6 1.5 -3.2 -0.3 0.9 0')
        do(f'aim {speed}', 2)
        do(f'walk -7 -60 {far} 0.7', 2)
        # Not every arrow meets it, and two in a row have to.
        take('jaw_bite', 150, [(4 + i * 24, 17) for i in range(5)], 4)
        do('aim off')
    # The found ones, and hands that were busy.
    for material, rarity in FOUND:
        if not wanted(f'{bow}_{material}'):
            continue
        reset()
        hold(bow, material, rarity)
        do('hud off')
        do('view 2.2 -58.9 2.9 0.4 -58.95 0.5')
        take(f'{bow}_{material}', full + 40, [(14, full + 6)])
    hold(bow)
    for name in ('own', 'front'):
        if not wanted(f'{bow}_torch_{name}'):
            continue
        reset()
        do('item replace entity @a weapon.offhand with torch')
        do('hud on' if name == 'own' else 'hud off')
        do('view own' if name == 'own' else 'view 0.1 -58.9 3.6 0.5 -58.9 0.5')
        take(f'{bow}_torch_{name}', full + 40, [(12, full + 4)], 14)
    do('item replace entity @a weapon.offhand with air')
    for name, pitch in (('up', -50), ('down', 45)):
        if not wanted(f'{bow}_{name}'):
            continue
        reset()
        do(f'tp @a 0.5 -60 0.5 0 {pitch}')
        do('hud off')
        do('view -2.9 -58.6 1.2 0.5 -58.8 0.8')
        take(f'{bow}_{name}', full + 34, [(8, full + 4)])


def main():
    global now
    now = 9
    for line in ('gamerule sendCommandFeedback false', 'gamerule doMobSpawning false', 'gamerule doDaylightCycle false',
                 'gamerule mobGriefing false', 'gamerule announceAdvancements false',
                 # Else the first hit pops one up in the picture.
                 'advancement grant @a everything',
                 'time set noon', 'difficulty normal', 'gamemode survival @a',
                 'tp @a 0.5 -60 0.5 0 0'):
        do(line)
    for i, line in enumerate((
            'fill -12 -61 -10 12 -61 40 stone_bricks', 'fill -12 -60 -9 12 -54 -9 deepslate_bricks',
            'fill 11 -60 -9 11 -54 36 deepslate_bricks', 'fill -11 -60 -9 -11 -54 36 deepslate_bricks',
            'fill -12 -60 36 12 -54 36 smooth_stone', 'setblock 0 -59 35 target',
            # Marks every five blocks, to judge how far something is.
            *(f'fill -10 -61 {z} 10 -61 {z} polished_deepslate' for z in range(5, 36, 5)))):
        do(line, 1 if i % 3 == 0 else 0)
    do('tick rate 4', 120)
    for bow in BOWS:
        film(bow)
    do('tick rate 20')
    print(';\n'.join(steps))


main()
