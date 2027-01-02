"""Clock of the walking charge. Shared by the drawing, the cuts and the pack."""
from math import floor

WALK = .205          # blocks a tick, measured in the client while charging
TOP = 51.0           # the highest state starts here and repeats
LAP = 10.0
END = TOP+10*LAP     # the selector restarts the clip here
STRIKE = 330         # shaft heading when face B meets a target dead ahead
CLASSES = (126, 216, 306, 396)
# Tick, unwrapped shaft heading, degrees a tick. Laps of 24, 16 and 11 ticks.
TURN = ((0, 189, 0), (3, 211, 13.5), (24, 549, 18), (40, 909, 27), (TOP, 1269, 360/LAP))
LEVELS = (0, 20, 40)


def ease(x):
    x = max(0, min(1, x))
    return x*x*(3-2*x)


def hermite(t, keys):
    """Cubic through (time, value, speed) keys."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, x, v), (b, y, w) in zip(keys, keys[1:]):
        if t <= b:
            d = b-a
            f = (t-a)/d
            return ((2*f**3-3*f*f+1)*x+(f**3-2*f*f+f)*d*v
                    + (-2*f**3+3*f*f)*y+(f**3-f*f)*d*w)
    return keys[-1][1]


def path(t, keys):
    """Eased steps through (time, value) keys."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, x), (b, y) in zip(keys, keys[1:]):
        if t <= b:
            return x+(y-x)*ease((t-a)/(b-a))
    return keys[-1][1]


def curve(t, keys):
    """Smooth through (time, value) keys. Flat only where the value turns round."""
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    slopes = []
    for i, (at, y) in enumerate(keys):
        if i in (0, len(keys)-1):
            slopes.append(0)
            continue
        (a, x), (b, z) = keys[i-1], keys[i+1]
        slopes.append(0 if (y-x)*(z-y) <= 0 else (z-x)/(b-a))
    return hermite(t, [(at, y, m) for (at, y), m in zip(keys, slopes)])


def heading(t):
    return 1269+360/LAP*(t-TOP) if t >= TOP else hermite(t, TURN)


def speed(t):
    return (heading(t+.01)-heading(t-.01))/.02


def build(t):
    """Zero at the press, then one, two and three. Most of the change comes in
    the first lap, so a level two release already shows two different wheels."""
    keys = ((0, 0), (12, 1), (24, 2), (40, 3))
    for (a, x), (b, y) in zip(keys, keys[1:]):
        if t <= b:
            return x+(y-x)*(t-a)/(b-a)
    return 3


def level(t):
    return 1+sum(t >= after for after in LEVELS[1:])


def remaining(theta):
    """Degrees to the strike. Under a quarter turn goes round once more."""
    left = (STRIKE-theta) % 360
    return left+360 if left < 90 else left


def pickup(theta):
    return CLASSES[int((remaining(theta)-90)//90)]


def release(tier, kind):
    """Elapsed tick whose pose opens this cut, on the quarter-tick clock."""
    first, last = ((3, 20), (24, 40), (TOP, TOP+LAP))[tier-1]
    best = None
    t = first
    while t < last:
        if pickup(heading(t)) == kind:
            # Sixty percent through the quarter: a late key-up never runs backwards far.
            into = (remaining(heading(t))-90) % 90
            score = abs(into-36)
            if best is None or score < best[0]:
                best = score, t
        t += .25
    if best is None:
        # Level one ends before this quarter. Use its last pose.
        return floor((last-.25)*4)/4
    return best[1]


def thresholds():
    """(elapsed, level, pickup) whenever either changes during one pass of the clip."""
    rows, before = [], None
    t = 0.0
    while t < END:
        now = level(t), pickup(heading(t))
        if now != before:
            rows.append((t, *now))
            before = now
        t += .25
    return rows
