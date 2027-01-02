"""Rebuild the chain saber clips, contact paths and branching attacks."""
import json
from pathlib import Path
import sys
import tarfile

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parents[1]))
import install as api
import import_weapon


def rebuild(root):
    folder = root / 'game'
    with tarfile.open(folder / 'drawings.tar.xz', 'r|xz') as bundle:
        drawings = {item.name: bundle.extractfile(item).read() for item in bundle
                    if item.isfile() and item.name.endswith('.json')}
    moves = json.loads(drawings['moves.json'])['moves']
    api.install(root)
    entry = api.WEAPONS / 'weapon_entries/chain_saber.json'
    api.write(entry, dict(json.loads(entry.read_text()), combat_tab=True))
    graphs = api.DATA / 'graph/chain_saber'
    # Shroud turns arrows aside without predicting body contacts or hit stop.
    path = graphs / 'shroud.json'
    shroud = json.loads(path.read_text())
    shroud['nodes']['abilities']['blows'] = []
    api.write(path, shroud)

    branches = {}
    for move in moves:
        clip = move['name']
        if clip.startswith('through-'):
            rows = json.loads(drawings[move['file']])
            branches[clip.removeprefix('through-')] = (
                move['windows'][1], import_weapon.clip(rows, 'hammer')[1])
    for group in ['main', 'run', 'walk']:
        path = graphs / (group + '.json')
        graph = json.loads(path.read_text())
        for base in list(graph['nodes']):
            if base not in branches:
                split_sequence(graph, base, branches, group == 'main')
        api.write(path, graph)

    path = graphs / 'special.json'
    graph = json.loads(path.read_text())
    nodes = graph['nodes']
    whole = nodes['special']
    nodes['special'] = api.slice_node(whole, 0, 28, [])
    hit = whole['blows'][-1]
    hit['at'][0] = 28
    nodes['release'] = api.slice_node(whole, 28, 49, [hit])
    level = dict(after=0, node='release', velocity=[0, 0, 0])
    graph['charges'] = {'special': dict(walk=1, levels=[level])}
    api.write(path, graph)
    # Keep the lengths without drawing a second chain over the player layer.
    for path in (api.DATA / 'path/chain_saber').glob('*.json'):
        path.write_text(path.read_text().replace('"chain_length"', '"saber_length"'))


def split_sequence(graph, base, branches, neutral):
    """Each tap can add one directional cut before the next main beat."""
    def key(i):
        return base if i == 0 else f'{base}_{i}'

    nodes = graph['nodes']
    whole = nodes[base]
    start = 0
    for i, hit in enumerate(whole['blows'][:6]):
        stop = hit['at'][1]
        part = api.slice_node(whole, start, stop, [hit])
        if neutral:
            # Re-aiming between presses already rotates each chord.
            _, dx, _, dz = part['step'][-1]
            advance = dx * dx / 5.4 + [-.25, .02, .12, -.22, -.20, .54][i]
            for step in part['step']:
                u = step[0] / (stop - start)
                step[3] += (advance - dz) * u * u * (3 - 2 * u)
        nodes[key(i)] = part
        part['rest'] = [stop, min(stop + (4 if i == 5 else 3), whole['ticks'])]
        part['links'] = []
        resume = dict(on='light', to=key((i + 1) % 6))
        for move in ('jump', 'crouch', 'sprint', 'back', 'left', 'right'):
            window, step = branches[move]
            dest = f'{base}_{move}_{i}'
            edge = dest + '_edge'
            graph['edges'][edge] = [[0, 0, 0], [0, 0, 1]]
            blow = dict(hit, id=dest, at=window['window'][:], contact=window['tick'],
                        edge=edge, damage=window['damage'], stagger=api.WEIGHTS[window['stagger']])
            clip = dict(clip='slop_combat:chain_saber/through-' + move, step=step)
            insert = api.slice_node(clip, *window['window'], [blow])
            insert['links'] = [resume]
            nodes[dest] = insert
            direction = 'air' if move == 'jump' else move
            part['links'].append(dict(on='light', direction=direction, to=dest))
        part['links'].append(resume)
        start = stop


if __name__ == "__main__":
    rebuild(here)
