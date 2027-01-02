"""Install the sickle with the shared step clock for the dive and collision sweep."""
from copy import deepcopy
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

source = Path(__file__).resolve().parent
sys.path.insert(0, str(source.parents[1]))
from install import ASSETS, DATA, WEAPONS, graph as make_graph, install, slice_node, write
from import_weapon import package


def build(folder):
    install(folder)
    entry = WEAPONS / 'weapon_entries/sickle.json'
    data = json.loads(entry.read_text())
    data['combat_tab'] = json.loads((folder / 'weapon.json').read_text())['combat_tab']
    write(entry, data)
    graphs=DATA/'graph/sickle'
    p=graphs/'dash.json'
    graph=json.loads(p.read_text())
    # Aim is validated by the session. Stride predicts the same route on both peers.
    node=graph['nodes']['dash']
    node['distance']=1.13
    node['step']=[[0,0,0,0],[3,0,0,0],[4,0,0,.8],[5,0,0,2.25],[6,0,0,3.8],[7,0,0,5.25],[8,0,0,6.1],[15,0,0,6.1]]
    # Sweep through the last stride and the first quarter turn as the feet brake.
    cut = graph['nodes']['dash']['blows'][0]
    cut.update(at=[7.5, 8.5], radius=.15, hit_stop=0)
    write(p,graph)
    write(ASSETS/'windows/sickle/main.json',{'*':dict(lead=0,buffer=1,late=3)})

    # Rush a second command before the hook closes and the hand has to reset.
    p=graphs/'main.json'
    graph=json.loads(p.read_text())
    nodes=graph['nodes']
    # An early repeat still pays a glancing cut but loses the chain.
    weak=deepcopy(nodes['main']['blows'][0])
    weak.update(id='glance',contact=3,at=[2.5,3.5],damage=.80)
    nodes['recover']=dict(clip='slop_combat:sickle/main',ticks=15,blows=[weak],**{'from':6})
    for key in ('main','follow_1','follow_2'):
        nodes[key]['blows'][0]['damage']*=1.27
    # Following a knockdown, cut beneath the old standing hurt box.
    nodes['follow_3']=deepcopy(nodes['crouch'])
    nodes['follow_3']['blows'][0].update(id='finish',damage=1.62)
    # The boots have caught the final tear. Keep the last weight shift in the
    # pose so the walking controller does not restart during the exit blend.
    for key, plant in [('follow_3', 13), ('follow_giant_main_3', 10)]:
        steps = nodes[key]['step']
        if key == 'follow_giant_main_3':
            nodes[key]['distance'] = 1.01
        for row in steps:
            if key == 'follow_giant_main_3':
                # Carry the rising shoulder in range for the boss's return.
                u = min(1, row[0] / 10)
                row[3] += .42 * u*u*(3-2*u)
            if row[0] > plant:
                row[1:] = steps[4 * plant][1:]
    # Short special off the first contact. Keep its release in this graph.
    with TemporaryDirectory() as tmp:
        out=Path(tmp)
        package(folder/'game',out)
        move=json.loads((out/'signature.move.json').read_text())
        move['source']='signature'
        track=json.loads((out/'signature.path.json').read_text())['tracks']
        short=make_graph('sickle',{'signature':(move,track)},[[None,'signature']],{})
        part=short['nodes']['signature']
        nodes['pass']=slice_node(part,9.5,part['ticks'],part['blows'][1:])
        graph['edges'].update(short['edges'])
        nodes['main']['links'].insert(0,{'on':'heavy','if':'hurt','to':'pass'})
        nodes['main']['links'].append({'on':'light','to':'recover'})
    # Do not hold a pose across a change of feet. The hook itself decelerates.
    for n in nodes.values():
        for hit in n['blows']:
            hit['hit_stop']=0
    write(p,graph)

    # Standalone ability graphs cannot own combo links. A paid dash can instead
    # route the following tap to the existing tail, including the boss variant.
    arrival = dict(graph, ways=[dict(to='follow_giant_main_1', **{'from':'boss'}), dict(to='follow_1')])
    arrival['nodes'] = {k:v for k,v in nodes.items() if k.startswith(('follow_', 'into_'))}
    arrival['nodes']['follow_1']['blows'][0]['damage']=2.40
    write(graphs/'arrival.json',arrival)
    write(ASSETS/'windows/sickle/arrival.json',{'*':dict(lead=0,buffer=1,late=3)})


if __name__ == '__main__':
    build(source)
