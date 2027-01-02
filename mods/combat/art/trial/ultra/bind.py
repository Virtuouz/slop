"""Apply weapon-specific links to the installed graphs. Run after install.py."""
from pathlib import Path
import sys,json
folder=Path(__file__).resolve().parent
sys.path.insert(0,str(folder.parents[1]))
from install import DATA,WEAPONS,write,slice_node
kind='ultra_greatsword'
# Already registered by WeaponItems, including language, combat tab and iron stats.
(WEAPONS/'weapon_entries'/f'{kind}.json').unlink(missing_ok=True)
# The original binding is also the lookup key for mobs and paired equipment.
(DATA/'weapon'/f'{kind}.json').unlink(missing_ok=True)
style=DATA/'moveset'/f'{kind}.json'
if style.exists():
    target=WEAPONS/'data/slop_weapons/slop_combat/moveset'/style.name
    moves=json.loads(style.read_text())['moves']
    current=json.loads(target.read_text())
    if current.get('moves') != moves:
        current['moves']=moves
        target.write_text(json.dumps(current,indent=2)+'\n')
    style.unlink()
model=WEAPONS/'assets/slop_weapons/models/item'/f'{kind}.json'
model.write_bytes((folder/'item.json').read_bytes())
for attack in ['main','special']:
    file=DATA/'graph'/kind/(attack+'.json')
    graph=json.loads(file.read_text())
    nodes=graph['nodes']
    if attack=='main':
        # An airborne press has already spent the grounded run-up.
        jump = nodes['jump']
        nodes['jump'] = slice_node(jump, 10, jump['ticks'], jump['blows'])
        full=nodes['main']
        for i,(name,end,to) in enumerate(zip(['main','wrap','scoop','drop'],[16,34,54,98],['wrap','scoop','drop','dash'])):
            start=[0,16,34,54][i]
            node=slice_node(full,start,end,[full['blows'][i]])
            # The shared client starts terminal recovery early without an authored tail.
            # Preserve the contiguous next poses during the handoff to a link or brake.
            node["rest"]=[end,min(101,end+4)]
            node['links']=[dict(on='light',to=to),dict(on='heavy',to='brake_'+name)]
            if i<3:
                node['links'][:0]=[dict(on='light',direction=d,to=d) for d in ['left','right','back','sprint','crouch']]
            nodes[name]=node
            brake=slice_node(full,end,min(end+4,101),[])
            brake.pop('step')
            brake['ticks']=min(end+4,101)-end
            nodes['brake_'+name]=brake
        dash=nodes['dash']
        dash['steer']={key:[[t,x*z or 0,0,y*z or 0] for t,_,_,z in dash['step']]
                       for key,x,y in [('left',1,0),('right',-1,0),('back',0,-1),('forward',0,1)]}
    for name,node in nodes.items():
        level=dict(wrap=1,scoop=2,drop=3,dash=4).get(name,0)
        for blow in node['blows']:
            blow.update(committed=True,knock_points=18+8*level,stagger=12+2*level,
                        radius=.16+.016*level,interrupts=False,push_strength=0)
            if name in ('main','wrap','scoop','drop','dash'):
                blow['damage']=[.5,1.12,1.34,1.62,1.8][level]
    write(file,graph)
