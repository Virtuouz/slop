#!/usr/bin/env python3
"""A kind's swings against its moves, from the files: time, damage, stagger and how far the blade gets.

    python3 docs/combat-moves/balance.py sword

The swings are the moveset's `light` and `heavy`, the moves its `moves`. Weapons are the vanilla
swords' attack damage at the kind's own speed; nothing else is counted in.
"""
import json, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]
D = ROOT/'mods/combat/src/main/resources/data/slop_combat/slop_combat'
KIND = sys.argv[1] if len(sys.argv) > 1 else 'sword'
SPEED = float(sys.argv[2]) if len(sys.argv) > 2 else 1.6
old = json.loads((D/f'moveset/{KIND}.json').read_text())
graph = lambda name: json.loads((D/f"graph/{name.split(':')[1]}.json").read_text())
light = graph(old['moves']['light'])
heavy = graph(old['moves']['heavy'])
SWING = 20/SPEED


def track(g, node, blow):
    return json.loads((D/f"path/{node['clip'].split(':')[1]}.json").read_text())['tracks'][blow['track']]


def rot(q, v):
    x, y, z, w = q
    vx, vy, vz = v
    # v' = q v q*
    tx, ty, tz = 2*(y*vz - z*vy), 2*(z*vx - x*vz), 2*(x*vy - y*vx)
    return (vx + w*tx + y*tz - z*ty, vy + w*ty + z*tx - x*tz, vz + w*tz + x*ty - y*tx)

def at(path, t):
    a = max((k for k in path if k[0] <= t + 1e-9), key=lambda k: k[0])
    later = [k for k in path if k[0] > a[0]]
    if not later:
        return a[1:4], a[4:8]
    b = later[0]
    u = (t - a[0])/(b[0] - a[0])
    p = [a[i] + (b[i] - a[i])*u for i in range(1, 4)]
    q = [a[i] + (b[i] - a[i])*u for i in range(4, 8)]
    n = sum(c*c for c in q)**.5
    return p, [c/n for c in q]

def step(node, t):
    keys = node.get('step', [[0, 0, 0, 0]])
    a = max((k for k in keys if k[0] <= t + 1e-9), key=lambda k: k[0])
    later = [k for k in keys if k[0] > a[0]]
    if not later:
        return a[3]
    b = later[0]
    return a[3] + (b[3] - a[3])*(t - a[0])/(b[0] - a[0])

def reach(graph, node, blow):
    """How far ahead of the feet's start the tip gets while the blow counts: without and with the step."""
    tip = graph['edges'][blow['edge']][-1]
    best = (0, 0, 0)
    t = blow['at'][0]
    while t <= blow['at'][1] + 1e-9:
        p, q = at(track(graph, node, blow), node.get('from', 0) + t)
        v = rot(q, tip)
        z = p[2] + v[2]
        if z > best[0]:
            best = (z, z + step(node, t), t)
        t += .05
    return best

print(f'Swings, at {SPEED} a second')
t = 0
for i, a in enumerate(old['light']):
    length = a['duration']*SWING
    hit = min(a.get('hit_ticks', 999), round(a['hit_at']*length))
    print(f"  light {i+1}: {length:5.2f} ticks, hit at {hit}, damage x{a['damage']}, reach {a['shape']['reach']} from the eyes, {a['shape']['angle']} deg, stagger {a.get('stagger', 0)}")
    t += length
print(f"  phrase: {t} ticks, damage x{sum(a['damage'] for a in old['light']):.2f}, {sum(a['damage'] for a in old['light'])/t*SWING:.4f} of a swing's damage a swing")
h = old['heavy']
print(f"  heavy: {h['duration']*SWING} ticks, hit at {min(h['hit_ticks'], round(h['hit_at']*h['duration']*SWING))}, x{h['damage']}, stagger {h['stagger']}, reach {h['shape']['reach']}, {h['shape']['angle']} deg")
print('Moves')
t = 0; total = 0
for name, node in light['nodes'].items():
    for blow in node['blows']:
        z, zs, when = reach(light, node, blow)
        print(f"  {name}: {node['ticks']} ticks, blow {blow['at']}, damage x{blow['damage']}, stagger {blow.get('stagger', 0)}, tip ahead {z:.2f} at {when:.2f}, with its step {zs:.2f} (step {node['step'][-1][3]})")
        total += blow['damage']
    t += node['ticks']
print(f"  phrase: {t} ticks, damage x{total:.2f}, {total/t*light['clock']['swing']:.4f} of a swing's damage a swing")
for name, node in heavy['nodes'].items():
    for blow in node['blows']:
        z, zs, when = reach(heavy, node, blow)
        print(f"  heavy {name}: {node['ticks']} ticks, blow {blow['at']}, x{blow['damage']}, stagger {blow.get('stagger', 0)}, tip ahead {z:.2f} at {when:.2f}, with its step {zs:.2f}")
print('Damage a second, by attack damage:')
for name, dmg in (('wooden', 4), ('stone', 5), ('iron', 6), ('diamond', 7), ('netherite', 8)):
    o = sum(a['damage'] for a in old['light'])*dmg/(sum(a['duration'] for a in old['light'])*SWING)*20
    n = total*dmg/t*20
    print(f"  {name}: swings {o:.3f}, moves {n:.3f}; hits swings {[round(a['damage']*dmg, 2) for a in old['light']]}, moves {[round(b['damage']*dmg, 2) for nd in light['nodes'].values() for b in nd['blows']]}; heavy swings {h['damage']*dmg:.2f} moves {next(iter(heavy['nodes'].values()))['blows'][0]['damage']*dmg:.2f}")


def sustained(hits, ability=None):
    """Repeat until the next light and cooldown match an earlier boundary."""
    name = light['ways'][0]['to']
    ready = ticks = uses = 0
    damage = 0
    seen = {}
    if ability:
        assert ability['sort'] == 'woven' and not ability.get('does')
        move = graph(ability['move'])
        cut, = move['nodes'].values()
        cooldown = round(20 * ability['cooldown'])
    while True:
        state = name, max(0, ready - ticks)
        if state in seen:
            start, before, count = seen[state]
            return (damage - before) * 20 / (ticks - start), ticks - start, uses - count
        seen[state] = ticks, damage, uses
        if ability and ticks >= ready:
            node = cut
            ready = ticks + cooldown
            uses += 1
        else:
            node = light['nodes'][name]
            name, = (link['to'] for link in node['links'] if link['on'] == 'light')
        damage += sum(b['damage'] * hits.get(b['id'], 0) for b in node['blows'])
        ticks += node['ticks']


# AbilityBalanceTest checks the hit counts at the drawn speed.
scenes = ROOT/f'mods/combat/src/test/resources/{KIND}-balance.json'
if scenes.exists() and SWING == light['clock']['swing']:
    ability = json.loads((D/f"ability/{old['ability'].split(':')[1]}.json").read_text())
    print(f"{old['ability']} in swings of damage per second, fixed feet")
    for scene in json.loads(scenes.read_text()):
        plain, _, _ = sustained(scene['hits'])
        woven, ticks, uses = sustained(scene['hits'], ability)
        print(f"  {scene['name']}: {plain:.3f} -> {woven:.3f} ({woven/plain-1:+.2%}), {uses} uses in {ticks} ticks")
