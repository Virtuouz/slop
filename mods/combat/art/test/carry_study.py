"""V7. The large hammer carried with its head behind. Run with Python 3 and the repo JDK.

Drawings only, in player pixels, 16 to the block as in head_study.py. x is the fighter's right
(the weapon side), y is up, z is forward. Every pose is built from boxes and checked: both fists
reach their grips, the head of the hammer touches neither body nor ground.
"""
from math import cos, dist, radians, sin, sqrt, tan
from pathlib import Path
import os
import subprocess
import sys
import tempfile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from study_notes import Notes
from bake import X, Y, Z, apply, rot
from head_study import DARK, GUIDE, HALF, HOT, INK, LENGTH, LIGHT, LOAD, PAPER, WOOD, add, cross, unit

notes = Notes()
OUT = Path(__file__).resolve().parents[4]/"build/review"
HEAD, DEEP = 12, 6          # the head is the last 12 px of the 40, and 12 px deep
UPPER, FORE = 4, 5          # shoulder pivot to elbow, elbow to the centre of the fist
SKIN, SLEEVE, CLOTH, LEGS, HAIR = "F4CC8E", "74B7BE", "5F7F96", "3B4F6B", "3A2E2A"
IRON, IRON_LIT, IRON_DARK, BRASS, LEATHER = "6B7480", "A9B2B8", "3C4350", "BE8748", "5A3B2A"
BONE, WAX, FLAME, SHADE = "E9E2CF", "A3242B", "FFB842", "E2DCCB"


def sub(a, b):
    return add(a, b, -1)


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def times(a, s):
    return tuple(x*s for x in a)


# ---------------------------------------------------------------- solids

def solid(tag, color, faces):
    """A convex solid. Turn every face outward."""
    points = [p for face in faces for p in face]
    middle = times(tuple(map(sum, zip(*points))), 1/len(points))
    out = []
    for face in faces:
        normal = (0, 0, 0)
        for a, b in zip(face, face[1:]+face[:1]):
            normal = add(normal, cross(a, b))
        normal = unit(normal)
        centre = times(tuple(map(sum, zip(*face))), 1/len(face))
        if dot(normal, sub(centre, middle)) < 0:
            normal = times(normal, -1)
        out.append((tag, color, face, normal))
    return out


def prism(tag, color, origin, axes, order, outline, low, high):
    """An outline in two of the axes, pushed along the third from low to high."""
    i, j, k = order

    def at(u, v, w):
        return add(add(add(origin, axes[i], u), axes[j], v), axes[k], w)
    a = [at(u, v, low) for u, v in outline]
    b = [at(u, v, high) for u, v in outline]
    n = len(outline)
    return solid(tag, color, [a, b]+[[a[m], a[(m+1) % n], b[(m+1) % n], b[m]] for m in range(n)])


def box(tag, color, origin, axes, lo, hi):
    return prism(tag, color, origin, axes, (0, 1, 2),
                 [(lo[0], lo[1]), (hi[0], lo[1]), (hi[0], hi[1]), (lo[0], hi[1])], lo[2], hi[2])


def obb(origin, axes, lo, hi):
    half = tuple((b-a)/2 for a, b in zip(lo, hi))
    centre = origin
    for axis, a, b in zip(axes, lo, hi):
        centre = add(centre, axis, (a+b)/2)
    return centre, axes, half


def gap(one, two):
    """Separating axis test. At least this far apart. Negative when they overlap."""
    (c1, a1, h1), (c2, a2, h2) = one, two
    tests = list(a1)+list(a2)+[cross(u, v) for u in a1 for v in a2]
    best = -1e9
    for axis in tests:
        size = dist(axis, (0, 0, 0))
        if size < 1e-6:
            continue
        axis = times(axis, 1/size)
        reach = sum(abs(dot(axis, u))*h for u, h in zip(a1, h1))
        reach += sum(abs(dot(axis, u))*h for u, h in zip(a2, h2))
        best = max(best, abs(dot(axis, sub(c2, c1)))-reach)
    return best


def frame(q):
    return tuple(apply(q, v) for v in ((1, 0, 0), (0, 1, 0), (0, 0, 1)))


# ---------------------------------------------------------------- the fighter

def limb(root, target, first, second, pole):
    """Two straight halves and one bend. Returns the bend, the end and what was out of reach."""
    delta = sub(target, root)
    length = dist(delta, (0, 0, 0))
    over = max(0, length-(first+second-.02))
    length = min(length, first+second-.02)
    along = unit(delta)
    a = (first*first-second*second+length*length)/(2*length)
    side = unit(sub(pole, times(along, dot(pole, along))))
    bend = add(add(root, along, a), side, sqrt(max(0, first*first-a*a)))
    return bend, add(root, along, length), over, unit(cross(along, side))


def part(tag, color, a, b, hinge, before=0, after=0, split=None):
    """A 4 by 4 length of arm or leg from a to b. The hinge is the axis of its joint."""
    y = unit(sub(b, a))
    x = unit(sub(hinge, times(y, dot(hinge, y))))
    axes = (x, y, cross(x, y))
    length = dist(a, b)
    faces = []
    if split:
        # The last pixels in another colour: a fist or a boot.
        faces += box(tag, split[1], a, axes, (-2, length+after-split[0], -2), (2, length+after, 2))
        faces += box(tag, color, a, axes, (-2, -before, -2), (2, length+after-split[0], 2))
    else:
        faces += box(tag, color, a, axes, (-2, -before, -2), (2, length+after, 2))
    return faces, obb(a, axes, (-2, -before, -2), (2, length+after, 2)), axes


def hammer(p, hips):
    """Head C, the caged relic drums, on its haft. Distances run from the butt."""
    h, e, r = (radians(p[k]) for k in ("heading", "pitch", "roll"))
    axis = (sin(h)*cos(e), sin(e), cos(h)*cos(e))
    flat = unit(cross((0, 1, 0), axis))
    up = cross(axis, flat)
    face = add(times(flat, cos(r)), up, sin(r))
    deep = add(times(flat, -sin(r)), up, cos(r))
    lead = add(hips, p["grip"])
    butt = add(lead, axis, -p["lead"])
    axes = (axis, face, deep)
    hot = p.get("live")

    def block(tag, color, d0, d1, w0, w1, t):
        return box(tag, color, butt, axes, (d0, w0, -t), (d1, w1, t))
    faces = block(20, WOOD, 2, 29, -1.5, 1.5, 1.5)
    faces += block(20, IRON, 0, 2.4, -2.3, 2.3, 2.3)
    faces += block(20, LEATHER, 4.4, 13, -1.9, 1.9, 1.9)
    faces += block(20, LEATHER, 19, 22.4, -1.9, 1.9, 1.9)
    faces += block(20, IRON_LIT, 14.6, 15.6, -2.2, 2.2, 2.2)
    faces += block(21, IRON, 24, 29.4, -2, 2, 2)
    # Two eight-sided drums. Their outer plates are the striking faces.
    ring = [(28, -4.4), (28, 4.4), (29.6, 6), (38.4, 6), (40, 4.4), (40, -4.4), (38.4, -6), (29.6, -6)]
    for s in (-1, 1):
        lo, hi = sorted((9.4*s, 12.6*s))
        faces += prism(22+(s > 0), IRON, butt, axes, (0, 2, 1), ring, lo, hi)
        lo, hi = sorted((12.6*s, 14*s))
        faces += prism(24+(s > 0), HOT if hot else IRON_LIT, butt, axes, (0, 2, 1), ring, lo, hi)
        lo, hi = sorted((10.6*s, 11.4*s))
        faces += prism(22+(s > 0), BRASS, butt, axes, (0, 2, 1),
                       [(d+(-.15 if d < 34 else .15), t*1.03) for d, t in ring], lo, hi)
        for t in (-1, 1):
            lo, hi = sorted((5.4*s, 6.8*s))
            faces += box(26, IRON, butt, axes, (30.6, lo, min(3.3*t, 4.5*t)), (37.4, hi, max(3.3*t, 4.5*t)))
    # The cage between them, open from side to side, and what it keeps.
    faces += block(26, IRON_DARK, 30.6, 32.3, -9.4, 9.4, 4.5)
    faces += block(26, IRON_LIT, 35.7, 37.4, -9.4, 9.4, 4.5)
    faces += block(26, IRON, 28.6, 37.4, -1.8, 1.8, 1.8)
    faces += block(26, BRASS, 37.4, 39.4, -2.2, 2.2, 2.2)
    faces += box(27, BONE, butt, axes, (32.4, 2.6, -1), (35.4, 3.6, 0))
    faces += box(27, BONE, butt, axes, (32.4, 7.4, 0), (35.2, 8.4, 1))
    faces += box(27, BONE, butt, axes, (32.3, -4.9, -.8), (34.2, -3.5, .8))
    faces += box(27, FLAME, butt, axes, (34.2, -4.7, -.5), (35.5, -3.7, .5))
    faces += box(28, BONE, butt, axes, (26.6, -7.7, -.4), (30.6, -6.9, .4))
    faces += box(28, WAX, butt, axes, (23.6, -9.2, -.8), (27, -5.6, .8))
    head = obb(butt, axes, (LENGTH-HEAD, -HALF, -DEEP), (LENGTH, HALF, DEEP))
    haft = obb(butt, axes, (0, -1.5, -1.5), (LENGTH-HEAD, 1.5, 1.5))
    low = min(p[1] for _, _, face, _ in faces for p in face)
    return faces, head, haft, lead, add(butt, axis, p["rear"]), axis, low


def build(p):
    """The whole fighter with the hammer. Returns faces and what the checks need."""
    hips = p["hips"]
    pelvis = frame(Y(p["pelvis"]))
    turn = rot(Y(p["chest"]), X(p["lean"]), Z(p.get("tilt", 0)))
    chest = frame(turn)
    faces, solids, notes = [], {}, {}

    faces += box(10, CLOTH, hips, chest, (-4, 0, -2), (4, 12, 2))
    faces += box(10, "4C6880", hips, chest, (-4.05, 0, -2.05), (4.05, 2, 2.05))
    solids["trunk"] = obb(hips, chest, (-4, 0, -2), (4, 12, 2))
    neck = add(hips, apply(turn, (0, 12, 0)))
    skull = frame(rot(Y(p.get("look", 0)), X(p.get("nod", 0))))
    faces += box(11, SKIN, neck, skull, (-4, 0, -4), (4, 8, 4))
    faces += box(11, HAIR, neck, skull, (-4.1, 6, -4.1), (4.1, 8.1, 4.1))
    faces += box(11, HAIR, neck, skull, (-4.1, 2, -4.1), (4.1, 8.1, -2))
    for s in (-1, 1):
        faces += box(11, INK, neck, skull, (min(s, 3*s), 3.4, 4), (max(s, 3*s), 4.6, 4.12))
    solids["skull"] = obb(neck, skull, (-4, 0, -4), (4, 8, 4))

    weapon, head, haft, lead, rear, axis, low = hammer(p, hips)
    faces += weapon

    # Right is the weapon side and takes the grip nearer the head.
    for side, name, grip, color in ((1, "right arm", lead, SKIN), (-1, "left arm", rear, SLEEVE)):
        root = add(hips, apply(turn, (6*side, 10, 0)))
        pole = apply(turn, p.get("elbow"+"LR"[side > 0], (side, -.3, -.9)))
        elbow, fist, over, hinge = limb(root, grip, UPPER, FORE, pole)
        notes[name] = over
        top, box1, _ = part(16+(side > 0), color, root, elbow, hinge, 2, .6)
        end, box2, _ = part(16+(side > 0), color, elbow, fist, hinge, .6, 1.2, (2.4, "E0B070" if side > 0 else SKIN))
        faces += top+end
        solids[name+" upper"], solids[name+" fore"] = box1, box2

    for side, name in ((1, "right leg"), (-1, "left leg")):
        root = add(hips, times(pelvis[0], 2*side))
        sole = p["feet"][side > 0]
        pole = add(times(pelvis[2], 1), pelvis[0], .12*side)
        ankle = sole
        for _ in range(6):
            knee, end, over, hinge = limb(root, ankle, 6, 6, pole)
            _, _, axes = part(0, "", knee, end, hinge)
            ankle = add(sole, (0, 2*(abs(axes[0][1])+abs(axes[2][1])), 0))
        notes[name] = over
        top, box1, _ = part(14+(side > 0), LEGS, root, knee, hinge, 0, .6)
        end, box2, _ = part(14+(side > 0), LEGS, knee, end, hinge, .6, 0, (2.2, INK))
        faces += top+end
        solids[name+" thigh"], solids[name+" shin"] = box1, box2

    body = min((gap(head, shape), name) for name, shape in solids.items())
    shaft = min((gap(haft, shape), name) for name, shape in solids.items() if "arm" not in name)
    feet = min(p[1] for tag, _, face, _ in faces if tag in (14, 15) for p in face)
    return faces, dict(notes, body=body, shaft=shaft, low=low, feet=feet, neck=neck, hips=hips,
                       eye=add(neck, (0, 2, 0)), lead=lead, rear=rear, axis=axis)


def settle(p):
    """Rest the head on the ground: find the pitch at which its lowest corner touches."""
    if "floor" not in p:
        return p
    lo, hi = -60, 30
    for _ in range(40):
        mid = (lo+hi)/2
        if hammer(dict(p, pitch=mid), p["hips"])[-1] < p["floor"]:
            lo = mid
        else:
            hi = mid
    return dict(p, pitch=hi)


def check(name, p):
    faces, n = build(p)
    for limb_name in ("right arm", "left arm", "right leg", "left leg"):
        notes.check(n[limb_name] < .01, "limb reach", name, limb_name, "out of reach by", round(n[limb_name], 2))
    notes.check(n["body"][0] > .5, "head near body", name, "head in the", n["body"])
    notes.check(n["shaft"][0] > 0, "haft inside body", name, "haft in the", n["shaft"])
    notes.check(n["low"] > -.01 and n["feet"] > -.05, "below floor", name, "under the ground", n["low"], n["feet"])
    return faces, n


# ---------------------------------------------------------------- the poses
# hips: where the pelvis is. pelvis, chest: turned to the right, degrees. lean: forward.
# feet: (left, right) soles. grip: the right fist from the hips. heading 180 points the head
# straight behind, pitch lifts it, roll turns the faces. lead, rear: px from the butt.

def pose(**changes):
    base = dict(hips=(0, 11.3, 0), pelvis=35, chest=72, lean=8, look=0, nod=0,
                feet=((-3, 0, 5.5), (4, 0, -4.5)), grip=(7, 4, -3),
                heading=178, pitch=-14, roll=0, lead=19, rear=11)
    base.update(changes)
    return settle(base)


CARRY = {
    "Rest": pose(hips=(0, 10.5, 0), feet=((-3, 0, 6.5), (4, 0, -5.5)), roll=10, heading=171, nod=4),
    "Walk": pose(hips=(0, 11, 0), lean=10, feet=((-3, 0, 6.5), (4, 1.2, -5)), heading=176, pitch=-11, roll=-6),
    "Run, left foot down": pose(hips=(0, 11.2, 0), lean=30, feet=((-3, 0, 3.5), (4, 8.5, -8.5)),
                                grip=(9, 4, -1.5), heading=180, pitch=4, roll=8),
    "Run, right foot down": pose(hips=(0, 11.2, 0), lean=30, feet=((-3, 8.5, -8.5), (4, 0, 3.5)),
                                 grip=(8, 3, -1.5), heading=172, pitch=-10, roll=-8),
    "Crouch": pose(hips=(0, 9.3, -1.5), lean=30, floor=.6, grip=(8, 3, -2)),
    "Air": pose(hips=(0, 18.5, 0), lean=16, feet=((-3, 9, 5), (4, 11.5, -4)), pitch=14, heading=176, grip=(7, 5, -3)),
}
OTHERS = {
    "B": pose(hips=(0, 11.4, 0), lean=3, feet=((-3, 0, 4), (4, 0, -3)), floor=0, grip=(5.5, 3, -5), heading=178, roll=14),
    "C": pose(hips=(0, 11.6, 0), pelvis=0, chest=10, lean=4, feet=((-3, 0, 2), (3.5, 0, -2)),
              grip=(7.5, 3, -5.5), heading=100, pitch=-4, lead=23, rear=10),
}


def moved(p, z):
    """The same pose further along."""
    return dict(p, hips=add(p["hips"], (0, 0, z)), feet=tuple(add(foot, (0, 0, z)) for foot in p["feet"]))


# Tick at speed .8, name, pose. The live span is ticks 5 and 6.
LIGHT_KEYS = [
    ("T00 Carry", CARRY["Rest"]),
    ("T02 Hips first", pose(hips=(0, 10.5, 1.5), pelvis=15, chest=45, lean=14, feet=((-3, 0, 7.5), (4, 0, -5.5)),
                            grip=(8, 5.5, 0), heading=158, pitch=-14, roll=5, lead=17, rear=9)),
    ("T04 Pass", pose(hips=(0, 10.3, 3), pelvis=-5, chest=25, lean=14, feet=((-3, 0, 8), (4, .8, -3)),
                      grip=(8, 4, 4.5), heading=105, pitch=-12, roll=12, lead=14, rear=7)),
    ("T05 Strike", pose(hips=(0, 10.4, 4.5), pelvis=-20, chest=-40, lean=14, feet=((-3, 0, 10), (4, 0, -1)),
                        grip=(0, 8, 11), heading=46, pitch=14, roll=60, lead=11, rear=2.5, live=True)),
    ("T09 Crown", pose(hips=(0, 11.6, 5.5), pelvis=-25, chest=-25, lean=0, feet=((-3, 0, 8), (4, 0, 1)),
                       grip=(-2, 13, 6.5), heading=0, pitch=75, roll=90, lead=10, rear=2.5)),
    ("T14 Fall behind", pose(hips=(0, 11.2, 5.5), pelvis=20, chest=75, lean=4, feet=((-3, 0, 9), (4, 0, 0)),
                             grip=(8, 9, -3), heading=170, pitch=25, roll=30, lead=18, rear=9)),
    ("T19 Carry", moved(CARRY["Rest"], 5.5)),
]


# ---------------------------------------------------------------- views

class View:
    def __init__(self, eye, forward, scale=None, focal=None, centre=(0, 0)):
        self.eye, self.forward = eye, unit(forward)
        self.right = unit(cross((0, 1, 0), self.forward))
        self.up = cross(self.forward, self.right)
        self.scale, self.focal, self.centre = scale, focal, centre
        self.sun = unit(add(add(times(self.forward, -.6), self.up, .7), self.right, -.4))

    def local(self, p):
        rel = sub(p, self.eye)
        return dot(rel, self.right), dot(rel, self.up), dot(rel, self.forward)

    def flat(self, v):
        x, y, z = v
        if self.focal:
            return self.centre[0]+self.focal*x/z, self.centre[1]-self.focal*y/z, -1/z
        return self.centre[0]+self.scale*x, self.centre[1]-self.scale*y, z

    def point(self, p):
        return self.flat(self.local(p))[:2]

    def draw(self, face, normal):
        points = [self.local(p) for p in face]
        if self.focal:
            if dot(normal, sub(self.eye, face[0])) <= 0:
                return None
            near, cut = 1.5, []
            for a, b in zip(points, points[1:]+points[:1]):
                if a[2] >= near:
                    cut.append(a)
                if (a[2] >= near) != (b[2] >= near):
                    t = (near-a[2])/(b[2]-a[2])
                    cut.append(add(a, sub(b, a), t))
            points = cut
            if len(points) < 3:
                return None
        elif dot(normal, self.forward) >= 0:
            return None
        return [self.flat(v) for v in points]


def tint(color, k):
    return "".join(f"{min(255, round(int(color[i:i+2], 16)*k)):02X}" for i in (0, 2, 4))


class Sheet:
    def __init__(self, width, height):
        self.commands = [f"B {width} {height} {PAPER}"]

    def rect(self, color, x, y, w, h):
        self.commands.append(f"R {color} {x:.1f} {y:.1f} {w:.1f} {h:.1f}")

    def line(self, color, width, a, b):
        self.commands.append(f"L {color} {width} {a[0]:.1f} {a[1]:.1f} {b[0]:.1f} {b[1]:.1f}")

    def text(self, x, y, words, size=16, color=INK, bold=0):
        self.commands.append(f"S {color} {bold} {size} {x} {y} {words}")

    def panel(self, x, y, w, h, faces, view, black=False, shadow=True, keep=None):
        self.commands.append(f"P {x} {y} {w} {h} {int(black)}")
        self.origin = x, y
        if shadow and not black and view.focal:
            for tag, _, face, _ in faces:
                if keep is None or keep(tag):
                    self.face(1, SHADE, [(a, .02, c) for a, _, c in face], (0, 1, 0), view, 1)
        for tag, color, face, normal in faces:
            if keep is None or keep(tag):
                k = .6+.4*max(0, dot(normal, view.sun))+.08*max(0, normal[1])
                self.face(tag, INK if black else color, face, normal, view, 1 if black else k)
        self.commands.append("E")

    def face(self, tag, color, face, normal, view, k):
        points = view.draw(face, normal)
        if points:
            x, y = self.origin
            self.commands.append(f"F {tag} {tint(color, k)} "+" ".join(f"{a-x:.2f} {b-y:.2f} {c:.6f}" for a, b, c in points))

    def paint(self, path, crops=()):
        notes.save(path)
        for name, x, y, w, h in crops:
            self.commands.append(f"C {name} {x} {y} {w} {h}")
        with tempfile.TemporaryDirectory(dir=OUT) as folder:
            source = Path(folder)/"Carry.java"
            source.write_text(PAINTER)
            subprocess.run(["java", "-Xmx1g", "-Djava.awt.headless=true", str(source), str(path)],
                           input="\n".join(self.commands), text=True, check=True)


def side(x, floor, scale):
    return View((0, 0, 0), (-1, 0, 0), scale=scale, centre=(x, floor))


def chase(x, floor, scale, z=0, back=64, dip=15, sign=1):
    """Minecraft's third-person camera: four blocks from the eye along the look, here looking a
    little down as players do. sign -1 is the view from the front."""
    d = radians(dip)
    forward = (0, -sin(d), sign*cos(d))
    view = View(add((0, 26, z), forward, -back), forward, focal=scale*back)
    view.centre = (0, 0)
    ground = view.point((0, 0, z))
    view.centre = (x-ground[0], floor-ground[1])
    return view


def behind(x, floor, scale, z=0, back=64):
    return chase(x, floor, scale, z, back)


def front(x, floor, scale, z=0, back=64):
    return chase(x, floor, scale, z, back, sign=-1)


# The own view is drawn for itself, as Minecraft draws its first-person arm: the hammer and two
# loose arms placed in the camera's space. From the true eye the fists at the hip are 75 degrees
# under the look and behind it, so nothing of the body pose can be reused here.
OWN = {
    "Rest": dict(grip=(6.5, -7.8, 13), heading=120, pitch=-2, roll=10),
    "Walk": dict(grip=(6.2, -7.3, 13), heading=117, pitch=-5, roll=4),
    "Run, left foot down": dict(grip=(6.5, -6.6, 12.5), heading=123, pitch=7, roll=14),
    "Run, right foot down": dict(grip=(7, -8.3, 12.5), heading=119, pitch=-6, roll=2),
    "Crouch": dict(grip=(6.5, -8.5, 13.5), heading=116, pitch=-10, roll=10),
    "Air": dict(grip=(6.5, -6, 12.5), heading=122, pitch=16, roll=18),
}


def own(name, x, y, w, h):
    p = dict(OWN[name], lead=19, rear=11)
    faces, _, _, lead, rear, axis, _ = hammer(p, (0, 0, 0))
    for fist, elbow, color, tag in ((lead, (9, -17, 3), SKIN, 17), (rear, (-7, -17, 7), SLEEVE, 16)):
        along = unit(sub(fist, elbow))
        faces += part(tag, color, add(fist, along, -10.8), fist, axis, 0, 1.2, (2.4, "E0B070" if tag == 17 else SKIN))[0]
    return faces, View((0, 0, 0), (0, 0, 1), focal=h/2/tan(radians(35)), centre=(x+w/2, y+h/2))


# Java2D with a depth buffer per panel. Faces arrive already projected.
PAINTER = """
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.*;
class Carry {
    static final int SS = 3;
    public static void main(String[] args) throws Exception {
        BufferedImage image = null;
        Graphics2D g = null;
        int px = 0, py = 0, pw = 0, ph = 0, black = 0;
        int[] color = null, tag = null;
        float[] depth = null;
        var in = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null;) {
            String[] a = line.split(" ");
            switch (a[0]) {
            case "B" -> {
                image = new BufferedImage(Integer.parseInt(a[1]), Integer.parseInt(a[2]), BufferedImage.TYPE_INT_RGB);
                g = image.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setColor(new Color(Integer.parseInt(a[3], 16)));
                g.fillRect(0, 0, image.getWidth(), image.getHeight());
            }
            case "R" -> {
                g.setColor(new Color(Integer.parseInt(a[1], 16)));
                g.fill(new Rectangle2D.Double(f(a[2]), f(a[3]), f(a[4]), f(a[5])));
            }
            case "L" -> {
                g.setColor(new Color(Integer.parseInt(a[1], 16)));
                g.setStroke(new BasicStroke((float) f(a[2]), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(new Line2D.Double(f(a[3]), f(a[4]), f(a[5]), f(a[6])));
            }
            case "S" -> {
                String[] s = line.split(" ", 7);
                g.setColor(new Color(Integer.parseInt(s[1], 16)));
                g.setFont(new Font("SansSerif", Integer.parseInt(s[2]), Integer.parseInt(s[3])));
                g.drawString(s[6], Integer.parseInt(s[4]), Integer.parseInt(s[5]));
            }
            case "P" -> {
                px = Integer.parseInt(a[1]); py = Integer.parseInt(a[2]);
                pw = Integer.parseInt(a[3]) * SS; ph = Integer.parseInt(a[4]) * SS;
                black = Integer.parseInt(a[5]);
                color = new int[pw * ph]; tag = new int[pw * ph]; depth = new float[pw * ph];
                java.util.Arrays.fill(depth, Float.MAX_VALUE);
            }
            case "F" -> {
                int id = Integer.parseInt(a[1]), rgb = Integer.parseInt(a[2], 16), n = (a.length - 3) / 3;
                double[] x = new double[n], y = new double[n], z = new double[n];
                for (int i = 0; i < n; i++) {
                    x[i] = f(a[3 + 3 * i]) * SS; y[i] = f(a[4 + 3 * i]) * SS; z[i] = f(a[5 + 3 * i]);
                }
                for (int i = 1; i + 1 < n; i++) {
                    double ax = x[0], ay = y[0], bx = x[i], by = y[i], cx = x[i + 1], cy = y[i + 1];
                    double area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);
                    if (Math.abs(area) < 1e-9) continue;
                    int x0 = (int) Math.max(0, Math.floor(Math.min(ax, Math.min(bx, cx))));
                    int x1 = (int) Math.min(pw - 1, Math.ceil(Math.max(ax, Math.max(bx, cx))));
                    int y0 = (int) Math.max(0, Math.floor(Math.min(ay, Math.min(by, cy))));
                    int y1 = (int) Math.min(ph - 1, Math.ceil(Math.max(ay, Math.max(by, cy))));
                    for (int v = y0; v <= y1; v++) for (int u = x0; u <= x1; u++) {
                        double qx = u + .5, qy = v + .5;
                        double w0 = ((bx - qx) * (cy - qy) - (by - qy) * (cx - qx)) / area;
                        double w1 = ((cx - qx) * (ay - qy) - (cy - qy) * (ax - qx)) / area;
                        double w2 = 1 - w0 - w1;
                        if (w0 < -1e-6 || w1 < -1e-6 || w2 < -1e-6) continue;
                        float d = (float) (w0 * z[0] + w1 * z[i] + w2 * z[i + 1]);
                        if (d < depth[v * pw + u]) { depth[v * pw + u] = d; color[v * pw + u] = rgb; tag[v * pw + u] = id; }
                    }
                }
            }
            case "E" -> {
                int[] inked = color.clone();
                boolean[] solid = new boolean[pw * ph];
                for (int i = 0; i < pw * ph; i++) solid[i] = tag[i] != 0;
                if (black == 0) for (int v = 0; v < ph; v++) for (int u = 0; u < pw; u++) {
                    int me = tag[v * pw + u];
                    look:
                    for (int dv = -2; dv <= 2; dv++) for (int du = -2; du <= 2; du++) {
                        if (du * du + dv * dv > 4) continue;
                        int uu = u + du, vv = v + dv;
                        if (uu < 0 || vv < 0 || uu >= pw || vv >= ph) continue;
                        int other = tag[vv * pw + uu];
                        if (other != me && Math.max(other, me) >= 10 && depth[v * pw + u] >= depth[vv * pw + uu]) {
                            inked[v * pw + u] = 0x152335; solid[v * pw + u] = true; break look;
                        }
                    }
                }
                for (int v = 0; v < ph / SS; v++) for (int u = 0; u < pw / SS; u++) {
                    int r = 0, gg = 0, b = 0, n = 0;
                    for (int j = 0; j < SS; j++) for (int i = 0; i < SS; i++) {
                        int at = (v * SS + j) * pw + u * SS + i;
                        if (!solid[at]) continue;
                        n++; r += inked[at] >> 16 & 255; gg += inked[at] >> 8 & 255; b += inked[at] & 255;
                    }
                    if (n == 0 || px + u >= image.getWidth() || py + v >= image.getHeight()) continue;
                    int old = image.getRGB(px + u, py + v), all = SS * SS, rest = all - n;
                    r = (r + rest * (old >> 16 & 255)) / all; gg = (gg + rest * (old >> 8 & 255)) / all; b = (b + rest * (old & 255)) / all;
                    image.setRGB(px + u, py + v, r << 16 | gg << 8 | b);
                }
            }
            case "C" -> ImageIO.write(image.getSubimage(Integer.parseInt(a[2]), Integer.parseInt(a[3]),
                    Integer.parseInt(a[4]), Integer.parseInt(a[5])), "png", new File(a[1]));
            default -> throw new IllegalArgumentException(line);
            }
        }
        g.dispose();
        ImageIO.write(image, "png", new File(args[0]));
    }
    static double f(String s) { return Double.parseDouble(s); }
}
"""


def proof(path):
    """A working sheet: every pose from the side, from behind and from the front."""
    poses = list(CARRY.items())+list(OTHERS.items())+LIGHT_KEYS
    only = os.environ.get("CARRY_ONLY")
    poses = [item for item in poses if not only or any(item[0].startswith(word) for word in only.split(","))]
    sheet = Sheet(1260, 20+300*len(poses))
    for i, (name, p) in enumerate(poses):
        faces, n = build(p)
        y = 20+300*i
        z = p["hips"][2]
        sheet.text(10, y+20, name, 18, INK, 1)
        report = (f"head {n['body'][0]:.1f} from {n['body'][1]}, haft {n['shaft'][0]:.1f} from {n['shaft'][1]}, "
                  f"low {n['low']:.1f}, arms {n['right arm']:.2f} {n['left arm']:.2f}, legs {n['right leg']:.2f} {n['left leg']:.2f}")
        sheet.text(10, y+40, report, 13, HOT if any(n[k] > .01 for k in ("right arm", "left arm", "right leg", "left leg")) or n['body'][0] < .5 or n['shaft'][0] < 0 or n['low'] < -.01 else DARK)
        print(name, report)
        sheet.rect(GUIDE, 0, y+270, 1260, 2)
        sheet.panel(0, y, 420, 300, faces, side(230-4*z, y+270, 5))
        sheet.panel(420, y, 420, 300, faces, behind(630, y+250, 5, z))
        sheet.panel(840, y, 420, 300, faces, front(1050, y+250, 5, z))
    sheet.paint(path)


# ---------------------------------------------------------------- the sheet

STATES = [
    ("Rest", "Still 1", ["Side on, left shoulder to the target, both fists at the",
                         "right hip. The haft runs back along the weapon side and",
                         "the head hangs free at hip height, faces across."]),
    ("Walk", "Forward, Back, Side 1", ["The same carry over a stride. The head sways a few",
                                       "degrees against the step and never swings in front."]),
    ("Run, left foot down", "Sprint 1", ["Chest down 30 degrees. The head streams level behind",
                                         "and rides up as the weapon-side heel kicks back",
                                         "under it."]),
    ("Run, right foot down", "Sprint 1", ["Half a stride on the head has dropped and swung out",
                                          "to the weapon side: a slow bounce, one per stride."]),
    ("Crouch", "Crouch 1", ["The weapon sinks with the fighter. The lower drum",
                            "skims the floor, so the scoop starts from the ground."]),
    ("Air", "Rising, Falling 1", ["Knees up, the head lifts behind like a tail above the",
                                  "hips: the overhead drop is already half raised."]),
]
CHOICES = [
    ("A", "Hung behind the hip", CARRY["Rest"],
     "Promise: the rest pose is the end of a wind-up. The head hangs on the arc of the blow, nothing to lift or tear free.",
     "Weakness: a head floating 1.3 blocks behind hides the legs from the camera and needs sway and lean to look heavy."),
    ("B", "Dragged on the ground", OTHERS["B"],
     "Promise: weight told at once. A furrow, a scrape, a head too heavy to lift.",
     "Weakness: it is the ultra greatsword's trick, and it must be torn off the floor first: the slowest start of the three."),
    ("C", "Across the back of the hips", OTHERS["C"],
     "Promise: the widest outline, already on the plane of the orbit and the level sweep.",
     "Weakness: both fists are behind the body, so the own view is empty. The head stands a block out to the side, into walls and the front outline."),
]
STORY = {
    "T00 Carry": ["Press. Nothing to gather:", "this is the loaded pose."],
    "T02 Hips first": ["Hips and chest unwind, fists", "shove along the haft. The head", "has not moved yet."],
    "T04 Pass": ["Head whips round the weapon", "side at knee height, a hand's", "width outside the leg."],
    "T05 Strike": ["First live tick of two. Chest", "has turned 110 degrees, fists", "are at the butt, head 2 blocks out."],
    "T09 Crown": ["A quarter arc past the target.", "Two ticks hung here: the load", "of the drop, or let it fall."],
    "T14 Fall behind": ["No press. The head falls back", "over the weapon shoulder, fists", "slide up to the wraps."],
    "T19 Carry": ["Caught in the carry half a", "block further on. The end is", "the next opener's wind-up."],
}
WEAPON = lambda tag: tag in (16, 17) or tag >= 20


def sheet(path, crops=()):
    W = 2400
    s = Sheet(W, 5000)
    s.rect(INK, 0, 0, W, 112)
    s.text(28, 48, "IRON TOLL    /    03   CARRIED BEHIND", 32, PAPER, 1)
    s.text(28, 86, "The head trails at rest and on the move   /   The first light comes forward from the back", 20, LIGHT)
    s.text(1300, 48, "2.5 × 1.75 blocks   /   40 × 28 px, head 12 px deep   /   head C, caged relic drums", 18, LIGHT)
    s.text(1300, 80, "Right arm sand, left arm teal.   Every pose is checked: fists reach the haft, the head touches neither body nor ground.", 16, LIGHT)

    def title(y, words, more=""):
        s.rect(INK, 0, y, W, 3)
        s.text(28, y+38, words, 24, INK, 1)
        s.text(28+16*len(words), y+38, more, 17, DARK)

    def ground(x, y, w):
        s.rect(GUIDE, x+10, y, w-20, 2)

    def cell(x, y, w, h, faces, z, kind, scale, black=False):
        floor = y+h-34
        if kind == "side":
            ground(x, floor, w)
            for block in range(-2, 2):
                s.rect(GUIDE, x+w*.56+scale*16*block, floor, 2, 6)
            view = side(x+w*.56-scale*z, floor, scale)
        else:
            view = (behind if kind == "behind" else front)(x+w/2, floor-52, scale, z)
        s.panel(x, y, w, h, faces, view, black)

    # 1. The carry in every state of movement.
    top = 112
    title(top, "THE CARRY", "    chosen: A, hung behind the hip.   Side   /   Behind, the usual camera 4 blocks back   /   Front   /   Own view")
    for i, (name, cells, words) in enumerate(STATES):
        faces, n = check(name, CARRY[name])
        y = top+56+i*282
        s.rect(GUIDE, 0, y-6, W, 1)
        s.text(28, y+30, name, 21, INK, 1)
        s.text(28, y+58, "opens "+cells, 16, HOT, 1)
        s.text(28, y+96, f"Head to {n['body'][1]}", 15, DARK)
        s.text(28, y+116, f"{n['body'][0]:.1f} px clear", 15, DARK, 1)
        s.text(28, y+142, "Head to ground", 15, DARK)
        s.text(28, y+162, f"{n['low']:.1f} px clear", 15, DARK, 1)
        s.text(28, y+188, f"Fists {CARRY[name]['rear']:g} and {CARRY[name]['lead']:g} px", 15, DARK)
        s.text(28, y+208, "from the butt", 15, DARK)
        for j, kind in enumerate(("side", "behind", "front")):
            cell(250+j*400, y, 400, 270, faces, 0, kind, 5.5 if kind == "side" else 5)
        # The own view: what the weapon layer shows, over a level horizon.
        x, w, h = 1470, 400, 225
        s.rect("C9D6DC", x, y+22, w, h/2)
        s.rect("B9B19C", x, y+22+h/2, w, h/2)
        s.panel(x, y+22, w, h, *own(name, x, y+22, w, h), shadow=False)
        s.rect(PAPER, x+w/2-7, y+22+h/2-1, 14, 2)
        s.rect(PAPER, x+w/2-1, y+22+h/2-7, 2, 14)
        for k, line in enumerate(words):
            s.text(1900, y+50+k*24, line, 17)
    y = top+56+6*282
    s.text(28, y-8, "How the head stays clear. At 28 px across it cannot hang beside a leg or under a hand, so three things are fixed: the faces lie across, which makes the head", 14, DARK)
    s.text(28, y+10, "12 px tall, enough to fit between hip and floor; 9 px of bare haft stay between the lead fist and the head, which keeps its front edge behind the swing of the", 14, DARK)
    s.text(28, y+28, "back heel; and in the run it rides up over the kicking heel instead of waiting behind it. The run is the tightest pose on the sheet.", 14, DARK)
    for k, line in enumerate((
            "Own view. From the true eye nothing of this carry is in frame: the fists are at the hip, under and behind the look.",
            "So it is drawn for itself, like Minecraft's own arm: both fists and the butt half of the haft lie across the lower right,",
            "and the haft runs out to the right, where the near drum and the seal stand at the edge of the frame as the reminder",
            "of what is held. The crosshair stays clear.")):
        s.text(1470, y-8+18*k, line, 14, DARK)

    # 2. Three carries to choose from.
    top = y+62
    title(top, "THREE CARRIES", "    side, behind, front, and filled black from behind")
    for i, (letter, name, p, promise, weakness) in enumerate(CHOICES):
        faces, n = check(letter, p)
        y = top+56+i*270
        s.rect(GUIDE, 0, y-6, W, 1)
        s.text(28, y+52, letter, 44, HOT if letter == "A" else INK, 1)
        s.text(74, y+34, name.split(" ", 1)[0], 18, INK, 1)
        s.text(74, y+56, name.split(" ", 1)[1], 18, INK, 1)
        s.text(28, y+96, f"Head to {n['body'][1]}", 15, DARK)
        s.text(28, y+116, f"{n['body'][0]:.1f} px clear", 15, DARK, 1)
        s.text(28, y+142, f"Ground {n['low']:.1f} px", 15, DARK)
        for j, kind in enumerate(("side", "behind", "front")):
            cell(250+j*380, y, 380, 262, faces, 0, kind, 5)
        cell(1390, y, 300, 262, faces, 0, "behind", 4, True)
        for k, words in enumerate((promise, weakness)):
            head, rest = words.split(": ", 1)
            rest = rest[0].upper()+rest[1:]
            s.text(1710, y+44+k*100, head, 17, LOAD if k == 0 else HOT, 1)
            line, row = "", 0
            for word in rest.split():
                if len(line)+len(word) > 62:
                    s.text(1710, y+68+k*100+row*22, line, 17)
                    line, row = "", row+1
                line += word+" "
            s.text(1710, y+68+k*100+row*22, line, 17)
    y = top+56+3*270
    s.rect(HOT, 28, y, 6, 74)
    s.text(48, y+22, "Pick A.  It is the only one of the three that is already a wind-up, it leaves the front outline to the fighter, and its fists are where an own view can show them.", 18, INK, 1)
    s.text(48, y+46, "B is not lost: it is what A becomes when the fighter crouches. C is not lost either: it is the plane the heavy's orbit starts on. A is told from the ultra greatsword's drag", 18)
    s.text(48, y+70, "by height: the slab trails on the floor behind one heel, the head hangs off the floor behind the other hip.", 18)

    # 3. The first light out of the carry.
    top = y+100
    title(top, "FIRST LIGHT OUT OF THE CARRY", "    Still 1, the rising scoop.   Ticks at the weapon's speed .8, as in combat-moves.md")
    wide = 340
    for i, (name, p) in enumerate(LIGHT_KEYS):
        faces, n = check(name, p)
        x, y = 10+i*wide, top+56
        live = "Strike" in name
        s.text(x+14, y+26, name[:3], 22, HOT, 1)
        s.text(x+62, y+26, name[4:]+("   LIVE" if live else ""), 20, HOT if live else INK, 1)
        for k, line in enumerate(STORY[name]):
            s.text(x+14, y+50+k*20, line, 15, DARK)
        floor = y+370
        s.rect(GUIDE, x+6, floor, wide-12, 2)
        s.panel(x, y+110, wide, 290, faces, side(x+150-4*(p["hips"][2]-3), floor, 4))
        s.panel(x, y+380, wide, 300, faces, behind(x+wide/2, y+610, 3.6, 3))
        if i:
            s.rect(GUIDE, x, y+8, 1, 670)
    # Three clocks under the strip.
    y = top+56+700
    span = 60
    for row, (words, total, gather, hot, note) in enumerate((
            ("Today, level sweep", 19, (0, 7), (7, 8), "live at 7 of 19"),
            ("V5 study, scoop after a moving gather", 15, (0, 9), (9, 10), "live at about 9, crown at 15"),
            ("Out of the carry", 19, (0, 5), (5, 7), "live on 5 and 6 of 19, free to chain from 9, carried again at 19"))):
        yy = y+row*40
        s.text(28, yy+20, words, 17, INK, 1)
        x0 = 400
        s.rect(GUIDE, x0, yy+4, total*span, 22)
        s.rect(LIGHT, x0+gather[0]*span, yy+4, (gather[1]-gather[0])*span, 22)
        s.rect(HOT, x0+hot[0]*span, yy+4, (hot[1]-hot[0])*span, 22)
        for tick in range(total+1):
            s.rect(INK, x0+tick*span, yy+4, 1, 22)
        s.text(x0+total*span+20, yy+21, note, 16, DARK)
    for tick in range(0, 20):
        s.text(400+tick*span+4, y+3*40+14, str(tick), 13, DARK)
    s.text(28, y+3*40+14, "blue: before the blow.  red: live", 13, DARK)

    # 4. Filled black.
    top = y+150
    title(top, "FILLED BLACK", "    the carries from behind and from the side. The weapon kind must be nameable, the fighter's head and shoulders must stay clear")
    shapes = [(name, CARRY[name]) for name, _, _ in STATES]+[("B, dragged", OTHERS["B"]), ("C, across the hips", OTHERS["C"])]
    for i, (name, p) in enumerate(shapes):
        faces, _ = build(p)
        x, y = 10+i*297, top+56
        s.text(x+14, y+20, name, 16, INK, 1)
        cell(x, y+20, 297, 215, faces, 0, "behind", 3.6, True)
        cell(x, y+225, 297, 205, faces, 0, "side", 3.6, True)

    # 5. At play size.
    top = top+56+450
    title(top, "AT PLAY SIZE", "    from the usual camera. A 1080 px screen shows the fighter about 385 px tall at 4 blocks. Upper row a quarter of that, lower row an eighth")
    small = shapes[:6]+[(name, p) for name, p in LIGHT_KEYS[1:6]]
    for i, (name, p) in enumerate(small):
        faces, _ = build(p)
        x, y = 10+i*216, top+56
        s.text(x+10, y+18, name, 14, INK, 1)
        z = p["hips"][2]
        s.panel(x, y+10, 216, 240, faces, behind(x+96, y+212, 3, z))
        s.panel(x, y+250, 216, 125, faces, behind(x+96, y+345, 1.5, z))
    bottom = top+56+395
    s.commands[0] = f"B {W} {bottom} {PAPER}"
    s.paint(path, [(f"{name}/part{i}.png", 0, y, W, min(900, bottom-y)) for name in crops for i, y in enumerate(range(0, bottom, 900))])


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    if "--proof" in sys.argv:
        proof(Path(os.environ.get("CARRY_PROOF", OUT/"hammer-carry-proof.png")))
    else:
        folder = os.environ.get("CARRY_CROPS")
        sheet(OUT/"hammer-carry.png", [folder] if folder else ())
