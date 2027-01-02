"""Run after editing weapon.json. LivePass owns damage, so graph hurt is unavailable."""
from pathlib import Path
import json,sys,math,tarfile
folder=Path(__file__).resolve().parent
sys.path.insert(0,str(folder.parents[1]))
from install import install,DATA,ASSETS,WEAPONS,write
# The accepted [27,28) stationary hold is already in the source package.
install(folder)
entry = WEAPONS/'weapon_entries/chain_blade.json'
row = json.loads(entry.read_text())
write(entry, dict(parts=row.pop('parts'), combat_tab=True, **row))
write(ASSETS/'windows/chain_blade/main.json',
      {"*":{"lead":0,"buffer":1,"late":0}})
with tarfile.open(folder/'game/drawings.tar.xz', 'r|xz') as source:
    drawings = {f.name:source.extractfile(f).read() for f in source if f.isfile()}
file=DATA/'graph/chain_blade/main.json'
graph=json.loads(file.read_text())
graph["keep"]=0  # Only a press at the catch continues the phrase.
for node in graph['nodes'].values():
    for link in node.get('links',[]):
        link.pop('if',None)
write(file,graph)

# The package joint's -Z is the point. The loose-item renderer reads +Z.
# Rotate about local X without changing the pivot, animation or hit samples.
for group in ('main','special'):
    file=DATA/f'graph/chain_blade/{group}.json'
    graph=json.loads(file.read_text())
    for node in graph['nodes'].values():
        if not node['blows']:
            continue
        path=DATA/'path'/(node['clip'].split(':')[1]+'.json')
        data=json.loads(path.read_text())
        tracks=data['tracks']
        start=node.get('from',0)
        # The grip separates before the first full link clears the hand.
        # Include the two exact hand coincidences at the edges of flight.
        clip=node['clip'].split('/')[-1]
        if clip.startswith('t'): clip='T'+clip[1:]
        samples=json.loads(drawings[clip+'.world.json'])
        active=[r['tick']-start for r in samples if start<=r['tick']<=start+node['ticks']
                and math.dist(r['tracks']['blade'][:3],r['tracks']['wrist.r'][:3]) > .0001]
        if not active:
            continue
        tracks['released']=[[t,x,y,z,w,k,-j,-i] for t,x,y,z,i,j,k,w in tracks['main']]
        write(path,data)
        node['throw']=dict(track='released',hand='main',leave=max(0,min(active)-.25),back=min(node['ticks'],max(active)+.25))
    write(file,graph)

# The normal span still joins left palm to pommel. On two close cuts the
# free end whips off the left hand at the outside rank, below the steel.
file=DATA/'path/chain_blade/near.json'
data=json.loads(file.read_text())
tr=data['tracks']
for i,(t,*_) in enumerate(tr['chain_length']):
    tr['chain_guide'][i]=tr['chain_start'][i].copy()
    length=tr['chain_length'][i]
    length[1:3]=[0,length[1]]
    for first,last in [(5,15),(35,46)]:
        if first<t<last:
            u=(t-first)/(last-first)
            w=math.sin(math.pi*u)**2
            x,y,z=tr['chain_guide'][i][1:4]
            a=3.8*(u-.55)+1.6
            head=[x+1.65*w*math.sin(a),y-.52*w,z+1.65*w*math.cos(a)]
            tr['chain_start'][i][1:4]=head
            length[1]=math.dist((x,y,z),head)*(1+.18*(1-w)**2)
write(file,data)
