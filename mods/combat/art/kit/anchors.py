"""Pin contacts after turns, grip fitting and root extraction. Room pixels right, up, ahead."""
from dataclasses import dataclass, replace
from math import asin, atan2, cos, degrees, isfinite, pi, sin, sqrt

from bake import X, Y, Z, apply, rot
from kit.haft import nearest, slerp
from kit.roll import bent
from kit.turn import _pivot


@dataclass(frozen=True)
class Anchor:
    point: str
    start: float
    end: float
    place: tuple
    approach: float = 0
    depart: float = 0
    lift: float = 1.8  # outgoing step to the next plant on this edge

    def weight(self, t):
        if self.start <= t <= self.end:
            return 1
        if t < self.start and self.approach:
            return _ease(1-(self.start-t)/self.approach)
        if t > self.end and self.depart:
            return _ease(1-(t-self.end)/self.depart)
        return 0


def _ease(u):
    return 0 if u <= 0 else u*u*(3-2*u)


def _leg(joints, suffix, edge, target, tick):
    """Invert the curved knee for the edge itself. A tilted toe is not the sole centre."""
    pelvis = joints["hips"][0]
    side = -1 if suffix == "_r" else 1
    start = apply(pelvis, (side*1.9, 0, 0))
    line = tuple(a-b for a, b in zip(target, start))
    far = sqrt(sum(x*x for x in line))

    def end(k):
        y, z = bent(12, 6, k)
        return y-edge*sin(k), z+edge*cos(k)

    # Limb.reach uses .02 to 2.6 radians. The toe peaks at .4084 on that curve.
    # Stay on the bent branch so straightening never flips the knee.
    lo, hi = (.4084 if edge < 0 else .02), 2.6
    for _ in range(26):
        k = (lo+hi)/2
        y, z = end(k)
        if y*y+z*z > far*far:
            lo = k
        else:
            hi = k
    if abs(sqrt(y*y+z*z)-far) > .01:
        raise ValueError(f"{suffix} sole at tick {tick:g} needs {far:.2f} px of reach")
    forward = apply(pelvis, (0, 0, 1))
    yaw = degrees(atan2(forward[0], forward[2]))-side*16
    dx, dy, dz = apply(Y(-yaw), line)
    thigh = rot(Y(yaw), X(degrees(atan2(dz, dy))), Z(-degrees(asin(dx/far))),
                X(-degrees(atan2(z, y))))
    return thigh, X(degrees(k))


class Anchors:
    def __init__(self, motion, weapon, end):
        self.feet = {"right": [], "left": []}
        self.haft = []
        self.markers = {}
        self.weapon = weapon
        for pin in sorted(motion.anchors, key=lambda p: p.start):
            if (not 0 <= pin.start < pin.end <= end or len(pin.place) != 3
                    or not all(map(isfinite, (*pin.place, pin.approach, pin.depart, pin.lift)))
                    or min(pin.approach, pin.depart) < 0):
                raise ValueError(f"invalid anchor {pin}")
            if motion.reverse:
                x, y, z = pin.place
                side, _, edge = pin.point.partition("_")
                name = {"left": "right", "right": "left"}.get(side)
                pin = replace(pin, point=name+"_"+edge if name else pin.point, place=(-x, y, z))
            if pin.point in ("head", "main", "off"):
                if not weapon or (pin.point == "head" and weapon.surface != "head"):
                    raise ValueError(f"{pin.point} requires a shared weapon with that point")
                rows = self.haft
                name = f"{pin.point}_{len(rows)}"
                self.markers["pin_"+name] = pin.start
                self.markers["free_"+name] = pin.end
            else:
                side, _, edge = pin.point.partition("_")
                if side not in self.feet or edge not in ("toe", "heel") or pin.place[1] != 0:
                    raise ValueError(f"expected a toe or heel on the floor: {pin}")
                rows = self.feet[side]
            if rows and pin.start-pin.approach < rows[-1].end+rows[-1].depart:
                raise ValueError(f"overlapping anchors at {pin.start}")
            rows.append(pin)
        if any(self.feet.values()):
            self.markers["world_feet"] = 0

    def solve(self, joints, t, root, grips):
        from kit import PIXEL, blend
        pelvis, pos = joints["hips"]
        hip = tuple(a*16+b/PIXEL for a, b in zip(pos, root))

        def relative(point):
            x, y, z = point
            return -x-hip[0], hip[1]-y, hip[2]-z

        # At a shared release and catch key the client already holds the new point.
        for pin in reversed(self.haft):
            weight = pin.weight(t)
            if not weight:
                continue
            if pin.point == "off" and any(grips.release):
                raise ValueError(f"off hand released during anchor at {t:g}")
            along = grips.spread if pin.point == "off" else 0
            if pin.point == "head":
                along = sum(self.weapon.head[:2])/2/PIXEL-grips.slide
            hand = _pivot(joints, "hand_r")
            offset = apply(joints["blade_r"], (0, 0, along))
            # Move the fitted upper body as one. Neither elbow can pull the head off the spot.
            x, y, z = (weight*(a-b-c) for a, b, c in zip(relative(pin.place), hand, offset))
            hip = hip[0]+x, hip[1]-y, hip[2]-z
            joints["hips"] = pelvis, (pos[0]+x/16, pos[1]-y/16, pos[2]-z/16)
            break

        for side, rows in self.feet.items():
            suffix = "_r" if side == "right" else "_l"
            for i, pin in enumerate(rows):
                weight, place = pin.weight(t), pin.place
                if i+1 < len(rows):
                    nxt = rows[i+1]
                    if t == nxt.start:
                        continue
                    if pin.point == nxt.point and pin.end < t < nxt.start:
                        u = _ease((t-pin.end)/(nxt.start-pin.end))
                        x, y, z = blend(place, nxt.place, u)
                        weight, place = 1, (x, y+pin.lift*sin(pi*u), z)
                if not weight:
                    continue
                edge = -2 if pin.point.endswith("toe") else 2
                leg = _leg(joints, suffix, edge, relative(place), t)
                for bone, q in zip(("leg", "knee"), leg):
                    old = joints[bone+suffix]
                    joints[bone+suffix] = slerp(old, nearest(old, q, False), weight)
                break
