"""Reduce the approved eye and polish reviews to the tracks used by the trial."""
import json
from pathlib import Path
import sys
from math import sqrt

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[2]))
from bake import apply, mul, files_axes, bake
from kit import PIXEL
from kit.hammer_exchange import JOINTS, OPTIONAL, PARENT, inv
from kit.interchange import tracks, buffer, sample, same_side


def reduce(polish, shaft):
    result = {}
    for name in ('main', 'single'):
        rows = json.loads((shaft/(name+'.json')).read_text())['joints']
        hands = []
        for drum, right, left, front, rear in rows:
            row = {}
            for side, arm, fist in [('r', right, front), ('l', left, rear)]:
                q = mul((0, 1, 0, 0), (*drum[4:], drum[3]))
                p = [-fist[0], fist[1], -fist[2]]
                axis = apply((*arm[4:], arm[3]), (0, 0, 1.09))
                row['hand_'+side] = [*p, *q]
                row['elbow_'+side] = [p[0]+axis[0], p[1]-axis[1], p[2]+axis[2], *mul((0, 1, 0, 0), (*fist[4:], fist[3]))]
            hands.append(row)
        result[name] = hands
    axis = (-sqrt(.5), 0, 0, sqrt(.5))
    for way in ('forward', 'back', 'left', 'right'):
        poses = []
        for frame in json.loads((polish/way/'world.json').read_text()):
            src = frame['tracks']
            row = {}
            rotations = {}
            for key in [*JOINTS, *OPTIONAL]:
                p = src[key.replace('_', '.')]
                q = mul(axis, mul((*p[4:], p[3]), inv(axis)))
                rotations[key] = q
                if key in PARENT:
                    q = mul(inv(rotations[PARENT[key]]), q)
                q = files_axes(q)
                row[key] = list(q)
                if key == 'hips':
                    pos = [(x-y)/(16*PIXEL) for x,y in zip(p, src['root'])]
                    row[key] = [pos[0], pos[2], -pos[1], *q]
            poses.append(row)
        result[way] = poses
    with (HERE/'poses.json').open('w') as out:
        json.dump({k:[{n:[round(x,7) for x in v] for n,v in row.items()} for row in rows]
                   for k,rows in result.items()}, out, separators=(',', ':'))


def attach(source, name, samples, way=None):
    body = tracks(source, buffer(source), source['animations'][0])
    end = 62 if name == 'main' else 41
    offset = 0 if name == 'main' else 43
    last = {}
    def pose(rows, t):
        f = min(len(rows)-1, (t+offset)*4/1.5)
        i = int(f)
        result = {}
        for k,a in rows[i].items():
            b = rows[min(i+1,len(rows)-1)][k]
            q = sample(([0,1], [a[-4:],b[-4:]], None), f-i, True)
            q = last[k] = same_side(last.get(k,q),q)
            result[k] = (q, [x+(y-x)*(f-i) for x,y in zip(a[:3],b[:3])]) if len(a)==7 else q
        return result

    def base(t):
        row = {}
        for k, channel in body:
            if channel == 'rotation':
                q = files_axes(body[k,channel][1][round(t*4)])
                pos = body.get((k,'translation'))
                row[k] = (q,pos[1][round(t*4)]) if pos else q
        if way and (offset or t <= 43):
            # Only borrow the stepping legs. Keep the new guard, arms and shaft.
            stride = pose(samples[way], t)
            u = min(1, (t+offset)/6, (end-t)/6 if offset else (43-t)/6)
            for k in ('leg_r', 'knee_r', 'leg_l', 'knee_l'):
                row[k] = sample(([0,1], [row[k], stride[k]], None), u*u*(3-2*u), True)
        return row

    def eye(t):
        return pose(samples['main' if offset else 'single'],t)

    art = source['extras']['slop_support']
    clip = bake(end, base, None if way else eye, support=None if way else lambda times: art)
    if not way and 'slop_joints' in source['extras']:
        clip['extras']['slop_joints'] = source['extras']['slop_joints']
    return clip


if __name__ == '__main__':
    reduce(*map(Path,sys.argv[1:]))
