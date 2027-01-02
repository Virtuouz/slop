"""Build the scythe and optionally stage it with the hammer."""
import argparse
from dataclasses import replace
import json
from pathlib import Path
import os
import shutil
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
from trial.hammer.main import pack as hammer
from kit.directions import choices
from kit import Move, Motion, ROOT, Span, key
from kit.export import bundle, fragments, java, ID
from kit.hammer import HAMMER, WEAPONS
from sketch import stage

SECTIONS = dict(haft=[[0, 0, 0], [0, 0, 2.1]],
                edge=[[0, 0, 2.13], [0, .53, 2.13], [0, .91, 2.02], [0, 1.239, 1.838]],
                point=[[0, 1.06, 1.94], [0, 1.239, 1.838]], butt=[[0, 0, 0], [0, 0, .24]],
                boot=[[0, 0, -.18], [0, 0, 0]])
SCYTHE = replace(HAMMER, name='scythe', item='minecraft:netherite_hoe',
                 calibration=dict(min=2.5, base=2.5, max=2.5, sections=SECTIONS),
                 surface='edge', radius=.09, half_turn=False, parts=())
PARTS = {
    'reap': (0, 'exit_ground', 'wheel', [
        Span('reap', 4, 6.5, 5.5, swing='rise_right'),
        Span('ground', 13, 16, 14.5, swing='left')]),
    'wheel': (16, 'exit_butt', 'plant', [
        Span('air_a', 21.75, 24.5, 23, swing='right'),
        Span('air_b', 26, 29, 27.5, swing='left'),
        Span('butt', 33.5, 35.25, 34.5, swing='thrust')]),
    'plant': (35.25, 'exit_haul', None, [
        Span('plant', 41.75, 43, 42.5, swing='down'),
        Span('haul', 45.5, 48, 47, swing='rise_left')])
}

VAULT = ('rising', 'apex', 'falling')
DIRECTIONS = {
    # Open after the low gathers clear the floor with the butt.
    'forward': [Span('advance', 11, 18, 12.75, swing='right')],
    'back': [Span('hook', 7, 15, 10.5, swing='left')],
    'crouch': [Span('grass', 10.75, 15, 11.5, swing='left'), Span('lift', 19, 26, 22, swing='rise_right')],
    'jump': [Span('guillotine', 8, 12, 11.25, swing='down')],
    'sprint': [Span('drag', 3, 11, 7, swing='right'), Span('tear', 11, 20, 12.5, swing='left')],
    'left': [Span('orbit_a', 7, 12, 9.25, swing='left'), Span('orbit_b', 14, 19, 16.25, swing='right')],
    'right': [Span('orbit_a', 7, 12, 9, swing='right'), Span('orbit_b', 14, 19, 16.25, swing='left')],
}
for variant in VAULT:
    DIRECTIONS[variant] = [Span('boot', 6, 10, 8, swing='thrust'), Span('rise', 12, 15.75, 13.25, swing='rise_left')]

PARTS.update({name: (0, 'exit_move', None, blows) for name, blows in DIRECTIONS.items()})


def target(node):
    return dict(graph=ID, node=node, entry='catch')


def surface(hit):
    if hit in ('butt', 'boot'):
        return hit
    return 'point' if hit in ('plant', 'haul') else 'edge'


def sections(name):
    def capsule(key, radius):
        line = SECTIONS[key]
        return dict(track='boot' if key == 'boot' else 'main', start=line[0], end=line[-1], radius=radius)

    solid = dict(haft=capsule('haft', .05))
    if name in VAULT:
        solid['boot'] = capsule('boot', .1)
    strike = {surface(b.name): capsule(surface(b.name), SCYTHE.radius) for b in PARTS[name][3]}
    return dict(strike=strike, solid=solid)


def attack(source):
    """One attack key, one visit per press. Directional exits can use the same clips."""
    balance = json.loads((HERE/'balance.json').read_text())
    graph = dict(ways=[dict(to=k) for k in PARTS], nodes={}, edges={})
    if balance.pop('handle_hits'):
        graph['edges']['haft'] = SECTIONS['haft']
    rules = dict(openers=[dict(when=w, target=target(n)) for w, n in [*choices(), ([], 'reap')]], nodes={})
    for name, (start, leave, dest, spans) in PARTS.items():
        clip = json.loads((HERE/(name+'.gltf')).read_text())
        art = clip['extras']['slop_support']
        end = art['root'][-1][0]
        live = tuple(replace(b, start=b.start-start, end=b.end-start, contact=b.mark-start) for b in spans)
        move = Move((key(0, 'carry'), key(end, 'carry')), live, {}, weapon=SCYTHE,
                    leave=art['cosmetic'][leave], buffer=0)
        part, policy = fragments(move, art, Motion(route=art['root']))
        rules['binding'] = policy['rules']['binding']
        node = graph['nodes'][name] = part['nodes']['cut']
        rule = rules['nodes'][name] = policy['rules']['nodes']['cut']
        node['clip'] = rule['motion']['support'] = 'sketch:'+name
        node['links'] = []
        rule['roll'] = [dict(open=0, close=end)]
        rule.update(momentum=dict(decay=0, curve=[[0, 0, 0], [end, end, end]]))
        if name in VAULT or name == "jump":
            # Travel keeps the jump velocity and advances gravity while following the horizontal step.
            node.pop("lift", None)
            node["step"] = [[t, x, 0, z] for t, x, _, z in node["step"]]
        node['distance'] = dict(reap=1.60, wheel=.70, plant=1.15, forward=1.58,
                                left=0, right=0, back=1.5, crouch=1.25, jump=1.5,
                                sprint=.8).get(name, 0)
        rule['exits'] = []
        linked = set()
        for marker, tick in art['cosmetic'].items():
            if not marker.startswith('exit_'):
                continue
            branches = list(choices())
            if marker == leave:
                branches.append(([], dest or 'reap'))
            for when, to in branches:
                rule['exits'].append(dict(on='light', open=0, yield_at=tick, late=0,
                                          when=['press', *when] if when else [], target=target(to)))
                if to not in linked:
                    node['links'].append(dict(on='light', to=to))
                    linked.add(to)
        # Keep the last handoff available through the wheel's return to carry.
        if name == 'wheel':
            for row in rule['exits']:
                if row['yield_at'] == art['cosmetic'][leave]:
                    # Allow the last key sample to cross the client and server ticks.
                    row['late'] = end - row['yield_at'] + 2
                    row['target']['entry'] = 0
        rule['exits'].sort(key=lambda e: e['yield_at'])
        hammer.tune(node, rule, balance)
        for blow in node['blows']:
            hit = blow['id']
            edge = surface(hit)
            if name in VAULT or name in ("left", "right"):
                blow["id"] = name+"_"+hit
                rule["blows"][blow["id"]] = rule["blows"].pop(hit)
            graph['edges'][edge] = SECTIONS[edge]
            blow.update(edge=edge)
            if edge == 'boot':
                blow.update(track='boot', radius=.15)
                rule['blows'][blow['id']]['solid'] = 'boot'
            rule['blows'][blow['id']]['surface'] = edge
        if any(art[key] != value for key, value in sections(name).items()):
            raise ValueError('Re-export '+name)
        shutil.copyfile(HERE/(name+'.gltf'), source/(name+'.gltf'))
    return graph, dict(version=2, rules=rules)


def performance(source, name, graph_id):
    """One uninterrupted performance using the same calibration as close light."""
    path = HERE/(name+'.gltf')
    clip = json.loads(path.read_text())
    art = clip['extras']['slop_support']
    end = art['root'][-1][0]
    spans = []
    for i, hit in enumerate(clip['extras']['swings']):
        t = hit['contact']
        lo, hi = (hit['start'], hit['end']) if name.startswith(('wide_','scythe_')) else (max(t-2,hit['start']),min(t+2,hit['end']))
        # The butt grazes the floor on the gather at 7. Start the rising
        # sweep when the shaft clears it, retaining the contact at tick 9.
        if name == 'close_special' and i == 0:
            lo = 7.5
        spans.append(Span(name+'_'+str(i+1), lo, hi,
                          t, swing='left' if i%2 else 'right'))
    move = Move((key(0,'carry'),key(end,'carry')),tuple(spans),{},weapon=SCYTHE,leave=end,buffer=0)
    part,policy = fragments(move,art,Motion(route=art['root']))
    node = part['nodes']['cut']
    rule = policy['rules']['nodes']['cut']
    node['clip'] = rule['motion']['support'] = 'sketch:'+name
    node['links'] = []
    rule.update(exits=[],momentum=dict(decay=0,curve=[[0,0,0],[end,end,end]]))
    points = 24 if name in ('close_special','wide_close_special') else 12
    tuning = {span.name:dict(damage=.85,push=.04,hit_stop=.15,knock_points=points) for span in spans}
    tuning[spans[-1].name].update(damage=2.3,push=1.15,hit_stop=.7)
    hammer.tune(node,rule,tuning)
    for blow in node['blows']:
        blow['edge'] = rule['blows'][blow['id']]['surface'] = 'edge'
    shutil.copyfile(path,source/path.name)
    graph = dict(ways=[dict(to=name)],nodes={name:node},edges=dict(edge=SECTIONS['edge']))
    entry = dict(graph=graph_id,node=name,entry='catch')
    return graph,dict(version=2,rules=dict(nodes={name:rule},openers=[dict(when=[],target=entry)],
                                          binding=policy['rules']['binding']))


def add_wide(source, graph, profile, strong, heavy):
    for path in sorted(HERE.glob('wide_*.gltf')) + sorted(HERE.glob('scythe_*.gltf')):
        name = path.stem
        held = name == 'wide_close_special'
        dst, config = (strong,heavy) if held else (graph,profile)
        part,policy = performance(source,name,'sketch:heavy' if held else ID)
        dst['ways'].extend(part['ways'])
        dst['nodes'].update(part['nodes'])
        config['rules']['nodes'].update(policy['rules']['nodes'])
        node = dst['nodes'][name]
        if name in ('wide_jump','wide_rising'):
            node.pop('lift',None)
            node['step'] = [[t,x,0,z] for t,x,_,z in node['step']]
        if name.startswith(('wide_left','wide_right')):
            i = int(name[-1]) if name[-1].isdigit() else 1
            if i < 4:
                switch = (14,9,8)[i-1]
                dest = name.rstrip('23')+str(i+1)
                config['rules']['nodes'][name]['exits'] = [
                    dict(on='auto',open=0,yield_at=switch,late=0,when=['hurt'],target=target(dest)),
                    dict(on='auto',open=0,yield_at=switch,late=0,when=[])]


def pack(both=False, fixture=False):
    folder = ROOT/('mods/combat/build/scytheFixture' if fixture else 'build/sketch/scythe_main/set')
    source = folder/'source/sketch'
    if folder.exists():
        shutil.rmtree(folder)
    source.mkdir(parents=True)
    graph, profile = attack(source)
    strong, heavy = performance(source, 'close_special', 'sketch:heavy')
    add_wide(source,graph,profile,strong,heavy)
    for config in (profile,heavy):
        config['rules']['binding']['required'] = [ID,'sketch:heavy']
    drawing = HAMMER.animation()
    carry = json.loads((HERE/'carry.json').read_text())
    drawing.update(ready=carry, fight=carry, sprint=carry)
    WEAPONS['sketch:scythe'] = SCYTHE
    old = os.environ.get('SLOP_STUDY')
    try:
        bundle(folder, graph, profile, strong, heavy, drawing=drawing)
        java('Preview', folder, 'false', '', str(SCYTHE.length))
    finally:
        del WEAPONS['sketch:scythe']
        if old is None:
            os.environ.pop('SLOP_STUDY', None)
        else:
            os.environ['SLOP_STUDY'] = old
    # The stand compiler validates sketch:cut. Give this trial a distinct
    # moveset, graph, manifest and stance before combining the two packs.
    for file in folder.glob('*/sketch/slop_combat/*/cut.json'):
        file.rename(file.with_name('scythe.json'))
    data = folder/'data/sketch/slop_combat'
    for file in data.glob('*/heavy.json'):
        file.rename(file.with_name('scythe_special.json'))
    for file in data.glob('*/scythe*.json'):
        file.write_text(file.read_text().replace(ID, 'sketch:scythe').replace('sketch:heavy','sketch:scythe_special'))
    # Share calibration and the compiled manifest, but keep ability entries
    # outside the attack graph so regular inputs cannot open them.
    light = data/'graph/scythe.json'
    policy = data/'profile/scythe.json'
    graph = json.loads(light.read_text())
    profile = json.loads(policy.read_text())
    rules = profile['rules']
    rules["binding"]["required"].extend(["sketch:scythe_harvest","sketch:scythe_halo"])
    for normal, boss in [('scythe_harvest','scythe_large'),('scythe_halo','scythe_ring')]:
        names = (normal,boss)
        part = dict(ways=[dict(to=n) for n in names],nodes={n:graph['nodes'].pop(n) for n in names},
                    edges=dict(edge=SECTIONS['edge']))
        graph['ways'] = [way for way in graph['ways'] if way['to'] not in names]
        move = 'sketch:'+normal
        entry = dict(graph=move,node=normal,entry='catch')
        config = dict(version=2,rules=dict(binding=dict(rules['binding'],required=[move]),
                      openers=[dict(when=[],target=entry)],nodes={n:rules['nodes'].pop(n) for n in names}))
        for kind,content in [('graph',part),('profile',config)]:
            (data/kind/(normal+'.json')).write_text(json.dumps(content,indent=2))
    light.write_text(json.dumps(graph,indent=2))
    policy.write_text(json.dumps(profile,indent=2))
    moveset = data/"moveset/scythe.json"
    moveset.write_text(json.dumps(json.loads(moveset.read_text()) | dict(ability="sketch:grip"), indent=2))
    shutil.copytree(HERE/"ability",data/"ability")
    assets = folder/'assets'
    shutil.copyfile(HERE/'model.json', assets/'minecraft/models/item/netherite_hoe.json')
    (assets/'sketch/textures/item/study.png').unlink()
    shutil.copyfile(HERE/'scythe.png', assets/'sketch/textures/item/scythe.png')
    if both:
        combine(folder, hammer.pack())
    return folder


def combine(path, other):
    for kind in ('assets', 'data'):
        for file in (other/kind).rglob('*'):
            if file.is_file() and (path/file.relative_to(other)).exists():
                raise ValueError('pack collision '+str(file))
        shutil.copytree(other/kind, path/kind, dirs_exist_ok=True)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--stage', action='store_true')
    parser.add_argument('--both', action='store_true')
    parser.add_argument('--fixture', action='store_true')
    args = parser.parse_args()
    path = pack(args.both, args.fixture)
    if args.stage:
        stage(path)
