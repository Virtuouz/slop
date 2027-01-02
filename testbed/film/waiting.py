"""Render planted feet and both waiting positions for the installed melee rows."""
from game_look import setup
from pathlib import Path
import json

root = Path(__file__).resolve().parents[2]/'mods'
names = set()
for mod, ns in [('combat','slop_combat'),('weapons','slop_weapons')]:
    for path in (root/mod/'src/main/resources/data'/ns/'slop_combat/weapon').glob('*.json'):
        item = json.loads(path.read_text()).get('items')
        if isinstance(item,str) and item.startswith('slop_weapons:'):
            names.add(item.split(':')[1])
rows = setup('sword')
rows.append((24,'follow 4 1.45 -1.4 0 .95 0'))
for i,name in enumerate(sorted(names)):
    t=54+i*49
    rows += [(t-19,'clear_reach_foes'),(t-17,'item replace entity @a weapon.mainhand with slop_weapons:'+name),
             (t,'film waiting/'+name+' 26 clip'),
             (t+5,'summon husk 0 -60 5 {NoAI:1b,Silent:1b,Tags:["reach_foe"]}')]
for tick,command in sorted(rows):
    print(f'{tick} {command};')
