"""A weapon in each hand. Time each arm, the trunk and optionally the legs separately.
Keep every key and fill in the quarter ticks before solving one Move.

Everything is given as the right-handed master sees it: headings to the right for either
hand. A fist is hand=(right, down, fold) from its own shoulder, a blade (heading, elevation).
A reverse grip is the same closed fist with the blade out of its other end: point it down
or back and the solver keeps it square to the forearm, as for any blade.

A closed fist holds its blade square to the forearm. So an arm cannot lie along its own
blade: a thrust is punched with a folded arm, the forearm across and the blade ahead, and
in a hook the blade trails the fist by about 90 degrees less half the fold. Where a key
asks for more, the fist is slid off the blade's line, and phrase() says so past SLIDE."""
from dataclasses import replace
from hashlib import sha256
from math import acos, asin, atan2, cos, degrees, radians, sin, sqrt
from pathlib import Path
import pickle

from kit import EASE, ROOT, Kind, Pose, aim, arc, blend, key, strain

# The trial pair: the placeholder dagger's own numbers, so that reach is the engine's.
DAGGER = Kind("dagger", .55, dict(edge=[[0, 0, .05], [0, 0, .42]], blade=[[0, 0, 0], [0, 0, .55]]),
              radius=.095, pair=True, kink=65, moveset="slop_combat:dagger")
GRIP = Pose(10, 0, 0, (0, 0, 0, 0), (0, 0), (0, 0, 0, 0, 0))
SLIDE = 48  # degrees a fist may leave its key in danger, or four times what it may open
PLANES = range(-110, 61, 10)  # where an elbow can be, as kit.grip has it
SLIDES = range(0, 61, 12)
AROUND = range(-135, 181, 45)
KEEP = 130  # ways kept for each quarter tick


def body(tick, ease="settle", **parts):
    """One key of the body: height, twist, lean, bank, shift, head, feet, face."""
    return tick, ease, parts


def hand(tick, fist, blade, ease="settle", via=None, eye=None):
    """One key of an arm. via: a blade line the steel passes on its way here from the last
    key, on one flat circle. eye: this fist and blade in the own view, if the usual guess
    hides the aim or loses the hand: (right, up, ahead, heading, elevation)."""
    return tick, ease, fist, blade, via, eye


def seen(fist, blade, side):
    """A guess at the own view from the drawn arm: the fist a little nearer the middle,
    higher and further ahead than the shoulder has it, so that a load leaves the frame and
    a strike comes back into it."""
    heading, dip, fold = fist
    x, y, z = aim(heading, -dip)
    reach = .7*cos(radians(fold)/2)
    x, y, z = .7*(side*.31+reach*x), -.25+reach*y+.28, max(-.3, reach*z+.45)
    # Never over the aim: a fist that would cover it passes below.
    if z > .1 and sqrt(x*x+y*y) < .36*z:
        y = -sqrt((.36*z)**2-x*x)
    return round(x, 3), round(y, 3), round(z, 3), blade[0], blade[1]


def _track(rows, t):
    for i in range(1, len(rows)):
        if t <= rows[i][0]:
            a, b = rows[i-1], rows[i]
            return a, b, EASE[b[1]]((t-a[0])/(b[0]-a[0]))
    return rows[-2], rows[-1], 1


def _arm(rows, t, side):
    before, after, u = _track(rows, t)
    fist = blend(before[2], after[2], u)
    if after[4]:
        # Beyond the end the steel runs on along its circle: an overshoot stays in the plane.
        line = arc(before[3], after[4], after[3], 96, .25)
        i = min(95, int(u*96))
        steel = (blend(line[i], line[i+1], u*96-i) if u <= 1
                 else blend(line[96], line[97], (u-1)/.25))
    else:
        steel = blend(before[3], after[3], u)
    eye = None
    if before[5] or after[5]:
        eye = blend(before[5] or seen(before[2], before[3], side),
                    after[5] or seen(after[2], after[3], side), u)
    return fist, steel, eye


def _ways(fist, steel, side):
    """The arms that could hold this, cheapest first: (cost, how far the fist is from its
    key as a vector, degrees it is slid, arm), by elbow plane and by where the fist is slid
    to off the blade's own line. Solved as a right arm, in the mirror for the left."""
    heading, dip, fold = side*fist[0], fist[1], fist[2]
    steel = side*steel[0], steel[1]
    h, b = aim(heading, -dip), aim(*steel)
    along = sum(i*j for i, j in zip(h, b))
    across = [i-along*j for i, j in zip(h, b)]
    size = sqrt(sum(i*i for i in across))
    if size < 1e-3:
        across, size = [b[2], 0, -b[0]], sqrt(b[0]**2+b[2]**2) or 1
    across = [i/size for i in across]
    other = [b[(i+1) % 3]*across[(i+2) % 3]-b[(i+2) % 3]*across[(i+1) % 3] for i in range(3)]
    start = degrees(acos(max(-1, min(1, along))))
    ways = []
    for slide in SLIDES:
        # Further from the blade's line, and around it: a blade that passes through the
        # arm's own line must be able to push the fist round it, not from side to side.
        angle = radians(min(90, start+slide) if along >= 0 else max(90, start-slide))
        for around in AROUND if slide else (0,):
            c, d = cos(radians(around)), sin(radians(around))
            way = [cos(angle)*j+sin(angle)*(c*i+d*k) for i, j, k in zip(across, b, other)]
            moved = degrees(acos(max(-1, min(1, sum(i*j for i, j in zip(way, h))))))
            turned = degrees(atan2(way[0], way[2]))
            turned += round((heading-turned)/360)*360
            down = -degrees(asin(max(-1, min(1, way[1]))))
            off = tuple(i-j for i, j in zip(way, h))
            for plane in PLANES:
                arm = turned, down, plane, fold
                open_ = strain(replace(GRIP, arm=arm, blade=steel))
                ways.append((3*max(0, open_-2)+.2*open_+.7*moved+.01*abs(plane+20),
                             off, round(moved), arm))
    return sorted(ways)[:KEEP]


def _solve(rows, side):
    """One arm through the whole move: the cheapest way that also moves calmly from one
    quarter tick to the next and ends as it began."""
    ways = [_ways(fist, steel, side) for fist, steel in rows]
    best, back = [0]+[1e9]*(len(ways[0])-1), []
    for now, last in zip(ways[1:], ways):
        cost, came = [], []
        for c, off, _, arm in now:
            least, source = 1e18, 0
            for j, (_, was, _, old) in enumerate(last):
                if best[j] >= 1e9:
                    continue
                price = (best[j]+.02*(arm[2]-old[2])**2
                         + 500*sum((p-q)**2 for p, q in zip(off, was)))
                if price < least:
                    least, source = price, j
            cost.append(least+c)
            came.append(source)
        best = cost
        back.append(came)
    at = 0 if rows[0] == rows[-1] else best.index(min(best))
    chosen = [at]
    for came in reversed(back):
        at = came[at]
        chosen.append(at)
    chosen.reverse()
    return [(way[i][3], way[i][2]) for way, i in zip(ways, chosen)]


def phrase(end, trunk, right, left, guard, live=(), *, legs=()):
    """The keys of a move for a pair. trunk, right and left are lists of body() and hand()
    keys, each from tick 0 to end. legs takes body() keys with feet and optional
    height and shift. Each key changes the guard pose. live: (from, to) spans in which to report a fist that left its key."""
    tracks = [("body", trunk), ("right", right), ("left", left)]
    if legs:
        tracks.append(("legs", legs))
        if any("feet" in row[2] for row in trunk) or any(
                set(row[2]) - {"height", "feet", "shift"} for row in legs):
            raise ValueError("legs own feet and may drive height and shift")
    for name, rows in tracks:
        ticks = [row[0] for row in rows]
        if not ticks or ticks[0] != 0 or ticks[-1] != end or ticks != sorted(set(ticks)):
            raise ValueError(f"{name} keys run from 0 to {end} in order")
    # The arms take a few seconds to solve. Keep what the same keys gave last time.
    mark = sha256((repr((end, trunk, right, left, guard, live, legs))
                   + Path(__file__).read_text()).encode()).hexdigest()[:24]
    kept = ROOT/"build/sketch/twin"/(mark+".pickle")
    if kept.exists():
        return pickle.loads(kept.read_bytes())
    parts = {name: getattr(guard, name) for name in
             ("height", "twist", "lean", "bank", "shift", "head", "feet", "face")}
    trunk = [(t, ease, parts | changes) for t, ease, changes in trunk]
    times = sorted({i/4 for i in range(round(end*4)+1)}
                   | {row[0] for _, rows in tracks for row in rows})
    if legs:
        names = {"feet"} | {name for _, _, changes in legs for name in changes}
        defaults = {name: parts[name] for name in names}
        legs = [(t, ease, defaults | changes) for t, ease, changes in legs]
    changes = []
    for t in times:
        before, after, u = _track(trunk, t)
        changes.append({name: blend(before[2][name], after[2][name], u) for name in parts})
        if legs:
            before, after, u = _track(legs, t)
            changes[-1].update({name: blend(before[2][name], after[2][name], u)
                                for name in defaults})
    worst = (0, "")
    for rows, side in ((right, 1), (left, -1)):
        wanted = [_arm(rows, t, side) for t in times]
        arms = _solve([(fist, steel) for fist, steel, _ in wanted], side)
        name = "right" if side > 0 else "left"
        for t, change, (fist, steel, eye), (arm, slide) in zip(times, changes, wanted, arms):
            if any(a-.5 <= t <= b for a, b in live):
                open_ = strain(replace(GRIP, arm=arm, blade=(side*steel[0], steel[1])))
                worst = max(worst, (slide, f"{name} fist slid {slide} degrees off its key to "
                                           f"stay closed at tick {t:g}"),
                            (4*open_, f"{name} fist would open {open_:.0f} degrees at tick {t:g}"))
            arm = side*arm[0], arm[1], side*arm[2], arm[3]
            change |= ({"arm": arm, "blade": steel, "eye": eye or seen(fist, steel, 1)}
                       if side > 0 else
                       {"free": arm, "twin": steel, "eye2": eye or seen(fist, steel, -1)})
    keys = tuple(key(t, "guard", "pass", **change) for t, change in zip(times, changes))
    if worst[0] > SLIDE:
        keys = (replace(keys[0], note=worst[1]), *keys[1:])
    kept.parent.mkdir(parents=True, exist_ok=True)
    kept.write_bytes(pickle.dumps(keys))
    return keys


def ready(height, twist, lean, right, left, **parts):
    """A guard for a pair from its two hands, each (fist, blade)."""
    (fist, steel), (fist2, steel2) = right, left
    arm, arm2 = (_solve([hold], side)[0][0] for hold, side in ((right, 1), (left, -1)))
    return Pose(height, twist, lean, arm, steel, seen(fist, steel, 1),
                (-arm2[0], arm2[1], -arm2[2], arm2[3]), twin=steel2,
                eye2=seen(fist2, steel2, -1), **parts)


def strain2(pose):
    """Degrees the left fist would have to open, as strain() counts them for the right."""
    heading, dip, plane, fold = pose.free
    return strain(replace(pose, arm=(-heading, dip, -plane, fold),
                          blade=(-pose.twin[0], pose.twin[1])))
