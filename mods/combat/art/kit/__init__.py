"""One implement, right-handed master. The player mirrors it at playback."""
from dataclasses import dataclass, field, replace
from math import isfinite, pi, sin
from pathlib import Path
import json

from bake import X, Y, Z, apply, arm, bake, body, edges, forearms, look, rot, sleeve, support

MOD = Path(__file__).resolve().parents[2]
ROOT = MOD.parents[1]
RES = MOD / "src/main/resources"
PIXEL = .9375/16
ZERO = (0, 0, 0)
IDENTITY = X(0)
CALIBRATION = json.loads((RES/"data/slop_combat/slop_combat/calibration/straight_sword.json")
                          .read_text())
SECTIONS = CALIBRATION["sections"]


@dataclass(frozen=True)
class Pose:
    height: float
    twist: float
    lean: float
    arm: tuple
    blade: tuple
    eye: tuple
    free: tuple = (-48, 46, -20, 55)
    bank: float = 0


SWORD = {
    "guard": Pose(10, 18, 4, (36, 40, 18, 74), (34, 66), (.38, -.32, .8, -20, 64)),
    "crown": Pose(11, 60, -18, (48, -44, 24, 76), (90, 132), (.44, -.12, .8, 36, 128),
                  (-22, 12, -20, 58), 13),
    "coil": Pose(8, -62, 24, (-54, 36, 8, 62), (-124, 6), (-.32, -.32, .88, -92, 16),
                 (-105, 28, -20, 35), -9),
    "draw": Pose(8, 72, 26, (95, 18, 24, 64), (144, 16), (.48, -.27, .78, 62, 42),
                 (-12, 16, -20, 30), 8),
    "cross": Pose(9, 0, 20, (6, 30, 16, 25), (0, 5), (.16, -.38, .82, -38, 38)),
    "reap": Pose(7, 62, 28, (66, 42, 22, 35), (106, 4), (.49, -.4, .75, 56, 30),
                 (-126, 36, -24, 35), 14),
    "bury": Pose(7, -46, 40, (-26, 54, 10, 38), (-78, -24), (-.16, -.49, .83, -90, 6),
                 (-84, 20, -22, 30), -12),
}
EASE = {
    "wind": lambda u: u*u,
    "strike": lambda u: u*(2-u),
    "pass": lambda u: u,
    "over": lambda u: 1+(u-1)**2*(2.5*u-1),
    "settle": lambda u: u*u*(3-2*u),
}


@dataclass(frozen=True)
class Key:
    tick: float
    pose: str
    ease: str = "settle"
    changes: dict = field(default_factory=dict)


def key(tick, pose, ease="settle", **changes):
    return Key(tick, pose, ease, changes)


@dataclass(frozen=True)
class Motion:
    step: tuple = (0, 0)  # left, forward, in blocks
    sink: float = 0
    lean: float = 0
    tuck: float = 0
    plants: tuple = ()  # point, start, end, optional mode
    edits: dict = field(default_factory=dict)  # tick -> pose overrides
    dash: bool = False  # finish travel by first live tick
    bank: float = 0
    turn: str = ""
    reverse: bool = False


CONTEXTS = {
    "still": Motion(),
    "forward": Motion((0, .55), lean=6),
    "back": Motion((0, -.42), lean=-10),
    "side": Motion((.48, 0), sink=1),
    "airborne": Motion(tuck=5),
    "crouched": Motion(sink=2, lean=10),
    "sprinting": Motion((0, 1.12), sink=1, lean=16),
}


@dataclass(frozen=True)
class Move:
    keys: tuple
    live: tuple
    versions: dict
    markers: dict = field(default_factory=dict)
    style: dict = field(default_factory=lambda: SWORD)

    def poses(self, motion):
        ticks = [k.tick for k in self.keys]
        if len(ticks) < 3 or ticks[0] != 0 or ticks != sorted(set(ticks)):
            raise ValueError("give at least three increasing keys starting at zero")
        if ticks[-1] > 400:
            raise ValueError("a node can last at most 400 ticks")
        if any(not isfinite(t) or t*4 != int(t*4) for t in ticks):
            raise ValueError("put pose keys on quarter ticks")
        if not 0 < self.live[0] < self.live[1] < ticks[-1]:
            raise ValueError("exit has no catch after the live interval")
        if not motion.edits.keys() <= set(ticks):
            raise ValueError("variant changes a missing key")
        poses = []
        for k in self.keys:
            if k.pose not in self.style:
                raise ValueError(f"unknown pose {k.pose} at tick {k.tick}")
            if k.ease not in EASE:
                raise ValueError(f"unknown ease {k.ease} at tick {k.tick}")
            p = replace(self.style[k.pose], **(k.changes | motion.edits.get(k.tick, {})))
            for part, size in (("arm", 4), ("free", 4), ("blade", 2), ("eye", 5)):
                values = getattr(p, part)
                if len(values) != size or not all(map(isfinite, values)):
                    raise ValueError(f"{part} needs {size} numbers at tick {k.tick}")
            if not 0 <= p.arm[3] <= 149:
                raise ValueError(f"grip impossible at tick {k.tick}, check elbow fold")
            poses.append(replace(p, height=p.height-motion.sink, lean=p.lean+motion.lean))
        if poses[-1] != poses[0]:
            raise ValueError(f"exit has no matching catch at tick {ticks[-1]}")
        return poses


def blend(a, b, u):
    if isinstance(a, tuple):
        return tuple(blend(x, y, u) for x, y in zip(a, b, strict=True))
    return a+(b-a)*u


def contacts(motion, end, start, stop):
    plants = motion.plants
    if not plants and not motion.tuck:
        plants = (("left_toe", stop, end),)
        if start:
            plants = (("right_toe", 0, start),) + plants
    spans = []
    for foot in ("right", "left"):
        last = 0
        for point, a, b, *mode in plants:
            if point not in ("left_toe", "right_toe", "left_heel", "right_heel"):
                raise ValueError(f"unknown foot point {point}")
            if len(mode) > 1 or (mode and mode[0] not in ("plant", "release", "pivot", "slide")):
                raise ValueError(f"unknown contact mode for {point} at tick {a}")
            if not point.startswith(foot):
                continue
            if not last <= a < b <= end:
                raise ValueError(f"{foot} plant overlaps or ends outside the clip at {a}")
            if last < a:
                spans.append((point, last, a, "release"))
            spans.append((point, a, b, mode[0] if mode else "plant"))
            last = b
        if last < end:
            spans.append((foot+"_toe", last, end, "release"))
    return [dict(point=p, mode=m, **{"from": a, "to": b}) for p, a, b, m in spans]


def section(name, radius):
    a, b = SECTIONS[name]
    return dict(track="main", start=a, end=b, radius=radius)


def draw(move, motion):
    poses = move.poses(motion)
    end = move.keys[-1].tick
    start, stop = move.live

    launch, land = (max(0, start-6), start) if motion.dash else move.live
    spans = contacts(motion, end, launch, land)
    if motion.turn and (motion.turn not in ("spin", "flip", "corkscrew")
                        or motion.plants or not motion.tuck):
        raise ValueError("turns require free feet and a tuck")

    if motion.turn:
        rotation(motion.turn, start, start, stop)

    def interpolate(t):
        for i, k in enumerate(move.keys[1:]):
            if t <= k.tick:
                a = move.keys[i].tick
                u = EASE[k.ease]((t-a)/(k.tick-a))
                return Pose(**{name: blend(value, getattr(poses[i+1], name), u)
                               for name, value in vars(poses[i]).items()})
        return poses[-1]

    def at(t):
        p = interpolate(t)
        if motion.dash:
            weight = sin(pi*t/end)
            p = replace(p, bank=p.bank+motion.bank*weight)
        if not motion.reverse:
            return p

        def reverse(arm):
            yaw, dip, plane, fold = arm
            return -yaw, dip, -plane, fold

        x, y, z, yaw, pitch = p.eye
        return replace(p, twist=-p.twist, bank=-p.bank, arm=reverse(p.arm), free=reverse(p.free),
                       blade=(-p.blade[0], p.blade[1]), eye=(-x, y, z, -yaw, pitch))

    def root(t):
        # Graph compares the starting Vec3 exactly, including the sign of zero.
        if t <= launch:
            return ZERO, IDENTITY
        u = min(1, (t-launch)/(land-launch))
        return (motion.step[0]*u, 0, motion.step[1]*u), IDENTITY

    def held(t):
        p = at(t)
        return arm(t, [(t, *p.arm, *p.blade, 0)])

    roll = edges([], held, end)
    # The edge solver does not know that the last grip meets the first.
    unwind = (roll(0)-roll(end)+180) % 360-180

    def foot(t, side):
        name = "right" if side < 0 else "left"
        # Hold the middle of a loaded interval fixed in room space.
        anchors = [(0, 0)]
        for span in spans:
            if span["point"].startswith(name) and span["mode"] in ("plant", "pivot"):
                anchors.append((span["from"], span["to"]))
        anchors.append((end, end))

        def shift(tick, anchor):
            x, _, z = root(tick)[0]
            ax, _, az = root(anchor)[0]
            return (ax-x)/PIXEL, (z-az)/PIXEL

        for a, b in anchors:
            if a <= t <= b:
                dx, dz = shift(t, (a+b)/2)
                return side*3.6+dx, 0, -side*2+dz
        for (a, b), (c, d) in zip(anchors, anchors[1:]):
            if b < t < c:
                dx, dz = blend(shift(b, (a+b)/2), shift(c, (c+d)/2), (t-b)/(c-b))
                break
        lift = sin(pi*min(1, max(0, (t-launch)/(land-launch)))) if any(motion.step) else 0
        tuck = motion.tuck*sin(pi*t/end)
        stride = side*lift*2
        if motion.dash:
            x, z = motion.step
            dx += stride*x
            dz += stride*(1-z)
        return (side*3.6+dx, tuck*(1+.42*side)+lift*(2+side),
                -side*(2+tuck*.6)+dz-stride)

    def pose(t):
        p = at(t)
        upper, elbow, blade = held(t)
        recovery = EASE["settle"](max(0, (t-stop)/(end-stop)))
        main = upper, elbow, rot(blade, Y(180), Z(roll(t)+unwind*recovery), Y(180))
        feet = [foot(t, side) for side in (-1, 1)]
        joints = body((0, p.height, 0), Y(p.twist*.5), rot(Y(p.twist), X(p.lean), Z(p.bank)),
                      rot(Y(.14*p.twist), X(.22*p.lean)), main, (*sleeve(*p.free), IDENTITY), feet)
        del joints["blade_l"]
        if motion.turn:
            # Rotate the whole solved drawing around the hips. Joint folds stay local.
            q = rotation(motion.turn, t, start, stop, motion.reverse)
            pelvis, position = joints["hips"]
            # Pivot inversions about the trunk so the crown clears the floor.
            x, height, z = position
            lift = 7*(1-apply(q, (0, 1, 0))[1])
            joints["hips"] = rot(q, pelvis), (x, height+lift/16, z)
            for name in ("head", "chest", "arm_r", "arm_l", "blade_r", "leg_l", "leg_r"):
                joints[name] = rot(q, joints[name])
        joints["track_stand"] = IDENTITY, ZERO
        return joints

    def eye(t):
        x, y, z, yaw, pitch = at(t).eye
        return (x, y, z), apply(look(-yaw, pitch), (0, 0, 1))

    elbow = forearms(end, eye, ways=24)

    def own(t):
        x, y, z, yaw, pitch = at(t).eye
        # Share the first elbow at the repeat, even if the solver favoured another exit.
        pickup = EASE["settle"](max(0, (t-stop)/(end-stop)))
        ex, ey, ez = blend(elbow(t), elbow(0), pickup)
        return {"hand_r": (look(yaw, pitch), (-x, y, z)), "elbow_r": (IDENTITY, (-ex, ey, ez)),
                "hand_l": (IDENTITY, (.44+.25*x, -.42+.2*y, .68)),
                "elbow_l": (IDENTITY, (.61, -.8, .31))}

    art = support(root, spans=spans,
                  sockets={"main": ("main", lambda t: (ZERO, IDENTITY))},
                  strike={"edge": section("edge", .01)}, solid={"blade": section("blade", .02)},
                  entries={"catch": 0}, cosmetic=move.markers)
    return bake(end, pose, own, support=art)


def cut(start, hit, end, chamber="draw", follow="bury", **cross):
    """A sword phrase from guard, with a long load and a short braking beat."""
    return (key(0, "guard"), key(start, chamber, "wind"), key(hit, "cross", "pass", **cross),
            key(2*hit-start, follow, "pass"), key(2*hit-start+1, follow, "over", bank=-16),
            key(end, "guard"))


def rotation(kind, tick, start, stop, reverse=False):
    """Finish a revolution at contact, with the live opening in the last quarter."""
    contact = (start+stop)/2
    duration = min(contact, 8)
    u = max(0, min(1, (tick-contact)/duration+1))
    angle = 360*EASE["settle"](u)
    if tick == start and (u == 1 or angle < 270):
        raise ValueError("shorten danger or load longer to strike late in the turn")
    yaw = -angle if reverse else angle
    if kind == "spin":
        return Y(yaw)
    if kind == "flip":
        return X(angle)
    return rot(Y(yaw), X(angle))


def spin(tuck=4, **changes):
    return Motion(turn="spin", tuck=tuck, **changes)


def flip(tuck=5, **changes):
    return Motion(turn="flip", tuck=tuck, **changes)


def corkscrew(tuck=4, **changes):
    return Motion(turn="corkscrew", tuck=tuck, **changes)


def lunge(distance=.8, lean=13):
    return Motion((0, distance), lean=lean, dash=True)


def drag(start, distance=.65):
    return Motion((0, distance), sink=1, edits={
        start: dict(arm=(110, 58, 20, 34), blade=(155, -32), lean=24)})


def low_sweep(start, hit):
    return Motion(sink=1, edits={start: dict(bank=-22, blade=(-136, -8)),
                                 hit: dict(height=8, lean=28, blade=(0, -12))})
