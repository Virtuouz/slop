"""BossShots, continuous combat from actual key bindings. No reset of the fighter."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/'scythe/main'))
from joint import setup, steps, put, zombie

setup()
put(11, 'steady')
put(258, 'effect give @a resistance infinite 9 true')
put(264, 'hud off')
put(270, 'gui 1 1152 648')
put(274, 'shoulder 3.45 2.35 -3.05 0 1.18 1.15')
put(280, 'tick rate 5')
put(290, 'film wide/sequence 596 clip')
put(291, 'press key.forward 19')


def foe(t, x, gap):
    put(t, 'execute at @p run '+zombie('~'+str(x), '~'+str(gap)))


def clear(t):
    put(t, 'tp @e[type=zombie] 0 -60 -45')
    put(t+1, 'kill @e[type=zombie]')


for at, key, gap in [(30,'main',3), (94,'dash',3.1), (159,'forward',3.2),
                     (195,'left',3.1), (232,'right',3.1), (270,'back',2.5),
                     (303,'sneak',2.8), (340,'jump',1.85), (380,'gate',6.2),
                     (420,'vault',7), (478,'special',5.8)]:
    t = 290+at
    clear(t-14)
    foe(t-(4 if key == 'jump' else 10), 0, gap)
    if key in ('gate','vault'):
        put(t-7, 'press key.forward 11')
        put(t-7, 'press key.sprint 11')
    if key in ('jump','vault'):
        put(t-3, 'press key.jump 1')
    elif key in ('forward','left','right','back','sneak'):
        put(t-1, f'press key.{key} 3')
    put(t, 'press key.attack '+('10' if key == 'special' else '0'))
    if key in ('main','dash'):
        put(t+5, 'press key.attack 0')
    if key == 'dash':
        put(t+2, 'press key.forward 36')
clear(890)
put(900, 'film wide/group 122 clip')
for x in (0,-.78,.78):
    foe(901, x, 6.8)
put(910, 'press key.attack 10')
put(1026, 'tick rate 20')
clear(1028)
put(1031, 'press key.hotbar.2 0')
put(1048, 'film wide/scythe 85 clip trace-only')
foe(1050, 0, 3.25)
for t in (1058, 1061, 1077):
    put(t, 'press key.attack 0')
put(1140, 'config slop_combat_client {}')
put(1142, 'pack sketch off')
put(1222, 'time set day')
print(';\n'.join(f'{t} {cmd}' for t, cmd in sorted(steps, key=lambda row: row[0])))
