"""Blender -b -P steady.py -- path/to/steady2. Resample the 80 Hz caches on the clip clock."""
import json
from math import dist
from pathlib import Path
import sys
from mathutils import Quaternion, Vector

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from trial.hammer.inputs.export import transform, bake_rows, fit_boot
from trial.hammer.inputs.moves import MOVES, HOPS
from trial.hammer.main.pack import drawing
from trial.hammer.special import take
from kit.hammer_exchange import timeline
from bake import apply, write
from kit.hammer import HAMMER
from kit import contacts, Motion


def read(frame):
    tracks = frame['tracks'].copy()
    for side in 'rl':
        tracks['heel.'+side] = tracks['ankle.'+side]
    return transform(tracks)


def mix(a, b, u):
    row = {}
    for k, v in a.items():
        w = b[k]
        q = Quaternion((v[6], *v[3:6])).slerp(Quaternion((w[6], *w[3:6])), u)
        row[k] = [*Vector(v[:3]).lerp(Vector(w[:3]), u), q.x, q.y, q.z, q.w]
    def rotation(v):
        return Quaternion((v[6], *v[3:6]))
    for side in 'rl':
        for parent, child in [('arm_', 'elbow_'), ('leg_', 'knee_')]:
            top, joint = parent+side, child+side
            def local(frame):
                return rotation(frame[top]).inverted() @ rotation(frame[joint])
            q = rotation(row[top]) @ local(a).slerp(local(b), u)
            row[joint][3:] = [q.x, q.y, q.z, q.w]
    return row


def sample(rows, t):
    f = t*4
    i = int(f)
    return mix(rows[i], rows[min(i+1, len(rows)-1)], f-i)


def settle(row, guard, weight):
    # Share a single rest pose across takes. Preserve earned root displacement.
    target = mix(guard, guard, 0)
    for value in target.values():
        value[:3] = Vector(value[:3])+Vector(row['travel'][:3])
    return mix(row, target, weight*weight*(3-2*weight))


def ground(rows):
    # The trial mesh and Blender cage have different rim clearance. Seat the
    # lowest painted corner during the two drags, feathering into each hold.
    base = HAMMER.head[1]
    corners = [(base*x*d/2, base*(offset+y*w/2), base*z)
               for a, b, w, d, _, offset in HAMMER.parts[4:]
               for x in (-1, 1) for y in (-1, 1) for z in (a, b)]
    for i, row in enumerate(rows):
        weight = max(0, min(1, (i-164)/8, (202-i)/10), min(1, (i-252)/2, (284-i)/8))
        if weight:
            h = row['hammer']
            clearance = h[1]+min(apply(h[3:], p)[1] for p in corners)
            for k in ('hammer', 'main', 'off'):
                row[k][1] -= weight*clearance


def export(root, name, guard):
    source = 'main' if name == 'main_slam' else name
    frames = json.loads((root/source/'world.json').read_text())
    if any(abs(f['tick']-i/4) > 1e-6 for i, f in enumerate(frames)):
        raise ValueError(f'{source} must be sampled at quarter ticks')
    rows = [read(f) for f in frames]
    hits = [h['contact'] for h in json.loads((root/source/'marks.json').read_text())['swings']]
    spec = None
    if name in MOVES:
        path = HERE/'inputs'/(name+'.gltf')
        spec = json.loads(path.read_text())['extras']['events']
        if hits != [spec['danger'][2]]:
            raise ValueError(f'{name}: contact changed')
        _, _, marks = timeline(spec, (len(rows)-1)/4, float)
        node = MOVES[name][0]
        if node in HOPS:
            start, land = HOPS[node]
            for i, row in enumerate(rows):
                row['travel'][1] = max(0, .04*(i/4-start)*(land-i/4))
        if name == 'jump':
            for row in rows:
                row['travel'][1] = max(0, min(1.25, row['hips'][1]-.60,
                    row['right_toe'][1], row['left_toe'][1]))
        if name == 'sprintjump':
            for row in rows:
                row['travel'][1] = max(0, row['travel'][1])
    else:
        path = HERE/source/(name+'.gltf')
        move, _, marks = take.drawing() if name == 'special' else drawing(name)
        expected = [8, 32/1.5, 62/1.5] if source == 'main' else [
            tick / take.SPEED for _, _, tick in (*take.LAPS, (113, 117, 115))]
        if any(abs(a-b) > 1e-6 for a,b in zip(hits, expected, strict=True)):
            raise ValueError(f'{name}: contact changed')
        offset = 43 if name == 'main_slam' else 0
        end = move.keys[-1].tick
        keys = [sample(rows, i/6) for i in range(4*end+1+offset*4)]
        if source == 'main':
            ground(keys)
            # Interpolation through the trailing key at 28.75 slows the
            # beginning of the drag. Match the next interval's incoming speed.
            for k in ('hammer', 'main', 'off'):
                keys[172][k][2] = 2*keys[173][k][2]-keys[174][k][2]
        keys = keys[4*offset:]
        if name == 'special':
            for i in range(12):
                keys[i] = settle(keys[i], guard, 1-i/12)
        if name != 'main':
            for i in range(16):
                keys[-1-i] = settle(keys[-1-i], guard, 1-i/16)
        # If no second tap comes, unwind into guard instead of starting the slam.
        if name == 'main':
            for i in range(193, len(keys)):
                u = (i-192)/(len(keys)-193)
                guard = mix(rows[0], rows[0], 0)
                for v in guard.values():
                    v[2] += .77
                keys[i] = mix(keys[192], guard, u*u*(3-2*u))
        rows = keys
    boots = []
    origin = rows[0]['travel'][:3]
    for row in rows:
        hammer = row['hammer']
        axis = Quaternion((hammer[6], *hammer[3:6])) @ Vector((0, 0, 1))
        grip = Vector(hammer[:3])
        row['main'][:3] = grip + axis * (Vector(row['main'][:3])-grip).dot(axis)
        for v in row.values():
            v[:3] = Vector(v[:3])-Vector(origin)
        boots.append({})
        fit_boot(row, fitted=boots[-1])
    plants = []
    for toe in ('right_toe', 'left_toe'):
        # A plant belongs to the fitted block boot. Require a full tick of
        # support and let the foot roll away before another pickup.
        points = [p[toe[0]] for p in boots]
        start = 0
        available = 0
        for i in range(1, len(points)+1):
            if i == len(points) or dist(points[i-1], points[i]) > .002:
                stop = next((j for j in range(start, i)
                             if dist(points[start], points[j]) > .010), i)
                # Allow two ticks to unload a redirected stride. Quarter-tick
                # gaps on a rolling boot must not break and remake the anchor.
                first = max(start, available)
                if points[start].y < .04 and stop-first >= 5:
                    plants.append((toe, first/4, (stop-1)/4, 'pivot'))
                    available = stop-1+8
                start = i
    end = (len(rows)-1)/4
    marks['spans'] = contacts(Motion(plants=tuple(plants)), end, 0, end)
    if spec:
        spec['supports'] = plants
    clip = bake_rows(rows, marks)
    if spec:
        clip['extras']['events'] = spec
    write(path, clip)


if __name__ == '__main__':
    root = Path(sys.argv[-1])
    guard = read(json.loads((root/'main/world.json').read_text())[0])
    for name in ['main', 'main_slam', 'special', *MOVES]:
        print(name, flush=True)
        export(root, name, guard)
