"""Where the body is in a move that leaves the ground, seen from the side: for the drawing, and to
check that two arms can hold the blade where its path says.

Everything is (ahead, up) in blocks from where the feet stood. Only the standard library is needed.
"""
import math

from path import curve

ARM, BLADE, TRUNK, LEG = 0.62, 2.05, 0.55, 0.42
SHOULDER = 1.4


def along(keys, t):
    """The value or values of keys [tick, ...] at a time."""
    padded = [[*k, 0, 0, 0][:4] for k in keys]
    return curve(padded, t)


def feet(move, t):
    """How far ahead and how high the feet have come."""
    ahead, up, _ = along(move["flight"]["way"], t)
    return ahead, up


def end(move, t):
    """The weapon's end. Paths count from the shoulders of someone who stands upright."""
    z, y = feet(move, t)
    _, up, out = curve(move["path"], t)
    side = math.radians(curve(move["path"], t)[0])
    up = math.radians(up)
    return z + out * math.cos(up) * math.cos(side), y + SHOULDER + out * math.sin(up)


def joint(a, b, first, second, toward):
    """A knee or an elbow between two points, bent toward a direction."""
    dz, dy = b[0] - a[0], b[1] - a[1]
    far = max(1e-6, math.hypot(dz, dy))
    reach = min(far, first + second - 1e-6)
    run = (first**2 - second**2 + reach**2) / (2 * reach)
    off = math.sqrt(max(0, first**2 - run**2))
    nz, ny = -dy / far, dz / far
    if nz * toward[0] + ny * toward[1] < 0:
        nz, ny = -nz, -ny
    return a[0] + dz / far * run + nz * off, a[1] + dy / far * run + ny * off


def pose(move, t):
    """Hip, neck, head, knee, foot, fists and the weapon's end. The lean turns forward, 360 is a whole flip."""
    z, y = feet(move, t)
    lean, hip_up, tuck = along(move["body"], t)
    a = math.radians(lean)
    up, front = (math.sin(a), math.cos(a)), (math.cos(a), -math.sin(a))
    at = lambda p, *way: (p[0] + sum(v[0] * d for v, d in way), p[1] + sum(v[1] * d for v, d in way))
    hip = (z - 0.12 * (1 - tuck), y + hip_up)
    neck = at(hip, (up, TRUNK))
    flight = move["flight"]
    if flight["launch"] < t < flight["land"]:
        foot = at(hip, (up, -0.78 + 0.5 * tuck), (front, 0.08 + 0.12 * tuck))
    else:
        foot = (z, y)
    tip = end(move, t)
    far = math.dist(neck, tip)
    arm = max(abs(far - BLADE), min(ARM, far + BLADE))
    fists = joint(neck, tip, arm, BLADE, front)
    return {"hip": hip, "neck": neck, "head": at(neck, (up, 0.24)), "knee": joint(hip, foot, LEG, LEG, front),
            "foot": foot, "fists": fists, "tip": tip, "arm": arm}
