"""Install one validated game package into the combat and weapon resource trees."""
import json
import re
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

from import_weapon import package

MODS = Path(__file__).resolve().parents[2]
ROOT = MODS/'combat/src/main/resources'
DATA = ROOT/'data/slop_combat/slop_combat'
ASSETS = ROOT/'assets/slop_combat/slop_combat'
WEAPONS = MODS/'weapons/src/main/resources'
WEIGHTS = {'quick': 6, 'light': 6, 'middle': 12, 'medium': 12, 'heavy': 20, 'knockdown': 100}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    if isinstance(data, bytes):
        path.write_bytes(data)
    else:
        path.write_text(json.dumps(data, separators=(',', ':'), allow_nan=False)+'\n')


def local(main, point):
    """Inverse rotate a measured edge point into the weapon frame."""
    _, x, y, z, a, b, c, w = main
    i, j, k = point[1]-x, point[2]-y, point[3]-z
    u, v, s = 2*(c*j-b*k), 2*(a*k-c*i), 2*(b*i-a*j)
    return [(round(n, 5) or 0.0) for n in (i+w*u+c*v-b*s, j+w*v+a*s-c*u, k+w*s+b*u-a*v)]


def slice_node(node, start, stop, blows):
    keys = node['step']
    _, x, y, z = keys[round(start*4)]
    step = [[t-start,a-x,b-y,c-z] for t,a,b,c in keys if start <= t <= stop]
    step[0] = [0,0,0,0]
    result = dict(node, ticks=stop-start, step=step, blows=[], **{'from':start})
    if 'throw' in node:
        flight = node['throw']
        if flight['back'] <= start or flight['leave'] >= stop:
            del result['throw']
        elif start <= flight['leave'] and flight['back'] <= stop:
            result['throw'] = dict(flight, leave=flight['leave']-start, back=flight['back']-start)
        else:
            raise ValueError(f"cannot cut through a throw at {start}..{stop}")
    for blow in blows:
        result['blows'].append(dict(blow, at=[t-start for t in blow['at']],
                                    contact=blow['contact']-start))
    return result


def sequence(graph, config):
    nodes = graph['nodes']
    for entry in ['main', *config.get('variants', [])]:
        if entry not in nodes or not config.get('on_hit'):
            continue
        follow = 'follow_' if entry == 'main' else 'follow_' + entry + '_'
        whole = nodes[entry]
        hits = whole['blows']
        start = 0
        for i, hit in enumerate(hits):
            name = entry if i == 0 else f'{follow}{i}'
            last = i == len(hits)-1
            stop = whole['ticks'] if last else hit['at'][1]
            part = slice_node(whole, start, stop, [hit])
            if not last:
                part['links'] = [{'on':'light', 'if':'hurt', 'to':f'{follow}{i+1}'}]
                part['rest'] = [stop, stop+3]
            nodes[name] = part
            start = stop
    if 'special' in nodes and 'hold' in config:
        whole = nodes['special']
        lower, release = config['hold']
        nodes['special'] = slice_node(whole, 0, lower, [])
        # During the hold the player walks freely. Replaying the last lowering
        # sample as an attack step would propel the owner on each loop.
        nodes['special'].pop('step')
        nodes['release'] = slice_node(whole, release, whole['ticks'], whole['blows'])
        levels = [dict(after=0,node='release',velocity=[0,0,0])]
        for level in config.get('levels', []):
            target = level['node']
            if target not in nodes:
                raise ValueError(f'missing charge node {target}')
            levels.append(dict(after=level['after'],node=target,velocity=level.get('velocity',[0,0,0])))
        graph['charges'] = {'special':dict(walk=config.get('walk',1),levels=levels)}
    if 'abilities' in nodes and 'activate' in config:
        nodes['abilities'] = slice_node(nodes['abilities'], 0, config['activate'], [])
        graph['edges'] = {}
    return graph


def graph(kind, moves, entries, config):
    nodes, edges, ways = {}, {}, []
    branches = config.get('branches', {}) if any(name == 'main' for _,name in entries) else {}
    for condition, name in entries + [('branch', name) for name in branches.values()]:
        name = name.lower()
        way = dict(to=name)
        if condition:
            way['from'] = condition
        if condition not in ('branch', 'level'):
            ways.append(way)
        if name not in moves:
            raise ValueError(f'{kind}: no take {name!r}, available: {sorted(moves)}')
        move, path = moves[name]
        if move.get('referenceOnly'):
            raise ValueError(f'{kind}: {name} uses retired equipment pickup and cannot be played')
        way['to'] = name.replace('-', '_')
        name = name.replace('-', '_')
        blows = []
        for i, hit in enumerate(move['windows']):
            t = round(hit['contact']*4)
            key = f'{name}_{i}'
            flight = move.get('throw')
            flying = flight and flight['leave'] <= hit['start'] and hit['end'] <= flight['back']
            channel = 'flying' if flying else 'main'
            edge = [local(path[channel][t], path[p][t]) for p in hit['line']]
            edges[key] = edge
            points = WEIGHTS[hit['stagger']]
            swings = config.get('swings', ['right','left'])
            blows.append(dict(id=key, at=[hit['start'],hit['end']], contact=hit['contact'],
                              track=channel, edge=key, radius=hit['radius'], damage=hit['damage'],
                              stagger=min(20,points), knock_points=points,
                              sound='minecraft:entity.player.attack.strong',
                              swing=swings[i%len(swings)]))
            if name in config.get("hit_stop", {}):
                blows[-1]["hit_stop"] = config["hit_stop"][name]
        node = dict(clip='slop_combat:'+kind+'/'+move['source'], ticks=move['ticks']['end'],
                    step=move['step'], blows=blows)
        if 'throw' in move:
            node['throw'] = move['throw']
            for blow in blows:
                blow.pop('swing')
        if name in nodes:
            raise ValueError(f'{kind}: duplicate node after normalizing {name!r}')
        nodes[name] = node
    result = sequence(dict(clock=dict(least=.1), buffer=config.get('buffer', 6) if any(name == 'main' for _, name in entries) else 6, ways=ways, edges=edges, nodes=nodes), config)
    for entry, tail in config.get('repeat', {}).items():
        if entry not in nodes:
            continue
        first = nodes[entry]
        loop = 'repeat_' + entry
        nodes[loop] = slice_node(first, 7, first['ticks'], first['blows'])
        nodes[loop]['links'] = list(first['links'])
        for blow in nodes[loop]['blows']:
            blow['id'] = 'repeat_' + blow['id']
        final = nodes['follow_' + ('' if entry == 'main' else entry + '_') + '4']
        final['links'] = [dict(on='light', **{'if':'hurt'}, to=loop)]
        final['clip'] = 'slop_combat:' + kind + '/' + tail
    for direction, source in branches.items():
        key = source.lower().replace('-', '_')
        take = nodes[key]
        prefix = config['prefix']
        nodes[key] = slice_node(take, prefix, take['ticks'],
                                [b for b in take['blows'] if b['at'][0] >= prefix])
    for key, part in nodes.items():
        if 'links' in part:
            part['links'][:0] = [dict(on='light',direction=d,to=name.lower().replace('-', '_'))
                                 for d,name in branches.items()]
    return result


def install(folder):
    config = json.loads((folder/'weapon.json').read_text())
    kind = config['item']
    for key in (kind, *config['graphs']):
        if not re.fullmatch('[a-z][a-z0-9_]*', key):
            raise ValueError(f'invalid item or graph ID {key!r}')
    for key in ('main','special'):
        if not config['graphs'].get(key) or not any(
                condition is None for condition, _ in config['graphs'][key]):
            raise ValueError(f'{kind}: {key} needs a default entry')
    if len(config['parts']) != 2 or len(config['swings']) != 2:
        raise ValueError(f'{kind}: supply a head, a handle and two first-person swings')
    moves = {}
    with TemporaryDirectory() as tmp:
        out = Path(tmp)
        package(folder/'game', out)
        for clip in sorted(out.glob('*.clip')):
            name = clip.stem.lower()
            path = json.loads(clip.with_suffix('.path.json').read_text())
            move = json.loads(clip.with_suffix('.move.json').read_text())
            move['source'] = name
            moves[name] = move, path['tracks']
        graphs = {group:graph(kind, moves, entries, config)
                  for group, entries in config['graphs'].items()}
        for clip in sorted(out.glob('*.clip')):
            write(ASSETS/'clip'/kind/clip.name, clip.read_bytes())
            write(DATA/'path'/kind/(clip.stem+'.json'),
                  json.loads(clip.with_suffix('.path.json').read_text()))
    ref = 'slop_combat:'+kind
    style = json.loads((DATA/'moveset/hammer.json').read_text())
    style['two_handed'] = config['both']
    style['moves'] = dict(light=ref+'/main', heavy=ref+'/special')
    for group, definition in graphs.items():
        write(DATA/'graph'/kind/(group+'.json'), definition)
    if "settings" in config:
        write(DATA/"settings"/(kind+".json"), config["settings"])
    if 'ability' in config:
        style['ability'] = ref
        write(DATA/'ability'/(kind+'.json'), config['ability'])
    write(DATA/'moveset'/(kind+'.json'), style)
    write(DATA/'weapon'/(kind+'.json'), dict(items='slop_weapons:'+kind, moveset=ref, priority=20))
    write(WEAPONS/'assets/slop_weapons/models/item'/(kind+'.json'), dict(parent='slop_weapons:item/hammer'))
    write(WEAPONS/'weapon_entries'/(kind+'.json'), dict(parts=config['parts'], lang=config['lang'], damage=config.get('damage',6), speed=config.get('speed',1.2)))


if __name__ == '__main__':
    try:
        install(Path(sys.argv[1]))
    except (KeyError, TypeError, ValueError, OSError) as error:
        sys.exit(f'{sys.argv[1]}: invalid weapon package: {error}')
