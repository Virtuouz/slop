"""Generate the owner's open-ended session or the joint client regression reel."""
from collections import Counter
from itertools import groupby
import json
from math import dist
from pathlib import Path
import subprocess
import sys
from rehearse import ITEM

steps = []


def put(t, command):
    steps.append((t, command))


def zombie(x, z, trial=True):
    attrs = ('Health:1000f,attributes:[{id:"minecraft:generic.max_health",base:1000d},'
             '{id:"minecraft:generic.attack_damage",base:0d}],Tags:["reach_foe"],') if trial else ''
    return (f'summon zombie {x} -60 {z} {{'+attrs+'Silent:1b,PersistenceRequired:1b,'
            'Rotation:[180f,0f],ArmorItems:[{},{},{},{id:"minecraft:stone_button",count:1}]}')


def setup():
    put(0, 'revision '+subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip())
    for tick, cmd in enumerate([
            'packs file/sketch', 'gamerule sendCommandFeedback false', 'gamerule doMobLoot false',
            'gamerule doDaylightCycle false', 'gamerule doMobSpawning false',
            'gamerule doWeatherCycle false', 'time set 5000', 'weather clear',
            'gamerule keepInventory true', 'config slop_mob_affixes {"enabled":false}',
            'setworldspawn 0 -60 0', 'gamemode survival @a', 'spawnpoint @a 0 -60 0',
            'tp @a 0.0 -60 0.0 0 0', 'fill -16 -61 -12 16 -61 32 polished_andesite',
            'pack sketch on'], 1):
        put(tick, cmd)
    put(260, 'item replace entity @a hotbar.0 with minecraft:mace')
    put(261, 'item replace entity @a hotbar.1 with '+ITEM)
    put(263, 'config slop_combat_client {"combat_camera":true,"camera_back":4.5}')
    put(265, 'view own')
    put(267, 'press key.togglePerspective 0')


GRADES = ('common', 'uncommon', 'rare', 'epic', 'legendary')


def rolled(weapon, grade):
    item = ITEM if weapon == 'scythe' else 'minecraft:mace'
    prefix = item[:-1]+',' if item.endswith(']') else item+'['
    return prefix+'custom_data={"slop_weapons:roll":{rarity:"slop_weapons:'+grade+'"}}]'


def comparison():
    for i, grade in enumerate(GRADES):
        for weapon, slot in [('scythe', 'hotbar.'+str(i)), ('hammer', 'inventory.'+str(i))]:
            put(268, 'item replace entity @a '+slot+' with '+rolled(weapon, grade))


def reset(t):
    put(t+1, 'tp @e[type=zombie] 0 -60 -45')
    put(t+2, 'kill @e[type=zombie]')
    put(t+3, 'tp @a 0.0 -60 0.0 0 0')


def review(full):
    put(11, 'steady')
    put(258, 'effect give @a resistance infinite 9 true')
    put(264, 'hud off')
    put(270, 'gui 1 854 480')
    t = 285
    put(t-5, 'tick rate 6')
    for run in range(5 if full else 1):
        if run == 1:
            put(t-7, 'gui 1 320 180')
            put(t-6, 'tick rate 20')
        put(t, f'film joint/slam{run} 480 clip')
        for gap in (2, 2.5, 3, 3.5, 4):
            reset(t)
            put(t+7, zombie(0.0, 7.0))
            put(t+31, f'tp @e[type=zombie,sort=nearest,limit=1] 0.0 -60 {gap:.1f} 180 0')
            put(t+33, 'press key.forward 35')
            put(t+31, 'press key.attack 0')
            put(t+35, 'press key.attack 0')
            t += 96
        t += 12
    reset(t)
    put(t+10, 'press key.hotbar.2 0')
    if full:
        put(t+23, 'tag @a add reach_study')
        put(t+46, 'fill -5 -60 -2 5 -55 4 air')
    t += 60
    put(t, 'gui 1 854 480')
    put(t+1, 'tick rate 6')
    for own in (False, True):
        reset(t)
        put(t+6, 'press key.hotbar.2 0')
        if own:
            put(t+9, 'hud on')
            put(t+10, 'view own')
        for x, z in ([(0.0, 5.0)] if own else [(0.0, 5.0), (-2.0, 12.5), (3.0, 16.0)]):
            put(t+14, zombie(x, z))
        put(t+19, 'look reach_foe 1.62 close')
        t += 30
        put(t, 'film joint/'+('own 220' if own else 'both 400')+' clip')
        taps = [(6,''),(9,''),(30,'')] if own else [
            (6,''),(9,'left'),(22,'back'),(39,'right'),(62,'sneak'),
            (87,'forward'),(113,''),(121,''),(139,''),(165,'left'),(185,'back')]
        for tick, key in taps:
            if key:
                put(t+tick-1, 'press key.'+key+' 3')
            put(t+tick, 'press key.attack 0')
        switch = 84 if own else 215
        put(t+switch, 'press key.hotbar.1 0')
        for start in range(switch+12, 200 if own else 390, 61):
            put(t+start+2, 'press key.forward 34')
            put(t+start, 'press key.attack 0')
            put(t+start+5, 'press key.attack 0')
        t += 235 if own else 415
    put(t-1, 'tick rate 20')
    put(t, 'config slop_combat_client {}')
    put(t+3, 'pack sketch off')
    put(t+80, 'time set day')


def taps():
    put(11, 'steady')
    put(269, 'press key.hotbar.2 0')
    put(280, 'tag @a add reach_study')
    put(300, 'fill -5 -60 -2 5 -55 4 air')
    put(304, 'tick rate 7')
    put(305, 'gui 1 384 216')
    put(309, 'hud off')
    put(310, 'view -6.2 -58.0 1.65 0 -58.55 1.65')
    put(315, zombie(0.0, 3.25).replace('Silent:1b', 'NoAI:1b'))
    put(330, 'film check/side 75 clip')
    for n in (6, 9, 25):
        put(330+n, 'press key.attack 0')
    put(408, 'kill @e[type=zombie]')
    put(410, 'tick rate 20')
    put(412, 'gui 1 240 135')
    put(420, 'view own')
    put(422, 'press key.togglePerspective 0')
    for i in range(30):
        t = 430+i*78
        put(t-4, 'tp @a 0.0 -60 0.0 0 0')
        put(t, f'film check/tap{i} 74 clip')
        for n in (6, 9, 22+i):
            put(t+n, 'press key.attack 0')
    put(t+78, 'config slop_combat_client {}')
    put(t+80, 'pack sketch off')
    put(t+160, 'time set day')


def planted(path):
    # Flat arena, default right-handed player. A held input can select a
    # different dash pose at each blow. Read the actual loaded toe or heel.
    with (path/'trace.jsonl').open() as stream:
        frames = [r for r in map(json.loads, stream) if 'body' in r]
    drift = []
    for side, field in [('right', 'mainEdge'), ('left', 'otherEdge')]:
        def support(row):
            return row.get('pictureNode'), row.get(field, 0)
        for (_, edge), interval in groupby(frames, support):
            if not edge:
                continue
            k = 0 if edge < 0 else 2
            track = []
            for frame in interval:
                body = frame['body']
                a = body[f'{side}_sole{k}']
                b = body[f'{side}_sole{k+1}']
                x, y, z = [(u+v)/2 for u, v in zip(a, b)]
                if abs(y+60) < .02:
                    track.append((x, z))
            if len(track) > 1:
                drift.append(max(dist(a, b) for a in track for b in track))
    print(path.name, len(drift), 'plants, max slide', round(max(drift), 5))


def check_taps(folder):
    for i in range(30):
        with (folder/f'tap{i}'/'ticks.jsonl').open() as ticks:
            nodes = [r['node'] for r in map(json.loads, ticks)
                     if r['side'] == 'server' and 'node' in r]
        assert list(dict.fromkeys(nodes)) == ['reap', 'wheel', 'plant'], (i, nodes)
    print('All 30 wheel taps reached the plant')
    planted(folder/'side')


def check(folder):
    # Count actual health losses on the server, including the shaft as a
    # distinct outcome. Each group of five has just one living target at a time.
    hits = Counter()
    for run in range(5):
        path = folder/f'slam{run}'
        with (path/'events.jsonl').open() as events:
            for line in events:
                row = json.loads(line)
                if row['sample']['view'] != 'server' or row['id']['kind'] != 'result':
                    continue
                if row['detail']['healthAfter'] < row['detail']['healthBefore']:
                    hits[row['id']['blow']] += 1
    heads = sum(hits[b] for b in ('sweep', 'cross', 'slam'))
    print(f'{heads}/75 head hits', dict(hits))
    planted(folder/'slam0')
    assert heads >= .95*75 and sum(hits.values()) <= 75


if __name__ == '__main__':
    if sys.argv[1] == 'check-taps':
        check_taps(Path(sys.argv[2]))
        sys.exit()
    if sys.argv[1] == 'check':
        check(Path(sys.argv[2]))
        sys.exit()
    setup()
    if sys.argv[1] in ('play', 'rarity'):
        if sys.argv[1] == 'rarity':
            comparison()
        for i in range(3):
            put(270+i, zombie(i*3-3, 12+i, False))
        put(275, 'freeplay')
    elif sys.argv[1] == 'taps':
        taps()
    elif sys.argv[1] in ('review', 'reel'):
        review(sys.argv[1] == 'review')
    else:
        raise SystemExit('Expected play, rarity, review, reel, taps, check or check-taps')
    print(';\n'.join(f'{t} {cmd}' for t, cmd in sorted(steps, key=lambda row: row[0])))
