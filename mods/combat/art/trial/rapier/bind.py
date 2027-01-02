"""Rebuild rapier resources from the accepted quarter-tick drawings."""
import json
import sys
from pathlib import Path

root = Path(__file__).resolve().parent
sys.path.insert(0, str(root.parents[1]))
from install import DATA, WEAPONS, install, slice_node, write

graphs = json.loads((root/'weapon.json').read_text())['graphs']
install(root)
write(DATA/'state/rapier.json', dict(seconds=6, most=1, per_giver=True, stays=True))
entry = WEAPONS/'weapon_entries/rapier.json'
write(entry, dict(json.loads(entry.read_text()), combat_tab=True))

for name in graphs:
    file=DATA/'graph/rapier'/(name+'.json')
    g=json.loads(file.read_text())
    if name.endswith('special'):
        g['charges']={}
        for key,node in list(g['nodes'].items()):
            release='release_'+key
            g['nodes'][key]=slice_node(node,0,15,[])
            g['nodes'][key].pop('step')
            g['nodes'][release]=slice_node(node,15,node['ticks'],node['blows'])
            # The actual wound resolves seven ticks after crossing. Do not freeze mid-pass.
            for blow in g["nodes"][release]["blows"]:
                blow["hit_stop"]=0
            g['charges'][key]=dict(walk=.6,levels=[dict(after=0,node=release,velocity=[0,0,0])])
    write(file,g)
# A fresh attack may start from any load. Keep the same source clock and tip edge.
for prefix in ('','s_'):
    base=DATA/'graph/rapier'
    original=json.loads((base/(prefix+'main.json')).read_text())
    for i,aim in enumerate(('low','high','heart'),1):
        g=dict(original,ways=[],nodes={},edges={})
        for boss in (False,):
            suffix=prefix+('boss' if boss else 'main')
            label='follow_'+('' if suffix=='main' else suffix+'_')+str(i)
            node=original['nodes'][label]
            node.pop('links',None)
            g['nodes'][label]=node
            edge=node['blows'][0]['edge']
            g['edges'][edge]=original['edges'][edge]
            g['ways'].append({'from':'boss','to':label} if boss else {'to':label})
        write(base/(prefix+aim+'.json'),g)

# Carry withdrawal in the attack that earned it, including on a missed link.
for name in graphs:
    file=DATA/'graph/rapier'/(name+'.json')
    g=json.loads(file.read_text())
    nodes=g['nodes']
    for key,n in nodes.items():
        for blow in n['blows']:
            blow['hit_stop']=0
        if 'rest' not in n: continue
        following=nodes[next(link['to'] for link in n['links'] if link.get('if')=='hurt')]
        extra=4
        t,x,y,z=n['step'][-1]
        n['step'] += [[t+dt,x+dx,y+dy,z+dz] for dt,dx,dy,dz in following['step'][1:17]]
        n['ticks']+=extra
        n.pop('rest')
        start=following['from']
        following.update(slice_node(following,extra,following['ticks'],following['blows']))
        following['from']=start+extra
    write(file,g)

# The shared waiting pose lets go at walking speed. Keep the soles planted
# through its three-tick blend, then finish the original step by tick six.
for name in ('main','s_main'):
    file=DATA/'graph/rapier'/(name+'.json')
    g=json.loads(file.read_text())
    n=g['nodes'][name]
    for row in n['step']:
        u=min(1,max(0,(row[0]-2.5)/3.5))
        for i in (1,3): row[i]=row[i]*u*u*(3-2*u) if u else 0.0
    write(file,g)
