"""Blender performance and paired controls. See POLISH.md."""
import json
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import draw as d
from draw import rig, out, Z, sample, v, fold, Quaternion, Vector
from review import shapes, boxes, overlap
from poses import carry, L, R, jump
from clearance import fit, guards

back = [
    carry,
    (1.5, -.06, .04, .41, -41, -69, 33, 6, -163, -3, .30, -.16, .14),
    (3, .14, .20, .36, -24, -53, 43, 19, -137, 1, .33, -.09, .38),
    (5, .53, .37, .52, -14, -31, 25, 13, -112, 4, .41, -.01, .56),
    (7, .84, .42, .56, -19, -16, 26, 6, -95, 1, .41, .01, .62),
    (8, .97, .43, .49, -26, -9, 25, 1, -90, 0, .39, .06, .67),
    (9.5, 1.02, .46, .28, -34, -8, 40, -6, -90, 0, .34, .15, .68),
    (10.75, .98, .74, .55, -15, -2, 28, -4, -90, 0, .5, .05, .68),
    (12, .89, .62, .60, -8, 5, 13, 9, -86, 5, .46, -.08, .50),
    (14, .77, .13, .56, -24, -8, -17, 14, -74, 4, .40, -.28, .24),
    (16, .59, -.46, .41, -38, -25, 15, -9, -58, -10, .39, -.34, .08),
    (18, .32, -.93, .26, -47, -56, 66, -27, -73, -16, .39, -.23, -.12),
    (19.5, .21, -1.06, .28, -48, -72, 78, -24, -100, -11, .39, -.14, -.16),
    (22, .29, -1.18, .42, -25, -71, 39, -11, -139, 1, .38, -.07, -.08),
    (25, .28, -1.18, *carry[3:])]
steps = (
    [(0, *L), (1.5, *L), (4, .74, .52, .28), (6, 1.21, .93, 0), (11, 1.21, .93, 0),
     (14, 1.17, .31, .27), (17, .87, -.59, 0), (20, .87, -.59, 0), (22, .66, -.79, .15), (24, .48, -.96, 0)],
    [(0, *R), (3, *R), (5, .25, .18, .24), (7, .73, .54, 0), (10.75, .73, .54, 0),
     (13, .36, -.10, .30), (16, .10, -.91, 0), (18, .10, -.91, 0), (20, -.05, -1.23, .16), (22, .06, -1.25, 0)])

wheel = [
    *jump[:3],
    (5.5, -.11, .18, 1.26, -7, -18, 54, -24, -154, -19, .31, -.22, .29, 5),
    (6.5, -.08, .39, 1.60, 0, -15, 65, -19, -151, -30, .34, -.17, .42, 39),
    (8, .07, .73, 1.92, 0, -7, 53, -9, -158, -26, .33, -.16, .50, 124),
    (9.5, .13, 1.08, 2.02, 0, 26, 38, -3, -167, 7, .34, -.09, .52, 215),
    (11, .07, .91, 1.92, -5, 52, 17, -11, -173, 66, .39, .05, .44, 296),
    (12.5, .01, .68, 1.65, -16, 60, 6, -8, -181, 126, .44, .06, .33, 344),
    (13.75, .02, .70, 1.06, -22, 52, 19, -3, -186, 174, .44, -.09, .28, 360),
    (14.5, .05, .76, .70, -22, 44, 35, 0, -186, 207, .42, -.15, .23, 360),
    (16, .10, .82, .40, -19, 35, 63, 10, -188, 205, .40, -.17, .22, 360),
    (17.5, .10, .84, .24, -24, 27, 84, 15, -190, 198, .38, -.19, .24, 360),
    (19, .05, .85, .30, -32, -9, 74, -2, -208, 195, .38, -.17, .18, 360),
    *[(t + 3, *p) for t, *p in jump[10:]]]
boots = (
    [(0, *L), (4, *L), (5.75, .31, .33, 1.05), (7, .48, .18, 1.94), (8.5, .45, .62, 2.37),
     (10, .36, 1.38, 2.23), (12, .33, 1.22, 1.43), (14.75, .42, 1.12, 0), (24, .42, 1.12, 0),
     (27, .3, 1.11, .12), (30, .2, 1.07, 0)],
    [(0, *R), (4, *R), (5.75, -.34, -.06, 1.13), (7, -.39, -.01, 1.87), (8.5, -.3, .48, 2.48),
     (10, -.32, 1.17, 2.44), (11, -.37, 1.44, 1.87), (12.5, -.34, .88, 1.03),
     (15, -.38, .43, 0), (20, -.38, .43, 0), (22, -.39, .54, .16), (24, -.22, .78, 0)])
d.moves = dict(back=(back, steps), jump=(wheel, boots))
d.balance = dict.fromkeys(d.moves, [(0, 0, 1, 0, 0), (32, 0, 1, 0, 0)])


def pressure(t):
    return sample([(0, 0), (7.5, 0), (9.5, .09), (10.75, .49), (14, 1.91)], t)[0]


def grip(name, t, prev, shoulders, guide, origin, q, right, left):
    axis = q @ Z
    if name == 'back':
        w, = sample([(4, 0), (8, 1), (10.75, 1), (12.5, 0)], t)
        centre = v(-.05, 1.09 - .085 * max(0, min(1, (7.75 - t) / .75)) +
                   pressure(min(t, 10.75)), 1.08 - .04 * min(1, max(0, t - 8)))
        origin = origin.lerp(centre - axis * rig.CENTER, w)
        left += w * (.14 - left)
    elif 13.75 < t < 20:
        w, = sample([(13.75, 0), (14.5, 1), (17.5, 1), (20, 0)], t)
        centre = v(-.18, 2.34, .55)
        for _ in range(8):
            axis = (q @ Z).lerp((centre - guide).normalized(), w).normalized()
            rot = (prev @ Z).rotation_difference(axis) @ prev
            centre.z = axis.z * rig.CENTER - min((rot @ p).z for p in d.CORNERS)
        q = rot
        origin = origin.lerp(centre - axis * rig.CENTER, w)
        mid = rig.CENTER - (centre - guide).length
        right += w * (mid + .09 - right)
        left += w * (mid - .09 - left)
    span = (right - left) / 2
    mid = origin + axis * (right - span)
    fixed = origin
    origin = d.midpoint(mid, axis, span, shoulders, False) - axis * (right - span)
    if name == "back":
        origin = origin.lerp(fixed, sample([(5, 0), (7.5, 1), (10.75, 1), (13, 0)], t)[0])
    return origin, q, right, left


def read(path):
    return [o['tracks'] for o in json.loads((out.parent / path / 'world.json').read_text())]


def vault(source):
    # Entry ends before the first sample of the accepted rim plant.
    for i, row in enumerate(source[:35]):
        t = i / 4
        dz, = sample([(0, 0), (2, 0), (3.5, -.18), (4.5, 0), (6.5, .47), (7.5, .32), (8.75, 0)], t)
        for p in row.values():
            p[2] += dz
        c = d.c
        for s, sign in rig.SIDES.items():
            start = Vector(row['leg.' + s][:3])
            toe = Vector(row['toe.' + s][:3])
            if 4.5 < t < 8.75:
                u = math.sin(math.pi * (t - 4.5) / 4.25)
                toe += v(sign * .12, .27 * sign, .21 if sign > 0 else .09) * u
            elif t <= 4.5 and s == 'r' and t >= 3:
                toe = v(-.24, 1.21, 0)
            rig.transform(c['toe.' + s], toe)
            rig.transform(c['PoleLeg.' + s], start + v(sign * .38, 1, .3))
        for k, ctrl in [('root', 'Travel'), ('hips', 'Pelvis')]:
            p = Vector(row[k][:3])
            if k == 'hips':
                p -= Vector(row['root'][:3])
            rig.transform(c[ctrl], p, Quaternion(row[k][3:]))
        for k, (p, q) in rig.pose().items():
            if k.startswith(('leg.', 'trouser.', 'knee.', 'ankle.', 'toe.', 'sole.', 'heel.', 'load.')):
                row[k] = [*p, *q]
    return source


def audit(name, rows):
    parts = [p for p in d.shapes('hammer') if p[0].z < 1]

    for k in guards:
        mesh = list(shapes(k))
        hits = [i / 4 for i, row in enumerate(rows) if any(overlap(a, b)
                                                           for a in boxes(row['hammer'], parts) for b in boxes(row[k], mesh))]
        assert not hits, (name, k, hits)
    for side in 'lr':
        assert max(math.dist(row["socket." + side][:3], row["wrist." + side][:3]) for row in rows) < 1e-5


def pin(rows):
    # Interpolate in drum space to a dead plant. Hands can still slide.
    for i in range(51, 80):
        a, b = (50, 60) if i < 58 else (60, 80)

        if i < 58:
            w = (i - 50) / 8
            u = w**1.18
        else:
            w = max(0, (i - 70) / 10)
            u = w * w
        p, q = rows[a], rows[b]
        old = rows[i]
        rot = Quaternion(p["hammer"][3:]).slerp(Quaternion(q["hammer"][3:]), w if i < 58 else u)
        centre = Vector(p["centre"][:3]).lerp(Vector(q["centre"][:3]), u)
        if i < 58:
            centre.y -= .32 * math.sin(math.pi * w)
        pos = centre - rot @ rig.PATCH["centre"]
        prior = Quaternion(old["hammer"][3:])
        for k in ["patch", *rig.PATCH, "wrist.l", "wrist.r", "socket.l", "socket.r", "goal.l", "goal.r"]:
            local = prior.inverted() @ (Vector(old[k][:3]) - Vector(old["hammer"][:3]))
            delta = pos + rot @ local - Vector(old[k][:3])
            if k.startswith('wrist'):
                for j in range(11):
                    h = old[f"sleeve.{k[-1]}.{j}"]
                    h[:3] = Vector(h[:3]) + delta * min(j / 9, 1)
            old[k][:3] = pos + rot @ local
            if not k.startswith(('wrist', 'goal')):
                old[k][3:] = rot
        old['hammer'] = [*pos, *rot]


def orbit(rows, phase):
    # One ballistic centre, 57 percent of the distance from belt to drum.
    # Blend out into the extended strike once the knees release.
    for i in range(16, 59):
        row = rows[i]
        t = i / 4
        u = (t - 4) / 10.5
        centre = Vector(row['hips'][:3]).lerp(Vector(row['centre'][:3]), .57)
        weight = sample([(4, 0), (6.5, 1), (11, 1), (14.5, 0)], t)[0]
        arc = v(-.41 + .67 * u, .02 + 1.68 * u, .92 - .32 * u + 5 * u * (1 - u))
        delta = (arc - centre) * weight
        if t > 9.5:
            height, mix = sample([(9.5, 2, 0), (10.5, 1.52, 1), (11.5, 1.4, 1),
                                 (12.5, 1.35, 1), (13.5, 1.15, 1), (14.5, .7, 0)], t)
            delta.z += (height - row["hips"][2] - delta.z) * mix
        # Match the incoming height and vertical velocity of a normal jump.
        f = min(1, (t - 4) / 4)
        incoming = (1 - f)**2 * (5 * phase * (1 - phase) * (1 + 2 * f) - 4 * f * phase)
        delta.z = max(delta.z + incoming, -min(row[k][2] for k in ("toe.r", "toe.l", "heel.r", "heel.l")))
        for k, p in row.items():
            if k != 'root':
                p[:3] = Vector(p[:3]) + delta


def check_entries(rows):
    for i in range(101):
        u = i / 100
        trial = [{k: p[:] for k, p in r.items()} for r in rows]
        orbit(trial, u)
        assert abs(trial[16]['toe.l'][2] - 5*u*(1-u)) < 1e-5
        for r in trial[16:33]:
            assert min(r[k][2] for k in ('toe.r', 'toe.l', 'heel.r', 'heel.l')) > -.0001
        assert d.contact(trial, 2.5) == 13.75


def save(name, rows, ticks, link, pins, start, end, rough=False):
    distance = dict(back=2, jump=2.5, sprintjump=7.5)[name]
    if not rough:
        if name == "jump":
            pin(rows)
        fit(rows, name)
        if name == "jump":
            phase = next((float(a.split("=")[1]) for a in sys.argv if a.startswith("phase=")), 0)
            assert 0 <= phase <= 1
            if "measure" in sys.argv:
                check_entries(rows)
            orbit(rows, phase)
    hit = d.contact(rows, distance)
    length = (len(rows) - 1) // 4
    def speed(i): return math.dist(rows[i - 2]['centre'][:3], rows[i + 2]['centre'][:3]) * 20
    # Drum speed over one tick centred on each sample.
    print(name, rough, hit, speed(round(hit * 4)), max((speed(i), i / 4) for i in range(2, len(rows) - 2)))
    for i, row in enumerate(rows):
        t = i / 4
        if name == 'back':
            onset = 11 if rough else 9.5
            x, z, a = sample([(onset, 0, 0, 0), (onset + 1.25, .49, 0, 0), (onset + 4.5, 1.91, .83, 29),
                              (onset + 8, 3, 1.14, 56), (onset + 12, 4.2, .51, 82), (onset + 13, 4.41, .22, 90),
                              (onset + 14, 4.46, .30, 85), (onset + 16, 4.5, .22, 90)], t)
            if not rough and t < onset + 4.5:
                x = pressure(t) if t <= onset else sample(
                    [(9.5, .09), (9.75, .23), (10.75, .75), (14, 1.91)], t)[0]
        else:
            x, z, a = sample([(hit, 0, 0, 0), (hit + 2, .36, .13, 29),
                             (hit + 5, .67, 0, 13), (hit + 9, .8, 0, 0)], t)
        row['Target'] = [0, -distance - x, z, *fold(a)]
    if not rough:
        audit(name, rows)
    key = ('rough-' if rough else '') + name
    d.takes[key] = rows
    folder = out / key
    folder.mkdir(exist_ok=True, parents=True)
    marks = dict(poses=ticks + [length], pins=pins, ends=[[0, 0], [49 if name == 'sprintjump' else length, length]],
                 swings=[dict(name=name, start=start, contact=hit, end=end, stops_on_hit=True)])
    (folder / 'marks.json').write_text(json.dumps(marks, indent=2))
    if not rough:
        (folder /
         'world.json').write_text(json.dumps([dict(frame=i, tracks=row) for i, row in enumerate(rows)]))
        links = dict(start=0, end=length, follow_from=link, follow_ticks=list(range(link, length + 1)))
        if name == "jump":
            links.update(air_entry=4, phase=phase, normal_jump_height=1.25)
        (folder / "links.json").write_text(json.dumps(links, indent=2))


for name, (body, feet) in d.moves.items():
    q = None
    rows = []
    for i in range(4 * body[-1][0] + 1):
        row, q = d.pose(name, i / 4, q, grip)
        rows.append(row)
    if name == 'back':
        save(name, rows, [p[0] for p in body[:-1]], 19, [], 5, 12)
    else:
        save(name, rows, [p[0] for p in body[:-1]], 19, [[14.5, 17.5]], 8, 15)
save('sprintjump', vault(read('vaultBase/bake')),
     [0, 2, 3.5, 5, 6.5, 8, 8.75, 11, 14, 18, 21, 24, 26, 28, 32, 37, 42, 49], 34, [[8.75, 11], [28, 33]], 22, 28)
if 'measure' not in sys.argv:
    for name, path in [('back', 'back/B'), ('jump', 'rough/jump'), ('sprintjump', 'vaultBase/bake')]:
        save(name, read(path), [0], 0, [], 0, 0, True)
    d.bake()
