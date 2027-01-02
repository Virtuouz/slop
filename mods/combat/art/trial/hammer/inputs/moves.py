"""Build directional nodes from the two cached hammer-2 performances."""
from dataclasses import replace
import json
from pathlib import Path

from bake import write
from kit import Span
from kit.directions import choices
from kit.export import ID, HEAVY, fragments
from kit.hammer_exchange import timeline

HERE = Path(__file__).resolve().parent
MOVES = dict(forward=('ram', 'thrust'), back=('push', 'thrust'),
             left=('stake_left', 'fall_right'), right=('stake_right', 'fall_left'),
             crouch=('quake', 'down'), jump=('wheel_air', 'down'),
             sprint=('gate', 'rise_left'), sprintjump=('vault', 'down'))


# Short hops start from the floor. Vault and wheel inherit the actual player jump.
HOPS = {'stake_right': (4.5, 9.5), 'gate': (4, 12)}


def install(folder, graph, profile, tune, handles):
    data = json.loads((HERE/'balance.json').read_text())
    haft = json.loads((HERE.parent/'main/balance.json').read_text())['haft']
    branches = [(keys, MOVES[key][0]) for keys, key in choices('sprintjump')] + [([], 'main')]
    profile['openers'] = [dict(when=w, target=dict(graph=ID, node=n, entry='catch'))
                          for w, n in branches]
    for source, (name, swing) in MOVES.items():
        clip = json.loads((HERE/(source+'.gltf')).read_text())
        spec = clip['extras'].pop('events')
        art = clip['extras']['slop_support']
        end = art['root'][-1][0]
        leave = spec['yield']
        if name == 'vault':
            art['cosmetic']['big'] = 0
        art['strike']['haft'] = art['solid']['haft']
        art['cosmetic']['blend_end'] = spec['entries']['catch']+2
        write(folder/f'source/sketch/{name}.gltf', clip)
        move, motion, _ = timeline(spec, end, float)
        live = (Span(name, *spec['danger'], swing=swing),)
        if name == 'quake':
            live += (Span('ring', 11.5, 12, 11.75),)
        elif name == 'vault':
            landing = art['cosmetic']['landing']
            data['vault_ring'] = data['ring']
            live += (Span('vault_ring', landing, landing+.5, landing+.25),)
        part, policy = fragments(replace(move, live=live), art, motion)
        node = graph['nodes'][name] = part['nodes']['cut']
        if name in HOPS:
            start, land = HOPS[name]
            duration = land-start
            step = node['step']
            _, x, _, z = step[round(start*4)]
            _, u, _, v = step[round(land*4)]
            node['step'] = [[t, a, 0, b] for t, a, _, b in step if t <= start]
            node['ballistic'] = dict(launch=[start, (u-x)/duration, .04*duration, (v-z)/duration],
                                     apex=(start+land)/2, fall=land-1, landing=land)
        if name in ('vault', 'wheel_air'):
            node['step'] = []
            touch = 14.75 if name == 'wheel_air' else landing
            node['air_phase'] = dict(fall=touch-1, landing=touch)
        rule = profile['nodes'][name] = policy['rules']['nodes']['cut']
        node['clip'] = rule['motion']['support'] = 'sketch:'+name
        rule.update(buffer=0, momentum=dict(decay=0, curve=[[0, 0, 0], [end, end, end]]))
        tune(node, rule, data)
        for blow in node['blows']:
            config = data[blow['id']]
            if 'lift' in config:
                blow['impact_lift'] = config['lift']
            if 'radius' in config:
                blow['ring_radius'] = config['radius']
        handles(node, rule, haft)
        node['links'] = [dict(on='light', to=n) for _, n in branches]
        rule['exits'] = []
        for keys, dest in branches:
            at = leave
            rule['exits'].append(dict(on='light', open=0, yield_at=at, late=end-at,
                                      when=['press', *keys] if keys else [],
                                      target=dict(graph=ID, node=dest, entry='catch')))
        rule['exits'].append(dict(on='heavy', open=0, yield_at=leave, late=end-leave,
                                  target=dict(graph=HEAVY, node='special', entry='catch')))
    graph['ways'] = [dict(to=n) for n in graph['nodes']]
