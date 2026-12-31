"""Rolls: whole-body moves that turn over and stand on hands and feet in turn.

A roll is drawn in the body's own frame and turned as a whole. Whatever is planted holds the
body: it pivots over that hand or foot, so nothing planted slides and the travel is what the
movement really covers. README.md says how to write one and what comes out.
"""
from dataclasses import dataclass, field, fields, replace
from math import acos, atan2, cos, degrees, hypot, pi, radians, sin, sqrt

from bake import X, Y, Z, apply, bake, curve, look, mul, rot, sleeve

PIXEL = .9375/16  # blocks in one pixel of the player model
PER_TICK = 8  # the solver's samples. The files keep every second one, a quarter tick
POINTS = ("hand_l", "hand_r", "foot_l", "foot_r", "body")
# Today's roll for every weapon, from RollConfig.DEFAULT: what a weapon's roll is compared to.
BASE = dict(ticks=8, distance=3.5, protect=(0, 6), cost=25, rest=8)
NEAR = .25  # how far a weapon's roll may be from the base in time and way, as a part of it
OFF_HAND = (-112, 72, 0, 22)  # the empty arm at rest, as kit.OFF_HAND


@dataclass(frozen=True)
class Shape:
    """One key. Everything but turn is in the body's own frame and turns with it."""
    turn: tuple = (0, 0, 0)  # degrees so far: wheel (head to the left), tumble (head forward),
    #                          face (to the right). Wheel is about the forward axis.
    twist: float = 0  # chest to the right of the hips
    lean: float = 0  # chest forward
    bank: float = 0  # chest to the left
    head: tuple = (0, 0)  # right and down of the chest
    arm: tuple = (30, 50, 10, 60)  # main arm: heading right, dip, elbow plane, fold
    blade: tuple = (20, 40)  # heading right and elevation
    free: tuple = OFF_HAND  # the other arm
    blade_l: tuple = (-20, 40)  # only drawn for a pair
    legs: tuple = ((0, 4, 0), (0, 4, 0))  # right then left: swing forward, splay out, knee
    eye: tuple = (.36, -.34, .7, -15, 50)  # own view, main fist: right, up, ahead, blade
    eye_l: tuple = (-.4, -.5, .6, 15, 50)  # own view, other fist


def _flat(value):
    if isinstance(value, tuple):
        return [x for part in value for x in _flat(part)]
    return [float(value)]


def _like(value, numbers):
    if isinstance(value, tuple):
        return tuple(_like(part, numbers) for part in value)
    return next(numbers)


def mirrored(shape, arms=True):
    """The same key to the other side. With arms=False each arm keeps its own drawing, for a
    roll that goes the other way with the weapon in the same hand."""
    def side(arm):
        return -arm[0], arm[1], -arm[2], arm[3]

    wheel, tumble, face = shape.turn
    right, left = shape.legs
    changes = dict(turn=(-wheel, tumble, -face), twist=-shape.twist, bank=-shape.bank,
                   head=(-shape.head[0], shape.head[1]), legs=(left, right))
    if arms:
        x, y, z, yaw, pitch = shape.eye
        a, b, c, d, e = shape.eye_l
        changes |= dict(arm=side(shape.free), free=side(shape.arm),
                        blade=(-shape.blade_l[0], shape.blade_l[1]),
                        blade_l=(-shape.blade[0], shape.blade[1]),
                        eye=(-a, b, c, -d, e), eye_l=(-x, y, z, -yaw, pitch))
    return replace(shape, **changes)


@dataclass(frozen=True)
class Roll:
    """One direction of one weapon's roll."""
    keys: tuple  # (tick, Shape) rows, from the stance and back to it
    plants: tuple  # (point, from, to): what stands on the floor and holds the body
    way: str = "left"  # left, right, forward or back: where it is meant to go
    hops: dict = field(default_factory=dict)  # tick the last plant ends -> pixels the flight
    #                                           rises, or (pixels, part of its speed it keeps)
    brushes: tuple = ()  # (point, from, to, reason): reaches for the floor and holds nothing
    show: tuple = ()  # the three ticks to fill black, if the widest are not the telling ones
    protect: tuple = BASE["protect"]  # ticks from and to in which no hit lands
    cost: float = BASE["cost"]  # stamina
    rest: float = BASE["rest"]  # ticks until the next roll
    leave: float = None  # the tick a saved press may go. The last key if not given
    strokes: tuple = ()  # dicts: name, at=(from, to), hand, optional
    exits: tuple = ()  # the attack contexts it hands over to, in words
    blade: float = 8.5  # the weapon from the fist to the point, in pixels
    twin: bool = False  # a second weapon in the other hand
    low: tuple = ()  # (from, to, blocks): how tall the body is in a span, for the hit box
    air: bool = False  # may begin without the floor

    @property
    def end(self):
        return self.keys[-1][0]

    def at(self, t):
        rows = [[tick, *_flat(tuple(getattr(shape, f.name) for f in fields(Shape)))]
                for tick, shape in self.keys]
        values = iter(curve(t, rows))
        first = self.keys[0][1]
        return Shape(*(_like(getattr(first, f.name), values) for f in fields(Shape)))

    def mirror(self, arms=True, **changes):
        """The roll to the other side. arms=False keeps both arms as drawn: give the keys new
        ones with edit()."""
        swap = {"l": "r", "r": "l"}
        plants = tuple((p[:-1]+swap[p[-1]] if arms or p.startswith("foot") else p, a, b)
                       for p, a, b in self.plants)
        way = {"left": "right", "right": "left"}.get(self.way, self.way)
        brushes = tuple((p[:-1]+swap[p[-1]] if arms else p, *rest) for p, *rest in self.brushes)
        other = {"main": "off", "off": "main"}
        strokes = tuple(st | {"hand": other[st.get("hand", "main")]} if arms and self.twin else st
                        for st in self.strokes)
        return replace(self, keys=tuple((t, mirrored(s, arms)) for t, s in self.keys),
                       plants=plants, brushes=brushes, way=way,
                       **dict(strokes=strokes) | changes)

    def face(self, degrees, into, out, **changes):
        """The same roll with the whole body turned to the right by so much: turning there
        over the ticks `into`, and back over the ticks `out`. A cartwheel to the left that is
        turned a quarter to the right goes forward."""
        def part(t):
            return _ease((t-into[0])/(into[1]-into[0]))*(1-_ease((t-out[0])/(out[1]-out[0])))

        return replace(self, keys=tuple(
            (t, replace(s, turn=(s.turn[0], s.turn[1], s.turn[2]+degrees*part(t))))
            for t, s in self.keys), **changes)

    def reverse(self, **changes):
        """The roll run backwards: a forward tumble becomes a backward one."""
        end, last = self.end, self.keys[-1][1].turn
        keys = tuple((end-t, replace(s, turn=tuple(a-b for a, b in zip(s.turn, last))))
                     for t, s in reversed(self.keys))
        plants = tuple((p, end-b, end-a) for p, a, b in reversed(self.plants))
        way = {"forward": "back", "back": "forward", "left": "right", "right": "left"}[self.way]
        return replace(self, keys=keys, plants=plants, way=way, **changes)

    def paced(self, ticks):
        """The same keys at other ticks, one for each key."""
        return replace(self, keys=tuple((t, s) for t, (_, s) in zip(ticks, self.keys, strict=True)))

    def edit(self, edits, **changes):
        """Other values for some keys: tick -> Shape fields."""
        if not edits.keys() <= {t for t, _ in self.keys}:
            raise ValueError("edit changes a missing key")
        return replace(self, keys=tuple((t, replace(s, **edits.get(t, {})))
                                        for t, s in self.keys), **changes)


def level(shape, leg="l"):
    """The key with that knee bent until both soles are at one height: to stand on both."""
    def gap(knee):
        legs = list(shape.legs)
        legs[leg == "l"] = (*legs[leg == "l"][:2], knee)
        fig = figure(replace(shape, legs=tuple(legs)))
        return _contact(fig, "foot_"+leg)[1]-_contact(fig, "foot_"+("r" if leg == "l" else "l"))[1]

    low, high = 0, 120
    if gap(low) > 0:
        return level(shape, "r" if leg == "l" else "l")
    for _ in range(24):
        middle = (low+high)/2
        low, high = (middle, high) if gap(middle) < 0 else (low, middle)
    legs = list(shape.legs)
    legs[leg == "l"] = (*legs[leg == "l"][:2], round(low, 2))
    return replace(shape, legs=tuple(legs))


def grip(heading, dip, fold, blade, prefer=0):
    """An arm for a fist that stays closed on that blade: picks the elbow's plane."""
    return heading, dip, min(range(-110, 111, 2), key=lambda plane: 4*_strain(
        (heading, dip, plane, fold), blade)+.05*abs(plane-prefer)), fold


def turn(shape):
    wheel, tumble, face = shape.turn
    return rot(Y(face), Z(wheel), X(tumble))


def bent(length, joint, angle):
    """Where the point `length` down a limb is, down and back, when it bends by angle (radians)
    at `joint`: the arc of the game's Bend."""
    s = length-joint+2
    if abs(angle) < 1e-3 or s <= 0:
        return length, 0
    radius, over = 4/angle, max(0, s-4)
    a = angle*min(1, s/4)
    return joint-2+radius*sin(a)+over*cos(a), radius*(1-cos(a))+over*sin(a)


def _file(q):
    """A turn of the model's axes in the room's: x left, y up, z forward."""
    x, y, z, w = q
    return x, -y, -z, w


def _add(*points):
    return tuple(sum(p[i] for p in points) for i in range(3))


def figure(shape, blade=8.5, twin=False):
    """Joints, boxes and named points of a key, from the hips, in the model's axes: x left,
    y down, z back. A box is a name, its turn, its pivot and two corners."""
    whole = turn(shape)
    pelvis = rot(whole, Y(.3*shape.twist))
    chest = rot(whole, Y(shape.twist), X(shape.lean), Z(shape.bank))
    head = rot(chest, Y(shape.head[0]), X(shape.head[1]))
    neck = _add(apply(pelvis, (0, -4, 0)), apply(chest, (0, -8, 0)))
    joints = dict(hips=pelvis, chest=chest, head=head)
    points = dict(neck=neck, crown=_add(neck, apply(head, (0, -8, 0))))
    boxes = [("head", head, neck, (-4, -8, -4), (4, 0, 4)),
             ("chest", chest, neck, (-4, 0, -2), (4, 8, 2)),
             ("hips", pelvis, (0, 0, 0), (-4, -4, -2), (4, 0, 2))]
    ends = {}
    for side, suffix, drawn, steel in ((-1, "_r", shape.arm, shape.blade),
                                       (1, "_l", shape.free, shape.blade_l)):
        upper, elbow = sleeve(*drawn)
        upper = mul(whole, upper)
        lower = mul(upper, elbow)
        shoulder = _add(neck, apply(chest, (5*side, 2, 0)))
        angle = -radians(drawn[3])

        def along(length, upper=upper, shoulder=shoulder, angle=angle, side=side):
            return _add(shoulder, apply(upper, (side, *bent(length, 4, angle))))

        hand = along(10)
        joints["arm"+suffix], joints["elbow"+suffix] = upper, elbow
        points["shoulder"+suffix], points["fist"+suffix], points["hand"+suffix] = (
            shoulder, along(9), hand)
        boxes += [("arm"+suffix, upper, shoulder, (side-2, -2, -2), (side+2, 4, 2)),
                  ("fore"+suffix, lower, hand, (-2, -6, -2), (2, 0, 2))]
        ends["hand"+suffix] = [_add(hand, apply(lower, (x, 0, z)))
                               for x in (-2, 2) for z in (-2, 2)]
        if side < 0 or twin:
            steel = rot(whole, Y(steel[0]), X(-steel[1]), Y(180))
            joints["blade"+suffix] = steel
            points["tip"+suffix] = _add(along(9), apply(steel, (0, 0, blade)))
            boxes.append(("blade"+suffix, steel, along(9), (-.35, -1.1, -2.2), (.35, 1.1, blade)))
        swing, splay, knee = shape.legs[side > 0]
        thigh = rot(pelvis, Z(-side*splay), X(-swing))
        shin = mul(thigh, X(knee))
        hip = apply(pelvis, (1.9*side, 0, 0))
        sole = _add(hip, apply(thigh, (0, *bent(12, 6, radians(knee)))))
        joints["leg"+suffix], joints["knee"+suffix] = thigh, X(knee)
        points["foot"+suffix] = sole
        boxes += [("leg"+suffix, thigh, hip, (-2, 0, -2), (2, 6, 2)),
                  ("shin"+suffix, shin, sole, (-2, -6, -2), (2, 0, 2))]
        ends["foot"+suffix] = [_add(sole, apply(shin, (x, 0, z)))
                               for x in (-2, 2) for z in (-2, 2)]
    return dict(joints=joints, boxes=boxes, points=points, ends=ends)


def corners(box):
    _, q, pivot, low, high = box
    return [_add(pivot, apply(q, (x, y, z)))
            for x in (low[0], high[0]) for y in (low[1], high[1]) for z in (low[2], high[2])]


def _contact(fig, point):
    """A planted hand or sole from the hips, in the room's axes (x left, y up, z forward):
    its middle, and the height of its lowest corner. For "body" it is the lowest corner of
    the whole figure, which the body rolls over."""
    if point == "body":
        x, y, z = max((c for box in fig["boxes"] if not box[0].startswith("blade")
                       for c in corners(box)), key=lambda c: c[1])
        return x, -y, -z
    x, _, z = fig["points"][point]
    return x, -max(c[1] for c in fig["ends"][point]), -z


def _ease(u):
    u = max(0, min(1, u))
    return u*u*(3-2*u)


def solve(roll):
    """Where the hips are at every sample, in pixels of the room from the start: x left, y up,
    z forward. Gives the frames and the notes of every landing."""
    spans = sorted(roll.plants, key=lambda s: s[1])
    for point, a, b in spans:
        if point not in POINTS or not 0 <= a < b <= roll.end:
            raise ValueError(f"plant {point} {a} to {b}: unknown point or outside the roll")
    n = round(roll.end*PER_TICK)
    figs = [figure(roll.at(i/PER_TICK), roll.blade, roll.twin) for i in range(n+1)]
    hips, drivers, landings = [], [], []
    driver = anchor = flight = None
    settle = (0, 0)
    for i, fig in enumerate(figs):
        t = i/PER_TICK
        active = [s for s in spans if s[1] <= t <= s[2]]
        now = max(active, key=lambda s: s[1]) if active else None
        if driver and driver is now and driver[0] == "body":
            # Rolling without sliding: the hips go round the corner the body lies on.
            x, low, z = _contact(figs[i-1], "body")
            a, b = (_file(turn(roll.at(j/PER_TICK))) for j in (i-1, i))
            wx, wy, wz, _ = mul(b, (-a[0], -a[1], -a[2], a[3]))
            wx, wy, wz = 2*wx, 2*wy, 2*wz
            anchor = (anchor[0]+wy*-z-wz*-low, anchor[1]+wx*-low-wy*-x)

        def held():
            x, low, z = _contact(fig, driver[0])
            lift = settle[0]*(1-_ease(t-settle[1]))
            if driver[0] == "body":
                return anchor[0], lift-low, anchor[1]
            return anchor[0]-x, lift-low, anchor[1]-z

        def flown():
            t0, p0, v, t1, y1, hop = flight
            u = (t-t0)/(t1-t0) if t1 > t0 else 0
            return (p0[0]+v[0]*(t-t0), p0[1]+(y1-p0[1])*u+4*hop*u*(1-u), p0[2]+v[1]*(t-t0))

        if now is not driver or i == 0:
            if i == 0:
                was = (0, -_contact(fig, now[0])[1] if now else 12, 0)
            else:
                was = held() if driver else flown()
            if now:
                x, low, z = _contact(fig, now[0])
                anchor = (was[0], was[2]) if now[0] == "body" else (was[0]+x, was[2]+z)
                settle = (was[1]+low, t)
                if i:
                    landings.append((now[0], t, settle[0]))
            else:
                nxt = min((s for s in spans if s[1] > t), key=lambda s: s[1], default=None)
                # Without a landing mark keep the launch height through the last frame.
                end = nxt[1] if nxt else roll.end
                height = -_contact(figs[round(end*PER_TICK)], nxt[0])[1] if nxt else was[1]
                back = hips[max(0, i-PER_TICK//2)] if i else was
                span = (i-max(0, i-PER_TICK//2))/PER_TICK
                speed = ((was[0]-back[0])/span, (was[2]-back[2])/span) if span else (0, 0)
                hop = roll.hops.get(driver[2] if driver else 0, 0)
                rise, keep = hop if isinstance(hop, tuple) else (hop, 1)
                flight = (t, was, (speed[0]*keep, speed[1]*keep), end, height, rise)
            driver = now
        hips.append(held() if driver else flown())
        drivers.append(driver[0] if driver else None)
    return figs, hips, drivers, landings


def _root(hips, way):
    """The way the player itself goes: the hips' path along the travel, calmed, never back."""
    n = len(hips)-1
    tx, tz = hips[-1][0]-hips[0][0], hips[-1][2]-hips[0][2]
    far = hypot(tx, tz) or 1
    along = [((h[0]-hips[0][0])*tx+(h[2]-hips[0][2])*tz)/far/far for h in hips]
    calm = []
    for i in range(n+1):
        k = min(i, n-i, PER_TICK)
        calm.append(sum(along[i-k:i+k+1])/(2*k+1))
    for i in range(1, n+1):
        calm[i] = max(calm[i], calm[i-1])
    return [(hips[0][0]+tx*c, hips[0][2]+tz*c) for c in calm]


@dataclass(frozen=True)
class Solved:
    roll: Roll
    figs: list
    hips: list  # pixels of the room
    drivers: list
    landings: list
    root: list  # (x, z) pixels of the room

    def frame(self, t):
        return max(0, min(len(self.figs)-1, round(t*PER_TICK)))

    def room(self, t, point):
        """A point of the model's axes from the hips, as a place in the room, in pixels."""
        h = self.hips[self.frame(t)]
        return h[0]+point[0], h[1]-point[1], h[2]-point[2]

    def named(self, t, name):
        if name == "body":
            h, (x, low, z) = self.hips[self.frame(t)], _contact(self.figs[self.frame(t)], name)
            return h[0]+x, h[1]+low, h[2]+z
        return self.room(t, self.figs[self.frame(t)]["points"][name])

    def travel(self):
        """Left and forward, in blocks."""
        return (self.root[-1][0]*PIXEL, self.root[-1][1]*PIXEL)


def solved(roll):
    figs, hips, drivers, landings = solve(roll)
    return Solved(roll, figs, hips, drivers, landings, _root(hips, roll.way))


WAYS = dict(left=(1, 0), right=(-1, 0), forward=(0, 1), back=(0, -1))


def report(s):
    """Rows of (ok, words): what can be counted without the game."""
    roll, rows = s.roll, []
    n = len(s.figs)-1
    left, forward = s.travel()
    far = hypot(left, forward)
    wx, wz = WAYS[roll.way]
    off = degrees(acos(max(-1, min(1, (left*wx+forward*wz)/(far or 1)))))
    rows.append((abs(roll.end/BASE["ticks"]-1) <= NEAR+1e-9,
                 f"lasts {roll.end:g} ticks (base {BASE['ticks']})"))
    rows.append((abs(far/BASE["distance"]-1) <= NEAR+1e-9 and off < 10,
                 f"travels {far:.2f} blocks {roll.way}, {off:.0f} degrees off the line "
                 f"(base {BASE['distance']})"))
    low, where, tick = min((s.room(i/PER_TICK, c)[1], box[0], i/PER_TICK)
                           for i, fig in enumerate(s.figs) for box in fig["boxes"]
                           for c in corners(box))
    rows.append((low > -1, f"lowest corner {low:.1f} px from the floor: {where} at tick {tick:g}"))
    for i in (0, n):
        if s.drivers[i] is None:
            rows.append((True, f"free of all supports at tick {i/PER_TICK:g}"))
    for point, t, gap in s.landings:
        rows.append((abs(gap) <= 1.5, f"{point} comes down at tick {t:g}, {gap:+.1f} px from "
                     "the floor before the body gives"))
    for point, a, b in roll.plants:
        if point == "body":
            continue
        # Whatever stands while something else already holds the body may not wander.
        spots = [s.named(i/PER_TICK, point) for i in range(round(a*PER_TICK), round(b*PER_TICK)+1)]
        slide = max(hypot(p[0]-spots[0][0], p[2]-spots[0][2]) for p in spots)
        high = max(abs(s.room(i/PER_TICK, c)[1]) for i in range(round(a*PER_TICK),
                   round(b*PER_TICK)+1) for c in [max(s.figs[i]["ends"][point],
                                                     key=lambda c: c[1])])
        rows.append((slide <= 2.5 and high <= 2,
                     f"{point} planted {a:g} to {b:g}: wanders {slide:.1f} px, "
                     f"up to {high:.1f} px off the floor"))
        if point.startswith("hand"):
            # A hand holds the body only from under its shoulder.
            suffix = point[-2:]
            leans = []
            for i in range(round(a*PER_TICK), round(b*PER_TICK)+1):
                hand, shoulder = (s.named(i/PER_TICK, name+suffix) for name in ("hand", "shoulder"))
                d = [p-q for p, q in zip(shoulder, hand)]
                leans.append((degrees(atan2(hypot(d[0], d[2]), d[1])), i/PER_TICK))
            under, mid = min(leans), leans[len(leans)//2]
            fold = max(s.roll.at(i/PER_TICK).free[3] if suffix == "_l" else
                       s.roll.at(i/PER_TICK).arm[3] for i in range(round(a*PER_TICK),
                                                                   round(b*PER_TICK)+1))
            rows.append((under[0] <= 15 and max(leans)[0] <= 55 and fold <= 40,
                         f"{point}: shoulder passes {under[0]:.0f} degrees off plumb at tick "
                         f"{under[1]:g}, {leans[0][0]:.0f} coming down, {leans[-1][0]:.0f} "
                         f"leaving, elbow at most {fold:.0f}"))
    for point, a, b, reason in roll.brushes:
        gaps = [(s.named(i/PER_TICK, point)[1], i/PER_TICK)
                for i in range(round(a*PER_TICK), round(b*PER_TICK)+1)]
        rows.append((min(gaps)[0] > -.5, f"{point} brushes {a:g} to {b:g}, nearest {min(gaps)[0]:.1f} "
                     f"px over the floor at tick {min(gaps)[1]:g}. Holds nothing: {reason}"))
    top = max((h[1], i/PER_TICK) for i, h in enumerate(s.hips))
    rows.append((True, f"hips highest {top[0]:.0f} px at tick {top[1]:g} (12 standing)"))
    first, last = roll.keys[0][1], roll.keys[-1][1]
    whole = [b-a for a, b in zip(first.turn, last.turn)]
    rows.append((replace(last, turn=first.turn) == first and all(w % 360 == 0 for w in whole),
                 f"ends in the stance it began in, after turns of {whole}"))
    gap = max(hypot(h[0]-r[0], h[2]-r[1]) for h, r in zip(s.hips, s.root))
    rows.append((gap <= 8, f"hips at most {gap:.1f} px from the player's own way"))
    fastest = max(max(abs(b-a) for a, b in zip(s.roll.at(i/PER_TICK).turn,
                                                s.roll.at((i+1)/PER_TICK).turn))*PER_TICK
                  for i in range(n))
    rows.append((fastest <= 100, f"turns {fastest:.0f} degrees a tick at its fastest"))
    for name, hand, steel in (("main", "arm", "blade"),)+((("other", "free", "blade_l"),)
                                                          if roll.twin else ()):
        worst = max((_strain(getattr(shape, hand), getattr(shape, steel)), t)
                    for t, shape in roll.keys)
        rows.append((worst[0] <= 8, f"{name} fist closed: blade {worst[0]:.0f} degrees past "
                     f"square at key {worst[1]:g}"))
    tips = [(s.named(i/PER_TICK, "tip_r")[1], i/PER_TICK) for i in range(n+1)]
    rows.append((min(tips)[0] >= 0, f"point of the blade {min(tips)[0]:.1f} px over the floor "
                 f"at its lowest, tick {min(tips)[1]:g}"))
    a, b = roll.protect
    rows.append((0 <= a < b <= roll.end, f"protected {a:g} to {b:g}, {b-a:g} ticks "
                 f"(base {BASE['protect'][1]-BASE['protect'][0]})"))
    for stroke in roll.strokes:
        a, b = stroke["at"]
        track = "tip_l" if stroke.get("hand") == "off" else "tip_r"
        path = [s.named(i/PER_TICK, track) for i in range(round(a*PER_TICK), round(b*PER_TICK)+1)]
        way = sum(sqrt(sum((q-p)**2 for p, q in zip(u, v))) for u, v in zip(path, path[1:]))
        rows.append((way*PIXEL >= 1, f"stroke {stroke['name']} {a:g} to {b:g}: the point "
                     f"travels {way*PIXEL:.1f} blocks"))
    spread = max((_spread(s, i), i/PER_TICK) for i in range(n+1))
    rows.append((spread[0] >= 28, f"widest outline {spread[0]:.0f} px across or tall "
                 f"at tick {spread[1]:g} (a standing player is 32 tall, 16 wide)"))
    return rows


def _spread(s, i):
    """How far the limbs stand out: the longest line between two of hands, feet and crown."""
    names = ("hand_l", "hand_r", "foot_l", "foot_r", "crown")
    pts = [s.figs[i]["points"][name] for name in names]
    return max(sqrt(sum((p-q)**2 for p, q in zip(a, b))) for a in pts for b in pts)


def _strain(arm, blade):
    """Degrees the fist would have to open, as kit.strain counts it."""
    heading, dip, plane, fold = arm
    upper, elbow = sleeve(heading, dip, plane, fold)
    forearm = apply(mul(upper, elbow), (0, 1, 0))
    steel = apply(rot(Y(blade[0]), X(-blade[1]), Y(180)), (0, 0, 1))
    dot = sum(a*b for a, b in zip(forearm, steel))
    return max(0, abs(degrees(asin_(dot)))-26)


def asin_(x):
    return atan2(x, sqrt(max(0, 1-x*x)))


def strongest(s, count=3):
    """The ticks whose outline reaches furthest, at least a tick and a half apart."""
    if s.roll.show:
        return list(s.roll.show)
    n = len(s.figs)-1
    ranked = sorted(range(PER_TICK, n-PER_TICK+1, PER_TICK//2), key=lambda i: -_spread(s, i))
    chosen = []
    for i in ranked:
        if all(abs(i-j) >= 1.5*PER_TICK for j in chosen):
            chosen.append(i)
        if len(chosen) == count:
            break
    return sorted(i/PER_TICK for i in chosen)


def export(s, clip):
    """The drawing as a glTF with the whole turn in its joints, and the roll file beside it."""
    roll = s.roll
    step = PER_TICK//4

    def pose(t):
        i = s.frame(t)
        joints, (x, y, z), (rx, rz) = dict(s.figs[i]["joints"]), s.hips[i], s.root[i]
        joints["hips"] = joints["hips"], ((x-rx)/16, y/16, (z-rz)/16)
        return joints

    def own(t):
        shape = roll.at(t)
        x, y, z, yaw, pitch = shape.eye
        a, b, c, d, e = shape.eye_l
        return {"hand_r": (look(yaw, pitch), (-x, y, z)),
                "elbow_r": (X(0), (-x-.2, y-.35, z-.3)),
                "hand_l": (look(d, e), (-a, b, c)),
                "elbow_l": (X(0), (-a+.2, b-.35, c-.3))}

    drawing = bake(roll.end, pose, own)
    quarter = range(0, len(s.figs), step)
    rows = [[i/PER_TICK, round(s.root[i][0]*PIXEL, 4), 0, round(s.root[i][1]*PIXEL, 4)]
            for i in quarter]
    whole = [[i/PER_TICK, *(round(v, 5) for v in _file(turn(roll.at(i/PER_TICK))))]
             for i in quarter]
    plants = []
    for point, a, b in roll.plants:
        x, _, z = s.named(a, point)
        plants.append({"point": point, "from": a, "to": b,
                       "at": [round(x*PIXEL, 3), round(z*PIXEL, 3)]})
    air = []
    for i, d in enumerate(s.drivers):
        if d is None and (i == 0 or s.drivers[i-1] is not None):
            air.append([i/PER_TICK, next((j for j in range(i, len(s.drivers))
                                          if s.drivers[j] is not None), len(s.drivers)-1)/PER_TICK])
    tall = [[i/PER_TICK, round(max(s.room(i/PER_TICK, c)[1] for box in s.figs[i]["boxes"]
                                   if not box[0].startswith("blade") for c in corners(box))
                               * PIXEL, 3)] for i in quarter]
    left, forward = s.travel()
    data = dict(
        version=1, clip=clip, ticks=roll.end, way=roll.way,
        travel=[round(left, 3), 0, round(forward, 3)], step=rows, turn=whole,
        protect=list(roll.protect), cost=roll.cost, rest=roll.rest,
        leave=roll.end if roll.leave is None else roll.leave,
        plants=plants, brushes=[{"point": p, "from": a, "to": b} for p, a, b, _ in roll.brushes],
        air=air, may_begin_in_air=roll.air, height=tall,
        strokes=[dict(optional=True, hand="main") | stroke | {"at": list(stroke["at"])}
                 for stroke in roll.strokes],
        exits=list(roll.exits))
    drawing["extras"] = dict(slop_roll=data)
    return drawing, data


