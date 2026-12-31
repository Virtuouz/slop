"""Tools to draw a movement by script and bake it into a glTF. Needs only Python 3.

A pose is a dict from a joint's name to its turn, or to (turn, place). README.md says which joints
there are and how they are counted.
"""
from base64 import b64encode
from functools import reduce
from math import asin, atan2, cos, degrees, pi, radians, sin, sqrt
import json
import struct


def curve(t, keys):
    """Cubic Hermite. Limit the tangent through each key so a planted foot stays still."""
    def slope(i, j):
        if not 0 < i < len(keys) - 1:
            return 0
        a, b, c = keys[i-1:i+2]
        u = (b[j]-a[j]) / (b[0]-a[0])
        v = (c[j]-b[j]) / (c[0]-b[0])
        return 2*u*v/(u+v) if u*v > 0 else 0

    for i, (a, b) in enumerate(zip(keys, keys[1:])):
        if t <= b[0]:
            span = b[0]-a[0]
            u = max(0, (t-a[0])/span)
            w = u*u*(3-2*u)
            return [a[j]*(1-w) + b[j]*w + span*u*(1-u) *
                    ((1-u)*slope(i, j)-u*slope(i+1, j)) for j in range(1, len(a))]
    return keys[-1][1:]


# Quaternions in player model space. Forward is -Z.
def mul(a, b):
    x, y, z, w = a
    i, j, k, h = b
    return (w*i+x*h+y*k-z*j, w*j+y*h+z*i-x*k, w*k+z*h+x*j-y*i, w*h-x*i-y*j-z*k)


def rot(*parts):
    return reduce(mul, parts)


def X(angle):
    a = radians(angle)/2
    return sin(a), 0, 0, cos(a)


def Y(angle):
    a = radians(angle)/2
    return 0, sin(a), 0, cos(a)


def Z(angle):
    a = radians(angle)/2
    return 0, 0, sin(a), cos(a)


def apply(q, xyz):
    x, y, z, w = q
    return rot(q, (*xyz, 0), (-x, -y, -z, w))[:3]


def arm(t, keys, spin=0, *, wrist=False):
    """Arm, elbow and blade. A key is the tick, then where the arm points: heading (to the right),
    dip, elbow plane, fold. Then the blade: heading, elevation, roll. All in degrees."""
    heading, dip, plane, fold, azimuth, elevation, roll = curve(t, keys)
    upper = rot(Y(spin+heading), X(dip-90), Y(plane), X(.58*fold))
    sword = rot(Y(spin+azimuth), X(-elevation), Z(roll), Y(180))
    if wrist:
        return upper, X(-fold), sword
    # Share the grip correction. Turning the blade alone spoils the sweep.
    forearm = apply(mul(upper, X(-fold)), (0,1,0))
    blade = apply(sword, (0,0,1))
    dot = sum(a*b for a, b in zip(forearm, blade))
    lean = asin(dot)
    error = lean - max(-.45, min(.45, lean))
    axis = [forearm[(i+1)%3]*blade[(i+2)%3] - forearm[(i+2)%3]*blade[(i+1)%3] for i in range(3)]

    def correct(q, angle):
        scale = sin(angle/2)/sqrt(max(.000001, 1-dot*dot))
        return mul((*[v*scale for v in axis], cos(angle/2)), q)

    return correct(upper, -.68*error), X(-fold), correct(sword, .32*error)


def sleeve(heading, dip, plane, fold):
    """An arm without a weapon: the same as in arm()."""
    return rot(Y(heading), X(dip-90), Y(plane), X(.58*fold)), X(-fold)


def edges(marks, hold, end, per_tick=4, calm=6):
    """How far to roll a two-edged blade about itself, so that an edge leads wherever it is fast and it turns over
    calmly in between. hold(t) gives what arm() does, for a blade without a roll. Gives a function of the tick."""
    n = round(end*per_tick)+1
    times = [i/per_tick for i in range(n)]
    turns = [hold(t)[2] for t in times]
    ahead = [apply(q, (0, 0, -1)) for q in turns]
    wanted, weight = [], []
    for i, q in enumerate(turns):
        a, b = ahead[max(0, i-1)], ahead[min(n-1, i+1)]
        way = [(y-x)*per_tick/2 for x, y in zip(a, b)]
        inside = apply((-q[0], -q[1], -q[2], q[3]), way)
        fast = sqrt(sum(v*v for v in way))
        angle = degrees(atan2(inside[0], -inside[1]))
        if wanted:
            # Both edges cut, so half a turn is no turn.
            angle = wanted[-1] + (angle-wanted[-1]+90) % 180 - 90
        elif fast < .02:
            angle = 0
        wanted.append(angle if fast > .02 or not wanted else wanted[-1])
        weight.append(fast*fast*20)
    # The least of: off from what is wanted, times how fast it is, and turning.
    low, high = [0]*n, [0]*n
    for i in range(n):
        middle = weight[i] + 1e-4 + calm*per_tick*((i > 0)+(i < n-1))
        under = calm*per_tick if i else 0
        middle -= under*(low[i-1] if i else 0)
        low[i] = calm*per_tick/middle
        high[i] = (weight[i]*wanted[i] + 1e-4*wanted[i] + under*(high[i-1] if i else 0))/middle
    for i in range(n-2, -1, -1):
        high[i] += low[i]*high[i+1]

    def roll(t):
        i = max(0, min(n-2, int(t*per_tick)))
        u = t*per_tick-i
        return high[i]*(1-u)+high[i+1]*u

    return roll


def forearms(end, held, side=1, per_tick=4, ways=60, tilts=(-24, -12, 0, 12, 24)):
    """Where the forearm of the own view points, so that a closed fist can hold the weapon all along: at most 28 degrees
    off square. Of all such ways through the movement, the one that is calm and looks most like a real arm.

    held(t) gives fist and blade, both to the right, up and ahead of the eyes. Side -1 is a left arm. Gives a function
    of the tick: where the elbow is."""
    def unit(v):
        far = sqrt(sum(x*x for x in v))
        return tuple(x/far for x in v)

    n = round(end*per_tick)+1
    fists, all_ways, costs = [], [], []
    for i in range(n):
        fist, blade = held(i/per_tick)
        blade = unit(blade)
        # Two lines square to the blade. They turn along with it, and don't jump unless it points straight back.
        x, y, z = blade
        k = 1/(1+max(z, -.999))
        across, over = (1-x*x*k, -x*y*k, -x), (-x*y*k, 1-y*y*k, -y)
        usual = unit((fist[0]-side*.62, fist[1]+.8, fist[2]-.2))
        rows, price = [], []
        for j in range(ways):
            a = 2*pi*j/ways
            for tilt in tilts:
                c, d = cos(radians(tilt)), sin(radians(tilt))
                way = tuple(c*(cos(a)*u+sin(a)*v)+d*b for u, v, b in zip(across, over, blade))
                elbow = tuple(f-.5*w for f, w in zip(fist, way))
                off = 1-sum(u*v for u, v in zip(way, usual))
                # Not ahead of the fist, not above it and not over to the other side.
                off += 60*max(0, .3-way[2])**2 + 200*max(0, elbow[1]-fist[1]+.08)**2 + 200*max(0, min(.25, side*fist[0]+.1)-side*elbow[0])**2
                # Nor so near past the eyes that one would look into it.
                past = max(0, sum(u*v for u, v in zip(fist, way)))
                off += 60*max(0, .5-sqrt(sum((f-past*w)**2 for f, w in zip(fist, way))))**2
                rows.append(way)
                price.append(off + .1*(tilt/24)**2)
        fists.append(fist)
        all_ways.append(rows)
        costs.append(price)
    m = len(tilts)
    best, back = [costs[0]], []
    for i in range(1, n):
        now, came = [], []
        for j in range(ways):
            for k in range(m):
                way = all_ways[i][j*m+k]
                least, source = 1e9, 0
                for dj in range(-6, 7):
                    for h in range(max(0, k-1), min(m, k+2)):
                        q = (j+dj) % ways*m+h
                        turn = 1-sum(u*v for u, v in zip(way, all_ways[i-1][q]))
                        price = best[-1][q] + 25*turn + 400*turn*turn
                        if price < least:
                            least, source = price, q
                now.append(least+costs[i][j*m+k])
                came.append(source)
        best.append(now)
        back.append(came)
    at = min(range(ways*m), key=lambda q: best[-1][q])
    chosen = [all_ways[-1][at]]
    for i in range(n-1, 0, -1):
        at = back[i-1][at]
        chosen.append(all_ways[i-1][at])
    chosen.reverse()
    # The steps between the ways were coarse.
    smooth = []
    for i in range(n):
        near = [(chosen[min(n-1, max(0, i+d))], w) for d, w in ((-2, 1), (-1, 2), (0, 3), (1, 2), (2, 1))]
        smooth.append(unit(tuple(sum(v[a]*w for v, w in near) for a in range(3))))

    def elbow(t):
        i = max(0, min(n-2, int(t*per_tick)))
        u = t*per_tick-i
        way = unit(tuple(a*(1-u)+b*u for a, b in zip(smooth[i], smooth[i+1])))
        fist, _ = held(t)
        return tuple(f-.5*w for f, w in zip(fist, way))

    return elbow


def look(heading, elevation, roll=0):
    """How a weapon in the own view is turned, in the file's axes: heading to the right, and up."""
    return rot(Y(-heading), X(-elevation), Z(roll))


def leg(hips, yaw, target, side):
    """Leg and knee, so that the sole stands on target. Pixels, z back. Side -1 is the right one."""
    # Invert the model's curved knee. Account for the lowest corner of a tilted square sole.
    delta = apply(Y(yaw), (1.9*side, 0, 0))
    x, y, z = (c-a-b for a, b, c in zip(hips, delta, target))
    y = -y
    facing = yaw - side*16
    x, _, z = apply(Y(-facing), (x, y, z))
    lo, hi = .02, 2.68
    for _ in range(20):
        k = (lo+hi)/2
        length = 8*cos(k/2) + 8*sin(k/2)/k
        drop = sqrt(max(.001, length**2-x*x-z*z))
        thigh = rot(Y(facing), X(degrees(atan2(z, drop))),
                    Z(-degrees(asin(max(-1, min(1, x/length))))), X(-degrees(k)/2))
        knee = X(degrees(k))
        shin = mul(thigh, knee)
        edge = 2*(abs(apply(shin, (1,0,0))[1])+abs(apply(shin, (0,0,1))[1]))
        if drop+edge > y:
            lo = k
        else:
            hi = k
    return thigh, knee


def body(hips, pelvis, chest, head, right, left, feet, spin=0):
    """A whole player. hips and feet in pixels: x to the left, height, z back.

    right and left are what arm() gives, feet the right and the left one."""
    x, h, z = hips
    pose = {"hips": (pelvis, (x/16, h/16, -z/16)), "chest": chest, "head": head}
    yaw = degrees(2*atan2(pelvis[1], pelvis[3]))
    for side, bones, foot in ((-1, right, feet[0]), (1, left, feet[1])):
        suffix = "_r" if side < 0 else "_l"
        for name, turn in zip(("arm", "elbow", "blade", "leg", "knee"),
                              (*bones, *leg(hips, yaw, foot, side))):
            pose[name+suffix] = turn
    return pose


def files_axes(turn):
    """From the model's axes (y down, z back) to the file's (y up, z forward)."""
    x, y, z, w = turn
    return x, -y, -z, w


def stock_roll(pose, roll):
    """Keep the original sword's sweep. Changing the twist of a key bends the interpolated tip path."""
    def draw(t):
        drawn = pose(t)
        # From the old -roll to the drawn +roll. Keep the original quaternion sign too.
        correction = 2*roll(t)
        drawn["blade_r"] = rot(drawn["blade_r"], Z(360-correction))
        drawn["track_main_roll"] = files_axes(Z(correction))
        return drawn

    return draw


def support(root, *, spans, sockets, strike, solid, entries, cosmetic):
    """Root and grip-local sockets return (position, rotation) in blocks and file axes."""
    def sample(times):
        def track(draw):
            rows = []
            for t in times:
                place, turn = draw(t)
                if len(place) != 3 or len(turn) != 4:
                    raise ValueError(f"expected xyz and xyzw at {t}")
                rows.append([t, *place, *turn])
            return rows

        return dict(version=2, root=track(root), spans=spans,
                    sockets={hand: dict(track=name, offset=track(draw))
                             for hand, (name, draw) in sockets.items()},
                    strike=strike, solid=solid, entries=entries, cosmetic=cosmetic)
    return sample


def bake(end, body, own=None, per_tick=4, *, support=None, extra=()):
    """Samples body(t), and own(t) for the own view, from tick 0 to end. Gives the glTF as a dict.

    own() already counts in the file's axes."""
    times = [i/per_tick for i in range(round(end*per_tick)+1)]
    support_times = times
    if extra:
        times = sorted(set(times).union(extra))
    binary = bytearray()
    names, views, accessors, animations = [], [], [], []

    def accessor(rows, kind):
        start = len(binary)
        for row in rows:
            binary.extend(struct.pack("<"+"f"*len(row), *row))
        views.append(dict(buffer=0, byteOffset=start, byteLength=len(binary)-start))
        accessors.append(dict(bufferView=len(views)-1, componentType=5126, count=len(rows), type=kind))
        return len(accessors)-1

    clock = accessor([(t/20,) for t in times], "SCALAR")
    accessors[0].update(min=[0], max=[end/20])
    for view, draw, axes in (("body", body, files_axes), ("own", own, tuple)):
        if draw is None:
            continue
        samplers, channels = [], []
        poses = [{k: v if len(v) == 2 else (v, None) for k, v in draw(t).items()} for t in times]

        def channel(node, path, rows, kind):
            channels.append(dict(sampler=len(samplers), target=dict(node=node, path=path)))
            samplers.append(dict(input=clock, output=accessor(rows, kind), interpolation="LINEAR"))

        for name in poses[0]:
            names.append(name)
            if poses[0][name][1] is not None:
                channel(len(names)-1, "translation", [p[name][1] for p in poses], "VEC3")
            channel(len(names)-1, "rotation", [axes(p[name][0]) for p in poses], "VEC4")
        animations.append(dict(name=view, channels=channels, samplers=samplers))
    uri = "data:application/octet-stream;base64,"+b64encode(binary).decode()
    drawing = dict(asset=dict(version="2.0"), scene=0, scenes=[dict(nodes=list(range(len(names))))],
                nodes=[dict(name=name) for name in names], accessors=accessors, bufferViews=views,
                buffers=[dict(byteLength=len(binary), uri=uri)], animations=animations)

    if support is not None:
        if per_tick != 4 or times[-1] != end:
            raise ValueError("support needs quarter ticks through the end")
        drawing["extras"] = dict(slop_support=support(support_times))
    return drawing


def write(file, gltf):
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(json.dumps(gltf, separators=(",", ":"))+"\n")
