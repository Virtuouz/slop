"""Measure the review take, including planted toe drift against the drawing."""
import json
import math
from pathlib import Path
import sys

if '--polish' in sys.argv:
    here = Path(__file__).resolve().parent
    sys.path[:0] = [str(here), str(here.parents[1] / 'main')]
    import take
    sys.path.insert(0, str(here.parents[1] / "main"))
    from polish import clock, revise
    if "--second" in sys.argv:
        from second import clock, revise
    moves = {}
    revise(moves)
else:
    from poses import moves

    def clock(name, t):
        return t


def heading(q):
    w, x, y, z = q[3:]
    return math.degrees(math.atan2(2 * (w * z + x * y), 1 - 2 * (y * y + z * z)))


def check(folder, move):
    keys, left, right, _ = move
    rows = [r['tracks'] for r in json.loads((folder / 'world.json').read_text())]
    hit = json.loads((folder / 'marks.json').read_text())['swings'][0]['contact']
    assert len(rows) == keys[-1][0] * 4 + 1
    assert all(r['Target'] == rows[0]['Target'] for r in rows[:round(hit * 4) + 1])
    assert all(a['Target'][1] >= b['Target'][1] for a, b in zip(rows, rows[1:]))
    speeds = {i / 4: 20 * math.dist(rows[i - 2]['centre'][:3], rows[i + 2]['centre'][:3])
              for i in range(2, len(rows) - 2)}
    drift = twist = miss = 0
    for side, path in [('l', left), ('r', right)]:
        for a, b in zip(path, path[1:]):
            if a[3] or b[3]:
                continue
            assert math.dist(a[1:], b[1:]) < 1e-6
            for i, row in enumerate(rows):
                if not a[0] <= clock(folder.name, i / 4) <= b[0]:
                    continue
                boot = row['toe.' + side]
                drift = max(drift, math.dist(boot[:3], (a[1], -a[2], 0)))
                twist = max(twist, abs((heading(boot) - heading(row['hips']) + 180) % 360 - 180))
        for row in rows:
            miss = max(miss, math.dist(row['wrist.' + side][:3], row['socket.' + side][:3]))
    print(folder.name, len(keys), 'poses', keys[-1][0], 'ticks', hit, 'contact',
          f'{speeds[hit]:.1f} at hit, {max(speeds.values()):.1f} peak',
          f'{drift:.6f} drift, {twist:.1f} twist, {miss:.6f} grip error')
    assert drift < .001 and twist <= 75 and miss < .001
    assert 24 <= speeds[hit] <= 32 and max(speeds.values()) <= 32


for name, move in moves.items():
    check(Path(sys.argv[-1]) / name, move)


def check_master(folder):
    import bpy
    from mathutils import Vector
    from review import boxes, shapes, overlap

    scene = bpy.context.scene
    index = json.loads((folder / 'index.json').read_text())
    haft = [part for part in shapes('hammer') if part[0].z < 1]
    armour = {name: list(shapes(name)) for name in (
        'hips', 'waist', 'chest', 'head', 'arm.l', 'arm.r', 'leg.l', 'leg.r', 'ankle.l', 'ankle.r')}
    assert haft and all(armour.values())

    def pose(key):
        obj = scene.objects[key]
        return [*obj.location, *obj.rotation_quaternion.normalized()]

    for name, (start, keys) in index.items():
        gap = 1
        last = None
        for i in range(2 * keys[-1] - 1):
            scene.frame_set(start + i // 2, subframe=(i % 2) / 2)
            parts = boxes(pose('hammer'), haft)
            for key, plates in armour.items():
                assert not any(overlap(a, b) for a in parts for b in boxes(pose(key), plates)), (name, i / 8, key)
            chest = scene.objects['chest'].rotation_quaternion.normalized()
            spread = scene.objects['elbow.l'].location - scene.objects['elbow.r'].location
            gap = min(gap, spread.dot(chest @ Vector((1, 0, 0))))
            hand = scene.objects['wrist.r'].rotation_quaternion.normalized()
            if last is not None:
                assert abs(last.dot(hand)) > .95, (name, i / 8)
            last = hand
        print(name, 'clear, minimum elbow spacing across chest', round(gap, 3))
        assert gap > 0


if '--polish' in sys.argv:
    check_master(Path(sys.argv[-1]))
