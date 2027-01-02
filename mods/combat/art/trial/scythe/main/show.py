"""Continuous real-key takes. Three pictures per game tick, played at 60 fps."""
from joint import setup, steps, put, zombie

setup()
put(11, 'steady')
put(258, 'effect give @a resistance infinite 9 true')
put(264, 'hud off')
put(269, 'press key.hotbar.2 0')
put(270, 'gui 1 1152 648')
put(274, 'shoulder 3.45 2.35 -3.05 0 1.18 1.15')
put(280, 'tick rate 5')


def foe(t, x, gap, still=False):
    mob = zombie('~'+str(x), '~'+str(gap))
    if still:
        mob = mob.replace('Silent:', 'NoAI:1b,Silent:')
    put(t, 'execute at @p run '+mob)


def clear(t):
    put(t, 'tp @e[tag=reach_foe] 0 -60 -45')
    put(t+1, 'kill @e[tag=reach_foe]')


def skill(t, slot):
    put(t, f'press key.slop_combat.ability.{slot} 0')


def giant(t, gap):
    put(t, 'execute at @p run summon ravager ~ ~ ~'+str(gap)+' {Rotation:[180f,0f],NoAI:1b,Silent:1b,Tags:["reach_foe"]}')


put(290, 'film scythe/abilities 224 clip')
foe(292, 0, 2.75, True)
skill(300, 2)
clear(346)
giant(352, 4.65)
skill(360, 3)
clear(423)
skill(425, 1)
giant(457, 3.1)
skill(465, 2)
clear(516)
skill(519, 1)
put(530, 'film scythe/sequence 520 clip')
put(531, 'press key.forward 18')
for at, key, gap in [(31,'main',3), (110,'forward',3.6), (154,'back',2.3),
                     (197,'left',2.65), (246,'right',2.65), (295,'sneak',3),
                     (344,'jump',2.8), (395,'sprint',5.4), (450,'vault',6)]:
    t = 530+at
    clear(t-14)
    foe(t-9, 0, gap)
    if key in ('sprint','vault'):
        put(t-7, 'press key.forward 11')
        put(t-7, 'press key.sprint 11')
    if key in ('jump','vault'):
        put(t-3, 'press key.jump 1')
    elif key in ('forward','left','right','back','sneak'):
        put(t-1, f'press key.{key} 3')
    put(t, 'press key.attack 0')
    if key == 'main':
        for extra in (3,19):
            put(t+extra, 'press key.attack 0')
clear(1052)
put(1060, 'film scythe/group 91 clip')
for x in (-1.2,0,1.2):
    foe(1062,x,2.9)
for t in (1072,1075,1091):
    put(t,'press key.attack 0')
clear(1153)
put(1160, 'film scythe/special 93 clip')
foe(1161,0,3.5)
put(1170, 'press key.attack 10')
clear(1255)
put(1260, 'film scythe/stance-key 125 clip')
foe(1261,0,2.7)
put(1269,'press key.attack 0')
skill(1296,1)
put(1304,'press key.attack 0')
skill(1354,1)
clear(1387)
skill(1390,1)
put(1400,'film scythe/wide-group 190 clip')
for x,z in ((-2,1.2),(-1.1,2.2),(0,2.65),(1,2.25),(2,1.15)):
    foe(1402,x,z)
put(1411,'press key.left 3')
put(1412,'press key.attack 0')
put(1477,'press key.attack 10')
put(1594,'tick rate 20')
clear(1596)
put(1600,'config slop_combat_client {}')
put(1602,'pack sketch off')
put(1682,'time set day')
print(';\n'.join(f'{t} {cmd}' for t, cmd in sorted(steps, key=lambda row: row[0])))
