"""Plan a continuous outside path for the rigid haft using separating planes."""
import numpy as np
from mathutils import Vector, Quaternion
from draw import rig, Z, shapes, boxes

guards = ['head', 'chest', 'waist', 'hips', 'leg.r', 'leg.l', 'arm.r', 'arm.l', 'ankle.l', 'ankle.r']


def planes(row):
    tool = boxes(row['hammer'], [p for p in shapes('hammer') if p[0].z < 1])
    body = [box for k in guards for box in boxes(row[k], shapes(k))]
    pairs = [(x, y) for x in tool for y in body]
    a, b = map(np.array, zip(*[(x[1], y[1]) for x, y in pairs]))
    axes = np.concatenate([a, b, np.cross(a[:, :, None], b[:, None]).reshape(len(a), 9, 3)], 1)
    axes /= np.maximum(1e-9, np.linalg.norm(axes, axis=2, keepdims=True))
    radius = 0
    for i, basis in enumerate([a, b]):
        half = np.array([pair[i][2] for pair in pairs])
        radius += (abs(axes @ basis.transpose(0, 2, 1)) * half[:, None]).sum(2)
    gap = (axes * np.array([x[0] - y[0] for x, y in pairs])[:, None]).sum(2)
    return axes[:, :, :2], gap, radius


def fit(rows, name):
    n = len(rows)
    axes, gaps, radii = map(np.array, zip(*(planes(row) for row in rows)))
    angles = np.arange(48) * np.pi / 24
    rays = np.stack([np.cos(angles), np.sin(angles)], 1)
    total = 0
    history = []
    for i, row in enumerate(rows):
        # Clearance intervals along each ray in the horizontal plane.
        along = axes[i] @ rays.T + 1e-11
        c = -gaps[i, :, :, None] / along
        r = (radii[i, :, :, None] + .018) / abs(along)
        lo = (c - r).max(1)
        hi = (c + r).min(1)
        offset = np.zeros(len(rays))
        for _ in range(12):
            offset = np.maximum(offset, np.where((lo <= offset) & (hi >= offset), hi + .0001, 0).max(0))
        opts = rays * offset[:, None]
        score = offset**2
        for s in 'lr':
            arm = Vector(row['wrist.' + s][:3]) - Vector(row['arm.' + s][:3])
            reach = np.sqrt(((opts + arm[:2])**2).sum(1) + arm.z**2)
            score += 3 * np.maximum(0, reach - .53)**2
        if name == 'back' and 26 <= i <= 45:
            score += 150 * opts[:, 1]**2
        if i:
            cost = total + 90 * ((opts[:, None] - prev[None])**2).sum(2)
            best = cost.argmin(1)
            score += cost.min(1)
        else:
            best = None
        history.append((opts, best))
        prev, total = opts, score
    j = total.argmin()
    path = []
    for opts, best in reversed(history):
        path.append(opts[j])
        if best is not None:
            j = best[j]
    path = np.array(path[::-1])
    # Relax the offsets while remaining in the clear halfspaces.
    idx = np.arange(n)
    for step in range(140):
        if step < 115:
            path[1:-1] = .28 * (path[2:] + path[:-2]) + .434 * path[1:-1]
        dist = gaps + np.einsum('ijkl,il->ijk', axes, path)
        gap = abs(dist) - radii
        a = gap.max(2).argmin(1)
        b = gap[idx, a].argmax(1)
        along = axes[idx, a, b]
        delta = np.maximum(0, .009 - gap[idx, a, b]) * np.sign(dist[idx, a, b])
        path += along * (delta / np.maximum(.001, (along**2).sum(1)))[:, None]
    # Check the two intermediate scene frames per sample as well.
    for iteration in range(6):
        if not iteration:
            sub = []
            for before, after in zip(rows, rows[1:]):
                for u in [0, 1 / 3, 2 / 3]:
                    frame = {}
                    for key in ['hammer', *guards]:
                        p, q = before[key], after[key]
                        frame[key] = [*Vector(p[:3]).lerp(Vector(q[:3]), u),
                                      *Quaternion(p[3:]).slerp(Quaternion(q[3:]), u)]
                    sub.append(planes(frame))
            subaxes, subgaps, subradii = map(np.array, zip(*sub))
        interp = np.column_stack([np.interp(np.arange(len(sub)) / 3, idx, col) for col in path.T])
        distance = subgaps + np.einsum('ijkl,il->ijk', subaxes, interp)
        gaps_now = abs(distance) - subradii
        for j in np.where(gaps_now.max(2).min(1) < .004)[0]:
            normal = subaxes[j]
            i, rem = divmod(j, 3)
            offset = (path[i] * (3 - rem) + path[i+1] * rem) / 3
            gap = abs(subgaps[j] + normal @ offset) - subradii[j]
            a = gap.max(1).argmin()
            b = gap[a].argmax()
            v = normal[a, b]
            adjust = v * np.sign(distance[j, a, b]) * max(0, .007 - gap[a, b]) / max(.02, v @ v)
            path += np.exp(-((idx - j / 3) / 2.4)**2)[:, None] * adjust
    for i, row in enumerate(rows):
        foot = 0
        dx = Vector((*path[i], 0))
        t = i / 4
        # Move the fighter around the fixed prop during a plant.
        base = Vector()
        if name == 'sprintjump':
            base = -dx
            foot = min(1, max(0, (t - 5) / 4), max(0, (28 - t) / 3))
        if name == 'jump':
            w = min(1, max(0, (t - 12) / 2.5), max(0, (20 - t) / 2.5))
            base = (Vector((.19, -.04, 0)) - dx) * w
        for k, p in row.items():
            if k.startswith(('hips', 'chest', 'head', 'waist', 'leg.', 'arm.')):
                shift(p, base)
            if k.startswith(('knee.', 'trouser.')):
                amount = .55 if k.startswith('knee.') else 1 - int(k[-1]) * .2
                shift(p, base * (amount + foot * (1 - amount)))
            if k.startswith(("ankle.", "heel.", "sole.", "toe.", "load.")):
                shift(p, base * foot)
        for k in ['hammer', 'patch', *rig.PATCH]:
            shift(row[k], dx + base)
        axis = Quaternion(row["hammer"][3:]) @ Z
        # Slide each grip towards its nearest point on the haft.
        # Preserve their order and distribute remaining reach over sleeve rings.
        shift_along = []
        for s in "lr":
            arm = Vector(row["socket." + s][:3]) + dx + base - Vector(row["arm." + s][:3])
            shift_along.append(-axis.dot(arm) * min(1, max(0, (arm.length - .52) * 6)))
        gap = Vector(row["socket.r"][:3]) - Vector(row["socket.l"][:3])
        extra = max(0, .18 - gap.dot(axis) + shift_along[0] - shift_along[1]) / 2
        shift_along[0] -= extra
        shift_along[1] += extra
        for side in 'lr':
            socket = row['socket.' + side]
            wrist = row['wrist.' + side]
            slide = axis.dot(Vector(socket[:3]) + dx + base - Vector(row["hammer"][:3]))
            slide_new = max(-.60, min(.94, slide + shift_along["lr".index(side)]))
            shift(socket, dx + base + axis * (slide_new - slide))
            delta = Vector(socket[:3]) - Vector(wrist[:3])
            for j in range(11):
                shift(row[f'sleeve.{side}.{j}'], base.lerp(delta, min(j / 9, 1)))
            shift(row['elbow.' + side], base.lerp(delta, .56))
            shift(wrist, delta)
            row['goal.' + side][:3] = socket[:3]
    for side in 'lr':
        print('reach', side, max((round(
            (Vector(r['arm.' + side][:3]) - Vector(r['wrist.' + side][:3])).length, 2), i / 4) for i, r in enumerate(rows)))


def shift(p, offset):
    p[:3] = Vector(p[:3]) + offset
