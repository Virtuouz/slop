"""Choose a continuous sequence of frames before baking the in-between poses."""
from math import acos, sin, sqrt

from bake import Z, look, mul


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def nearest(a, b, half_turn):
    if half_turn:
        # Local +Z is the haft. Either end of the head can lead.
        other = mul(b, Z(180))
        if abs(dot(a, other)) > abs(dot(a, b))+1e-10:
            b = other
    return tuple(-x for x in b) if dot(a, b) < 0 else b


def slerp(a, b, u):
    """Adjacent unit frames, already on the same hemisphere."""
    d = dot(a, b)
    if d > .99999:
        q = tuple(x+(y-x)*u for x, y in zip(a, b))
        length = sqrt(dot(q, q))
        return tuple(x/length for x in q)
    angle = acos(d)
    return tuple((x*sin((1-u)*angle)+y*sin(u*angle))/sin(angle) for x, y in zip(a, b))


def frames(poses, weapon):
    body, own = [], []
    for p in poses:
        for track, q in ((body, weapon.line(p, 0)), (own, look(*p.eye[3:], 180-p.hold[1]))):
            track.append(nearest(track[-1], q, weapon.half_turn) if track else q)
    return body, own


def mirror(q):
    x, y, z, w = q
    return x, -y, -z, w


def clearance(grip, along, neck, hips):
    """Keep the leading haft outside Preview's torso capsule while solving both reaches."""
    bottom = (hips[0], 24-hips[1], hips[2])
    spine = tuple(b-a for a, b in zip(neck, bottom))
    worst = 0
    for at in range(4, 17, 2):
        point = tuple(g+at*d-n for g, d, n in zip(grip, along, neck))
        u = max(0, min(1, dot(point, spine)/max(.001, dot(spine, spine))))
        gap = tuple(p-u*s for p, s in zip(point, spine))
        depth = 3.6-sqrt(dot(gap, gap))
        if depth > worst:
            worst = depth
            offset = gap
    if worst <= 0:
        return grip
    factor = worst/max(.01, 3.6-worst)
    return tuple(g+v*factor for g, v in zip(grip, offset))
