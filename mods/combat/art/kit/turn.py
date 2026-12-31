"""A rigid turn of a solved move. Model axes for joints, file axes for places and own view."""
from dataclasses import dataclass
from math import acos, atan2, ceil, isfinite, sin, sqrt

from bake import X, Y, Z, apply, files_axes, mul, rot
from kit.roll import bent
from kit.spine import down as spine_down


@dataclass(frozen=True)
class Attitude:
    tick: float
    pitch: float = 0
    yaw: float = 0
    roll: float = 0
    ease: str = "pass"
    winding: bool = False  # read angles literally on the way into this key
    lift: float = 0  # extra height of the drawing above the moving root, in pixels

    def angles(self):
        return self.pitch, self.yaw, self.roll


def _rotation(angles):
    pitch, yaw, roll = angles
    return rot(X(pitch), Z(roll), Y(yaw))


def _short(a, b, u):
    dot = sum(x*y for x, y in zip(a, b))
    if dot < 0:
        dot, b = -dot, tuple(-x for x in b)
    if dot > .99999:
        q = tuple(x+(y-x)*u for x, y in zip(a, b))
        length = sqrt(sum(x*x for x in q))
        return tuple(x/length for x in q)
    angle = acos(dot)
    return tuple((sin((1-u)*angle)*x+sin(u*angle)*y)/sin(angle) for x, y in zip(a, b))


def _plus(a, b):
    return tuple(x+y for x, y in zip(a, b))


def _about(q, point, pivot):
    return _plus(pivot, apply(q, tuple(x-y for x, y in zip(point, pivot))))


def _pivot(joints, name):
    """Solved point from the hips, in model pixels. Same curved limbs as Rig and SupportBake."""
    pelvis = joints["hips"][0]
    if name == "hips":
        return (0, 0, 0)
    if name == "feet":
        return tuple((x+y)/2 for x, y in zip(_pivot(joints, "foot_r"), _pivot(joints, "foot_l")))
    side = -1 if name.endswith("_r") else 1
    suffix = name[-2:]
    hand = name.startswith("hand")
    if hand:
        chest = joints["chest"]
        if "waist" in joints:
            offset = spine_down(chest, joints["waist"], pelvis)
            start = tuple(a-b for a, b in zip(apply(chest, (side*5, 2, 0)), offset))
        else:
            x, y, z, w = chest
            _, down, back = apply(mul((-x, -y, -z, w), pelvis), (0, 1, 0))
            dy, dz = bent(12, 8, atan2(back, down))
            start = apply(chest, (side*5, 2-dy, -dz))
    else:
        start = apply(pelvis, (side*1.9, 0, 0))
    fold = joints[("elbow" if hand else "knee")+suffix]
    angle = 2*atan2(fold[0], fold[3])
    end = (side, *bent(9, 4, angle)) if hand else (0, *bent(12, 6, angle))
    return _plus(start, apply(joints[("arm" if hand else "leg")+suffix], end))


@dataclass(frozen=True)
class Turn:
    keys: tuple
    pivot: str = "hips"
    eye: tuple = (0, -.25, .8)  # centre of the own drawing, in blocks from the eye

    def samples(self, end):
        from kit import EASE

        if self.pivot not in ("hips", "feet", "foot_r", "foot_l", "hand_r", "hand_l"):
            raise ValueError("unknown turn pivot")
        if len(self.eye) != 3 or not all(map(isfinite, self.eye)):
            raise ValueError("give the own turn pivot in three coordinates")
        if not self.keys:
            raise ValueError("missing turn keys")
        times = set()
        prior = None
        for key in self.keys:
            if (not 0 <= key.tick <= end or (prior and key.tick <= prior.tick)
                    or key.ease not in EASE or not all(map(isfinite, (*key.angles(), key.lift)))):
                raise ValueError(f"invalid turn key at tick {key.tick}")
            times.add(key.tick)
            if prior:
                # Keep winding even when an entire revolution fits between support samples.
                span = sum(abs(a-b) for a, b in zip(prior.angles(), key.angles()))
                steps = ceil((span if key.winding else 180)/30)
                times.update(prior.tick+(key.tick-prior.tick)*i/steps for i in range(1, steps))
            prior = key
        return times

    def at(self, t, reverse=False):
        from kit import EASE

        a = self.keys[0]
        for b in self.keys[1:]:
            if t <= b.tick:
                u = EASE[b.ease](max(0, (t-a.tick)/(b.tick-a.tick)))
                if b.winding:
                    q = _rotation(x+(y-x)*u for x, y in zip(a.angles(), b.angles()))
                else:
                    q = _short(_rotation(a.angles()), _rotation(b.angles()), u)
                lift = a.lift+(b.lift-a.lift)*u
                break
            a = b
        else:
            q, lift = _rotation(a.angles()), a.lift
        return (files_axes(q) if reverse else q), lift

    def body(self, joints, t, reverse=False, pair=False):
        q, lift = self.at(t, reverse)
        name = self.pivot
        if reverse and (name.startswith("foot_") or pair and name.startswith("hand_")):
            name = name[:-1]+("l" if name.endswith("r") else "r")
        dx, dy, dz = _about(q, (0, 0, 0), _pivot(joints, name))
        pelvis, place = joints["hips"]
        joints["hips"] = mul(q, pelvis), _plus(place, (dx/16, (lift-dy)/16, -dz/16))
        for bone in joints:
            if bone.startswith(("arm_", "leg_", "blade_")) or bone in ("chest", "waist", "head"):
                joints[bone] = mul(q, joints[bone])

    def own(self, hands, t, reverse=False, pair=False):
        q = files_axes(self.at(t, reverse)[0])
        pivot = (-self.eye[0], *self.eye[1:]) if reverse else self.eye
        if self.pivot.startswith("hand_"):
            name = self.pivot
            if reverse and pair:
                name = "hand_l" if name == "hand_r" else "hand_r"
            pivot = hands[name][1]
        return {name: (mul(q, turn), _about(q, place, pivot))
                for name, (turn, place) in hands.items()}
