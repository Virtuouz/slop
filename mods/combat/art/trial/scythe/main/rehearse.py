"""Print a BossShots rehearsal or check the resulting server and picture records."""
from collections import defaultdict
import json
from math import isclose
from pathlib import Path
import subprocess
import sys

SIDE = "view -4.35 -58.25 0.65 0 -58.48 0.65"
TAKES = {
    "side": (SIDE, (3, 18), 2.6),
    "one": (SIDE, (), 2.6),
    "two": (SIDE, (14,), 2.6),
    "near": (SIDE, (3, 18), 2),
    "far": (SIDE, (14, 33), 3),
    "late": (SIDE, (18,), 2.6),
    "mace": (SIDE, (15,), 2.99),
    "roll": (SIDE, (3,), 2.6),
    "slab": (SIDE, (3, 18), 2.6),
    "wall": (SIDE, (3, 18), 2.6),
    "edge": (SIDE, (3, 18), 2.6),
    "eye": ("view own", (3, 18), 2.6),
    "shoulder": ("view own", (3, 18), 2.6),
}
ITEM = 'minecraft:netherite_hoe[attribute_modifiers=[{id:"minecraft:base_attack_damage",type:"minecraft:generic.attack_damage",amount:5,operation:"add_value",slot:"mainhand"}]]'


def script(custom=None, setup=None):
    commands = []

    def put(t, line):
        commands.append((t, line))

    put(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    for t, line in enumerate([
            "packs file/sketch", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
            "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
            "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
            'config slop_mob_affixes {"enabled":false}', "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0 -60 0 0 0",
            "fill -16 -61 -12 16 -61 32 polished_andesite", "pack sketch on"], 1):
        put(t, line)
    t = 260
    if not TAKES and setup:
        setup(put, "", 0, t)
        t += 20
    attrs = dict(max_health=1000, knockback_resistance=0, movement_speed=0, follow_range=0,
                 attack_damage=0)
    values = ",".join(f'{{id:"minecraft:generic.{k}",base:{v}.0d}}' for k, v in attrs.items())
    husk = ('{Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:1000f,'
            'attributes:['+values+'],ArmorItems:[{},{},{},{id:"minecraft:stone_button"}]}')
    for name, (camera, taps, gap) in TAKES.items():
        put(t, "tick rate 20")
        put(t+1, "tp @e[type=!player] 0 -60 -40")
        put(t+2, "kill @e[type=!player]")
        put(t+3, "item replace entity @a weapon.mainhand with air")
        put(t+4, "tp @a 0.0 -60 0.0 0 0")
        if name in ('wall', 'edge', 'eye'):
            put(t+5, 'fill -2 -60 1 2 -58 1 air')
            put(t+6, 'fill -2 -61 1 2 -61 1 polished_andesite')
        if name == 'wall':
            put(t+7, 'fill -2 -60 1 2 -58 1 polished_andesite')
        if name == 'edge':
            put(t+7, 'fill -2 -64 1 2 -61 1 air')
        item = 'minecraft:mace' if name == 'mace' else ITEM
        put(t+10, 'item replace entity @a weapon.mainhand with '+item)
        if setup:
            setup(put, name, gap, t)
        elif name == "walk":
            put(t+36, 'summon zombie 0.0 -60 4.0 {Silent:1b,PersistenceRequired:1b,ArmorItems:[{},{},{},{id:"minecraft:stone_button"}]}')
        else:
            put(t+11, f"summon husk 0.0 -60 {gap:.2f} {husk}")
        put(t+12, "hud on" if name == "eye" else "hud off")
        put(t+13, camera)
        if name == "shoulder":
            put(t+14, "press key.togglePerspective 0")
        put(t+33, "tick rate 8" if custom else "tick rate 7")
        t += 37
        if custom:
            t += custom(put, name, t)+2
            continue
        put(t, f"film main/{name} 74 clip")
        put(t+8, "press key.attack 0")
        if name == 'roll':
            put(t+17, 'press key.slop_combat.roll 1')
        if name == 'slab':
            put(t+32, 'fill -2 -60 1 2 -60 1 stone_slab')
        for tap in taps:
            put(t+8+tap, "press key.attack 0")
        t += 76
    put(t, "tick rate 20")
    put(t+2, "kill @e[type=!player]")
    put(t+4, "pack sketch off")
    put(t+70, "time set 5000")
    print(";\n".join(f"{tick} {cmd}" for tick, cmd in sorted(commands, key=lambda c: c[0])))


def records(file):
    with file.open() as stream:
        for line in stream:
            yield json.loads(line)


def check(folder):
    expected = dict(reap=5.5, ground=14.5, air_a=23, air_b=27.5, butt=34.5,
                    plant=42.5, haul=47)
    offsets = dict(reap=0, wheel=16, plant=35.25)
    for name in TAKES:
        path = folder/name
        rows = list(records(path/'trace.jsonl'))
        assert sum(r.get('pictures', 0) for r in rows) == 222
        visits = list(dict.fromkeys(r['node'] for r in rows if 'node' in r))
        if name == 'mace':
            assert visits == ['main', 'main_slam'], visits
            assert len([r for r in rows if 'hurt' in r]) == 3
            continue
        positions = [r['at'] for r in rows if 'at' in r]
        if name == 'wall':
            # The crosshair is on solid stone. Vanilla owns the mining press.
            assert not visits and not any('hurt' in r for r in rows)
            assert all(z == 0 for x, y, z in positions)
            continue
        if name == 'slab':
            assert all(r['at'][1] == -59.5 for r in rows if 'at' in r and 40 <= r['t'] <= 43)
        if name == 'edge':
            assert min(y for x, y, z in positions) >= -60
            assert max(z for x, y, z in positions) < 1.31
        if name == 'roll':
            assert min(z for x, y, z in positions) < -1
            assert 'wheel' not in visits and 'plant' not in visits, visits
            assert max(r['clipTick'] for r in rows if 'clipTick' in r and r.get('node') == 'reap') < 16
            continue
        first = next(r for r in rows if r.get('targets'))
        assert isclose(first['targets'][0]['at'][2], TAKES[name][2], abs_tol=.001), name
        count = dict(one=1, late=1, two=2).get(name, 3)
        assert visits == list(offsets)[:count], (name, visits)
        ticks = [r for r in records(path/'ticks.jsonl') if r['side'] == 'server' and 'age' in r]
        origin = ticks[0]['tick']-ticks[0]['age']
        marks, windows = {}, {}
        for row in ticks:
            offset = row['tick']-row['age']-origin
            assert isclose(offset, offsets[row['node']], abs_tol=1e-6), (name, row)
            for blow in row['spans']:
                marks[blow['id']] = offset+blow['mark']
                windows[blow['id']] = (offset, blow['from'], blow['until'])
        assert marks == dict(list(expected.items())[:(2, 5, 7)[count-1]]), (name, marks)
        hits = defaultdict(dict)
        for row in records(path/'events.jsonl'):
            key = row['id']
            if key['kind'] != 'result' or row['sample']['view'] != 'server':
                continue
            assert row['detail']['healthAfter'] < row['detail']['healthBefore']
            victim = key['victim']['uuid']
            blow = key['blow']
            assert blow not in hits[victim], (name, victim, blow)
            offset, start, end = windows[blow]
            clip = row['sample']['clip']
            assert start <= clip <= end, (name, blow, clip)
            hits[victim][blow] = round(clip+offset, 3)
        assert sum(len(h) for h in hits.values()) == sum('hurt' in r for r in rows)
        # At a ledge the player cannot take the full closing step.
        misses = {'edge': {'air_b'}}
        contacts = [k for k in marks if k not in misses.get(name, ())]
        assert len(hits) == 1 and list(next(iter(hits.values()))) == contacts, (name, hits)
        if name == 'side':
            z = [r['targets'][0]['at'][2] for r in rows if r.get('targets')]
            assert .85 < max(z)-z[-1] < 1.15
        print(name, visits, list(hits.values()))


if __name__ == '__main__':
    if sys.argv[1:] == ['play']:
        print('1 packs file/sketch; 17 pack sketch on; 260 gamemode survival @a; '
              '270 item replace entity @a weapon.mainhand with '+ITEM+
              '; 271 give @a minecraft:mace; 72000 pack sketch off; 72060 time set day')
    elif len(sys.argv) == 1:
        script()
    else:
        check(Path(sys.argv[1]))
