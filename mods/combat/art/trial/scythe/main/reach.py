"""Historical f0e15da77 spacing model. For current travel run server_reach.py. One moving box, no combat reactions."""
from bisect import bisect_right
from functools import lru_cache
from math import hypot, dist, sin, cos, atan2
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[3]))
from bake import apply
from kit.haft import slerp
from kit.interchange import same_side

DATA = Path('build/sketch/scythe_main/set/data/sketch/slop_combat')
GRAPH = json.loads((DATA/'graph/scythe.json').read_text())
NODES = GRAPH['nodes']
RATE = 32


def sample(keys, t):
    i = bisect_right(keys, t, key=lambda row: row[0])
    if not i or i == len(keys):
        return keys[-1 if i else 0][1:]
    a, b = keys[i-1], keys[i]
    u = (t-a[0])/(b[0]-a[0])
    result = [x+u*(y-x) for x, y in zip(a[1:4], b[1:4])]
    if len(a) == 8:
        result.extend(slerp(a[4:], same_side(a[4:], b[4:]), u))
    return result


@lru_cache(None)
def tracks(name):
    return json.loads((DATA/'path'/(name+'.json')).read_text())['tracks']


def point(pose, v):
    return tuple(a+b for a, b in zip(pose, apply(pose[3:], v)))


@lru_cache(None)
def frame(name, i):
    t = i/RATE
    n = NODES[name]
    live = []
    for hit in n['blows']:
        if hit['at'][0] <= t < hit['at'][1]:
            pose = sample(tracks(name)[hit['track']], t)
            live.append((hit['id'], [point(pose, v) for v in GRAPH['edges'][hit['edge']]],
                         hit['radius']+1/64))
    x, _, z = sample(n['step'], t)
    return x, sample(n.get('lift', [[0, 0]]), t)[0], z, live


def touches(a, b, x, y, z, radius):
    ax, ay, az = a[0]+x, a[1]+y, a[2]+z
    dx, dy, dz = (q-p for p, q in zip(a, b))
    def gap(t):
        return (max(0, abs(ax+t*dx)-.3)**2 + max(0, abs(az+t*dz)-.3)**2
                + max(0, abs(ay+t*dy-.975)-.975)**2)
    lo, hi = 0, 1
    for _ in range(12):
        u, v = (2*lo+hi)/3, (lo+2*hi)/3
        if gap(u) < gap(v):
            hi = v
        else:
            lo = u
    return gap((lo+hi)/2) <= radius**2


def route(names, gap, speed):
    x = z = tx = 0
    tz = gap
    hits = []
    for name in names:
        node = NODES[name]
        orbit = name in ('left','right')
        scale = gap/1.47 if orbit and gap <= 2.6 else 1
        px = pz = 0
        end = dict(reap=16, wheel=19.25).get(name, node['ticks'])
        for i in range(round(end*RATE)+1):
            a, y, b, live = frame(name, i)
            dx, dz = (a-px)*scale, (b-pz)*scale
            px, pz = a, b
            if name == 'sprint':
                angle = atan2(.94, max(1.5, gap))
                dx, dz = dx*cos(angle)+dz*sin(angle), dz*cos(angle)-dx*sin(angle)
            if node['distance'] and abs(tx-x) <= .8 and tz > z:
                dz = min(dz, max(0, tz-z-node['distance']-.3))
            if abs(x+dx-tx) < .7 and abs(z+dz-tz) < .7 and y < 1.8:
                if abs(x-tx) >= .7:
                    dx = 0
                else:
                    dz = 0
            x += dx
            z += dz
            r = hypot(x-tx, z-tz)
            if speed and i and r > .7:
                step = min(speed/RATE, r-.7)/r
                tx += step*(x-tx)
                tz += step*(z-tz)
            for key, line, radius in live:
                if key not in hits and any(touches(p, q, x-tx, y, z-tz, radius)
                                           for p, q in zip(line, line[1:])):
                    hits.append(key)
    return hits


def thrust(frames=None):
    def centre(i):
        # The speed window crosses the handoff. The wheel's unused tail
        # returns to carry and is not part of the three-press attack.
        name, t = ('wheel', i/4-16) if i/4 <= 35.25 else ('plant', i/4-35.25)
        origin = sample(NODES[name]['step'], t)
        if name == 'plant':
            origin = [x+y for x,y in zip(origin, sample(NODES['wheel']['step'],19.25))]
        head = point(sample(tracks(name)['main'], t), (0,.315206,2.167081))
        return [a+b for a,b in zip(origin,head)]
    marks = json.loads(Path('build/take/marks.json').read_text())['swings'][4]
    times = range(round(marks['start']*4), round(marks['end']*4)+1)
    def speed(fn):
        return round(sum(20*dist(fn(i-2), fn(i+2)) for i in times)/len(times), 3)
    print('Packed thrust', speed(centre), file=sys.stderr)
    if frames:
        from trial.scythe.main.films import sample as interpolate, OFFSET
        stamps = [r['clipTick']+OFFSET[r['node']] for r in frames
                  if r.get('node') in OFFSET and 'right_across' in r.get('body', {})]
        captured = [(t, centre(t*4)) for t in stamps]
        print('Packed thrust sampled at client times', speed(lambda i:interpolate(captured, i/4)), file=sys.stderr)


if __name__ == '__main__':
    thrust()
    print('| Move |'+'|'.join(str(i/4) for i in range(6,17))+'|')
    print('|---|'+'---|'*11)
    for names in [['reap','wheel','plant']]+[[k] for k in list(NODES)[3:]]:
        hits = [h['id'] for n in names for h in NODES[n]['blows']]
        masks = []
        for i in range(6,17):
            cells = []
            for speed in (0, .114):
                result = route(names, i/4, speed)
                cells.append(''.join(str(j+1) for j,k in enumerate(hits) if k in result) or '–')
            masks.append('/'.join(cells))
        print('| '+('main' if len(names)>1 else names[0])+' |'+'|'.join(masks)+'|', flush=True)
