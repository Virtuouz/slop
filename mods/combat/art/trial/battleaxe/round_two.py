"""Battle axe hall review. The enemy's swing can miss or be interrupted."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[5]/'testbed/film'))
from game_look import setup, shot

rows = setup('battle_axe')
taps = [(tick, 'key.attack') for tick in (6, 19, 30, 40, 49, 62)]
rows.append((24, 'attribute @p minecraft:generic.knockback_resistance base set 1'))
for start, name, length, presses in [(66, 'main', 89, taps[:3]), (205, 'group', 105, taps[:1])]:
    for t, cmd in shot(start, 'battle_axe/'+name, length, presses, cue='spar', fight=False):
        if cmd.startswith('summon'):
            cmd = cmd.replace('attributes:[', 'attributes:[{id:"minecraft:generic.attack_damage",base:12d},')
            if name == 'main':
                cmd = cmd.replace('base:12d', 'base:8d')
            if name == 'group':
                for offset, x, z, role in [(1, -1.65, 2.9, 'second'), (2, 1.65, 3.6, 'third')]:
                    other = cmd.replace('0 -60 2.22', f'{x} -60 {z}')
                    rows.append((t+offset, other.replace('"spar"', f'"spar","{role}"')))
        rows.append((t, cmd))
for t, cmd in shot(757, 'battle_axe/orbit', 96, taps, fight=False):
    rows.append((t, cmd.replace('summon zombie', 'summon slop_bosses:aveline')))
rows.append((854, 'attribute @p minecraft:generic.knockback_resistance base set 0'))
for i, cue in enumerate(('kneel','drive','reel','span')):
    rows += shot(357+i*100, 'body/'+cue, 56, cue=cue, distance=4 if cue=='reel' else 2.4)
for t, cmd in sorted(rows):
    print(f'{t} {cmd};')
