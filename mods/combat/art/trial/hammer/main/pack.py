"""Stage the main attack, special attack and five-block vault."""
import argparse
from dataclasses import replace
import json
import os
from pathlib import Path
import runpy
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
os.environ.update(SLOP_HAMMER_CARRY="A", SLOP_HAMMER_GRIP="0")
from kit import ROOT, Span, RES
from kit.export import fragments, ID, HEAVY
from kit.hammer import HAMMER
from kit.hammer_exchange import timeline
from kit.table import table, compile_table
from trial.hammer.special import take
from trial.hammer.main.samples import attach
from bake import write


def drawing(name, supports=()):
    first = name == 'main'
    end = 62 if first else 41
    leave = 43 if first else 40
    spec = dict(entries=dict(catch=0), markers=dict(main_half_turn=0), patches={},
                supports=supports, danger=[11, 14, 12] if first else [18, 21, 19])
    spec['yield'] = leave
    move, motion, marks = timeline(spec, end, float)
    live = (Span('sweep', 11, 14, 12, 1, swing='right'),
            Span('cross', 31, 33.5, 32, 2, swing='fall_left')) if first else (
        Span('slam', 18, 21, 19, swing='fall_right'),)
    return replace(move, live=live), motion, marks


def install(folder, graph, profile, strong, rules):
    graph['nodes'].clear()
    profile['nodes'].clear()
    add_main(folder, graph, profile)
    add_special(folder, profile, strong, rules)
    from trial.hammer.inputs.moves import install as directions
    directions(folder, graph, profile, tune, handles)


def add_main(folder, graph, profile):
    data = json.loads((HERE/'balance.json').read_text())
    poses = json.loads((HERE/"poses.json").read_text())
    graph.setdefault('edges', {})['haft'] = HAMMER.calibration['sections']['haft']
    for name in ('main', 'main_slam'):
        path = HERE/(name+'.gltf')
        art = json.loads(path.read_text())['extras']['slop_support']
        source = json.loads(path.read_text())
        support = source['extras']['slop_support']
        support['strike']['haft'] = support['solid']['haft']
        support['cosmetic']['blend_end'] = 1.5
        out = folder/'source/sketch'
        write(out/path.name, attach(source, name, poses))
        for way in ('forward', 'back', 'left', 'right'):
            write(out/(name+'_'+way+'.gltf'), attach(source, name, poses, way))
        plants = [(s['point'], s['from'], s['to'], s['mode'])
                  for s in art['spans'] if s['mode'] != 'release']
        move, motion, marks = drawing(name, plants)
        if art['root'][-1][0] != move.keys[-1].tick or any(
                art[k] != v for k, v in marks.items()):
            raise ValueError('Re-export '+name)
        part, policy = fragments(move, art, motion)
        node = graph['nodes'][name] = part['nodes']['cut']
        rule = profile['nodes'][name] = policy['rules']['nodes']['cut']
        node['clip'] = rule['motion']['support'] = 'sketch:'+name
        first = name == 'main'
        dest = 'main_slam' if first else 'main'
        link, = rule['exits']
        link.update(open=0 if first else 38, late=0, target=dict(graph=ID, node=dest, entry='catch'))
        # Remember the second tap from the opening step.
        rule['buffer'] = 0
        duration = node['ticks']/1.5
        rule['momentum'] = dict(decay=0, curve=[[0, 0, 0], [node['ticks'], duration, duration]])
        node['links'] = [dict(on=link['on'], to=dest)]
        tune(node, rule, data)
        handles(node, rule, data['haft'], True)


def handles(node, rule, weak, drawn=False):
    for blow in list(node['blows']):
        if 'ring_radius' in blow:
            continue
        if drawn:
            blow.pop('swing', None)
        key = blow['id']

        stroke = rule['blows'][key]
        stroke['group'] = key
        share = stroke['share'].copy()
        for channel in ('damage', 'push'):
            share[channel] *= weak[channel]
        share['stagger'] *= .5
        rule['blows']['haft_'+key] = dict(stroke, surface='haft', share=share)
        node['blows'].append(dict(blow, id='haft_'+key, edge='haft', radius=.05,
                                  sound=weak['sound'], hit_stop=weak['hit_stop'],
                                  damage=blow['damage']*weak['damage'],
                                  knock_points=blow['knock_points']*.5,
                                  stagger=blow['stagger']*.5,
                                  stagger_ticks=blow.get('stagger_ticks', 0)*.5,
                                  impact_lift=blow.get('impact_lift', 0)*.5))
        node['blows'][-1].pop('swing', None)


def tune(node, rule, data):
    if 'boss_points' in data[node['blows'][0]['id']]:
        points = sum(data[b['id']]['boss_points'] for b in node['blows'])
        rule['budget']['stagger'] = points
        for b in node['blows']:
            key = b['id']
            b['stagger'] = data[key]['boss_points']
            rule['blows'][key]['share']['stagger'] = b['stagger']/points
            if data[key].get('committed'):
                b['committed'] = True
            if 'stagger_ticks' in data[key]:
                b['stagger_ticks'] = data[key]['stagger_ticks']
    for channel in ('damage', 'push'):
        total = sum(data[b['id']][channel] for b in node['blows'])
        rule['budget'][channel] = total
        for b in node['blows']:
            value = data[b['id']][channel]
            rule['blows'][b['id']]['share'][channel] = value/total if total else 1/len(node['blows'])
            if channel == 'damage':
                tuning = data[b["id"]]
                b['knock_points'] = tuning['knock_points']
                b.update(damage=value, interrupts=True, hit_stop=tuning["hit_stop"])
                if "push_direction" in tuning:
                    b["push_direction"] = tuning["push_direction"]


def add_special(folder, profile, strong, rules):
    source = HERE.parent/'special'
    path = source/'special.gltf'
    clip = json.loads(path.read_text())
    art = clip['extras']['slop_support']
    # Finish the carry correction when the first right toe lands at 2.25.
    art['cosmetic']['blend_end'] = 2.25
    (folder/'source/sketch'/path.name).write_text(json.dumps(clip, separators=(',', ':')))
    tuning = json.loads((source/'balance.json').read_text())
    move, motion, marks = take.drawing()
    if art['root'][-1][0] != take.END or art['entries'] != marks['entries']:
        raise ValueError('Re-export special')
    part, policy = fragments(move, art, motion)
    node = part['nodes']['cut']
    rule = policy['rules']['nodes']['cut']
    node['clip'] = rule['motion']['support'] = 'sketch:special'
    tune(node, rule, {span.name: tuning['lap'] for span in move.spans[:-1]} | dict(rise=tuning['rise']))
    for blow in node['blows']:
        blow['speed_response'] = tuning['speed_response']
        if blow['id'] != 'rise':
            blow['carry_limit'] = tuning['lap']['carry_limit']
    # A constant clock regardless of incoming speed preserves the quarter-tick source keys.
    duration = node['ticks']/take.SPEED
    rule.update(momentum=dict(decay=0, curve=[[0, 0, 0], [take.END, duration, duration]]),
                roll=[dict(open=take.LAPS[0][0], close=take.LAPS[-1][1])])
    # The graph samples direction at the press. Offset only the lap steps,
    # then keep the earned displacement through the strike and return.
    start, stop = take.LAPS[0][0], take.LAPS[-1][1]
    node['steer'] = {}
    for key, dx, dz in [('left', 1, 0), ('right', -1, 0), ('forward', 0, 1), ('back', 0, -1)]:
        steps = []
        for t, x, y, z in node['step']:
            trim = .36*min(1, max(0, (t-start)/(stop-start)))
            steps.append([t, x+dx*trim, y, z+dz*trim])
        node['steer'][key] = steps
    node['links'] = []
    rule['exits'][0].update(open=139, target=dict(graph=ID, node='main', entry='catch'))
    target = dict(graph=HEAVY, node='special', entry='catch')
    strong.update(ways=[dict(to='special')], nodes=dict(special=node))
    rules.update(openers=[dict(when=[], target=target)], nodes=dict(special=rule))
    for name, other in profile['nodes'].items():
        other['exits'] = [e for e in other['exits'] if e['target']['graph'] != HEAVY]
        if name in ('main', 'main_slam'):
            end = 62 if name == 'main' else 41
            # The hold still takes six game ticks. Keep eight to register and settle it.
            other['exits'].append(dict(on='heavy', open=end-12, yield_at=end, late=0, target=target))
        else:
            other['exits'].append(other['exits'][-1] | dict(on='heavy', when=[], target=target))


def pack(fixture=False):
    source = HERE.parent/'slice.py'
    spec = runpy.run_path(str(source))
    folder = ROOT/("mods/combat/build/hammerFixture" if fixture else "build/sketch/hammer_main/set")
    if folder.exists():
        shutil.rmtree(folder)
    folder.mkdir(parents=True)
    lines, resolved, errors = table(source, {'one': spec['one']}, spec['dash'],
                                    dict.fromkeys(spec['one'], 'fallback one still'))
    if errors:
        raise ValueError(lines)
    drawing = HAMMER.animation()
    stock = json.loads((RES/'assets/slop_combat/slop_combat/animation/hammer.json').read_text())
    length, reach = .70, .38
    centre = HAMMER.calibration['sections']['head'][0][2]
    for key in ('ready', 'fight'):
        drawing[key] = {k: v for k, v in drawing[key].items() if not k.startswith('view_')}
        drawing[key].update({k: v for k, v in stock[key].items() if k.startswith('view_')})
        drawing[key]['view_fit'] = [length, length*centre/HAMMER.length-reach, reach]
    compile_table(folder, ['one', 'heavy'], resolved, charge=lambda *args: install(folder, *args),
                  drawing=drawing)
    return folder


if __name__ == '__main__':
    from sketch import stage
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stage', action='store_true')
    parser.add_argument("--fixture", action="store_true")
    args = parser.parse_args()
    path = pack(args.fixture)
    print(path)
    if args.stage:
        stage(path)
