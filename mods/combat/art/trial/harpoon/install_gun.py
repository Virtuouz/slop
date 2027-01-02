"""Install the clips, then split at the two trigger decisions.
The gun stays in both hands. Head owns collision and flight in world space.
"""
import json
import sys
from pathlib import Path

folder = Path(__file__).resolve().parent
sys.path.insert(0, str(folder.parents[1]))
import install

install.install(folder)
entry = install.WEAPONS/'weapon_entries/harpoon.json'
install.write(entry, dict(json.loads(entry.read_text()), combat_tab=True))
for path in (install.DATA/'graph/harpoon').glob('*.json'):
    graph = json.loads(path.read_text())
    nodes = graph['nodes']
    graph['edges'] = {}
    for node in nodes.values():
        node.pop('throw', None)
        node['blows'] = []
        if path.stem == 'hook':
            node.pop('step', None)  # live tow replaces the preview's fixed ledge
    if path.stem == 'main':
        graph['keep'] = 1
        main = nodes['main']
        wall = nodes.pop('wall')
        for key, node in list(nodes.items()):
            end = dict(main=14, jump=19, left=17, right=20, back=15,
                       sprint=32, crouch=15)[key]
            nodes[key] = dict(install.slice_node(node, 0, end, []),
                              links=[dict(on='light',to='blue'),dict(on='heavy',to='sight')])
        # The linked presentation clock hands off one tick before the opener ends.
        nodes['blue'] = install.slice_node(main,13,51,[])
        nodes['sight'] = install.slice_node(wall,14,25,[])
        nodes['sight'].pop('step')
        graph['charges'] = dict(sight=dict(walk=1,levels=[dict(after=0,node='slam',velocity=[0,0,0])]))
        nodes['slam'] = install.slice_node(wall,25,57,[])
        for key in ('blue','slam'):
            nodes[key]['links'] = [dict(on='light',to='recall')]
        nodes['recall'] = install.slice_node(main,58,72,[])
    if path.stem == "special":
        # After the recoil the rope owns travel, including the normal return step.
        node = nodes["release"]
        node["step"] = [row for row in node["step"] if row[0] <= 4]
    install.write(path,graph)

# Without a live hand tether the generic renderer falls back to the preview
# enemies. Their coordinates cannot represent a moving server contact.
for path in (install.DATA/'path/harpoon').glob('*.json'):
    data = json.loads(path.read_text())
    for key in ('chain_start','chain_end','chain_guide','chain_length'):
        data['tracks'].pop(key,None)
    install.write(path,data)
