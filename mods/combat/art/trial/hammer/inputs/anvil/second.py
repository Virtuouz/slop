"""Targeted changes to the five selected roughs. Preserve their toe anchors."""
from copy import deepcopy
from mathutils import Vector
from take import sample, midpoint, v
from polish import bridge, chain, collisions, gloves, prepare, sweep
import polish


def revise(moves):
    from poses import moves as originals
    source = deepcopy(originals)
    first = {}
    polish.revise(first)
    moves.clear()
    for name in chain[1:5] + ['sprint']:
        keys, left, right, swing = source['sprintjump' if name == 'sprint' else name]
        if name == 'sprint':
            run, left, right, swing = first[name]
            keys = run[:4] + keys[4:]
        for i, pose in enumerate(keys):
            p = list(pose)
            t = p[0]
            if name == 'forward':
                if t == 12:
                    p[8] = 3
                if t == 14:
                    p[2], p[5], p[8] = 1.81, 46, 34
                if t == 17:
                    p[2], p[5], p[8] = 1.68, 21, 34
            if name == 'left' and 10 <= t <= 14:
                p[7] += 7
            if name == 'right' and t in (13, 15, 18):
                p[6] += 4
                p[9] = {13: -8, 15: -27, 18: -29}[t]
                if t == 13:
                    p[1], p[2] = -1.27, .25
            if name == "crouch" and t == 17:
                p[9] = -9
            if name == 'crouch' and t == 12:
                p[0], p[3], p[6] = 13, .23, 46
            if name == "sprint" and t == 19:
                p[5] = 41
            if name == 'sprint' and t == 23:
                p[5], p[8], p[9] = -54, 150, 69
            keys[i] = tuple(p)
        moves[name] = keys, left, right, swing


def clock(name, t):
    lead = dict(forward=.5, left=.5, right=1.5, crouch=.5, sprint=.25)[name]
    if name == "right":
        lead += .03 * max(-1, min(1, t - 10.25))
    if name == "crouch":
        lead += .16 * max(-1, min(1, t - 9.25))
    return t + lead * min(1, t / 8, max(0, (24 - t) / 9))


def grip(axis, guide, shoulders, gap, slide, chest, neck, hip, waist, look, pelvis, name, t):
    if name == 'sweep':
        return polish.grip(axis, guide, shoulders, gap, slide, chest, neck, hip, waist, look, pelvis)
    # Preserve the drawing's hand spacing and slide. Move both hands together
    # in the horizontal plane so clearance cannot shorten the downward stroke.
    margin = .21 if name == "right" and 5 < t < 7 else .116
    constraints = polish.clearance_planes(axis, gap, chest, neck, hip, waist, look, pelvis, margin)
    mid = midpoint(guide, axis, gap / 2, shoulders, False)
    front = chest @ v(0, 1, 0)
    if name == "right":
        front = front.lerp(v(-1, .25, 0), sample([(1, 0), (3, 1), (5, 1), (7, 0)], t)[0])
    front.z = 0
    front.normalize()
    for _ in range(6):
        for planes in constraints:
            if any(d - u.dot(mid) + dot * slide < -.00001 for u, dot, d in planes):
                continue
            mid += front * min((d - u.dot(mid) + dot * slide + .001) / u.dot(front)
                               for u, dot, d in planes if u.dot(front) > .015)
    return mid, slide


def accent(name, side, t):
    result = Vector()
    for key, a, b, c, d, delta in [
        ("forwardr", 14.25, 15.7, 21, 23, (-.065, .13, .045)),
        ("forwardl", 11, 12, 13.5, 15, (-.06, -.01, .045)),
        ("sprintl", 12, 13.25, 14.5, 16, (-.065, -.02, .09)),
        ("rightr", 0.6, 2.25, 5.6, 6.6, (.16, .01, -.1)),
        ("crouchl", 15, 16, 17, 18, (-.01, .014, -.01)),
        ("crouchl", 22, 23, 24, 25, (.015, 0, .012)),
        ("crouchl", 8, 9, 10, 11, (0, .05, .04)),
        ("crouchl", 22, 24, 26.5, 28, (0, .015, .05)),
    ]:
        if name + side == key:
            result += Vector(delta) * sample([(a, 0), (b, 1), (c, 1), (d, 0)], t)[0]
    return result


def hands(row, name, t, linked):
    if linked and name in ("left", "right"):
        end = 30 if name == "left" else 31
        row["arm.l"][2] += sample([(end - 4, 0), (end - 2.8, .026), (end - .5, .026), (end, 0)], t)[0]
    polish.hands(row, name, t, linked, accent)
