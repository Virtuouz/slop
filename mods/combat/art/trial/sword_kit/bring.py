"""Rebuild the sword graphs and clips on the existing item tag."""
import json
from pathlib import Path
import sys
from tempfile import TemporaryDirectory

here = Path(__file__).resolve().parent
sys.path.insert(0, str(here.parents[1]))
from install import ASSETS, DATA, graph, slice_node, write
from import_weapon import package


def install():
    config = json.loads((here / 'weapon.json').read_text())
    moves = {}
    with TemporaryDirectory() as tmp:
        out = Path(tmp)
        package(here / 'game', out)
        for clip in sorted(out.glob('*.clip')):
            name = clip.stem
            path = json.loads(clip.with_suffix('.path.json').read_text())
            move = json.loads(clip.with_suffix('.move.json').read_text())
            moves[name] = dict(move, source=name), path['tracks']
            write(ASSETS / 'clip/sword_kit' / clip.name, clip.read_bytes())
            write(DATA / 'path/sword_kit' / (name + '.json'), path)
    for group,entries in config['graphs'].items():
        g=graph('sword_kit',moves,entries,config)
        nodes=g['nodes']
        if 'forward' in nodes:
            nodes['forward']['blows'][0]['stagger']=15
        if group=='passing':
            node=nodes.pop('passing')
            node['pass']=dict(reach=2.5,behind=1.65,wide=1.5)
            # Progress on the server's detour is proportional to step length.
            # Meet on approach, cross after contact, then finish the turn.
            node['step']=[[6,0,0,0],[10,0,0,.2],[12,0,0,.65],[17,0,0,3.2]]
            node['distance']=.9
            node['face']=[9,21,24]
            node['blows'][0]['id']='passing_cut'
            nodes['pass']=node
            g['ways']=[dict(to='pass')]
        if group=='main':
            whole=nodes.pop('main')
            g['edges']['blade']=g['edges']['main_0']
            begin=0
            for label,stop,hit,to in zip(['main','rise','level','lunge'],[14,22,30,51],whole['blows'],['rise','level','lunge',None]):
                part=slice_node(whole,begin,stop,[hit])
                part['distance']=1.35
                part['blows'][0].update(stagger=5 if to else 10,knock_points=10 if to else 20)
                if to:
                    part['links']=[dict(on='light',direction=d,to=d) for d in ['air','crouch','sprint','back','left','right']]
                    part['links'][0]['to']='wheel'
                    part['links'].append(dict(on='light',to=to))
                    part['rest']=[stop,stop+3]
                nodes[label]=part
                begin=stop
        write(DATA/'graph/sword_kit'/(group+'.json'),g)
    for name,seconds in [('passing',8),('answer',10),('feint',6)]:
        write(DATA/'ability'/('passing_cut.json' if name=='passing' else name+'.json'),
              dict(sort='woven',cooldown=seconds,move='slop_combat:sword_kit/'+name))


if __name__ == '__main__':
    install()
