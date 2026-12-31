"""Read a packed performance in blocks and clip ticks, without a graph or profile."""
from bisect import bisect_right
from dataclasses import dataclass
from math import acos, dist, hypot, sin

from bake import apply


def delta(a, b):
    return tuple(y-x for x, y in zip(a, b))


def add(a, b):
    return tuple(x+y for x, y in zip(a, b))


def pose(rows, tick):
    # The compiler reduces constant runs. Keep opposite quaternion signs on one arc.
    j = bisect_right(rows, tick, key=lambda row: row[0])
    a, b = rows[max(0, j-1)], rows[min(len(rows)-1, j)]
    u = (tick-a[0])/(b[0]-a[0]) if a != b else 0
    xyz = tuple(x+(y-x)*u for x, y in zip(a[1:4], b[1:4]))
    dot = sum(x*y for x, y in zip(a[4:], b[4:]))
    sign = -1 if dot < 0 else 1
    left, right = 1-u, u
    if abs(dot) < .999999:
        angle = acos(abs(dot))
        left, right = sin(left*angle), sin(right*angle)
    q = [x*left+sign*y*right for x, y in zip(a[4:], b[4:])]
    size = hypot(*q)
    return xyz, tuple(x/size for x in q)


@dataclass(frozen=True)
class Frame:
    hip: tuple
    head: tuple
    grip: tuple
    root: tuple
    grounded: bool = False
    vertical: float = 0


def frames(path, support, surface=None):
    art = support["art"]
    sections = art["strike"]
    if surface is None:
        if len(sections) != 1:
            raise ValueError(f"select --surface from {list(sections)}")
        surface = next(iter(sections))
    section = sections[surface]
    centre = tuple((a+b)/2 for a, b in zip(section["start"], section["end"]))
    track = path["tracks"][section["track"]]
    end = support["pelvis"][-1][0]
    for i in range(round(end*4)+1):
        tick = i/4
        root, facing = pose(art["root"], tick)
        hip, _ = pose(support["pelvis"], tick)
        grip, turn = pose(track, tick)
        head = add(grip, apply(turn, centre))

        def room(point):
            return add(root, apply(facing, point))

        grounded = any(span["mode"] in ("plant", "pivot") and span["from"] <= tick
                       and (tick < span["to"] or tick == span["to"] == end)
                       for span in art.get("spans", ()))
        # Either end can enter the target before the centre, especially on a drop.
        end_point = room(add(grip, apply(turn, section["end"])))
        middle = room(head)
        vertical = abs(end_point[1]-middle[1])+section.get("radius", 0)
        yield Frame(room(hip), middle, room(grip), root, grounded, vertical)


def strikes(samples, speed=.45, height=2.25, width=1.25, bottom=0):
    """Group fast passes in front. Rank contact by speed near the line of aim."""
    spans = []
    for i, (a, b) in enumerate(zip(samples, samples[1:])):
        velocity = delta(a.head, b.head)
        rate = 4*hypot(*velocity)
        x, y, z = (v/2 for v in add(a.head, b.head))
        x -= (a.hip[0]+b.hip[0])/2
        z -= (a.hip[2]+b.hip[2])/2
        # Count transverse cuts and descending blows, but not a pull straight back.
        extent = (a.vertical+b.vertical)/2
        if (rate < speed or z <= 0 or abs(x) > width or y+extent < bottom or y-extent > height
                or -velocity[2] > hypot(*velocity[:2])):
            continue
        tick = i/4
        score = rate/(1+x*x)
        if not spans or spans[-1]["at"][1] != tick:
            spans.append(dict(at=[tick, tick], score=0, peak=0))
        span = spans[-1]
        span["at"][1] = tick+.25
        span["peak"] = max(rate, span["peak"])
        if score > span["score"]:
            span.update(score=score, contact=tick+.125)
    for span in spans:
        del span["score"]
        span["peak"] = round(span["peak"], 4)
    return spans


def step(samples):
    """Transfer room hip displacement to the player. Keep compression in the pose."""
    rows = []
    for i, frame in enumerate(samples):
        x, y, z = delta(samples[0].hip, frame.hip)
        rows.append([i/4, round(x, 5), 0 if frame.grounded else round(max(0, y), 5), round(z, 5)])
    return rows


def leave(samples, after, following):
    """Compare hand, weapon and hip positions at the incoming stance and match velocity."""
    def speed(i):
        a, b = samples[i-1:i+1]
        return dist(a.head, b.head)+dist(a.hip, b.hip)

    def cost(i):
        a, b = samples[i-1:i+1]
        c, d = following[:2]
        mismatch = dist(delta(a.head, b.head), delta(c.head, d.head))
        for p, q in ((b.head, c.head), (b.grip, c.grip), (b.hip, c.hip)):
            mismatch += dist(delta(b.root, p), delta(c.root, q))
        return mismatch

    start = max(1, round(after*4))
    # Offer the first rest before the return to carry. Also allow a moving handoff
    # if the next drawing picks up that motion with less of a jump.
    end = len(samples)-1
    for i in range(start, end):
        if speed(i) <= .05 and speed(i) <= speed(i+1):
            end = i
            break
    rank = (lambda i: cost(i)+speed(i)) if following else speed
    return min(range(start, end+1), key=rank)/4


def propose(samples, following=None, fraction=.4, entry=None, **target):
    passes = strikes(samples, **target)
    # A pickup can start halfway through a fast return or skip it altogether.
    pickup = []
    if entry is not None:
        while passes and passes[0]["at"][1] <= entry:
            pickup.append(passes.pop(0))
        if passes and (passes[0]["at"][0] < entry or
                       len(passes) > 1 and passes[0]["at"][0] == entry):
            pickup.append(passes.pop(0))
    peak = max((s["peak"] for s in passes), default=0)
    spans = [s for s in passes if s["peak"] >= fraction*peak]
    tier = int(bool(spans)) + int(peak >= 1) + int(peak >= 2)
    after = spans[-1]["at"][1] if spans else (len(samples)-1)/4
    travel = step(samples)
    apex = max(travel, key=lambda row: row[2])
    return dict(graph=dict(step=travel, blows=[dict(at=s["at"]) for s in spans]),
                profile=dict(exits=[dict(open=after, yield_at=leave(samples, after, following))]),
                contacts=[s["contact"] for s in spans], peak=peak, lift=[apex[0], apex[2]],
                speed_tier=tier, pickup=pickup,
                weaker=[s for s in passes if s["peak"] < fraction*peak])
