"""Bake the played quarter-tick tracks and server clock from round seven."""
import csv
import json
import math
import struct
import sys
from pathlib import Path

source = Path(sys.argv[1])
src = Path(__file__).resolve().parents[3] / 'src'
tracks = 'hips chest waist head arm.r elbow.r wrist.r leg.r knee.r ankle.r blade arm.l elbow.l wrist.l leg.l knee.l ankle.l centre'.split()
clips = {}
contacts = {}
with (source/'contacts.tsv').open() as table:
    for row in csv.DictReader(table, delimiter='\t'):
        contacts.setdefault(row['take'], []).append(float(row['R7 tick']))
for name in sorted(contacts):
    folder = source/'Full'/name
    marks = json.loads((folder/'marks.json').read_text())
    assert contacts[name] == [s['contact'] for s in marks['swings']]
    clips[name] = json.loads((folder/'world.json').read_text())

def excerpt(name, parent, start, end, event):
    clips[name] = clips[parent][round(start*4):round(end*4)+1]
    contacts[name] = [contacts[parent][event]-start]

for i, (name, start, end) in enumerate([
        ('Falling-Cut', 0, 12.5), ('Backhand', 10, 22.5),
        ('High-Thrust', 20, 32.5), ('Step-Bash', 28.75, 46.25)]):
    excerpt(name, 'Main', start, end, i)
for side in ('Forward', 'Left', 'Right', 'Back'):
    parent = 'Deflect-'+side
    excerpt('Parry-'+side, parent, 0, 17.5, 0)
    excerpt('Counter-'+side, parent, 17.5, clips[parent][-1]['tick'], 1)

assert len(clips) == 35
with (src/'main/resources/knight.properties').open('w') as table:
    for name, times in contacts.items():
        print(name+'='+','.join(map(str,times)), file=table)
with (src/'client/resources/knight.bin').open('wb') as out:
    for name, rows in clips.items():
        out.write(struct.pack('>H',len(name))+name.encode()+struct.pack('>H',len(rows)))
        for row in rows:
            data = row['tracks']
            root = [*data['hips'][:2], 0]
            for side in 'rl':
                for a,b,length in [('leg','knee',.3515625),('knee','ankle',.2783203125),
                                   ('arm','elbow',.24158824),('elbow','wrist',.29296875)]:
                    d = math.dist(data[a+'.'+side][:3],data[b+'.'+side][:3])
                    assert abs(d-length)<.00001,(name,row['tick'],side,a,d)
            for key in tracks:
                x,y,z = [a-b for a,b in zip(data[key],root)]
                out.write(struct.pack('>fff',x,z,-y))
            out.write(struct.pack('>fff',root[0],0,-root[1]))
            for key in ('head','chest','blade','centre','ankle.r','ankle.l','arm.r','elbow.r','leg.r','knee.r','arm.l','elbow.l','leg.l','knee.l'):
                w,x,y,z = data[key][3:]
                out.write(struct.pack('>ffff',x,z,-y,w))

# Graph ticks are divided by Ask.tempo in Run. Undo only the nominal .8 here.
data = src/'main/resources/data/slop_combat/slop_combat'
nodes = {}
names = ['fall','rim','thrust','bash']
starts = [0,10,20,28.75,46.25]
for i,name in enumerate(names):
    start,end = starts[i:i+2]
    at = (contacts['Main'][i]-start)*.8
    length = (end-start)*.8
    nodes[name] = dict(ticks=length, clip='slop_combat:knight', **{'from':start*.8},
        turn=[[0,3,20]], blows=[dict(id=name, at=[at, min(length,at+1.5)],
        track='main' if i%2==0 else 'off', edge='blade' if i%2==0 else 'boss',
        radius=.1 if i%2==0 else .38, damage=[.75,.65,1.5,.85][i], stagger=5)])
    if i<3:
        nodes[name]['links']=[dict(on='light',to=names[i+1])]
    rows=clips['Main'][round(start*4):round(end*4)+1]
    nodes[name]['step']=[[round(j*.2,3),0,0,round(rows[0]['tracks']['hips'][1]-row['tracks']['hips'][1],5)]
                         for j,row in enumerate(rows) if j%5==0 or j==len(rows)-1]
graph=dict(ways=[dict(to='fall')],edges=dict(blade=[[0,.2,0],[0,.65,0],[0,1.17,0]],
            boss=[[0,-.3,.1],[0,.3,.1]]),nodes=nodes)
paths={}
for key,track in [('main','blade'),('off','centre')]:
    paths[key]=[]
    for row in clips['Main']:
        d=row['tracks']
        x,y,z,w,i,j,k=d[track]
        paths[key].append([round(n,6) for n in
            [row['tick']*.8,x-d['hips'][0],z,d['hips'][1]-y,i,k,-j,w]])
for folder,obj in [('graph',graph),('path',dict(tracks=paths))]:
    (data/folder/'knight.json').write_text(json.dumps(obj,separators=(',',':')).replace('],[','],\n[')+'\n')
