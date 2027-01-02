"""Install the approved takes and split them where a live aim or contact is needed."""
from pathlib import Path
import sys, json
folder=Path(__file__).resolve().parent
sys.path.insert(0,str(folder.parents[1]))
from install import WEAPONS, install, write, DATA, ASSETS, slice_node
kind = 'chain_axe'
install(folder)

entry = WEAPONS / 'weapon_entries' / (kind + '.json')
write(entry, dict(json.loads(entry.read_text()), combat_tab=True))
for route in ['main','special']:
    path=DATA/'graph'/kind/(route+'.json')
    g=json.loads(path.read_text())
    nodes=g['nodes']
    start='main' if route=='main' else 'release'
    node=nodes[start]
    nodes[start]=slice_node(node,0,23 if start=='main' else 25,[])
    windows={'*':dict(lead=0,buffer=1,late=0),start:dict(lead=7,buffer=1,late=0)}
    links=nodes[start]['links']=[]
    if route=='main':
        for direction,branch in json.loads((folder/'weapon.json').read_text())['branches'].items():
            links.append(dict(on='light',direction=direction,to=branch.replace('-','_')))
    for key,src,a,b,ready in [
            ('pull','main',21,40,5),('climb','giant',21,50,12),
            ('chop','giant',37,58,16),('brace','giant',33,43,0),('rest','giant',33,43,0),
            ('spring','group',39,57,1),('kick','giant',62,80,1),
            ('cast','giant',64,78,10),('retry','rescue',72,81,6),
            ('fall','miss',72,100,1),('returning','main',46,58,12)]:
        nodes[key]={'clip':'slop_combat:chain_axe/ride_'+src,'from':a,'ticks':b-a,'blows':[]}
        # Live head damage never sets the graph hurt flag. Only redirect enters these nodes.
        links.append(dict(on='light',to=key,**{'if':'hurt'}))
        windows[key]=dict(lead=b-a-ready,buffer=1,late=0)
    write(path,g)
    write(ASSETS/'windows'/kind/(route+'.json'),windows)
