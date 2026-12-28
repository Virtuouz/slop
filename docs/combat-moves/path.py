"""Reads the moves in data/ and works out where a weapon's end is at any time.

A key of a path is [tick, side, up, out]: degrees to the weapon's side (+) or the other (-),
degrees up from level, and blocks from the shoulders to the weapon's end. Up may go past 90,
over the head to behind. Only the standard library is needed.
"""
import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
ORDER = [
    "sword", "short_sword", "dagger", "hatchet", "mace", "sickle",
    "hammer", "battle_axe", "greatsword", "ultra_greatsword", "spear", "scythe",
    "pair_blades", "pair_daggers", "pair_heads", "pair_sword_dagger",
]


def load():
    return {k: json.loads((HERE / "data" / f"{k}.json").read_text()) for k in ORDER}


def curve(keys, t):
    """A smooth way through the keys that never swings past one (monotone cubic)."""
    if t <= keys[0][0]:
        return keys[0][1:]
    if t >= keys[-1][0]:
        return keys[-1][1:]
    i = max(n for n, k in enumerate(keys[:-1]) if k[0] <= t)
    a, b = keys[i], keys[i + 1]
    h = b[0] - a[0]
    u = (t - a[0]) / h

    def slope(n, c):
        if n in (0, len(keys) - 1):
            m = min(n, len(keys) - 2)
            return (keys[m + 1][c] - keys[m][c]) / (keys[m + 1][0] - keys[m][0])
        h0, h1 = keys[n][0] - keys[n - 1][0], keys[n + 1][0] - keys[n][0]
        d0 = (keys[n][c] - keys[n - 1][c]) / h0
        d1 = (keys[n + 1][c] - keys[n][c]) / h1
        if d0 * d1 <= 0:
            return 0
        w0, w1 = 2 * h1 + h0, h1 + 2 * h0
        return (w0 + w1) / (w0 / d0 + w1 / d1)

    return [
        (2 * u**3 - 3 * u**2 + 1) * a[c] + (u**3 - 2 * u**2 + u) * h * slope(i, c)
        + (3 * u**2 - 2 * u**3) * b[c] + (u**3 - u**2) * h * slope(i + 1, c)
        for c in (1, 2, 3)
    ]


def place(pose):
    """Right, up and ahead of the shoulders, in blocks."""
    side, up, out = math.radians(pose[0]), math.radians(pose[1]), pose[2]
    return (out * math.cos(up) * math.sin(side), out * math.sin(up),
            out * math.cos(up) * math.cos(side))


def tip(keys, t):
    return place(curve(keys, t))


def hits(kind):
    return [b["hit"] for b in kind["phrase"]]


def gaps(kind):
    """From each hit to the next, the last one back to the first of the next phrase."""
    h = hits(kind)
    return [round(b - a, 2) for a, b in zip(h, h[1:] + [kind["ticks"] + h[0]])]
