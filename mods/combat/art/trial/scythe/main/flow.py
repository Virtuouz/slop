"""Run under Blender with -- path/to/flow. Read the approved 80 Hz world tracks."""
from pathlib import Path
from math import dist
import json
import sys
from mathutils import Quaternion, Vector

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
from trial.hammer.steady import settle
from trial.hammer.inputs.export import transform, fit_boot, bake_rows
from kit import Motion, contacts
from trial.scythe.main.pack import PARTS, VAULT, sections
from bake import write, files_axes, mul
from kit.hammer import reach
from kit import PIXEL


def read(folder):
    frames = json.loads((folder/'world.json').read_text())
    rows = []
    for i, frame in enumerate(frames):
        if abs(frame.get('tick', i/4)-i/4) > .00001:
            raise ValueError(folder)
        src = frame['tracks'].copy()
        for s in 'rl':
            src['heel.'+s] = src['ankle.'+s]
        src.update(hammer=src['butt'], root=[0,0,0,1,0,0,0])
        row = transform(src)
        for hand, s in [('main','r'), ('off','l')]:
            x,y,z = src['palm.'+s][:3]
            row[hand][:3] = [x,z,-y]
        x,y,z = row['hips'][:3]
        row['travel'][:3] = [x,0,z]
        rows.append(row)
    return rows


def bake(name, rows, marks, boot=False):
    origin = Vector(rows[0]['travel'][:3])
    for row in rows:
        for v in row.values():
            v[:3] = Vector(v[:3])-origin
        h = row['hammer']
        axis = Quaternion((h[6],*h[3:6])) @ Vector((0,0,1))
        grip = Vector(h[:3])
        row['main'][:3] = grip + axis*(Vector(row['main'][:3])-grip).dot(axis)
        fit_boot(row)
        if name not in PARTS:
            from kit.hammer_exchange import limbs, inv, PARENT
            turns = {k: v[3:] for k,v in row.items()}
            for k, parent in PARENT.items():
                turns[k] = mul(inv(row[parent][3:]),row[k][3:])
            for key,point in limbs(turns,row["hips"][:3]).items():
                if key.endswith("_toe"):
                    row[key][:3] = point
        for hand, side, sign in [("main","r",-1),("off","l",1)]:
            shoulder = Vector(row["arm_"+side][:3])
            def model(key):
                v = Vector(row[key][:3])-shoulder
                return (v.x/PIXEL,-v.y/PIXEL,-v.z/PIXEL)
            upper,bend,_ = reach((0,0,0),model(hand),sign,model("elbow_"+side))
            row["arm_"+side][3:] = files_axes(upper)
            row["elbow_"+side][3:] = files_axes(mul(upper,bend))
    end = (len(rows)-1)/4
    plants = []
    for toe in ('right_toe','left_toe'):
        start = 0
        for i in range(1,len(rows)+1):
            point = rows[start][toe][:3]
            if i == len(rows) or dist(point,rows[i][toe][:3]) > .012:
                if point[1] < .04 and i-start >= 3:
                    plants.append((toe,start/4,(i-1)/4,'pivot'))
                start = i
    data = dict(entries=dict(catch=0), cosmetic=marks,
                spans=contacts(Motion(plants=tuple(plants)),end,0,end))
    clip = bake_rows(rows,data,boot=boot)
    art = clip['extras']['slop_support']
    art.update(sections(name) if name in PARTS else sections("forward"))
    return clip


def close(root):
    files = dict(zip(VAULT, ('sprintjump-low','sprintjump','sprintjump-falling')))
    main = read(root/'main')
    guard = main[0]
    for name,(start,_,_,spans) in PARTS.items():
        path = HERE/(name+'.gltf')
        old = json.loads(path.read_text())['extras']['slop_support']
        end = old['root'][-1][0]
        source = 'main' if name in ('reap','wheel','plant') else files.get(name,name)
        hits = json.loads((root/source/'marks.json').read_text())['swings']
        for hit in spans:
            if hit.name not in ('drag','boot') and hit.mark not in [h['contact'] for h in hits]:
                raise ValueError((name,hit.mark))
        rows = read(root/source)[int(start*4):]
        if name in ('reap','wheel'):
            rows = rows[:int((end-10)*4)+1]
            rows.extend([settle(rows[-1],guard,i/40) for i in range(1,41)])
        if len(rows) != end*4+1:
            raise ValueError((name,len(rows),end))
        for i,row in enumerate(rows):
            if name in VAULT or name=='jump':
                row['travel'][1] = max(0,min(row['hips'][1]-.6,row['left_toe'][1],row['right_toe'][1]))
            if name=='wheel':
                row['travel'][1] = max(0,.04*(i/4-3)*(12.6-i/4))
        for i in range(13):
            rows[-1-i] = settle(rows[-1-i],guard,1-i/12)
        print(name,flush=True)
        clip = bake(name,rows,old['cosmetic'],name in VAULT)
        write(path,clip)


def extra(folder,name,expected=None,start=0):
    rows = read(folder)
    swings = json.loads((folder/'marks.json').read_text())['swings']
    if expected and [s['contact'] for s in swings] != expected:
        raise ValueError(folder)
    if start:
        rows = rows[start*4:]
        swings = [{**s, **{k:s[k]-start for k in ('start','end','contact')}} for s in swings[-1:]]
    if name.endswith(('jump','rising')):
        for row in rows:
            row['travel'][1] = max(0,min(row['hips'][1]-.6,row['left_toe'][1],row['right_toe'][1]))
    clip = bake(name,rows,dict(blend_end=3))
    clip['extras']['swings'] = swings
    write(HERE/(name+'.gltf'),clip)


if __name__ == '__main__':
    root = Path(sys.argv[-1])
    if '--abilities' in sys.argv:
        for take in ('Harvest','Large','Halo','Ring'):
            extra(root/take,'scythe_'+take.lower())
    elif root.name == 'fast':
        extra(root,'close_special',[9,16.5,23.25,30,44])
    elif root.name == 'rough5':
        for take in ('Main','Forward','Back','Crouch','Jump','Sprint','SprintJump','Pendulum'):
            name = {'Main':'reap','SprintJump':'rising','Pendulum':'close_special'}.get(take,take.lower())
            print(take,flush=True)
            extra(root/take,'wide_'+name)
        # rough5 retains rough4's prefix-identical turns and all four recoveries.
        for side in ('Left','Right'):
            for i,start in enumerate((0,14,23,31),1):
                print(side,i,flush=True)
                extra(root.parent/'rough4'/(side+str(i)),'wide_'+side.lower()+('' if i==1 else str(i)),start=start)
    else:
        close(root)
