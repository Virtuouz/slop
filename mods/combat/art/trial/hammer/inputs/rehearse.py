"""Print a BossShots script for the directional review."""
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]/'scythe/main'))
from joint import put, reset, setup, steps, zombie


def press(t, key):
    if key in ('gate', 'vault'):
        put(t-7, 'press key.forward 11')
        put(t-7, 'press key.sprint 11')
    if key in ('jump', 'vault'):
        put(t-3, 'press key.jump 1')
    elif key not in ('gate', 'main'):
        put(t-1, f'press key.{key} 3')
    put(t, 'press key.attack 0')


setup()
put(11, 'steady')
put(258, 'effect give @a resistance infinite 9 true')
put(264, 'hud off')
put(270, 'gui 1 854 480')
put(282, 'tick rate 6')
t = 300
for name in ('all', 'fight', 'own'):
    if name == 'own':
        put(t-10, 'view own')
        put(t-9, 'hud on')
    if name == 'fight':
        reset(t-15)
        for x, z in [(0., 3.6), (-1.6, 5.), (2., 6.)]:
            put(t-5, zombie(x, z))
        put(t-1, 'look reach_foe 1.62 close')
        put(t, 'film inputs/fight 400 clip')
        for tick, key in [(4,'forward'), (20,'left'), (43,'back'), (66,'main'), (76,'main'),
                          (145,'right'), (163,'sneak'), (185,'forward'), (211,'back'),
                          (254,'gate'), (280,'left'), (308,'main'), (318,'main'), (378,'jump')]:
            press(t+tick, key)
        t += 400
    else:
        put(t, f'film inputs/{name} 466 clip')
        for key in ('forward','back','left','right','sneak','jump','gate','vault'):
            reset(t)
            gap = dict(gate=6.3, vault=7.6, jump=3.8, left=3.6, right=3.6).get(key,3.1)
            put(t+5, zombie(0., gap))
            if key == 'sneak':
                put(t+5, zombie(2.1, gap+.35))
            put(t+7, 'look reach_foe 1.62 close')
            press(t+16, key)
            t += 56 if key != 'vault' else 74
    t += 20
put(t,'tick rate 20')
put(t+2,'config slop_combat_client {}')
put(t+4,'pack sketch off')
put(t+80,'time set day')
print(';\n'.join(f'{t} {cmd}' for t,cmd in sorted(steps,key=lambda x:x[0])))
