"""The large hammer: one implement in two fists, carried with its head behind.

The grip locates the main fist relative to the hips. Slide places it on the model.
Spread and release locate the other fist relative to the main one.
"""
from dataclasses import dataclass, replace
from math import asin, atan2, cos, degrees, radians, sin, sqrt
import json
import os

from bake import X, Y, Z, apply, mul, rot
from kit import IDENTITY, PIXEL, RES, ZERO, Pose, key
from kit.haft import clearance, dot, nearest
from kit.spine import down as spine_down, orientation as waist_orientation

# Scale both drums and the cage about the socket. Keep the butt and wraps fixed.
DRUM = .85
JOINT = 36/32-.05
RADIUS = 12/32*DRUM
CENTER = JOINT+RADIUS
TIP = JOINT+2*RADIUS
CAP = 28/32*DRUM
PX = 1/PIXEL  # model pixels to a block
ARM, ELBOW = 9, 4


def _bend(angle, joint, twist, p):
    """Bend.move: a point of a straight box hanging from its pivot, bent at a joint."""
    x, y, z = p
    s = y-joint+2
    if s <= 0:
        return p
    part = min(1, s/4)
    if twist:
        a = twist*part
        x, z = x*cos(a)+z*sin(a), -x*sin(a)+z*cos(a)
    if abs(angle) < 1e-3:
        return x, y, z
    turned, radius, over = angle*part, 4/angle, max(0, s-4)
    return (x, joint-2+radius*sin(turned)-z*sin(turned)+over*cos(turned),
            radius*(1-cos(turned))+z*cos(turned)+over*sin(turned))


def _conj(q):
    return -q[0], -q[1], -q[2], q[3]


def shoulders(hips, pelvis, chest, waist=None):
    """Neck and both shoulder pivots as the game's rig has them, in model pixels: x to the
    left, y down from the neck of someone standing, z back."""
    lower = mul(_conj(chest), pelvis)
    down = apply(lower, (0, 1, 0))
    bend = atan2(down[2], down[1])
    x, y, z = apply(lower, (1, 0, 0))
    y, z = y*cos(-bend)-z*sin(-bend), y*sin(-bend)+z*cos(-bend)
    twist = atan2(-z, x)
    origin = hips[0], 24-hips[1], hips[2]
    spine = (spine_down(chest, waist, pelvis) if waist else
             apply(chest, _bend(bend, 8, twist, (0, 12, 0))))
    neck = tuple(a-b for a, b in zip(origin, spine))
    return neck, {side: tuple(a+b for a, b in zip(apply(chest, (side*5, 2, 0)), neck))
                  for side in (-1, 1)}


def _unit(v):
    size = sqrt(sum(a*a for a in v)) or 1
    return tuple(a/size for a in v)


def _cross(a, b):
    return a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]


def _frame(along, toward):
    a = _unit(along)
    d = sum(i*j for i, j in zip(a, toward))
    b = tuple(i-d*j for i, j in zip(toward, a))
    if sum(i*i for i in b) < 1e-9:
        b = (a[1], a[2], a[0])
        d = sum(i*j for i, j in zip(a, b))
        b = tuple(i-d*j for i, j in zip(b, a))
    b = _unit(b)
    return a, b, _cross(a, b)


def _quaternion(columns):
    (a, b, c), (d, e, f), (g, h, i) = columns  # columns of the matrix
    trace = a+e+i
    if trace > 0:
        s = sqrt(trace+1)*2
        return (f-h)/s, (g-c)/s, (b-d)/s, s/4
    if a > e and a > i:
        s = sqrt(1+a-e-i)*2
        return s/4, (d+b)/s, (g+c)/s, (f-h)/s
    if e > i:
        s = sqrt(1+e-a-i)*2
        return (d+b)/s, s/4, (h+f)/s, (g-c)/s
    s = sqrt(1+i-a-e)*2
    return (g+c)/s, (h+f)/s, s/4, (b-d)/s


def reach(shoulder, target, side, pole):
    """An arm whose fist is at target: the upper arm's turn, the elbow's, and by how many
    pixels the target was out of reach. Side -1 is the right arm."""
    way = tuple(t-s for s, t in zip(shoulder, target))
    far = sqrt(sum(a*a for a in way))

    def fist(fold):
        return _bend(-radians(fold), ELBOW, 0, (side, ARM, 0))

    def size(fold):
        return sqrt(sum(a*a for a in fist(fold)))

    low, high = 1.5, 146
    over = max(0, far-size(low))
    if far >= size(low):
        fold = low
    elif far <= size(high):
        fold = high
    else:
        for _ in range(40):
            fold = (low+high)/2
            if size(fold) > far:
                low = fold
            else:
                high = fold
    local = _frame(fist(fold), (0, 0, 1))
    world = _frame(way if far > 1e-6 else (0, 1, 0), pole)
    # world * transpose(local), by columns.
    columns = [tuple(sum(world[k][r]*local[k][c] for k in range(3)) for r in range(3))
               for c in range(3)]
    return _quaternion(columns), X(-fold), over


@dataclass(frozen=True)
class Grips:
    slide: float
    spread: float
    release: tuple  # right, up, ahead
    local: tuple  # release in path axes

    def eye(self, fist, turn):
        x, y, z = self.release
        return tuple(a+b*self.spread*PIXEL+d*PIXEL
                     for a, b, d in zip(fist, apply(turn, (0, 0, 1)), (-x, y, z)))

    def socket(self, main):
        if not self.slide and self.local == ZERO:
            # Keep old support files byte-for-byte, including the integer zeros.
            return (ZERO if main else (0, 0, self.spread*PIXEL)), IDENTITY
        if main:
            return (0, 0, self.slide*PIXEL), IDENTITY
        x, y, z = self.local
        return (x*PIXEL, y*PIXEL, (self.slide+self.spread+z)*PIXEL), IDENTITY


@dataclass(frozen=True)
class Weapon:
    """An implement the kit can draw instead of the straight sword."""
    name: str
    calibration: dict
    item: str  # the stand-in whose model the trial pack replaces
    surface: str
    solid: str
    radius: float
    stagger: float
    parts: tuple  # start, end, width, thickness, paint, across: fractions of grip to tip
    head: tuple  # the box that must stay clear: from, to, half across, half deep, in blocks
    slide: tuple  # where the other fist may be, pixels along the haft from the main fist
    zoom: float = .6
    pivot: float = .6  # how far from the hips to the head a turn in the air goes around
    rear: tuple = (-.72, -.2, 4.5)  # the preview's rear camera: round, down, blocks away
    notes: list = None
    half_turn: bool = False

    @property
    def length(self):
        return self.calibration["base"]

    def study(self, folder):
        """What Preview and the study model read. Returns the file to name in SLOP_STUDY."""
        haft = self.calibration["sections"][self.solid]
        file = folder/"study.json"
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(dict(
            length=self.length, item=self.item.split(":")[1], zoom=self.zoom, drop=22,
            parts=self.parts, head=[v*PX for v in self.head], rear=self.rear,
            haft=[haft[0][2]*PX, haft[1][2]*PX, 1.1, 1.1])))
        os.environ["SLOP_STUDY"] = str(file)
        return file

    # ---- the drawing

    def line(self, p, yaw):
        """The haft's own turn, as a blade's, with the head rolled as the pose says."""
        if p.frame:
            return mul(Y(yaw), p.frame)
        heading, elevation = p.blade
        return rot(Y(yaw+heading), X(-elevation), Z(p.hold[1]), Y(180))

    def hands(self, p, yaw, shift, tick, moving=False):
        """Both arms and the implement for a pose with a grip. Fists that cannot reach are
        brought in, and the note says by how much."""
        hips = shift[0], p.height, -shift[1]
        pelvis = Y(yaw+p.twist*.5)
        chest = rot(Y(yaw+p.twist), X(p.lean), Z(p.bank))
        neck, pivots = shoulders(hips, pelvis, chest, waist_orientation(p.waist, yaw) if p.waist else None)
        right, up, ahead = p.grip
        off = apply(Y(yaw), (-right, -up, -ahead))
        grip = hips[0]+off[0], 24-hips[1]+off[1], hips[2]+off[2]
        blade = self.line(p, yaw)
        along = apply(blade, (0, 0, 1))
        outward = apply(Y(yaw+p.twist), (1, 0, 0))
        back = apply(Y(yaw), (0, 0, 1))

        def pole(side):
            # Elbows down, out to their own side and a little back. Each wish counts by how
            # far it lies across the arm, so the elbow never spins where the arm points at one.
            def wish(shoulder, fist):
                arm = _unit(tuple(f-s for s, f in zip(shoulder, fist)))
                total = (0, 0, 0)
                for want, weight in (((0, 1, 0), 1), (tuple(side*o for o in outward), .8), (back, .5)):
                    d = sum(i*j for i, j in zip(arm, want))
                    across = tuple(i-d*j for i, j in zip(want, arm))
                    size = sum(i*i for i in across)
                    total = tuple(t+weight*size*i for t, i in zip(total, across))
                return total
            return wish

        # An arm reaches this far, and folds no nearer than that.
        most, least = sqrt(ARM*ARM+1)-.5, 5.9
        wanted, pulled = p.hold[0], 0
        low, high = (self.slide[0], -4.3) if wanted < 0 else (4.3, self.slide[1])

        def second(at):
            return tuple(g+a*at for g, a in zip(grip, along))

        def off(at):
            far = sqrt(sum((a-b)**2 for a, b in zip(pivots[1], second(at))))
            return far-most if far > most else far-least if far < least else 0

        butt, thick = self.calibration["sections"][self.solid][0][2]*PX, 1.1

        def trunk(grip):
            # How deep the haft, from its butt to short of the head, lies in the chest.
            worst = 0, 0
            for i in range(25):
                at = butt+(self.head[0]*PX-2-butt)*i/24-p.slide
                x, y, z = apply(_conj(chest), tuple(g+a*at-n for g, a, n in zip(grip, along, neck)))
                worst = max(worst, (min(4+thick-abs(x), 2+thick-abs(z), y+thick, 12+thick-y), at))
            return worst

        for _ in range(8):
            if not moving:
                grip = clearance(grip, along, neck, hips)
            way = tuple(g-s for s, g in zip(pivots[-1], grip))
            far = sqrt(sum(a*a for a in way))
            if not least <= far <= most:
                to = max(least, min(most, far))
                pulled += abs(far-to)
                grip = tuple(s+a*to/far for s, a in zip(pivots[-1], way)) if far else (
                    pivots[-1][0], pivots[-1][1]+to, pivots[-1][2])
            if p.release != ZERO:
                # The free arm cannot pull the weapon back toward its shoulder.
                at = wanted
                break
            # The other fist slides along where its arm is too short, never over the main one.
            at = wanted if moving else max(low, min(high, wanted))
            if not moving and off(at):
                at = min((low+(high-low)*i/40 for i in range(41)),
                         key=lambda v: (abs(off(v)), abs(v-wanted)))
            gap = off(at)
            if not gap:
                break
            # Still out: both fists and the haft give way toward that shoulder, or from it.
            to = _unit(tuple(s-t for s, t in zip(pivots[1], second(at))))
            grip = tuple(g+d*(gap+(.05 if gap > 0 else -.05)) for g, d in zip(grip, to))
            pulled += abs(gap)
        else:
            self.note(tick, f"fists {abs(gap):.1f} px out of reach of the haft")
        deep, where = trunk(grip)
        if deep > .25:
            self.note(tick, f"haft {deep:.1f} px in the chest, {where:.0f} px along from the main fist")
        if pulled > 1.5:
            self.note(tick, f"fists brought in {pulled:.1f} px to reach the haft", soft=pulled < 3.5)
        upper, elbow, _ = reach(pivots[-1], grip, -1, pole(-1)(pivots[-1], grip))
        target = second(at)
        local = release = ZERO
        if p.release != ZERO:
            delta = apply(Y(yaw), tuple(-v for v in p.release))
            way = tuple(g+d-s for g, d, s in zip(target, delta, pivots[1]))
            far = sqrt(sum(a*a for a in way))
            length = max(least, min(most, far))
            if abs(far-length) > .01:
                self.note(tick, f"free hand adjusted {abs(far-length):.1f} px for reach", soft=True)
            direction = _unit(way) if far else (0, 1, 0)
            free = tuple(s+a*length for s, a in zip(pivots[1], direction))
            delta = tuple(f-g for f, g in zip(free, target))
            release = tuple(-v for v in apply(Y(-yaw), delta))
            # The file flips model Y and Z, then turns the blade round Y.
            x, y, z = apply(_conj(blade), delta)
            local = -x, -y, z
            target = free
        other, fold, _ = reach(pivots[1], target, 1, pole(1)(pivots[1], target))
        return (upper, elbow, blade), (other, fold, IDENTITY), Grips(p.slide, at, release, local)

    def same(self, a, b):
        """Compare the actual frames, including at either pole."""
        first, last = self.line(a, 0), self.line(b, 0)
        return (dot(first, nearest(first, last, self.half_turn)) > 1-1e-12
                and replace(a, blade=b.blade, hold=(a.hold[0], b.hold[1]), face=a.face % 360)
                == replace(b, face=b.face % 360))

    def around(self, p, yaw, q, place):
        """A turn in the air goes around what fighter and head have in common, nearer the
        head: it hangs almost where it was and the body goes around it."""
        right, up, ahead = p.grip
        along = apply(self.line(p, yaw), (0, 0, 1))
        middle = sum(self.head[:2])/2*PX-p.slide
        pivot = tuple(self.pivot*(g+a*middle)
                      for g, a in zip(apply(Y(yaw), (-right, -up, -ahead)), along))
        dx, dy, dz = (a-b for a, b in zip(pivot, apply(q, pivot)))
        return place[0]+dx/16, place[1]-dy/16, place[2]-dz/16

    def note(self, tick, words, soft=False):
        if self.notes is not None:
            self.notes.append((tick, words, soft))

    def art(self, grips):
        """Both socket tracks are relative to the same painted origin."""
        sections = self.calibration["sections"]

        def capsule(name, radius):
            a, b = sections[name][0], sections[name][-1]
            return dict(track="main", start=a, end=b, radius=radius)

        return dict(
            sockets={"main": ("main", lambda t: grips[t].socket(True)),
                     "off": ("main", lambda t: grips[t].socket(False))},
            strike={self.surface: capsule(self.surface, self.radius)},
            solid={self.solid: capsule(self.solid, .05)})

    # ---- the trial pack

    def fragments(self, graph, profile):
        """Turn a sword fragment into this implement's: its sections, its calibration, the
        game's own ticks for a clock, and the carry for a stance."""
        sections = self.calibration["sections"]
        graph.pop("clock", None)
        graph["edges"] = {self.surface: sections[self.surface]}
        for node in graph["nodes"].values():
            for blow in node["blows"]:
                blow.update(edge=self.surface, radius=self.radius,
                            stagger=self.stagger*blow["stagger"])
        rules = profile["rules"]
        rules["binding"].update(main="sketch:"+self.name, stance="sketch:cut")
        for rule in rules["nodes"].values():
            rule["budget"] = rule["budget"] | dict(stagger=self.stagger)
            for stroke in rule["blows"].values():
                stroke.update(surface=self.surface, solid=self.solid)

    def animation(self):
        drawing = json.loads((RES/"assets/slop_combat/slop_combat/animation/hammer.json").read_text())
        drawing.update(ready=stance(CARRY), fight=stance(CARRY), sprint=stance(RUN[0]))
        return drawing

    def pack(self, folder):
        """After the bundle: the calibration, the moveset and the stand-in item."""
        data = folder/"data/sketch/slop_combat"
        (data/"calibration").mkdir(exist_ok=True)
        (data/f"calibration/{self.name}.json").write_text(json.dumps(self.calibration)+"\n")
        style = json.loads((RES/"data/slop_combat/slop_combat/moveset/hammer.json").read_text())
        style["moves"] = json.loads((data/"moveset/cut.json").read_text())["moves"]
        (data/"moveset/cut.json").write_text(json.dumps(style, indent=2)+"\n")
        (data/"weapon/cut.json").write_text(json.dumps(
            dict(items=self.item, moveset="sketch:cut", priority=1000), indent=2)+"\n")
        self.study(folder)


def _parts():
    """Head C, the caged relic drums, as boxes of the model's own measures: 80 by 56 by 24
    texels at 32 a block, the grip 20 texels from the butt. Return blocks."""
    joint = JOINT*32
    rows = [
        (-20, -17, 5, 5, 1, 0),      # butt cap
        (-17, joint, 3, 3, 0, 0),       # haft
        (-8, 8, 4, 4, 1, 0),         # wraps under the fists
        (joint-6, joint, 6, 6, 1, 0),        # socket
    ]
    drums = [
        (37, 40, 38, 9, 1, 0),       # floor of the cage
        (56, 59, 38, 9, 1, 0),       # roof
        (40, 56, 4, 4, 0, 0),        # post, and what the cage keeps
        (44, 51, 6, 5, 1, 9),
        (59, 60, 6, 6, 1, 0),        # keystone
    ]
    for s in (-1, 1):
        drums += [(36, 60, 7, 18, 2, s*24.5),   # a drum, eight-sided as far as boxes go
                 (38, 58, 7, 24, 2, s*24.5),
                 (40, 56, 2, 16, 1, s*20),     # its hoop
                 (41, 55, 1.5, 1.5, 1, s*12)]  # a bar of the cage
    for a, b, w, d, paint, y in drums:
        rows.append((joint+(a-36)*DRUM, joint+(b-36)*DRUM, w*DRUM, d*DRUM, paint, y*DRUM))
    return [(a/32, b/32, w/32, d/32, paint, y/32) for a, b, w, d, paint, y in rows]


def hammer(shift=0):
    """Move the main grip toward the butt by shift texels without resizing the prop."""
    offset = shift/32
    base = TIP+offset
    inner = .656*DRUM
    face = [[0, y, CENTER+offset] for y in (CAP, inner, -inner, -CAP)]
    sections = dict(haft=[[0, 0, -.625+offset], [0, 0, JOINT+offset]], face=face, head=face[1:3])
    calibration = dict(min=base, base=base, max=base, sections=sections)
    if not .01 <= calibration["min"] <= base <= calibration["max"] <= 32 or any(
            sqrt(sum(x*x for x in p)) > base
            for section in calibration["sections"].values() for p in section):
        raise ValueError("Calibration requires lengths in .01 to 32 and sections within base")
    parts = tuple(((a+offset)/base, (b+offset)/base, w/base, d/base, paint, y/base)
                  for a, b, w, d, paint, y in _parts())
    return Weapon(
        name="great_hammer", calibration=calibration, item="minecraft:mace",
        surface="head", solid="haft", radius=.2*DRUM, stagger=24, parts=parts,
        head=(JOINT+offset, base, CAP, RADIUS), slide=(-8.2+offset*PX, 15), notes=[], half_turn=True)


HAMMER = hammer(int(os.getenv("SLOP_HAMMER_GRIP", "0")))

# height, twist, lean, an arm the solver replaces, where the haft points, the own view.
_ARM = (20, 60, 0, 40)


def feet(right, left):
    """Soles in pixels to the right, up and ahead of the root, as the kit's marks want them."""
    (a, b, c), (d, e, f) = right, left
    return (3.6-a, b, c+2), (-3.6-d, e, f-2)


# The carry, chosen 2026-12-30: side on, both fists at the weapon-side hip, the haft back along
# that side, the head free behind at hip height with its faces across. It is the kit's rest
# pose for this weapon and the load of every opener.
CARRY = Pose(10.5, 72, 8, _ARM, (168, 6), (.42, -.5, .8, 120, -2),
             feet=feet((4, 0, -5.5), (-3, 0, 6.5)), head=(-10, 4),
             grip=(7.2, 4, -2.6), hold=(-4.4, 30))
# The drums stand one over the other, leaning out: from behind the camera sees the head's
# narrow side, so both legs and the ground ahead stay in view. With the faces across (roll 84,
# the haft at 171, -4) the head hid the legs from behind.
# The same carry by what the feet do. Two phases each for the walk and the run: the head sways
# against the step, and in the run it rides up once a stride over the kicking heel.
WALK = (replace(CARRY, height=11, lean=10, blade=(173, 6), hold=(-4.4, 37),
                feet=feet((4, 1.4, -5), (-3, 0, 6.5))),
        replace(CARRY, height=11, lean=10, blade=(165, 5), hold=(-4.4, 25),
                feet=feet((4, 0, 5.5), (-3, 1.4, -5.5))))
RUN = (replace(CARRY, height=11.2, lean=30, twist=74, blade=(176, 12), hold=(-4.4, 24),
               grip=(8, 4.2, 1), feet=feet((4, 8.5, -8.5), (-3, 0, 3.5)), head=(-10, -18),
               eye=(.42, -.42, .78, 123, 7)),
       replace(CARRY, height=10.4, lean=30, twist=78, blade=(170, 7), hold=(-4.4, 35),
               grip=(7.6, 3.4, 1), feet=feet((4, 0, 3.5), (-3, 8.5, -8.5)), head=(-10, -18),
               eye=(.44, -.52, .78, 119, -6)))
CROUCH = replace(CARRY, height=7.6, lean=30, shift=(0, -1.5), blade=(170, 14), grip=(8, 3.2, -1),
                 hold=(-4.4, 34),
                 feet=feet((4.5, 0, -6.5), (-3.5, 0, 6)), head=(-10, -14),
                 eye=(.41, -.53, .84, 116, -10))
AIR = replace(CARRY, height=13, lean=16, twist=78, blade=(176, 16), grip=(7, 5, -.5), hold=(-4.4, 40),
              feet=feet((4, 6, -3.5), (-3, 3.5, 5)), eye=(.41, -.38, .78, 122, 16))


def carried(p, orientation):
    """Preserve the changes of angle over the stride relative to rest."""
    if orientation == "B":
        return p
    if orientation != "A":
        raise ValueError("SLOP_HAMMER_CARRY must be A (across) or B (on end)")
    yaw, pitch = p.blade
    off, roll = p.hold
    return replace(p, blade=(yaw+3, pitch-10), hold=(off, roll+54),
                   eye=(*p.eye[:3], p.eye[3]+3, p.eye[4]-10))


orientation = os.getenv("SLOP_HAMMER_CARRY", "B")
CARRY, CROUCH, AIR = (carried(p, orientation) for p in (CARRY, CROUCH, AIR))
WALK = tuple(carried(p, orientation) for p in WALK)
RUN = tuple(carried(p, orientation) for p in RUN)
STYLE = {"carry": CARRY, "walk": WALK[0], "walk2": WALK[1], "run": RUN[0], "run2": RUN[1],
         "crouch": CROUCH, "air": AIR}
WEAPONS = {"sketch:great_hammer": HAMMER}


def _fit(height, twist, lean, bank, grip, way, off, waist=()):
    """How deep the haft lies in the chest and how far the fists are from reaching it, for a
    main fist and the haft's direction, both right, up and ahead of the hips."""
    pelvis, chest = Y(twist*.5), rot(Y(twist), X(lean), Z(bank))
    neck, pivots = shoulders((0, height, 0), pelvis, chest, waist_orientation(waist, 0) if waist else None)
    fist = -grip[0], 24-height-grip[1], -grip[2]
    along = -way[0], -way[1], -way[2]
    butt, thick = HAMMER.calibration["sections"][HAMMER.solid][0][2]*PX, 1.1
    deep = 0
    for i in range(13):
        at = butt+(HAMMER.head[0]*PX-2-butt)*i/12
        x, y, z = apply(_conj(chest), tuple(g+a*at-n for g, a, n in zip(fist, along, neck)))
        deep = max(deep, min(4+thick-abs(x), 2+thick-abs(z), y+thick, 12+thick-y))
    most, least = sqrt(ARM*ARM+1)-.4, 6.1

    def short(pivot, at):
        far = sqrt(sum((g+a*at-s)**2 for g, a, s in zip(fist, along, pivot)))
        return max(0, far-most, least-far)

    low, high = (HAMMER.slide[0], -4.3) if off < 0 else (4.3, HAMMER.slide[1])
    return deep, short(pivots[-1], 0)+min(short(pivots[1], low+(high-low)*i/8) for i in range(9))


def settle(changes, base):
    """Moves the fists of a key so that the haft's butt clears the chest and both arms reach,
    as little as that takes. The head stays exactly where the key put it: the haft is aimed
    at it again from the new fist."""
    pose = replace(base, **{k: v for k, v in changes.items() if k in ("height", "twist", "lean",
                                                                     "bank", "grip", "blade", "waist")})
    heading, elevation = radians(pose.blade[0]), radians(pose.blade[1])
    way = sin(heading)*cos(elevation), sin(elevation), cos(heading)*cos(elevation)
    head = tuple(g+w*REACH for g, w in zip(pose.grip, way))
    past = abs((pose.blade[1]+180) % 360-180) > 90
    best = None
    for dx in range(-6, 7):
        for dz in range(-6, 7):
            for dy in (-2, 0, 2):
                fist = pose.grip[0]+dx, pose.grip[1]+dy, pose.grip[2]+dz
                aim = _unit(tuple(h-f for f, h in zip(fist, head)))
                fist = tuple(h-a*REACH for h, a in zip(head, aim))
                deep, short = _fit(pose.height, pose.twist, pose.lean, pose.bank, fist, aim,
                                   changes.get("off", base.hold[0]), pose.waist)
                cost = sqrt(dx*dx+dy*dy+dz*dz)+60*max(0, deep+.3)+60*short
                if best is None or cost < best[0]:
                    best = cost, fist
    if best[1] == pose.grip or sqrt(sum((a-b)**2 for a, b in zip(best[1], pose.grip))) < .05:
        return {}
    return onto(best[1], head, over=past, near=pose.blade)


def hold(tick, ease="settle", pose="carry", **changes):
    """A key of the named stance with these changes. off is the other fist's place on the
    haft, faces where the striking faces look (see roll). The own view follows the body
    unless eye says otherwise."""
    base = STYLE[pose]
    if "spread" in changes:
        if "off" in changes:
            raise ValueError("choose spread or legacy off")
        changes["off"] = changes.pop("spread")
        changes.setdefault("slide", base.slide)
    moving = "slide" in changes or "release" in changes
    if not changes.pop("exact", moving) and ("grip" in changes or "blade" in changes):
        changes |= settle(changes, base)
    blade = changes.get("blade", base.blade)
    if {"off", "faces", "turn"} & set(changes):
        faces = changes.pop("faces", None)
        turn = base.hold[1] if faces is None else roll(blade, faces)
        if "turn" in changes:
            turn = changes.pop("turn")
        changes["hold"] = changes.pop("off", base.hold[0]), turn
    if changes and "eye" not in changes:
        changes["eye"] = eye(changes, base)
    return key(tick, pose, ease, **changes)


def stance(p):
    """A kit pose as a pose of the game's stance file."""
    def flat(angles):
        blade = HAMMER.line(replace(p, blade=angles), 0)
        return [round(-v, 3) for v in apply(blade, (1, 0, 0))]

    (a, b, c), (d, e, f) = p.feet
    return dict(
        hips=[-p.shift[0], p.height-12, p.shift[1]], turn=[p.twist/2, p.twist],
        lean=[p.lean, p.bank], hand=[p.grip[0]-p.shift[0], p.height+p.grip[1], p.grip[2]+p.shift[1]],
        blade=list(p.blade), flat=flat(p.blade), view_flat=flat(p.eye[3:]),
        hold=[0, round(p.hold[0]/(HAMMER.length*PX), 3), 1],
        rear_foot=[3.6-a, b, c-2], front_foot=[-3.6-d, e, f+2],
        view_hand=list(p.eye[:3]), view_blade=list(p.eye[3:]), aim=.15)


def roll(blade, toward):
    """The roll that turns the striking faces toward a way: "across", "up", "ahead" or
    (right, up, ahead). For a key's hold, with the haft's line."""
    toward = dict(across=(1, 0, 0), up=(0, 1, 0), ahead=(0, 0, 1)).get(toward, toward)
    want = -toward[0], -toward[1], -toward[2]
    heading, elevation = blade
    def fit(angle):
        face = apply(rot(Y(heading), X(-elevation), Z(angle), Y(180)), (0, 1, 0))
        return abs(sum(a*b for a, b in zip(face, want)))
    best = max(range(-90, 91), key=fit)
    return max((best+i/10 for i in range(-10, 11)), key=fit)


def eye(changes, base=CARRY):
    """A first own view from the body's pose: the fists where they are from the eyes, drawn
    in toward the frame, kept off the aim, and the haft never pointing at the eye."""
    grip = changes.get("grip", base.grip)
    heading, elevation = changes.get("blade", base.blade)
    x, y, z = grip[0]*PIXEL, (grip[1]-16)*PIXEL, grip[2]*PIXEL
    x, y, z = max(-.8, min(.8, x)), max(-.75, min(.5, y*.6-.1)), max(.45, min(1, .72+.45*z))
    far = sqrt(x*x+y*y)
    if far < .4*z:
        # Nothing sits on the crosshair: out along its own way, down and to the right if none.
        x, y = (x*.4*z/far, y*.4*z/far) if far > .05 else (.28*z, -.28*z)
    h, e = radians(heading), radians(elevation)
    way = sin(h)*cos(e), sin(e), cos(h)*cos(e)
    turn = degrees(atan2(way[0], way[2]))
    return (round(x, 3), round(y, 3), round(z, 3), max(-125, min(125, turn)),
            degrees(atan2(way[1], sqrt(way[0]**2+way[2]**2))))


REACH = sum(HAMMER.head[:2])/2/PIXEL  # the main fist to the middle of the head, in pixels


def onto(grip, head, over=False, near=(0, 0)):
    """The fist and the haft's line that put the middle of the head at a place. Both are
    pixels right, up and ahead of the hips. The fist is moved along the line to fit. over
    names the same line past straight down or up, for a haft that goes over the top."""
    way = _unit(tuple(h-g for g, h in zip(grip, head)))
    grip = tuple(round(h-w*REACH, 2) for h, w in zip(head, way))
    lift = degrees(asin(max(-1, min(1, way[1]))))
    if over:
        heading, elevation = degrees(atan2(-way[0], -way[2])), -180-lift
    else:
        heading, elevation = degrees(atan2(way[0], way[2])), lift
    heading += 360*round((near[0]-heading)/360)
    elevation += 360*round((near[1]-elevation)/360)
    return dict(grip=grip, blade=(round(heading, 2), round(elevation, 2)))


def home(tick, ease="over", over=False, face=0):
    """The carry again after a body has gone round, or after the haft went over the top:
    the same pose, counted on."""
    heading, elevation = CARRY.blade
    blade = (heading-180, -180-elevation) if over else CARRY.blade
    past = over
    return hold(tick, ease, blade=blade, face=face, turn=CARRY.hold[1]-180*past, eye=CARRY.eye,
                exact=True)


def phrase(*keys, calm=None):
    """Keep old calls with calm=. Export now chooses equivalent frames after edits."""
    return keys
