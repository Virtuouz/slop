"""Write a fixed-camera input reel for the installed package."""
from pathlib import Path
import subprocess
import sys
kind = sys.argv[1]
out = Path(sys.argv[2])
out.mkdir(parents=True, exist_ok=True)
rev = subprocess.check_output(['git','rev-parse','HEAD'],text=True).strip()
rows = []
def send(t, command):
    rows.append((t,command))
for t,line in enumerate([f'revision {rev}','gamerule sendCommandFeedback false',
        'gamerule doMobLoot false','gamerule doDaylightCycle false','gamerule doMobSpawning false',
        'gamerule doWeatherCycle false','time set 5000','weather clear','gamerule keepInventory true',
        'config slop_mob_affixes {"enabled":false}','setworldspawn 0 -60 0','steady',
        'gamemode survival @a','spawnpoint @a 0 -60 0','tp @a 0 -60 0 0 0',
        'fill -16 -61 -12 16 -61 32 polished_andesite','effect give @a resistance infinite 9 true',
        f'item replace entity @a weapon.mainhand with slop_weapons:{kind}',
        'hud off','gui 1 1152 648','tick rate 5']):
    send(t,line)
t = 45
for name,reach,duration in [('main',2.22,90),('left',1.55,44),('right',1.55,44),
        ('back',1.15,44),('crouch',2.3,46),('jump',2.36,50),('sprint',3.6,52),
        ('special',4.2,94),('wounds',2.22,88),('own',2.22,90),('boss',2.15,90)]:
    if sys.argv[3:] and name not in sys.argv[3:]:
        continue
    send(t-10,'hud on' if name=='own' else 'hud off')
    send(t-9,'clear_reach_foes')
    send(t-8,'tp @a 0 -60 0 0 0')
    send(t-7,'view own' if name=='own' else 'view 6.1 -58.1 1.9 0 -58.7 1.9')
    entity = 'slop_bosses:aveline' if name=='boss' else 'zombie'
    send(t-6,f'summon {entity} 0 -60 {reach} '+ '{NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:1000f,attributes:[{id:"minecraft:generic.max_health",base:1000d},{id:"minecraft:generic.knockback_resistance",base:1d}],Tags:["reach_foe"],Rotation:[180f,0f],ArmorItems:[{},{},{},{id:"minecraft:stone_button",count:1}]}')
    if name == 'boss':
        # Leave the boss's invulnerable arrival before the first swing.
        t += 75
    send(t, f'film {kind}/{name} {duration} clip')
    if name in ('left','right','back','crouch'):
        send(t+5,'press key.'+('sneak' if name=='crouch' else name)+' 3')
    if name=='jump': send(t+3,'press key.jump 1')
    if name=='sprint':
        send(t+1,'press key.forward 9')
        send(t+1,'press key.sprint 9')
    if name=='special': send(t+5,'press key.attack 32')
    else:
        for delta in ([6,19,30,40,49,62] if name == 'main' else [6,19,30,40,49] if name in ('boss','own') else [6]):
            send(t+delta,'press key.attack 0')
    if kind == 'battle_axe' and name in ('wounds', 'own'):
        send(t+23,'effect clear @a minecraft:resistance')
        send(t+25,'damage @p 8 minecraft:mob_attack by @e[tag=reach_foe,limit=1]')
        send(t+duration+1,'effect give @a resistance infinite 9 true')
        send(t+duration+2,'effect give @a instant_health 1 3 true')
    t += duration+18
send(t,'let go')
send(t+2,'tick rate 20')
send(t+5,'time set day')
(out/'inputs.shots').write_text(';\n'.join(f'{a} {b}' for a,b in rows)+'\n')
