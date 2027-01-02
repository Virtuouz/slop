"""Shared hall setup. Ticks in presses are relative to the first recorded frame."""
import argparse


def setup(weapon):
    commands = [
        'gamerule sendCommandFeedback false', 'gamerule doMobLoot false',
        'gamerule doMobSpawning false', 'gamerule doDaylightCycle false',
        'time set 6000', 'weather clear', 'config slop_mob_affixes {"enabled":false}',
        'steady daylight', 'gamemode survival @a', 'tp @a 0 -60 0 0 0',
        'fill -32 -61 -32 32 -61 40 smooth_stone',
        'fill -6 -47 -6 6 -47 9 air',
        'attribute @p minecraft:generic.max_health base set 200',
        'effect give @a instant_health 1 8 true',
        *['item replace entity @a armor.' + slot + ' with air' for slot in ('feet','legs','chest','head')],
        'item replace entity @a weapon.mainhand with slop_weapons:' + weapon,
        'hud off', 'gui 1 1152 648', 'tick rate 6']
    return list(enumerate(commands))


def shot(t, name, frames, presses=(), camera='side', cue='main', distance=2.22, fight=True):
    view = {'side':'follow 5.0 1.55 0.55 0 1.0 1.1',
            'shoulder':'shoulder 1.35 2.15 -3.25 0 1.24 1.2'}[camera]
    zombie = ('summon zombie 0 -60 ' + str(distance) +
              ' {NoAI:1b,Silent:1b,PersistenceRequired:1b,Health:200f,'
              'attributes:[{id:"minecraft:generic.max_health",base:200d},'
              '{id:"minecraft:generic.armor",base:15d},'
              '{id:"minecraft:generic.knockback_resistance",base:1d}],'
              'Tags:["reach_foe","daylight_actor","' + cue + '"],Rotation:[180f,0f],ArmorItems:[{},{},{},{}]}')
    rows = [(t-35,'clear_reach_foes'), (t-34,'tp @a 0 -60 0 0 0'), (t-33,view),
            (t-32,zombie), (t,'film %s %d clip' % (name, frames))]
    rows.extend((t + tick, 'press ' + key + ' 0') for tick,key in presses)
    if cue == 'main' and fight:
        rows.append((t+3, 'execute as @e[type=zombie,tag=daylight_actor] run data merge entity @s {NoAI:0b}'))
    if cue != 'main':
        rows.extend([(t+6,'tag @a add body_demo'), (t+frames+1,'tag @a remove body_demo')])
    return rows


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('--weapon', default='battle_axe')
    parser.add_argument('--camera', default='side')
    parser.add_argument('--proof', action='store_true')
    args = parser.parse_args()
    rows = setup(args.weapon)
    rows += shot(66, args.weapon+'/main', 90,
                 [(i,'key.attack') for i in (6,19,30,40,49,62)], args.camera)
    if args.proof:
        for i, cue in enumerate(('kneel','drive','reel','span')):
            rows += shot(200+i*100, 'body/'+cue, 56, cue=cue, distance=4 if cue=='reel' else 2.4)
    for tick, command in sorted(rows):
        print(f'{tick} {command};')
