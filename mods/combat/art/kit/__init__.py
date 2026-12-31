"""One implement, right-handed master. The player mirrors it at playback."""
from dataclasses import dataclass, field, replace
from math import asin, atan2, cos, degrees, isfinite, pi, radians, sin, sqrt
from pathlib import Path
import json
import os
import re

from .spine import orientation
from bake import X, Y, Z, apply, arm, bake, body, edges, forearms, look, mul, rot, sleeve, support
from kit.anchors import Anchor, Anchors
from kit.haft import frames, mirror, slerp
from kit import spans
from kit.spans import Span
from kit.turn import Attitude, Turn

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
    feet: tuple = ((0, 0, 0), (0, 0, 0))  # right then left: pixels left, up, forward of its mark
    shift: tuple = (0, 0)  # hips, pixels left and forward of the root
    grip: tuple = ()  # two hands on a haft: the main fist, pixels right, up and ahead of the hips
    hold: tuple = ()  # with it: the other fist, pixels along the haft, and the head's roll
    head: tuple = (0, 0)  # degrees right and down, beyond what the chest gives it
    face: float = 0  # degrees the whole drawn body turns right of the action's facing
    # A shield in the other hand: where its handle points (degrees right, elevation) and its
    # roll. The plate faces forward when the handle stands up at heading 0 without a roll.
    shield: tuple = ()
    turn: float = 0  # degrees the blade rolls about itself, on top of what its edge asks for
    eye_off: tuple = ()  # the other fist in the own view: blocks right, up and ahead of the eye
    # A second weapon, in the left hand: its blade's heading right and elevation, and its fist
    # and blade in the own view. With these, free is the arm that holds it. See kit/twin.py.
    twin: tuple = ()
    eye2: tuple = ()
    frame: tuple = ()  # solved local weapon rotation
    view_frame: tuple = ()
    # Local to each forearm, in degrees. Omission throughout keeps the old grip solver.
    wrist: tuple = ()
    off_wrist: tuple = ()
    slide: float = 0  # pixels from the painted grip to the main fist, positive toward the head
    release: tuple = ZERO  # other fist off the haft, pixels right, up and ahead
    waist: tuple = ()  # twist, lean, bank in degrees from the facing, like the chest


# The arm without a weapon is unarmed, relaxed and working for balance. It hangs a little off
# the hip with an easy bend, swings against the sword arm from the shoulder a beat behind the
# chest, opens on big cuts and settles back. It is never held up in front as if it had a grip.
#
# Three treatments can be told apart by eye. "armed" is the first pass, cocked and held up.
# "tucked" is the second, pinned to the hip. "balance" is the one the rule describes.
# "loose" keeps the armed pass's movement at the shoulder and changes only what hangs below
# it: the elbow nearly open, the forearm trailing under its own weight. Its rest is given as
# the shoulder's line. The elbow is worked out when the arm is drawn.
OFF_REST = {"armed": (-48, 46, -20, 55), "tucked": (-112, 72, 0, 22),
            "balance": (-98, 62, 0, 34), "loose": (-150, 54, 0, 20),
            # "firm" is loose with three places redrawn: see firm in off().
            "firm": (-150, 54, 0, 20)}
# Firm carries this arm at a run: the upper arm 20 degrees back, the elbow bent 55.
OFF_RUN = (20, 78, -5, 55)
# The styles whose forearm hangs from the drawn shoulder.
HANGING = ("loose", "firm")
OFF_STYLE = os.environ.get("SLOP_OFF", "balance")
OFF_HAND = OFF_REST[OFF_STYLE]  # degrees right, down, elbow plane, fold
# By phase: elbow bend from and to in degrees, then pixels the fist may be out from under its
# shoulder. A 12 pixel arm.
OFF_LIMITS = {"rest": (25, 45, 7), "between": (12, 50, 9), "counter": (10, 50, 11.5)}
OFF_LOW = 2  # pixels the fist stays below the shoulder, at the least
OFF_FRONT = (3, 6)  # raised in front: more than 3 pixels ahead and less than 6 below
OFF_LAG = 1  # ticks the empty arm follows a cut behind the chest
OFF_OVER = .12  # how far past its end it swings before it settles
OFF_TRAIL = 1.5  # ticks a loose elbow answers its shoulder late


def set_off(style=None):
    """Choose the treatment of the empty arm before the move files are read. The
    environment's SLOP_OFF wins, so one table can be staged three ways."""
    global OFF_STYLE, OFF_HAND
    style = os.environ.get("SLOP_OFF", style or "balance")
    if style not in OFF_REST:
        raise ValueError(f"off is one of {', '.join(OFF_REST)}")
    OFF_STYLE, OFF_HAND = style, OFF_REST[style]
    return style


def off_rest():
    return OFF_REST[OFF_STYLE]


def off(armed, tucked, balance, firm=None):
    """The empty arm of one pose, in each treatment. Loose moves as armed does, and firm as
    loose does except where a pose names its own."""
    return dict(armed=armed, tucked=tucked, balance=balance, loose=armed,
                firm=firm or armed)[OFF_STYLE]


def loose_fold(free):
    """How far a relaxed elbow is bent for this line of the upper arm: about 22 degrees
    hanging, opening to 10 as the arm swings out level, and drooping again above that."""
    _, y, _ = apply(sleeve(*free)[0], (0, 1, 0))
    return 22-12*sqrt(max(0, 1-y*y)) if y >= 0 else 10+32*-y


def loosen(free, fold=None):
    """The upper arm exactly where free has it, the forearm hanging from the elbow as far
    down as the fold lets it, a little forward when straight down leaves the choice open."""
    fold = loose_fold(free) if fold is None else fold
    x, y, z = apply(sleeve(*free)[0], (0, 1, 0))
    # The shortest turn that takes straight down to the upper arm's line.
    size = sqrt(z*z+x*x)
    angle = atan2(size, y)
    base = ((z/size*sin(angle/2), 0, -x/size*sin(angle/2), cos(angle/2)) if size > 1e-6
            else IDENTITY if y > 0 else X(180))

    def hang(roll):
        a, b, c = apply(rot(base, Y(roll), X(-fold)), (0, 1, 0))
        return b-.05*c

    roll = max(range(0, 360, 3), key=hang)
    return rot(base, Y(roll)), X(-fold)


def loose_tuple(free):
    """The four angles nearest to a loosened arm, for a stance that only takes angles."""
    upper, bend = loosen(free)
    fold = loose_fold(free)
    want = [apply(upper, v) for v in ((0, 1, 0), (0, 0, 1))]

    def miss(angles):
        got = sleeve(*angles, fold)[0]
        return sum((a-b)**2 for v, w in zip(((0, 1, 0), (0, 0, 1)), want)
                   for a, b in zip(apply(got, v), w))

    best = min(((h, d, q) for h in range(-180, 180, 6) for d in range(0, 91, 6)
                for q in range(-180, 180, 12)), key=miss)
    for step in (2, .5):
        best = min(((best[0]+i*step, best[1]+j*step, best[2]+k*step) for i in range(-3, 4)
                    for j in range(-3, 4) for k in range(-6, 7)), key=miss)
    # Refinement can cross the stance reader's ±180° limit.
    heading, dip, plane = best
    return (round((heading + 180) % 360 - 180, 1), round(dip, 1),
            round((plane + 180) % 360 - 180, 1), round(fold, 1))


def peak(free):
    """For the mid of a swing: where the empty arm opens to at the height of the cut."""
    return dict(free=free) if OFF_STYLE == "balance" else {}


def off_hand(free):
    """The fold of the empty arm, how far out its fist is from under the shoulder, how far
    below it and how far ahead of it, in pixels of a 12 pixel arm."""
    upper, bend = loosen(free) if OFF_STYLE in HANGING else sleeve(*free)
    x, y, z = (a+b for a, b in zip(apply(upper, (0, 6, 0)), apply(rot(upper, bend), (0, 6, 0))))
    return (loose_fold(free) if OFF_STYLE in HANGING else free[3]), sqrt(x*x+z*z), y, -z


def off_hand_phase(move, tick, brake=3):
    if tick in (0, move.keys[-1].tick):
        return "rest"
    counter = any(s.start-1.5 <= tick <= s.end+brake for s in move.spans)
    return "counter" if counter else "between"


def off_hand_faults(move, motion=None, brake=3):
    """Where the empty arm breaks the rule: (tick, words) rows. A span named in move.off is
    left out. The widest reach holds from a tick and a half before danger to brake after."""
    rows = []
    poses = move.poses(motion or next(iter(move.versions.values())))
    for k, p in zip(move.keys, poses):
        if any(start <= k.tick <= end for start, end, _ in move.off):
            continue
        fold, out, below, ahead = off_hand(p.free)
        phase = off_hand_phase(move, k.tick, brake)
        least, most, far = OFF_LIMITS[phase]
        if not least-.05 <= fold <= most+.05:
            rows.append((k.tick, f"elbow bent {fold:.0f} degrees ({least} to {most} at {phase})"))
        if out > far+.05:
            rows.append((k.tick, f"fist {out:.1f} px out from the shoulder "
                                 f"(at most {far:g} at {phase})"))
        if below < OFF_LOW-.05:
            rows.append((k.tick, f"fist {below:.1f} px below the shoulder (at least {OFF_LOW})"))
        elif ahead > OFF_FRONT[0] and below < OFF_FRONT[1]:
            rows.append((k.tick, f"fist held up in front, {ahead:.1f} px ahead and "
                                 f"{below:.1f} below the shoulder"))
    return rows


def off_hand_peak(move, motion=None):
    """The widest reach and the deepest bend over the move's own keys, outside its excuses."""
    poses = move.poses(motion or next(iter(move.versions.values())))
    seen = [off_hand(p.free) for k, p in zip(move.keys, poses)
            if not any(start <= k.tick <= end for start, end, _ in move.off)]
    if not seen:
        return None
    return max(s[1] for s in seen), max(s[0] for s in seen)


# Clips that begin in one of these carry the drawn arm on the moving shoulder.
BALANCED = (OFF_REST["tucked"], OFF_REST["balance"], OFF_REST["loose"], OFF_REST["firm"])

SWORD = {
    # The guard presents the sword: the upper arm is lifted 35 degrees off the ribs and the
    # elbow half open, so that no cut begins or ends with the forearm carrying the blade.
    "guard": Pose(10, 18, 4, (44, 30, -20, 48), (34, 66), (.38, -.32, .8, -20, 64)),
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
    note: str = ""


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
    turn: str | Turn = ""
    reverse: bool = False
    over: tuple = ()  # ticks from and to for the step, eased, instead of the live interval
    travel: tuple = ()  # tick, lift and forward in blocks, taken out of the solved drawing
    lift: tuple = ()  # tick and height in blocks, preserving horizontal travel
    inherit_speed: bool = False
    orbit: tuple = ()  # blocks to the point ahead and degrees around it to the left, for step
    ease_lift: bool = False
    cross_edges: bool = False
    relative: bool = False  # poses drawn relative to the moving feet
    anchors: tuple[Anchor, ...] = ()
    fall_bonus: dict | None = None
    knockout: float = 4
    ballistic: dict | None = None  # launch, gravity, impulses and clip phases
    route: tuple = ()  # tick, left, up, forward, incoming ease in the action frame


CONTEXTS = {
    "still": Motion(),
    "forward": Motion((0, .55), lean=6),
    "back": Motion((0, -.42), lean=-10),
    "side": Motion((.48, 0), sink=1),
    "airborne": Motion(tuck=5),
    "crouched": Motion(sink=2, lean=10),
    "sprinting": Motion((0, 1.12), sink=1, lean=16),
}


def fx(tick, file, at="main", *, strength=1, on="time", until=None):
    """One cosmetic cue. A number selects a point from grip (0) to tip (1)."""
    point = 1
    if isinstance(at, (int, float)):
        point, at = at, "blade"
    if at not in ("main", "off", "grip", "tip", "blade", "feet", "ground"):
        raise ValueError(f"unknown effect socket {at}")
    if on not in ("time", "hit", "ground") or (at == "ground" and on == "hit"):
        raise ValueError(f"invalid effect condition {on} at {at}")
    if not 0 <= point <= 1 or not 0 <= strength <= 10:
        raise ValueError("effect point must be 0 to 1 and strength 0 to 10")
    if not isfinite(tick) or tick < 0 or until is not None and not tick < until:
        raise ValueError("invalid effect tick or end")
    cue = dict(tick=tick, file=file, at=at, point=point, strength=strength,
               on="ground" if at == "ground" else on)
    if until is not None:
        cue["until"] = until
    return cue


def check_fx(cue, end):
    if cue.get("until", cue["tick"]) > end:
        raise ValueError(f"effect outside move ending at {end}")
    namespace, _, name = cue["file"].partition(":")
    parts = [namespace, *name.split("/")]
    if all(re.fullmatch(r"[a-z0-9_.-]+", part) and part not in (".", "..") for part in parts):
        relative = f"assets/{namespace}/slop_core/effect/{name}.json"
        packs = [Path(p) for p in os.getenv("SLOP_FX_PACKS", "").split(os.pathsep) if p]
        roots = [*packs, ROOT/"core/src/main/resources", ROOT/"testbed/src/main/resources",
                 *(ROOT/"mods").glob("*/src/main/resources")]
        if any((root/relative).is_file() for root in roots):
            return
    raise ValueError(f"unknown effect file {cue['file']}")


@dataclass(frozen=True)
class Kind:
    """The weapon a move is drawn for, where it is not the straight sword."""
    name: str  # its calibration in the sketch pack
    base: float  # blocks from the grip to the tip
    sections: dict  # edge and blade, as in a calibration
    radius: float = .01
    pair: bool = False  # one in each hand, on the tracks main and off
    # Degrees the tip's way may turn in a quarter tick of danger before a review calls it a
    # kink. 40 is the sword's. A shorter blade on a folded arm goes round a smaller circle
    # at the same hand speed, so its honest arcs turn faster by about the ratio of lengths.
    kink: float = 40
    moveset: str = ""


@dataclass(frozen=True)
class Move:
    keys: tuple
    live: tuple  # (start, end), a sequence of pairs or a sequence of Span values
    versions: dict
    markers: dict = field(default_factory=dict)
    weapon: object = None  # another implement than the straight sword, see hammer.py
    style: dict = field(default_factory=lambda: SWORD)
    leave: float = None  # a saved press goes at this tick instead of the last key
    off: tuple = ()  # (from, to, reason): where the empty arm may leave its rule, and why
    # A guard clip is not a cut. open: it ends in another pose than it began in (a raise, a
    # release). quiet: nothing in it is dangerous, live only names the beat it is about.
    open: bool = False
    quiet: bool = False
    impact: int = None
    cues: tuple = ()
    kind: Kind = None  # the straight sword if left out
    # (name, "main" or "off", from, to, share): each blade's own danger. live spans them all.
    blows: tuple = ()
    beats: tuple = ()  # the five ticks a review shows instead of the ones it would pick
    buffer: float = None
    hurt: bool = False  # bake the moving torso and head into the server path
    derive_eye: bool = False

    def __post_init__(self):
        if self.buffer is not None and not 0 <= self.buffer <= 2**22:
            raise ValueError("buffer must be within the clip clock")
        if self.impact is not None and (type(self.impact) is not int or not 0 <= self.impact <= 3):
            raise ValueError("impact must be an integer from 0 to 3")

    @property
    def spans(self):
        return spans.passes(self.live, self.blows)

    @property
    def window(self):
        """The whole movement for step and exit defaults, including safe gaps."""
        rows = self.spans
        return min(s.start for s in rows), max(s.end for s in rows)

    def poses(self, motion):
        ticks = [k.tick for k in self.keys]
        if len(ticks) < 2 or ticks[0] != 0 or ticks != sorted(set(ticks)):
            raise ValueError("give at least two increasing keys starting at zero")
        for cue in self.cues:
            check_fx(cue, ticks[-1])
        if not 1 <= ticks[-1] <= 2**22:
            raise ValueError("Graph.Node reads 1 to 2**22 ticks")
        if not all(map(isfinite, ticks)) or not float(ticks[-1]*4).is_integer():
            raise ValueError("support must end on a quarter tick")
        spans.check(self.spans, ticks[-1])
        if self.leave is not None and not 0 <= self.leave <= ticks[-1]:
            raise ValueError("leave must fit the node")
        if not motion.edits.keys() <= set(ticks):
            raise ValueError("variant changes a missing key")
        poses = []
        # A part changed at two keys changes at the keys between them too, by as much as
        # lies between the two changes. So a variant's legs do not snap back inside a swing.
        between = {}
        for name in {n for edit in motion.edits.values() for n in edit}:
            marks = sorted(t for t, edit in motion.edits.items() if name in edit)
            for t, u in zip(marks, marks[1:]):
                def base(tick):
                    k = self.keys[ticks.index(tick)]
                    value = k.changes.get(name, getattr(self.style[k.pose], name, None))
                    if name == "waist" and not value:
                        pose = replace(self.style[k.pose], **k.changes)
                        return pose.twist, pose.lean, pose.bank
                    return value
                if not all(isinstance(base(x), (int, float, tuple)) for x in (t, u)):
                    continue
                for tick in ticks:
                    if t < tick < u and isinstance(base(tick), type(base(t))):
                        w = (tick-t)/(u-t)
                        a, b = ((motion.edits[x][name], base(x)) for x in (t, u))
                        delta = blend(_minus(*a), _minus(*b), w)
                        between.setdefault(tick, {})[name] = _minus(base(tick), delta, -1)
        for k in self.keys:
            if k.pose not in self.style:
                raise ValueError(f"unknown pose {k.pose} at tick {k.tick}")
            if k.ease not in EASE:
                raise ValueError(f"unknown ease {k.ease} at tick {k.tick}")
            p = replace(self.style[k.pose], **(k.changes | between.get(k.tick, {})
                                               | motion.edits.get(k.tick, {})))
            for part, size in (("arm", 4), ("free", 4), ("blade", 2), ("eye", 5), ("shift", 2),
                               ("head", 2), ("release", 3), ("feet", 6), ("shield", 3), ("eye_off", 3),
                               ("waist", 3), ("wrist", 3), ("off_wrist", 3),
                               *((("grip", 3), ("hold", 2)) if p.grip else ())):
                values = getattr(p, part)
                if part in ("shield", "eye_off", "waist", "wrist", "off_wrist") and not values:
                    continue
                if part == "feet":
                    values = sum(values, ()) if len(values) == 2 else ()
                if len(values) != size or not all(map(isfinite, values)):
                    raise ValueError(f"{part} needs {size} numbers at tick {k.tick}")
            if not isfinite(p.slide):
                raise ValueError(f"slide needs a finite number at tick {k.tick}")
            poses.append(replace(p, height=p.height-motion.sink, lean=p.lean+motion.lean))
        if any(p.waist for p in poses):
            poses = [p if p.waist else replace(p, waist=(p.twist, p.lean, p.bank)) for p in poses]
        return poses


def _minus(a, b, sign=1):
    if isinstance(a, tuple):
        return tuple(_minus(x, y, sign) for x, y in zip(a, b, strict=True))
    return a-sign*b


def blend(a, b, u):
    if isinstance(a, tuple):
        return tuple(blend(x, y, u) for x, y in zip(a, b, strict=True))
    return a+(b-a)*u


def contacts(motion, end, start, stop):
    plants = motion.plants
    if motion.anchors:
        feet = [p for p in motion.anchors if p.point.endswith(("_toe", "_heel"))]
        sides = {p.point.split("_")[0] for p in feet}
        plants = tuple(p for p in plants if p[0].split("_")[0] not in sides)
        plants += tuple((p.point, p.start, p.end) for p in sorted(feet, key=lambda p: p.start))
    if motion.reverse:
        swap = {"l": "right", "r": "left"}
        plants = tuple((swap[p[0][0]]+p[0][p[0].index("_"):], *p[1:]) for p in plants)
    if not plants and not (motion.anchors or motion.tuck or motion.turn or motion.travel or motion.route):
        plants = (("left_toe", stop, end),) if stop < end else ()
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


def section(name, radius, sections=SECTIONS, track="main"):
    a, b = sections[name]
    return dict(track=track, start=a, end=b, radius=radius)


def draw(move, motion, off=False, entries=None, body_track=False, *, notes=None):
    """The glTF of one version. off keeps a track and a socket for the other hand, with the
    face of a shield as its surface, and entries names the gameplay entries: both for a
    drawing that the engine starts by itself, such as the reply to a perfect block."""
    poses = move.poses(motion)
    for field in ("wrist", "off_wrist"):
        if any(getattr(p, field) for p in poses):
            poses = [p if getattr(p, field) else replace(p, **{field: ZERO}) for p in poses]
    balanced = not (off or move.weapon or poses[0].twin) and poses[0].free in BALANCED
    end = move.keys[-1].tick
    start, stop = move.window

    launch, land = (max(0, start-6), start) if motion.dash else move.window
    if motion.over:
        launch, land = motion.over
        if not 0 <= launch < land <= end:
            raise ValueError("step outside the clip")
    pins = Anchors(motion, move.weapon, end) if motion.anchors else None
    spans = contacts(motion, end, launch, land)
    turn = motion.turn if isinstance(motion.turn, Turn) else None
    samples = turn.samples(end) if turn else set()
    if poses[0].twin:
        samples.update(k.tick for k in move.keys if k.tick*4 % 1)
    if pins:
        samples.update(t for p in motion.anchors for t in (p.start, p.end))
    if motion.turn and not turn:
        presets = ("spin", "flip", "corkscrew", "barrel", "level", "dive", "pinwheel")
        if motion.turn not in presets:
            raise ValueError(f"unknown turn {motion.turn}")


    repeat = poses[-1] == poses[0] or (move.weapon and move.weapon.same(poses[-1], poses[0]))

    def recovery(t):
        return EASE["settle"](max(0, (t-stop)/(end-stop))) if stop < end else 0

    if move.weapon:
        body_keys, eye_keys = frames(poses, move.weapon)

    def interpolate(t):
        for i, k in enumerate(move.keys[1:]):
            if t <= k.tick:
                a = move.keys[i].tick
                u = EASE[k.ease]((t-a)/(k.tick-a))
                p = Pose(**{name: blend(value, getattr(poses[i+1], name), u)
                            for name, value in vars(poses[i]).items()})
                if move.weapon:
                    p = replace(p, frame=slerp(body_keys[i], body_keys[i+1], u),
                                view_frame=slerp(eye_keys[i], eye_keys[i+1], u))
                return p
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

        def across(eye):
            x, y, z, yaw, pitch = eye
            return -x, y, z, -yaw, pitch

        if p.waist:
            twist, lean, bank = p.waist
            p = replace(p, waist=(-twist, lean, -bank))

        def mirror_wrist(q):
            return (q[0], -q[1], -q[2]) if q else ()

        r, l = (p.off_wrist, p.wrist) if p.twin else (p.wrist, p.off_wrist)
        p = replace(p, wrist=mirror_wrist(r), off_wrist=mirror_wrist(l))
        (a, b, c), (d, e, f) = p.feet
        if p.twin:
            # A pair changes hands with the side: what the left did the right does now.
            return replace(p, twist=-p.twist, bank=-p.bank, arm=reverse(p.free),
                           free=reverse(p.arm), blade=(-p.twin[0], p.twin[1]),
                           twin=(-p.blade[0], p.blade[1]), eye=across(p.eye2),
                           eye2=across(p.eye), feet=((-d, e, f), (-a, b, c)),
                           shift=(-p.shift[0], p.shift[1]), head=(-p.head[0], p.head[1]),
                           face=-p.face)
        # Reversing the cut does not swap arms. Keep the balance arm outside its own hip.
        free = p.free if balanced else reverse(p.free)
        return replace(p, twist=-p.twist, bank=-p.bank, arm=reverse(p.arm), free=free,
                       blade=(-p.blade[0], p.blade[1]), eye=across(p.eye),
                       feet=((-d, e, f), (-a, b, c)), shift=(-p.shift[0], p.shift[1]),
                       head=(-p.head[0], p.head[1]), face=-p.face,
                       release=(-p.release[0], *p.release[1:]),
                       grip=tuple(-v if i == 0 else v for i, v in enumerate(p.grip)),
                       frame=mirror(p.frame) if p.frame else (),
                       view_frame=mirror(p.view_frame) if p.view_frame else (),
                       hold=tuple(-v if i == 1 else v for i, v in enumerate(p.hold)))

    if motion.route:
        if (any(motion.step) or motion.orbit or motion.travel or motion.lift or motion.over
                or motion.ballistic is not None or motion.inherit_speed or motion.ease_lift):
            raise ValueError("route replaces other travel")
        last = -1
        for tick, x, y, z, ease in motion.route:
            if (not all(map(isfinite, (tick, x, y, z))) or not last < tick <= end
                    or tick*4 % 1 or ease not in EASE or y < 0):
                raise ValueError("route needs ordered quarter ticks, valid ease and height")
            last = tick
        if tuple(motion.route[0][:4]) != (0, 0, 0, 0) or last != end:
            raise ValueError("route must start at the origin and cover the clip")

    def root(t):
        # Graph compares the starting Vec3 exactly, including the sign of zero.
        if motion.route:
            if t == 0:
                return ZERO, IDENTITY
            for a, b in zip(motion.route, motion.route[1:]):
                if t <= b[0]:
                    u = EASE[b[4]]((t-a[0])/(b[0]-a[0]))
                    x, y, z = blend(tuple(a[1:4]), tuple(b[1:4]), u)
                    if y < 0:
                        raise ValueError("route eased below the floor")
                    return (-x if motion.reverse else x, y, z), IDENTITY
            raise ValueError("outside route")
        if t <= launch:
            return ZERO, IDENTITY
        u = min(1, (t-launch)/(land-launch))
        if motion.over:
            u = EASE["settle"](u)
        if motion.orbit:
            # The action's facing stays. Only the way bends around the point ahead.
            far, angle = motion.orbit
            x, z = far*sin(radians(angle)*u), far*(1-cos(radians(angle)*u))
            return (-x if motion.reverse else x, 0, z), IDENTITY
        return (motion.step[0]*u, 0, motion.step[1]*u), IDENTITY

    def rise(u):
        return u*u*(3-2*u) if motion.ease_lift else u

    def travel(t):
        if motion.lift:
            (x, _, z), q = root(t)
            for (a, low), (b, high) in zip(motion.lift, motion.lift[1:]):
                if a <= t <= b:
                    return (x, low+(high-low)*rise((t-a)/(b-a)), z), q
            if t > motion.lift[-1][0]:
                return (x, motion.lift[-1][1], z), q
            return root(t)
        if not motion.travel:
            return root(t)
        for (a, h, z), (b, up, forward) in zip(motion.travel, motion.travel[1:]):
            if a <= t <= b:
                u = (t-a)/(b-a)
                return (root(t)[0][0] if turn else 0, h+(up-h)*rise(u), z+(forward-z)*u), IDENTITY
        raise ValueError("travel must cover the clip")

    def facing(t):
        # Going around to the left the drawn body turns right to keep the point ahead of it.
        # It comes back with the return, as the action's own facing never left.
        yaw = at(t).face
        if motion.orbit:
            u = min(1, max(0, (t-launch)/(land-launch))) if land > launch else 0
            back = recovery(t)
            yaw += (-1 if motion.reverse else 1)*motion.orbit[1]*EASE["settle"](u)*(1-back)
        return yaw

    def turned(x, z, yaw):
        c, d = cos(radians(yaw)), sin(radians(yaw))
        return x*c-z*d, x*d+z*c

    def held(t):
        p = at(t)
        return arm(t, [(t, *p.arm, *p.blade, 0)], facing(t), wrist=p.wrist)

    roll = (lambda t: 0) if move.weapon else edges([], held, end)
    # The edge solver does not know that the last grip meets the first.
    unwind = (roll(0)-roll(end)+180) % 360-180
    twin = bool(poses[0].twin)

    def held2(t):
        p = at(t)
        return arm(t, [(t, *p.free, *p.twin, 0)], facing(t), wrist=p.off_wrist)

    if twin:
        roll2 = edges([], held2, end)
        unwind2 = (roll2(0)-roll2(end)+180) % 360-180
    slid = {}
    moving = any(p.slide or p.release != ZERO for p in poses) or any(
        "slide" in k.changes for k in move.keys)
    if move.quiet:
        # Nothing cuts in a guard clip: the flat faces where the pose turns it.
        roll, unwind = (lambda t: 0), 0

    def foot(t, side):
        name = "right" if side < 0 else "left"
        # A loaded foot stays where it came down in the room. A free one flies to its next mark.
        anchors = [(0, 0)]
        for span in spans:
            if span["point"].startswith(name) and span["mode"] in ("plant", "pivot"):
                anchors.append((span["from"], span["to"]))
        anchors.append((end, end))
        if (motion.route and not motion.plants) or motion.turn or (pins and (pins.feet[name] or not motion.plants)):
            # In a turn the feet are the body's own. They go where it goes, at once.
            anchors = []

        def mark(tick):
            return at(tick).feet[side > 0]

        def room(tick, floor=0):
            (x, _, z), (a, b, c) = root(tick)[0], mark(tick)
            a, c = turned(side*3.6+a, side*2+c, facing(tick))
            return a+x/PIXEL, b*floor, c+z/PIXEL

        x, y, z = room(t, 1)
        for a, b in anchors:
            if a <= t <= b:
                # A loaded foot is on the floor, whatever height its mark has at that tick.
                x, y, z = room(a) if 0 < a or b < end else room(a, 1)
                break
        else:
            for (a, b), (c, d) in zip(anchors, anchors[1:]):
                if b < t < c:
                    w = EASE["settle"]((t-b)/(c-b))
                    p, q = room(a, a == b), room(c, c == d)
                    drift = blend(mark(b), mark(c), w)
                    x, y, z = (blend(i, j, w)+k-m for i, j, k, m in zip(p, q, mark(t), drift))
                    y += sin(pi*w)*min(2.5, .25*((q[0]-p[0])**2+(q[2]-p[2])**2)**.5)
                    break
        tuck = motion.tuck*sin(pi*t/end)
        rx, _, rz = root(t)[0]
        return x-rx/PIXEL, y+tuck*(1+.42*side), -(z-rz/PIXEL+side*tuck*.6)

    def middle(t):
        p = at(t)
        return turned(*p.shift, facing(t))

    short = {}
    carried = {}

    def pose(t):
        p = at(t)
        upper, elbow, blade = held(t)
        pickup = recovery(t) if repeat else 0
        # The solver counts the roll in the blade's own frame, as arm() leaves it.
        main = upper, elbow, rot(blade, Z(roll(t)+unwind*pickup+p.turn))
        feet = [foot(t, side) for side in (-1, 1)]
        yaw, shift = facing(t), middle(t)
        for side, sole in zip((-1, 1), feet):
            # Report a sideways reach beyond the leg.
            hip = apply(Y(yaw+p.twist*.5), (1.9*side, 0, 0))
            dx, dz = (c-a-b for a, b, c in zip((shift[0], -shift[1]), hip[::2], sole[::2]))
            name = "right" if side < 0 else "left"
            if pins and pins.feet[name]:
                continue
            if any(s["point"].startswith(name) and s["mode"] != "release"
                   and s["from"] <= t <= s["to"] for s in spans):
                far = dx*dx+dz*dz
                if far > 11.2**2:
                    short.setdefault(name, []).append((sqrt(far), t))
                else:
                    p = replace(p, height=min(p.height, sole[1]+sqrt(11.6**2-far)))
        free = p.free[0]+yaw, *p.free[1:]
        if twin:
            upper, elbow, blade = held2(t)
            other = upper, elbow, rot(blade, Z(roll2(t)+unwind2*pickup))
        elif move.weapon:
            main, other, slid[t] = move.weapon.hands(p, yaw, shift, t, moving)
        elif p.shield:
            # The shield is held like a weapon: the same grip correction as the sword arm.
            other = arm(t, [(t, *p.free, *p.shield)], yaw, wrist=p.off_wrist)
            plate = rot(turn.at(t, motion.reverse)[0], other[2]) if turn else other[2]
            carried[t] = (*apply(plate, (0, 0, 1)), *apply(plate, (0, 1, 0)))
        elif OFF_STYLE in HANGING:
            # The elbow answers the shoulder a tick and a half late, so the forearm trails.
            late = at(max(0, t-OFF_TRAIL)).free
            limb = loosen(free, loose_fold((late[0]+facing(max(0, t-OFF_TRAIL)), *late[1:])))
            other = (*limb, IDENTITY)
        else:
            other = (*sleeve(*free), IDENTITY)
        joints = body((shift[0], p.height, -shift[1]), Y(yaw+p.twist*.5),
                      rot(Y(yaw+p.twist), X(p.lean), Z(p.bank)),
                      rot(Y(yaw+.14*p.twist+p.head[0]), X(.22*p.lean+p.head[1])), main,
                      other, feet)
        if p.waist:
            joints["waist"] = orientation(p.waist, yaw)

        for name, angles in (("wrist_r", p.wrist), ("wrist_l", p.off_wrist)):
            if angles:
                bend, twist, bank = angles
                joints[name] = rot(Y(twist), X(bend), Z(bank))
        if not (twin or off):
            del joints["blade_l"]
        if turn:
            turn.body(joints, t, motion.reverse, twin)
        elif motion.turn:
            # Rotate the whole solved drawing around the hips. Joint folds stay local.
            q = rotation(motion.turn, t, start, stop, motion.reverse, end)
            pelvis, position = joints["hips"]
            # Pivot inversions about the trunk so the crown clears the floor.
            x, height, z = position
            lift = 7*(1-apply(q, (0, 1, 0))[1])
            joints["hips"] = rot(q, pelvis), (x, height+lift/16, z)
            for name in ("head", "chest", "arm_r", "arm_l", "blade_r", "leg_l", "leg_r",
                         *(("waist",) if p.waist else ()), *(("blade_l",) if twin else ())):
                joints[name] = rot(q, joints[name])
            if move.weapon:
                joints["hips"] = joints["hips"][0], move.weapon.around(p, yaw, q, joints["hips"][1])
        if not motion.relative and (motion.lift or (motion.travel and not turn)):
            # Keep the solved world pose. The player now carries part of the hips' path.
            pelvis, pos = joints["hips"]
            # The clip stores sixteenths. A rendered player pixel is slightly smaller.
            if pins:
                pos = tuple(x+(a-b)/(16*PIXEL) for x, a, b in zip(pos, root(t)[0], travel(t)[0]))
            else:
                pos = tuple(x+a-b for x, a, b in zip(pos, root(t)[0], travel(t)[0]))
            joints["hips"] = pelvis, pos
        if move.weapon and moving:
            joints["track_main_grip"] = IDENTITY, (0, 0, p.slide*PIXEL)
        if pins:
            pins.solve(joints, t, travel(t)[0], slid.get(t))
        joints["track_stand"] = IDENTITY, ZERO
        if body_track:
            joints["track_body"] = IDENTITY, joints["hips"][1]
        return joints

    def eye(t):
        p = at(t)
        x, y, z, yaw, pitch = p.eye
        return (x, y, z), apply(mirror(p.view_frame) if p.view_frame else look(-yaw, pitch), (0, 0, 1))

    elbow = None if move.derive_eye else forearms(end, eye, ways=24)

    def eye2(t):
        x, y, z, yaw, pitch = at(t).eye2
        return (x, y, z), apply(look(-yaw, pitch), (0, 0, 1))

    elbow2 = forearms(end, eye2, side=-1, ways=24) if twin and not move.derive_eye else None

    def own(t):
        x, y, z, yaw, pitch = at(t).eye
        # Share the first elbow at the repeat, even if the solver favoured another exit.
        pickup = recovery(t) if repeat else 0
        ex, ey, ez = blend(elbow(t), elbow(0), pickup)
        p = at(t)
        left = .44+.25*x, -.42+.2*y, .68
        if move.weapon:
            left = slid[t].eye((-x, y, z), p.view_frame)
        elif p.eye_off:
            a, b, c = p.eye_off
            left = -a, b, c
        grip_turn = p.view_frame or look(yaw, pitch)
        other = grip_turn if move.weapon else look(*p.shield) if p.shield else IDENTITY
        hands = {"hand_r": (grip_turn, (-x, y, z)), "elbow_r": (IDENTITY, (-ex, ey, ez)),
                "hand_l": (other, left),
                "elbow_l": (IDENTITY, (left[0]+.17, left[1]-.38, left[2]-.37)
                            if p.eye_off else (.61, -.8, .31))}

        if twin:
            x, y, z, yaw, pitch = at(t).eye2
            ex, ey, ez = blend(elbow2(t), elbow2(0), pickup)
            hands |= {"hand_l": (look(yaw, pitch), (-x, y, z)),
                      "elbow_l": (IDENTITY, (-ex, ey, ez))}
        if turn:
            return turn.own(hands, t, motion.reverse, twin)
        return hands

    if move.weapon:
        parts = move.weapon.art(slid)
    else:
        kind = move.kind
        sections = kind.sections if kind else SECTIONS
        radius = kind.radius if kind else .01
        grip = lambda t: (ZERO, IDENTITY)  # noqa: E731
        sockets = {"main": ("main", grip)}
        strike = {"edge": section("edge", radius, sections)}
        solid = {"blade": section("blade", radius+.01, sections)}
        if twin or off:
            sockets["off"] = ("off", grip)
        if twin:
            strike["off_edge"] = section("edge", radius, sections, "off")
            solid["off_blade"] = section("blade", radius+.01, sections, "off")
        elif off:
            face = dict(track="off", start=[-.52, -.15, 0], end=[.52, -.15, 0], radius=.1)
            strike["face"] = solid["rim"] = face
        parts = dict(sockets=sockets, strike=strike, solid=solid)
    markers = move.markers
    if pins:
        markers = markers | pins.markers
    if balanced:
        markers = markers | {"balance_arm": 0}
    if move.weapon and move.weapon.half_turn:
        markers = markers | {"main_half_turn": 0}
    def displacement(t):
        (x, y, z), q = travel(t)
        return (x, y-start_height, z), q

    # Support starts at the origin even when the pose starts in the air.
    start_height = travel(0)[0][1]
    art = support(displacement, spans=spans, **parts, entries=entries or {"catch": 0},
                  cosmetic=markers)
    drawing = bake(end, pose, None if move.derive_eye else own, support=art, extra=samples)
    if move.hurt:
        drawing["extras"]["slop_hurt"] = True
    if move.cues:
        drawing["extras"]["slop_support"]["cues"] = sorted(move.cues, key=lambda c: c["tick"])
    if carried:
        # For the rehearsal's picture only: the shield's handle and the way its plate faces.
        drawing["extras"]["slop_shield"] = [[t, *line] for t, line in sorted(carried.items())]
    if notes is not None:
        notes.extend(
            f"{name} foot up to {max(rows)[0]:.1f} pixels from its hip at tick {max(rows)[1]:g}, "
            f"over 11 from {rows[0][1]:g} to {rows[-1][1]:g}" for name, rows in short.items())
    return drawing


def cut(start, hit, end, chamber="draw", follow="bury", **cross):
    """A sword phrase from guard, with a long load and a short braking beat."""
    return (key(0, "guard"), key(start, chamber, "wind"), key(hit, "cross", "pass", **cross),
            key(2*hit-start, follow, "pass"), key(2*hit-start+1, follow, "over", bank=-16),
            key(end, "guard"))


def rotation(kind, tick, start, stop, reverse=False, end=None):
    """Finish a revolution at contact, with the live opening in the last quarter."""
    contact = (start+stop)/2
    duration = min(contact, 8)
    u = max(0, min(1, (tick-contact)/duration+1))
    angle = 360*EASE["settle"](u)
    if kind == "pinwheel":
        # One turn about the body's own long axis, spread over the whole pass: a quarter to
        # open, half through danger, a quarter to close. The body tips forward to nearly
        # level at the middle and is upright again a tick after danger ends.
        smooth = lambda v: v*v*(3-2*v)
        whole = stop+1 if end is None else min(end, stop+1)
        u = max(0, min(1, tick/whole))
        yaw = 360*(.5*u+.5*smooth(u))
        tip = 74*smooth(min(1, u/.4))*smooth(min(1, (1-u)/.4))
        return rot(X(tip), Y(-yaw if reverse else yaw))
    if kind in ("barrel", "level", "dive"):
        # The body lies level along its way, head first. It tips over in the first third
        # of the turn and stands up again after danger. A barrel also turns once about
        # its own long axis meanwhile.
        yaw = (-angle if reverse else angle) if kind == "barrel" else 0
        tip = EASE["settle"](min(1, 3*u))
        if end is not None and tick > stop:
            tip = 1-EASE["settle"](min(1, (tick-stop)/min(4, end-stop)))
        return rot(X((112 if kind == "dive" else 78)*tip), Y(yaw))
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


def barrel(tuck=1, **changes):
    """A level turn about the body's own long axis, head first along the way."""
    return Motion(turn="barrel", tuck=tuck, **changes)


def level(tuck=1, **changes):
    """The body thrown level, head first along the way, without a turn. Draw it upright:
    what is above the head in the keys is ahead of it in the air."""
    return Motion(turn="level", tuck=tuck, **changes)


def pinwheel(tuck=1, **changes):
    """One turn about the long axis while the body tips to nearly level and back: drawn upright."""
    return Motion(turn="pinwheel", tuck=tuck, **changes)


def dive(tuck=1, **changes):
    """As level(), but tipped past level: head first and downward."""
    return Motion(turn="dive", tuck=tuck, **changes)


def lunge(distance=.8, lean=13):
    return Motion((0, distance), lean=lean, dash=True)


def drag(start, distance=.65):
    return Motion((0, distance), sink=1, edits={
        start: dict(arm=(110, 58, 20, 34), blade=(155, -32), lean=24)})


def low_sweep(start, hit):
    return Motion(sink=1, edits={start: dict(bank=-22, blade=(-136, -8)),
                                 hit: dict(height=8, lean=28, blade=(0, -12))})


def aim(heading, elevation):
    """A unit line (right, up, ahead) for a blade heading and elevation in degrees."""
    h, e = radians(heading), radians(elevation)
    return sin(h)*cos(e), sin(e), cos(h)*cos(e)


def arc(start, via, end, parts=4, past=0):
    """Blade headings and elevations on the one flat circle through three of them.

    A cut that stays in its plane keeps its edge leading. Gives parts+1 pairs from start
    to end, the heading running on without a jump, and one more beyond the end by the
    fraction past for the brake."""
    a, v, b = aim(*start), aim(*via), aim(*end)
    p, q = [j-i for i, j in zip(a, v)], [j-i for i, j in zip(a, b)]
    n = [p[(i+1) % 3]*q[(i+2) % 3]-p[(i+2) % 3]*q[(i+1) % 3] for i in range(3)]
    size = sqrt(sum(i*i for i in n))
    if size < 1e-6:
        raise ValueError("give three different blade lines for an arc")
    n = [i/size for i in n]
    off = sum(i*j for i, j in zip(n, a))
    centre = [i*off for i in n]
    e1 = [i-j for i, j in zip(a, centre)]
    radius = sqrt(sum(i*i for i in e1))
    e1 = [i/radius for i in e1]
    e2 = [n[(i+1) % 3]*e1[(i+2) % 3]-n[(i+2) % 3]*e1[(i+1) % 3] for i in range(3)]

    def angle(point):
        d = [i-j for i, j in zip(point, centre)]
        return atan2(sum(i*j for i, j in zip(d, e2)), sum(i*j for i, j in zip(d, e1))) % (2*pi)

    total = angle(b)
    if angle(v) > total:
        raise ValueError("arc turned over, check the middle blade line")
    points, last = [], start[0]
    for i in [*range(parts+1)]+([parts*(1+past)] if past else []):
        x, y, z = (c+radius*(cos(total*i/parts)*f+sin(total*i/parts)*g)
                   for c, f, g in zip(centre, e1, e2))
        heading = degrees(atan2(x, z))
        last += (heading-last+180) % 360-180
        points.append((round(last, 2), round(degrees(asin(max(-1, min(1, y)))), 2)))
    return points


def strain(pose):
    """Degrees by which the fist would have to open: the blade further than 26 from square
    to the forearm. The solver turns arm and blade to make up for it, off the drawing."""
    if pose.wrist:
        return 0
    heading, dip, plane, fold = pose.arm
    upper = rot(Y(heading), X(dip-90), Y(plane), X(.58*fold))
    forearm = apply(mul(upper, X(-fold)), (0, 1, 0))
    blade = apply(rot(Y(pose.blade[0]), X(-pose.blade[1]), Y(180)), (0, 0, 1))
    dot = sum(a*b for a, b in zip(forearm, blade))
    return max(0, abs(degrees(asin(max(-1, min(1, dot)))))-26)


def grip(heading, dip, fold, blade, prefer=-20):
    """An arm for where the fist goes: degrees right and down from the shoulder and how far
    the elbow folds. Picks the elbow's plane that keeps the given blade square in the fist,
    as near to prefer as that allows. Negative swings the right elbow out to the right."""
    def cost(plane):
        arm = heading, dip, plane, fold
        return 4*strain(replace(SWORD["guard"], arm=arm, blade=blade))+.05*abs(plane-prefer)

    return heading, dip, min(range(-110, 61, 2), key=cost), fold


def square(hand, blade, most=.3):
    """Slide the fist the least way that lets it stay closed: off the blade's own line, so
    that the line from the shoulder to the fist is near enough square to the blade.
    hand is degrees right, degrees down and the fold."""
    heading, dip, fold = hand
    h, b = aim(heading, -dip), aim(*blade)
    along = sum(i*j for i, j in zip(h, b))
    if abs(along) <= most:
        return hand
    # Keep the part across the blade and as much along it as a closed fist allows.
    across = [i-along*j for i, j in zip(h, b)]
    size = sqrt(sum(i*i for i in across)) or 1
    keep = most if along > 0 else -most
    x, y, z = (sqrt(1-most*most)*i/size+keep*j for i, j in zip(across, b))
    turned = degrees(atan2(x, z))
    turned += round((heading-turned)/360)*360
    return turned, -degrees(asin(max(-1, min(1, y)))), fold


def _follow(heading, dip, fold, blade, plane):
    # Along a cut the elbow may not flip to save a few degrees.
    near = grip(heading, dip, fold, blade, plane)
    return heading, dip, max(plane-35, min(plane+35, near[2])), fold


def swing(start, end, a, b, via, parts=4, past=0, brake=1.5, mid=None, pose="guard",
          ramp=.3):
    """Keys of one cut from tick start to end, in one plane, at a pace that gathers and then holds.

    a and b are pose changes with the fist as hand=(right, down, fold) and the blade line.
    Everything in them moves together from a to b, gathering speed over the first ramp of the way, the blade on the arc through via, the elbow
    following the grip. mid bends other parts at the half-way point. The first key is the
    load itself, at start, eased by wind. past adds the brake beyond the end over that
    many ticks. Use live from one of the inner keys."""
    # The blade gathers speed over the first part of the way and then keeps it.
    def pace(u):
        return (u*u/(2*ramp) if u < ramp else u-ramp/2)/(1-ramp/2) if ramp else u

    total = arc(a["blade"], via, b["blade"], 96, past)
    line = [total[round(96*pace(i/parts))] for i in range(parts+1)]+total[97:]
    keys, plane = [], a.get("plane", -20)
    for i, point in enumerate(line):
        u = pace(i/parts) if i <= parts else 1+past
        w = sin(pi*min(1, u))
        tick = start+(end-start)*min(1, i/parts)+(brake if i > parts else 0)
        changes = {}
        for name in a:
            if name in ("blade", "plane"):
                continue
            v, bend = u, w
            if name == "free" and OFF_STYLE == "balance" and past:
                # The empty arm follows the chest a beat behind and swings a little past
                # its end while the blade brakes. Without a brake it keeps the blade's time.
                if i <= parts:
                    v = pace(max(0, i/parts-OFF_LAG/(end-start)))
                else:
                    v = 1+OFF_OVER
                bend = sin(pi*min(1, v))
            value = blend(a[name], b[name], v)
            if mid and name in mid:
                half = blend(a[name], b[name], .5)
                if isinstance(value, tuple):
                    value = tuple(x+bend*(m-h) for x, m, h in zip(value, mid[name], half))
                else:
                    value += bend*(mid[name]-half)
            changes[name] = value
        hand = changes.pop("hand")
        if changes.get("wrist"):
            plane = blend(a.get("plane", -20), b.get("plane", -20), u)
            arm = hand[0], hand[1], plane, hand[2]
        else:
            arm = (grip if i == 0 else _follow)(*square(hand, point), point, plane)
        plane = arm[2]
        keys.append(key(tick, pose, "wind" if i == 0 else "over" if i > parts else "pass",
                        arm=arm, blade=point, **changes))
    return keys


def trail(hand, toward, lean=0):
    """The blade line for a stretched arm: square to the line from shoulder to fist, as near
    to toward as that allows. hand is degrees right, down and the fold, toward degrees right
    and up. lean tips the point up to 24 degrees along the arm, for reach."""
    heading, dip, _ = hand
    h, want = aim(heading, -dip), aim(*toward)
    along = sum(i*j for i, j in zip(h, want))
    flat = [w-along*i for w, i in zip(want, h)]
    size = sqrt(sum(v*v for v in flat))
    if size < 1e-6:
        raise ValueError("toward lies along the arm: name another side")
    tip = radians(max(-24, min(24, lean)))
    x, y, z = (cos(tip)*v/size+sin(tip)*i for v, i in zip(flat, h))
    return round(degrees(atan2(x, z)), 1), round(degrees(asin(max(-1, min(1, y)))), 1)


def held(tick, ease="settle", pose="guard", plane=-20, **changes):
    """One key with the fist given as hand=(right, down, fold), like the ends of a swing."""
    changes.pop("plane", None)
    hand = changes.pop("hand")
    arm = ((hand[0], hand[1], plane, hand[2]) if changes.get("wrist") else
           grip(*square(hand, changes["blade"]), changes["blade"], plane))
    return key(tick, pose, ease, arm=arm, **changes)


def full(**changes):
    """Every part a swing moves, as the guard has it, with these changes."""
    guard = SWORD["guard"]
    heading, dip, _, fold = guard.arm
    return dict(height=guard.height, twist=guard.twist, lean=guard.lean, bank=guard.bank,
                shift=guard.shift, head=guard.head, hand=(heading, dip, fold), blade=guard.blade,
                free=off_rest(), eye=guard.eye, feet=guard.feet) | changes


def home(tick, finish, share=.5, under=1.1, ease="pass", **changes):
    """One key on the way back from a finish to the guard, share of the way there. In the
    own view the fist dips under the picture on its way, so that no forearm crosses it."""
    guard = full()
    pose = {name: blend(value, guard[name], share) for name, value in finish.items()
            if name in guard and name != "free"}
    x, _, z, yaw, pitch = pose["eye"]
    pose["eye"] = (x, -under, min(z, .45), yaw, pitch)
    return held(tick, ease, **pose | dict(free=blend(finish["free"], off_rest(), share)) | changes)


def rest(tick, ease="settle", **changes):
    """The guard at the start or the end of a one-handed cut, the empty hand by the hip."""
    return key(tick, "guard", ease, **dict(free=off_rest()) | changes)
