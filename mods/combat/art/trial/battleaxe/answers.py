from pathlib import Path
import sys
sys.path.insert(0,str(Path(__file__).resolve().parents[5]/'testbed/film'))
from game_look import setup,shot

rows=[(t, 'tick rate 4' if cmd.startswith('tick rate ') else cmd) for t,cmd in setup('battle_axe')]
rows.append((24,'attribute @p minecraft:generic.knockback_resistance base set 1'))
taps=[(n,'key.attack') for n in (6,19,30,40,49,62)]
for start,name,length in [(62,'main',66),(180,'group',105),(350,'boss',97)]:
    for t,cmd in shot(start,'battle_axe/'+name,length,taps if name=='boss' else taps[:3],cue='spar',fight=False):
        if cmd.startswith('follow '):
            cmd='follow 3.38 1.42 0.74 0 1.03 1.1' if name!='boss' else 'follow 3.53 1.73 0.22 0 1.55 1.1'
        if cmd.startswith('summon'):
            if name=='boss':
                rows.append((t,'boss_trial cue orbit'))
                continue
            cmd=cmd.replace('attributes:[','attributes:[{id:"minecraft:generic.attack_damage",base:8d},')
            if name=='group':
                for delta,x,z,tag in [(1,-1.3,2.9,'second'),(2,1.25,3.2,'third')]:
                    extra=cmd.replace('0 -60 2.22',f'{x} -60 {z}').replace('"spar"',f'"spar","{tag}"')
                    rows.append((t+delta,extra))
            cmd=cmd.replace('Health:200f','Health:8f')
        rows.append((t,cmd))
rows += [(234,'press key.left 4'),(241,'press key.back 3'),(405,'boss_trial strike shaft'),(449,'boss_trial cue clear'),(450,'attribute @p minecraft:generic.knockback_resistance base set 0')]
for tick,cmd in sorted(rows):
    print(f'{tick} {cmd};')
