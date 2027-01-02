"""Changes on top of the owner's five picks. All numbers are in the drawing clock."""
import math
import json
from mathutils import Vector, Quaternion
from take import v, Z, midpoint, sample
from review import boxes, shapes, overlap

chain = ['sprint', 'forward', 'left', 'right', 'crouch', 'sweep']


def revise(moves):
    moves.clear()
    moves['forward'] = ([
        (0, 0, 0, 0.59, -36, -72, 8, 0, -171, -4, 0.35, -0.33, 0, 0.33, 0),
        (3, -0.14, -0.08, 0.4, -45, -86, 32, -8, -166, -1, 0.32, -0.23, 0.12, 0.42, 0),
        (6, -0.15, 0.06, 0.34, -36, -70, 48, -13, -144, 13, 0.34, -0.1, 0.36, 0.54, 0),
        (8, 0.02, 0.46, 0.55, -28, -46, 51, -12, -115, 24, 0.3, 0.02, 0.54, 0.63, 0),
        (9, 0.2025, 0.85, 0.6, -24, -33, 52, -10, -120, 26, 0.33, 0.04, 0.62, 0.66, 0),
        (11, 0.38725, 1.49, 0.39, -10, 21, 45, 16, -69, 12, 0.54, 0.02, 0.9, 0.57, 0),
        (12, 0.41, 1.67, 0.34, 3, 52.88889, 36, 24, 9, 2, 0.55, -0.07, 0.74, 0.23, 0),
        (14, 0.28255, 1.81, 0.36, 15, 123, 38, 20, 46, -9, 0.47, -0.15, 0.62, 0.23, 0),
        (17, 0.02, 1.85, 0.43, 4, 115, 38, 10, 38, -15, 0.4, -0.24, 0.43, 0.23, 0),
        (21, -0.09, 1.75, 0.5, -25, 45, 24, -14, -32, -9, 0.4, -0.23, 0.25, 0.23, 0),
        (25, -0.06, 1.74, 0.55, -42, -47, 18, -8, -114, 0, 0.35, -0.18, 0.1, 0.23, 0),
        (28, 0, 1.8, 0.48, -36, -85, 18, 0, -145, -4, 0.35, -0.33, 0, 0.33, 0),
    ],
        [
        (0, 0.2, 0.22, 0),
        (5, 0.2, 0.22, 0),
        (8, 0.32, 0.955, 0.36),
        (10, 0.26, 1.92, 0),
        (17, 0.26, 1.92, 0),
        (20, 0.29, 2, 0.11),
        (23, 0.2, 2.02, 0),
        (28, 0.2, 2.02, 0),
    ],
        [
        (0, -0.22, -0.07, 0),
        (7, -0.22, -0.07, 0),
        (10, -0.18, 0.77, 0.23),
        (13, -0.2, 1.21, 0.11),
        (16, -0.22, 1.73, 0),
        (28, -0.22, 1.73, 0),
    ],
        (9, 12))
    moves['left'] = ([
        (0, 0, 0, 0.59, -36, -72, 8, 0, -171, -4, 0.35, -0.33, 0, 0.33, 0),
        (3, -0.14, -0.04, 0.37, -42, -83, 38, -20.0, -155, 7, 0.31, -0.18, -0.05, 0.33, 0),
        (6, 0.02, 0.01, 0.44, -24, -42, 18, -32.0, -121, 44, 0.36, 0.14, -0.22, 0.3, 0),
        (8, 0.49, 0.08, 0.67, -5, -31, 0, -20.25, -88, 67, 0.26, 0.4, -0.33, 0.24, 0),
        (9, 0.76, 0.14, 0.59, -13, -14, 0, -14.0, -71, 65, 0.35, 0.4, -0.37, 0.21, 0),
        (10, 1.01, 0.23, 0.46, -24, -29, 7, -10.75, -47, 42, 0.42, 0.31, -0.39, 0.2, 0),
        (11, 1.21, 0.3, 0.35, -31, -19, 42, -10.0, -31, 13, 0.52, 0.04, -0.39, 0.2, 0),
        (12, 1.34, 0.29, 0.26, -38, 42, 46, -13.96217, -9, -19, 0.55, -0.18, -0.36, 0.23, 0),
        (14, 1.47, 0.23, 0.28, -41, 93, 38, -12.26151, 16, -28, 0.45, -0.19, -0.22, 0.23, 0),
        (17, 1.56, 0.11, 0.36, -32, 58, 26, -2.99415, -19, -24, 0.38, -0.26, 0.04, 0.23, 0),
        (21, 1.55, -0.06, 0.53, -28, 41, 27, 5.0, -36, -13, 0.35, -0.21, 0.19, 0.23, 0),
        (26, 1.42, -0.06, 0.49, -38, -47, 22, -9, -114, 3, 0.34, -0.17, 0.08, 0.23, 0),
        (30, 1.5, 0, 0.48, -36, -85, 18, 0, -145, -4, 0.35, -0.33, 0, 0.33, 0),
    ],
        [
        (0, 0.2, 0.22, 0),
        (4, 0.2, 0.22, 0),
        (7, 0.83, 0.28, 0.31),
        (10, 1.67, -0.01, 0),
        (18, 1.67, -0.01, 0),
        (21, 1.69, 0.35, 0.15),
        (24, 1.7, 0.22, 0),
        (30, 1.7, 0.22, 0),
    ],
        [
        (0, -0.22, -0.07, 0),
        (6, -0.22, -0.07, 0),
        (9, 0.24, -0.14, 0.16),
        (12, 0.83, 0.27, 0),
        (16, 0.83, 0.27, 0),
        (19, 1.1, -0.11, 0.14),
        (22, 1.28, -0.07, 0),
        (30, 1.28, -0.07, 0),
    ],
        (9, 13))
    moves['right'] = ([
        (0, 0, 0, 0.59, -36, -72, 8, 0, -171, -4, 0.35, -0.33, 0, 0.33, 0),
        (3, 0.12, 0.06, 0.42, -17, -54, 31, 17, -182, 9, 0.31, -0.14, -0.1, 0.3, 0),
        (6, 0.03, 0.12, 0.33, -10, -81, 26, 32, -205, 46, 0.29, 0.21, -0.23, 0.27, 0),
        (8, -0.44, 0.18, 0.64, 15, -28, -9, 38, -243, 67, 0.23, 0.41, -0.3, 0.23, 0),
        (10, -0.86, 0.28, 0.53, 34, 15, -4, 28, -290, 59, 0.32, 0.42, -0.36, 0.22, 0),
        (11, -1.1, 0.34, 0.42, 29, 35, 10, 22, -313, 33, 0.44, 0.29, -0.38, 0.21, 0),
        (12, -1.28, 0.35, 0.32, 21, 22, 41, 33, -330, 8, 0.53, 0.01, -0.39, 0.21, 0),
        (13, -1.4, 0.29, 0.27, 16, -18, 48, 37, -350, -22, 0.56, -0.17, -0.36, 0.22, 0),
        (15, -1.54, 0.18, 0.31, 8, -56, 34, 28, -374, -29, 0.46, -0.2, -0.2, 0.23, 0),
        (18, -1.61, 0.07, 0.42, -6, -109, 10, 10, -425, -23, 0.43, -0.23, -0.37, 0.23, 0),
        (22, -1.52, -0.03, 0.53, -26, -25, 22, -10, -447, -6, 0.39, -0.24, 0.1, 0.23, 0),
        (27, -1.43, -0.05, 0.47, -43, -54, 24, -6, -480, 3, 0.34, -0.16, 0.08, 0.23, 0),
        (31, -1.5, 0, 0.48, -36, -85, 18, 0, -505, -4, 0.35, -0.33, 0, 0.33, 0),
    ],
        [
        (0, 0.2, 0.22, 0),
        (6, 0.2, 0.22, 0),
        (9, -0.21, 0.09, 0.16),
        (12, -0.8, 0.08, 0),
        (16, -0.8, 0.08, 0),
        (20, -1.1, 0.07, 0.14),
        (24, -1.3, 0.22, 0),
        (31, -1.3, 0.22, 0),
    ],
        [
        (0, -0.22, -0.07, 0),
        (4, -0.22, -0.07, 0),
        (7, -0.83, 0.21, 0.31),
        (10, -1.63, 0.21, 0),
        (18, -1.63, 0.21, 0),
        (22, -1.73, 0.17, 0.17),
        (26, -1.72, -0.07, 0),
        (31, -1.72, -0.07, 0),
    ],
        (8.5, 12.5))
    moves['crouch'] = ([
        (0, 0, 0, 0.59, -36, -72, 8, 0, -171, -4, 0.35, -0.33, 0, 0.33, 0),
        (3, -0.12, 0, 0.32, -30, -74, 53, -9, -162, 3, 0.36, -0.14, 0.18, 0.4, 0),
        (5, -0.05, 0.13, 0.63, -20, -18, 27, -18, -135, 23, 0.35, 0.09, 0.24, 0.28, 0),
        (7, 0, 0.65, 1.03, -8, -2, -9, -13, -89, 46, 0.38, 0.32, 0.58, 0.41, 0),
        (9, 0, 1.15, 1.01, 0, 22, -19, -4, -62, 53, 0.34, 0.42, 0.63, 0.35, 0),
        (10, 0, 1.46, 0.65, 0, 33, 9, 0, -64, 10, 0.39, 0.28, 0.84, 0.31, 0),
        (11, 0, 1.55, 0.48, 0, 0, 25, 0, -58, -69, 0.5, 0.06, 0.94, 0.18, 0),
        (12, 0.29, 1.62, 0.23, 14, 13, 38, 8, -55, -88, 0.52, 0.09, 0.97, 0.18, 0),
        (13.25, -0.29, 1.32, 0.53, -19, 23, 9, -7, -86, -36, 0.53, 0.21, 0.93, 0.19, 0),
        (17, -0.08, 1.4, 0.41, -16, -22, 32, 4, -82, -48, 0.5, 0.06, 0.62, 0.25, 0),
        (21, -0.09, 1.46, 0.54, -22, -43, 12, -8, -100, -22, 0.4, -0.22, 0.31, 0.38, 0),
        (25, -0.04, 1.52, 0.49, -42, -67, 29, -6, -125, 0, 0.33, -0.16, 0.11, 0.34, 0),
        (28, 0, 1.55, 0.48, -36, -85, 18, 0, -145, -4, 0.35, -0.33, 0, 0.33, 0),
    ],
        [
        (0, 0.2, 0.22, 0),
        (5, 0.2, 0.22, 0),
        (7, 0.46, 1.11, 0.52),
        (11, 0.55, 1.86, 0),
        (18, 0.55, 1.86, 0),
        (20, 0.39, 1.84, 0.15),
        (22, 0.2, 1.77, 0),
        (28, 0.2, 1.77, 0),
    ],
        [
        (0, -0.22, -0.07, 0),
        (5, -0.22, -0.07, 0),
        (7, -0.46, 0.92, 0.52),
        (11, -0.55, 1.86, 0),
        (15, -0.55, 1.86, 0),
        (17, -0.42, 1.59, 0.18),
        (19, -0.22, 1.48, 0),
        (28, -0.22, 1.48, 0),
    ],
        (8.75, 11))
    moves['sprint'] = ([
        (0, 0, 0, 0.58, -36, -72, 37, 0, -171, -4, 0.35, -0.33, 0, 0.33, 0),
        (3, -0.12, 0.66, 0.39, -44, -87, 56, -15, -173, -3, 0.36, -0.13, 0.1, 0.39, 0),
        (5, -0.07, 1.04, 0.61, -39, -76, 68, -18, -172, 3, 0.38, -0.03, 0.12, 0.4, 0),
        (7, 0, 1.51, 1.12, -35, -65, 82, -19, -164, -4, 0.41, -0.06, 0.08, 0.38, 0),
        (10, 0.06, 2.24, 0.62, -19, -50, 71, -23, -127, -12, 0.44, -0.21, 0.03, 0.29, 0),
        (11, 0.08, 2.41, 0.37, -5, -33, 64, -26, -105, -9, 0.47, -0.22, 0.09, 0.26, 0),
        (12, 0.11, 2.47, 0.32, 10, -4, 59, -16, -68, -7, 0.51, -0.21, 0.03, 0.24, 0),
        (13, 0.14, 2.53, 0.36, 21, 37, 48, 5, -24, -6, 0.53, -0.18, 0.03, 0.23, 0),
        (14, 0.14, 2.58, 0.43, 31, 43, 34, 18, 17, 1, 0.49, -0.12, 0.15, 0.25, 0),
        (16, 0.09, 2.63, 0.53, 37, -2, 8, 15, 79, 21, 0.41, 0.04, 0.06, 0.3, 0),
        (19, 0.02, 2.68, 0.54, 20, 19, 6, 0, 102, 52, 0.37, 0.17, 0, 0.34, 0),
        (23, -0.08, 2.61, 0.46, -13, -54, 6, 0, 120, 90, 0.31, 0.31, 0.02, 0.35, -0.16),
        (27, -0.09, 2.56, 0.43, -45, -106, 29, -14, 192, 21, 0.32, -0.04, 0.08, 0.35, 0),
        (30, 0, 2.65, 0.59, -36, -72, 8, 0, 189, -4, 0.35, -0.33, 0, 0.33, 0),
    ],
        [
        (0, 0.22, -0.31, 0.17),
        (2, 0.21, 0.68, 0.29),
        (3, 0.22, 1.18, 0),
        (5, 0.22, 1.18, 0),
        (7, 0.32, 1.24, 0.76),
        (8, 0.35, 1.86, 0.89),
        (10, 0.32, 2.79, 0),
        (19, 0.32, 2.79, 0),
        (22, 0.28, 2.87, 0.15),
        (24, 0.2, 2.87, 0),
        (30, 0.2, 2.87, 0),
    ],
        [
        (0, -0.22, 0.27, 0),
        (1, -0.22, 0.27, 0),
        (3, -0.24, 0.56, 0.21),
        (4, -0.25, 0.88, 0),
        (5, -0.25, 0.88, 0),
        (7, -0.31, 1.03, 0.82),
        (8, -0.31, 1.28, 0.77),
        (10, -0.32, 1.98, 0),
        (15, -0.32, 1.98, 0),
        (18, -0.38, 2.34, 0.22),
        (21, -0.22, 2.58, 0),
        (30, -0.22, 2.58, 0),
    ],
        (10, 15))


def clock(name, t):
    if name == "forward":
        return sample([(0, 0), (7, 7), (9, 8.82), (10, 10.15), (10.75, 11.27), (12, 12.15), (17, 17), (28, 28), (31, 31)], t)[0]
    lead = dict(left=.28, right=1.48, crouch=.20, sprint=.38)[name]
    t += dict(left=.03, right=.06, crouch=.1, sprint=.05)[name] * max(-1.5, min(1.5, t - dict(
        left=10, right=10, crouch=9.5, sprint=12)[name])) * min(1, t / 6, max(0, (18 - t) / 3))
    return t + lead * min(1, t / 7, max(0, (21 - t) / 6))


def prepare():
    global haft, plates
    haft = [p for p in shapes('hammer') if p[0].z < 1]
    plates = {n: list(shapes(n)) for n in ['hips', 'waist', 'chest', 'head']}


def collisions(row):
    parts = boxes(row['hammer'], haft)
    return [n for n in plates if any(overlap(a, b) for a in parts for b in boxes(row[n], plates[n]))]


def clearance_planes(axis, gap, chest, neck, hip, waist, look, pelvis, margin):
    # Separate the swept handle from each oriented torso plate.
    transforms = dict(hips=(hip, pelvis), waist=(hip + v(0, 0, .25), waist),
                      chest=(neck, chest), head=(neck, look))
    constraints = []
    for n, (pos, rot) in transforms.items():
        basis = [rot @ vec for vec in (v(1, 0, 0), v(0, 1, 0), Z)]
        normals = basis + [vec.cross(axis).normalized() for vec in basis] + [axis]
        for offset, size in plates[n]:
            centre = pos + rot @ offset
            planes = []
            for u in normals:
                if u.length < .5:
                    continue
                w = sum(abs(u.dot(e)) * d for e, d in zip(basis, size)) + margin
                for sign in (1, -1):
                    direction = u * sign
                    dot = direction.dot(axis)
                    planes.append((direction, dot, direction.dot(centre) + w -
                                  dot * (gap / 2 + (-.625 if dot > 0 else 1.074))))
            constraints.append(planes)
    return constraints


def grip(axis, guide, shoulders, gap, slide, chest, neck, hip, waist, look, pelvis, name=None, t=None):
    constraints = clearance_planes(axis, gap, chest, neck, hip, waist, look, pelvis, .116)
    mid = midpoint(guide, axis, gap / 2, shoulders, False)
    front = chest @ v(0, 1, 0)
    # Push the palms toward the open side until every segment clears.
    # Closest shared separating half-space for the head and the torso.
    for step in range(6):
        worst = 0
        for planes in constraints:
            errs = [(d - u.dot(mid) + dot * slide, u, dot) for u, dot, d in planes]
            if min(e[0] for e in errs) < 0:
                continue
            best = float("inf")
            for err, u, dot in errs:
                c = u.dot(front)
                if c <= .04:
                    continue
                ds = max(gap - .61 - slide, min(1 - slide, -err * dot / (dot * dot + .19 * c * c)))
                lift = (err + ds * dot) / c
                if lift * lift + .19 * ds * ds < best:
                    best = lift * lift + .19 * ds * ds
                    shift, stepout = ds, lift
            mid += front * stepout
            slide += shift
            worst = max(worst, stepout + abs(shift))
        if worst < .0001:
            break
    return mid, slide


def hands(row, name, t, linked, adjust=None):
    # Extend the shoulder and cuff together. Keep each fist on the moving
    # socket and transport its knuckles with the handle instead of the IK pole.
    for side in "lr":
        key = '.' + side
        accents = {("forward", "r"): (9.3, 10.2, 11.3, (.012, .055, .02)),
                   ("forward", "l"): (10.6, 12.5, 14.6, (-.025, 0, .105)),
                   ("right", "r"): (2.5, 4.7, 8, (.14, -.035, -.012)),
                   ("crouch", "l"): (9.45, 11.5, 24, (-.07, .104, .123))}
        shrug = Vector()
        if (name, side) in accents:
            a, b, c, delta = accents[name, side]
            shrug = Vector(delta) * sample([(a, 0), (b, 1), (max(b + .01, c - 1.7), 1), (c, 0)], t)[0]
        if linked and name == "right" and side == "r":
            shrug += v(.02, 0, .071) * sample([(0, 1), (1.1, .6), (2, 0)], t)[0]
        if linked and name == "left" and side == "r":
            shrug += v(.02, 0, .071) * sample([(28, 0), (30, 1)], t)[0]
        if adjust:
            shrug += adjust(name, side, t)
        socket = row['socket' + key]
        delta = Vector(socket[:3]) - Vector(row['wrist' + key][:3])
        for j in range(11):
            section = row['sleeve' + key + '.' + str(j)]
            section[:3] = Vector(section[:3]) + shrug * (.6 - .06 * j) + delta * (.32 + .68 * j / 10)
        for joint_name, factor in [('arm', .27), ('elbow', .55)]:
            joint = row[joint_name + key]
            joint[:3] = Vector(joint[:3]) + delta * factor + shrug * (1 if joint_name == "arm" else .57)
        row['wrist' + key] = socket.copy()


def gloves(rig, scene):
    import bpy
    for side in "lr":
        hand = scene.objects['wrist.' + side]
        for obj in list(hand.children):
            bpy.data.objects.remove(obj, do_unlink=True)
        rig.box(hand, (0, 0, 0), (.21, .21, .18), rig.DARK)
        for z in (-.053, 0, .053):
            rig.box(hand, (0, -.068, z), (.19, .10, .043), rig.STEEL)


def bridge(moves, name):
    # Neighbouring knots expressed in this lane and on the same yaw branch.
    i = chain.index(name)
    keys = moves[name][0][:]

    def shifted(row, offset, sign, az):
        t, x, y, *rest = row
        rest[5] += round((az - rest[5]) / 360) * 360
        return (t + sign * offset[0], x + sign * offset[1], y + sign * offset[2], *rest)
    if i:
        prev = moves[chain[i - 1]][0]
        keys[:1] = [shifted(row, prev[-1], -1, keys[1][8]) for row in prev[-3:-1]]
    if i + 1 < len(chain):
        nxt = moves[chain[i + 1]][0]
        keys[-1:] = [shifted(row, keys[-1], 1, keys[-2][8]) for row in nxt[1:3]]
    return keys


def sweep(moves, source):
    # Read the approved through take at 1.5x. Keep its toe paths, pelvis,
    # chest and shaft arc, solving the grip on the incoming drum frame.
    rows = json.loads(source.read_text())
    body, left, right = [], [], []
    for j in range(49):
        t = j / 4
        i = int(6 * t)
        a, b = rows[i]['tracks'], rows[i + 1]['tracks']
        def pos(n): return Vector(a[n][:3]).lerp(Vector(b[n][:3]), 6 * t - i)
        def rot(n): return Quaternion(a[n][3:]).slerp(Quaternion(b[n][3:]), 6 * t - i)
        hip = pos('hips')
        axis = rot('hammer') @ Z
        az = math.degrees(math.atan2(axis.x, -axis.y))
        if az > 160:
            az -= 360
        chest = rot('chest').to_euler('YXZ')
        slide = (pos('socket.r') - pos('hammer')).dot(axis)
        gap = (pos('socket.r') - pos('socket.l')).length
        body.append((t, hip.x, -hip.y, hip.z, math.degrees(rot('hips').to_euler().z),
                     *map(math.degrees, (chest.z, chest.x, chest.y)), az,
                     math.degrees(math.asin(axis.z)), .39, -.1, slide, gap, 0))
        for path, n in ((left, 'toe.l'), (right, 'toe.r')):
            p = pos(n)
            path.append((t, p.x, -p.y, max(0, p.z)))
    moves['sweep'] = (body, left, right, (5, 10))
