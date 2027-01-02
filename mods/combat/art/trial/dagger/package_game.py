"""Install the dagger graphs and add the paired grip to the standard clip layout."""
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parents[1]))
import install
from import_weapon import track
from import_clips import add_grips, read_drawings


drawings = read_drawings(here/'game')
moves = json.loads(drawings['moves.json'])
graphs = json.loads((here/'weapon.json').read_text())['graphs']
# Keep the existing registration, default model, and mixed-wield fallback.
style = install.DATA/'moveset/dagger.json'
native = json.loads(style.read_text())
with TemporaryDirectory() as tmp:
    install.WEAPONS = Path(tmp)
    install.install(here)
native['moves'] = dict(light='slop_combat:dagger/single', heavy='slop_combat:dagger/evade')
install.write(style, native)
(install.DATA/'weapon/dagger.json').unlink()

add_grips(install.ASSETS/'clip/dagger', moves, drawings)
for move in moves:
    name = move['name']
    rows = json.loads(drawings[move.get('file', name+'.world.json')])
    if 'off' not in rows[0]['tracks'] or name == 'pair_run':
        continue
    file = install.DATA/'path/dagger'/(name+'.json')
    data = json.loads(file.read_text())
    data['tracks']['off'] = [track(row,'off','off') for row in rows]
    install.write(file,data)
for group in graphs:
    file = install.DATA/'graph/dagger'/(group+'.json')
    graph = json.loads(file.read_text())
    for name,node in list(graph['nodes'].items()):
        path = json.loads((install.DATA/'path/dagger'/(name+'.json')).read_text())['tracks']
        windows = next(m['windows'] for m in moves if m['name']==name)
        if name in ('special','boss_hook'):
            # Keep the root at the shoulder until the authored push off.
            lock = node['step'][43][3]
            end = node['step'][98][3]
            for key in node['step'][43:]:
                key[3] = lock if key[0]<=24.5 else key[3]+lock-end
        for blow,hit in zip(node['blows'],windows,strict=True):
            if 'off' in path:
                blow['swing']='left' if hit['line'][0]=='off' else 'right'
            if hit['line'][0]=='off':
                blow['track']='off'
                i=round(hit['contact']*4)
                graph['edges'][blow['edge']]=[[0,0,0],install.local(path['off'][i],path['left_tip'][i])]
        if name in ('main','giant'):
            for index,(a,b) in enumerate([(0,34),(34,68),(68,node['ticks'])]):
                part=install.slice_node(node,a,b,[h for h in node['blows'] if a<h['contact']<b])
                if index<2:
                    part['links']=[{'on':'light','to':name+str(index+1)}]
                graph['nodes'][name+(str(index) if index else '')]=part
    if group=='main':
        # At the catch, continue with the approved hook and cross instead of
        # resetting to guard. Keep the press window tied to the spin launch.
        main = graph['nodes']['main']
        tail = install.slice_node(main,17,34,[h for h in main['blows'] if h['contact']>17])
        for hit in tail['blows']:
            hit['id']='exit_'+hit['id']
        graph['nodes']['spin_exit']=tail
        for key in ('spin_left','spin_right'):
            graph['nodes'][key]['links']=[dict(on='light',to='spin_exit')]
        install.write(install.ASSETS/'windows/dagger/main.json',
                      {key:dict(lead=15,buffer=0,late=0) for key in ('spin_left','spin_right')})
    for name,node in graph['nodes'].items():
        node['turn']=[[0,5,5]]
        if name in ('main','main1','main2','giant','giant1','giant2','spin_left','spin_right'):
            node['turn'].append([17,21,6])
    graph['buffer']=1
    install.write(file,graph)
hand = dict(items='slop_weapons:dagger')
install.write(install.DATA/'dual/daggers.json',dict(main=hand,off=hand,
    light=[dict(hand='both',attack=native['light'][0])],heavy=native['heavy'],
    moves=dict(light='slop_combat:dagger/main',heavy='slop_combat:dagger/special')))
