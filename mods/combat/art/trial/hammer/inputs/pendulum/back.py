"""Two rear inputs on the Pendulum stage. See BACK.md."""
import sys
import json
import math
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import draw as stage
from draw import rig, Z, v, sample, fold, CORNERS, out
from poses import carry, L, R

drag = [
    carry,
    (3, -.09, .01, .39, -38, -66, 36, -16, -161, 4, .34, -.18, .07),
    (6, -.05, .11, .55, -16, -44, 8, -28, -159, 36, .36, .08, -.04),
    (8, .02, .16, .62, -9, -24, -31, -23, -171, 73, .32, .34, -.12),
    (10, .07, .20, .57, -18, -11, -22, -10, -180, 127, .39, .31, -.11),
    (11.5, .10, .23, .44, -25, 2, 15, 5, -180, 177, .46, .04, -.05),
    (13, .12, .22, .30, -27, 5, 68, 10, -180, 201, .31, -.19, .18),
    (15, .07, .04, .31, -32, 0, 56, 0, -180, 201, .34, -.17, .02),
    (17, -.08, -.26, .40, -40, -7, 15, -9, -180, 199, .46, -.11, -.34),
    (19, -.16, -.48, .36, -36, -6, -6, -8, -180, 197, .48, -.08, -.41),
    (22, -.02, -.88, .49, 3, 12, 17, 12, -180, 200, .42, -.13, -.36),
    (25, .13, -1.26, .32, 21, 3, -8, 8, -180, 198, .50, -.11, -.42),
    (29, -.13, -1.83, .44, -27, -23, 4, -13, -180, 194, .42, -.12, -.31),
    (35, -.07, -2.12, .33, -41, -38, 31, -16, -180, 196, .34, -.19, -.12)]
drag_feet = (
    [(0, *L), (3, *L), (5, .42, .35, .21), (8, .33, .51, 0), (17, .33, .51, 0),
     (20, .39, -.44, .22), (23, .24, -1.28, 0), (28, .24, -1.28, 0), (31, .41, -1.59, .17), (34, .29, -1.85, 0)],
    [(0, *R), (13, *R), (16, -.34, -.35, .19), (18, -.23, -.67, 0), (23, -.23, -.67, 0),
     (26, -.39, -1.4, .25), (29, -.32, -2.16, 0)])
shove = [
    carry,
    (2, -.05, .03, .42, -31, -65, 35, 4, -161, -3, .31, -.16, .14),
    (4, .14, .21, .39, -27, -48, 42, 16, -135, 0, .32, -.09, .4),
    (6, .44, .41, .50, -15, -27, 28, 8, -107, 2, .37, .0, .69),
    (8, .59, .53, .52, -13, -9, 24, 1, -92, 1, .37, .03, .86),
    (9, .61, .59, .50, -18, 0, 26, 0, -90, 0, .37, .04, .935),
    (11, .67, .63, .28, -32, -5, 57, 0, -90, 0, .30, .16, .935),
    (12.25, .64, .88, .55, -12, 0, 40, 0, -90, 0, .52, .01, .935),
    (14, .56, .6, .61, -11, 9, 8, 12, -87, 12, .51, -.12, .66),
    (17, .28, -.09, .64, -31, -14, -39, 21, -77, 24, .39, -.13, .28),
    (20, -.04, -.71, .48, -52, -45, -26, -10, -64, 2, .44, -.18, .04),
    (23, -.09, -1.09, .28, -42, -55, 24, -27, -69, -13, .37, -.21, -.18),
    (27, .04, -1.13, .36, -24, -43, 41, -14, -101, -11, .42, -.11, -.24),
    (32, 0, -1.08, .40, -33, -57, 28, 4, -132, -7, .39, -.13, -.14)]
shove_feet = (
    [(0, *L), (2, *L), (4, .58, .52, .22), (6, .86, .92, 0), (13, .86, .92, 0),
     (18, .43, -.13, .22), (21, .33, -.62, 0)],
    [(0, *R), (4, *R), (6, .09, .18, .18), (8, .39, .54, 0), (12.25, .39, .54, 0),
     (16, -.33, -.29, .32), (19, -.34, -1.02, 0), (22, -.34, -1.02, 0), (24, -.41, -1.24, .13), (27, -.31, -1.46, 0)])


def brisk(keys):
    return [(round(17 + (t - 17) * 2 / 3, 2) if t > 17 else t, *row) for t, *row in keys]


drag = brisk(drag)
drag_feet = tuple(map(brisk, drag_feet))
stage.moves = dict(A=(drag, drag_feet), B=(shove, shove_feet))
stage.balance = dict.fromkeys(stage.moves, [(0, 0, 1, 0, 0), (35, 0, 1, 0, 0)])


def constrain(name, t, prev, shoulders, guide, origin, q, right, left):
    if name == 'A' and t > 11.5:
        weight, = sample([(11, 0), (13, 1)], t)
        advance, = sample(brisk([(0, 1.94), (17, 1.94), (18, 1.82), (21, 1.30), (23, 1.01),
                                 (26, .52), (29, .04), (32, -.42), (35, -.63)]), t)
        guide.x = sum(p.x for p in shoulders.values()) * .5
        centre = v(0, advance, .42)
        for _ in range(6):
            direction = (centre - guide).normalized()
            axis = (q @ Z).lerp(direction, weight).normalized()
            rot = (prev @ Z).rotation_difference(axis) @ prev
            centre.z = rig.CENTER * axis.z - min((rot @ p).z for p in CORNERS)
        mid = rig.CENTER - (centre - guide).length
        near = []
        for sign in (-1, 1):
            line = centre - shoulders[sign]
            depth = line.dot(axis)
            near.append(rig.CENTER - depth + math.sqrt(max(0, .52**2 -
                        (line - axis * depth).length_squared)) + sign * .1)
        mid = max(-.52, min(mid, *near))
        target = centre - axis * rig.CENTER
        origin = origin.lerp(target, weight)
        q = rot
        right += weight * (mid + .1 - right)
        left += weight * (mid - .1 - left)
    if name == 'B':
        weight, = sample([(0, 0), (5, 0), (9, 1), (12.25, 1), (13.8, 0)], t)
        push, = sample([(0, 0), (11, 0), (12.25, .40), (16, 1.81)], min(12.25, t))
        centre = v(0, 1.099 + push, 1.05)
        origin = origin.lerp(centre - q @ rig.PATCH['centre'], weight)
        left += weight * (.47 - left)
        axis = q @ Z
        span = (right - left) / 2
        centre_grip = origin + axis * (right - span)
        origin = stage.midpoint(centre_grip, axis, span, shoulders, False) - axis * (right - span)
    return origin, q, right, left


out.mkdir(exist_ok=True, parents=True)
for name, (body, feet) in stage.moves.items():
    rows = []
    q = None
    length = int(body[-1][0])
    for i in range(length * 4 + 1):
        row, q = stage.pose(name, i / 4, q, constrain)
        rows.append(row)
    distance = 2.25 if name == 'A' else 2
    hit = stage.contact(rows, distance)
    print(name, hit)
    for i, row in enumerate(rows):
        t = i / 4
        if name == 'A':
            d, z, angle = sample([(0, 0, 0, 0), (hit, 0, 0, 0), (hit + 2, .41, .08, 33),
                                 (hit + 6, .75, 0, 9), (hit + 10, .81, 0, 0)], t)
        else:
            d, z, angle = sample([(0, 0, 0, 0), (11, 0, 0, 0), (12.25, .40, 0, 0), (16, 1.81, .83, 29),
                                  (19, 2.98, 1.14, 56), (23, 4.19, .51, 82), (24, 4.4, .22, 90),
                                  (25, 4.49, .31, 85), (27, 4.6, .22, 90)], t)
        row['Target'] = [0, -distance - d, z, *fold(angle)]
        if i % 4 == 0:
            speed = math.dist(rows[max(i - 2, 0)]['centre'][:3],
                              rows[min(len(rows) - 1, i + 2)]['centre'][:3]) * 20
            print(t, round(speed, 1), *[','.join(str(round(x, 2)) for x in row[k][:3]) for k in ['centre', 'hips']],
                  *[round(math.dist(row['socket.' + s][:3], row['wrist.' + s][:3]), 2) for s in 'rl'])
    stage.takes[name] = rows
    folder = out / name
    folder.mkdir(exist_ok=True)
    marks = dict(poses=[p[0] for p in body], ends=[[0, 0], [length, length]], pins=[[12.5, 17]] if name == 'A' else [[9, 11]],
                 swings=[dict(name=name, start=8 if name == 'A' else 5, contact=hit, end=13, stops_on_hit=True)])
    (folder / 'marks.json').write_text(json.dumps(marks, indent=2))
    (folder /
     'world.json').write_text(json.dumps([dict(frame=i, tracks=row) for i, row in enumerate(rows)]))
# Grow a fixed furrow from the grounded cap.
cut = rig.node('Furrow')
rig.box(cut, (0, .5, 0), (.16, 1, .012), (.042, .024, .014))
for x in (-.1, .1):
    rig.box(cut, (x, .5, 0), (.04, 1, .04), (.26, .16, .09))
cut.location = (-.68, -1.88, .014)
fore = stage.takes['A']
for i, row in enumerate(fore):
    cut.scale = (1, max(0, row['centre'][1] + 1.94) if i >= 68 else 0, 1)
    cut.keyframe_insert('scale', frame=i * 3)
cut.scale = (0, 0, 0)
cut.keyframe_insert('scale', frame=len(fore) * 3)
if 'measure' not in sys.argv:
    stage.bake()
