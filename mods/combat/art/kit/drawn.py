"""Moves of a weapon that has a drawn animation file, baked for version 2.

The file is played by the game's own classes (Legacy.java), so a stroke that is only wrapped
comes out as the stock one. New strokes are more keys in the same file's words, which the same
solver turns into a body: they share the weight, the two hands on the shaft and the drag.
Everything is right-handed. Rows count in the model's pixels, x left, y down from 24, z back.
"""
from dataclasses import dataclass, field
from math import ceil, cos, degrees, floor, hypot, radians, sin, sqrt
import json
import struct
import subprocess

from bake import apply, bake, mul, support
from kit import IDENTITY, MOD, PIXEL, ROOT, ZERO, spans

CLASSPATH = MOD/"build/sketch.classpath"
RATE = 4  # rows in a tick, as Legacy.java writes them
PARTS = (("t", 1), ("hips", 3), ("pelvis", 4), ("chest", 4), ("head", 4), ("arm_r", 4),
         ("elbow_r", 1), ("arm_l", 4), ("elbow_l", 1), ("leg_r", 4), ("knee_r", 1),
         ("leg_l", 4), ("knee_l", 1), ("blade", 3), ("edge", 3), ("grip", 3), ("fist", 3),
         ("other", 3), ("held", 1), ("middle", 3), ("sole_r", 3), ("sole_l", 3), ("neck", 3),
         ("view_hand", 3), ("view_blade", 3), ("view_arm", 3), ("view_other", 3),
         ("view_other_arm", 3), ("view_flat", 3))
TURNS = ("pelvis", "chest", "head", "arm_r", "arm_l", "leg_r", "leg_l")
PLACES = ("hips", "grip", "fist", "other", "middle", "sole_r", "sole_l", "neck")


@dataclass(frozen=True)
class Weapon:
    """What the solver and the checks must know about one kind of weapon."""
    animation: object  # path of the stock animation file
    moveset: object  # path of the stock moveset
    length: float  # grip to tip in model pixels, as the game measures the held item
    calibration: dict  # sections in blocks from the grip, +z to the tip, +y to the edge
    outline: tuple  # (along, across) corners of the flat in blocks, for the picture and the floor
    thick: float  # blocks through the flat
    stance: str  # the animation's id, which stays the rest pose
    item: str
    speed: float  # its attack speed, which sets the graph's clock

    @property
    def back(self):
        """The points that can touch a floor, as [along, below] in parts of the length."""
        size = self.length*PIXEL
        return [[a/size, -b/size] for a, b in self.outline if a > .3]


def parse(row):
    out, i = {}, 0
    for name, size in PARTS:
        out[name] = row[i] if size == 1 else tuple(row[i:i+size])
        i += size
    return out


def play(weapon, animation, scenes):
    """Runs scenes of key presses through the game's solver. Gives the rows of each by name."""
    folder = ROOT/"build/sketch/drawn"
    folder.mkdir(parents=True, exist_ok=True)
    files = [folder/name for name in ("animation.json", "script.json", "rows.json")]
    files[0].write_text(json.dumps(animation))
    files[1].write_text(json.dumps(dict(length=weapon.length, back=weapon.back, scenes=scenes)))
    done = subprocess.run(["java", "-cp", CLASSPATH.read_text(),
                           "io.github.virtuouz.slop.combat.impl.pose.Legacy", *map(str, files)],
                          capture_output=True, text=True)
    if done.returncode:
        cause = [s for s in done.stderr.splitlines() if "Exception" in s or "Error" in s]
        raise ValueError(cause[0] if cause else done.stderr)
    return {name: [parse(row) for row in rows]
            for name, rows in json.loads(files[2].read_text()).items()}


def window(step, hit, length):
    """StepMotion.Window: the first tick of a step and how many it takes."""
    def tick(part):
        return part*hit if part <= 1 else hit+(part-1)*(length-hit)

    def half_up(x):
        return floor(x+.5)

    first = half_up(tick(step["from"]))
    ticks = max(half_up(tick(step["to"]))-first, 3, ceil(step["distance"]/.5))
    return first, max(1, min(floor(length)-first, ticks))


def covered(part):
    p = max(0, min(1, part))
    return p*p*(6-8*p+3*p*p)


def lift(height):
    """StepMotion.lift: the speed upward that carries a body this high."""
    low, high = 0, 1
    for _ in range(30):
        speed, at, up = (low+high)/2, 0, (low+high)/2
        while up > 0:
            at += up
            up = (up-.08)*.98
        low, high = (speed, high) if at < height else (low, speed)
    return high if height > 0 else 0


def travel(step, hit, length, way=(0, 1), end=None):
    """Where the root is after each whole tick: [left, up, forward], from a standing start
    on clear ground, as the stock step asks for it. way is (left, forward)."""
    end = ceil(length) if end is None else end
    places = [(0, 0, 0)]
    if not step:
        return places*(end+1)
    first, ticks = window(step, hit, length)
    distance = min(step["distance"], .5*ticks)
    up, height = lift(step.get("jump", 0)), 0
    # Vanilla uses float drag and zeros a tiny velocity at the apex.
    drag = struct.unpack("f", struct.pack("f", .98))[0]
    for tick in range(1, end+1):
        part = covered((tick-first)/ticks)
        if tick > first and (height > 0 or up > 0):
            height = max(0, height+up)
            up = (up-.08)*drag
            if abs(up) < .003:
                up = 0
        places.append((way[0]*distance*part, height, way[1]*distance*part))
    return places


def moves(places):
    """What the legs are told each tick: [to the main hand's side, forward, up, on the ground]."""
    out = [[0, 0, 0, 1]]
    for a, b in zip(places, places[1:]):
        out.append([-(b[0]-a[0]), b[2]-a[2], b[1]-a[1], 0 if b[1] > 0 else 1])
    return out


def turn_all(row, q, pivot, shift=(0, 0, 0)):
    """The whole solved body turned about a point and moved, joint folds staying local."""
    out = dict(row)
    for name in TURNS:
        out[name] = mul(q, row[name])
    for name in PLACES:
        rel = [a-b for a, b in zip(row[name], pivot)]
        out[name] = tuple(p+r+s for p, r, s in zip(pivot, apply(q, rel), shift))
    for name in ("blade", "edge"):
        out[name] = apply(q, row[name])
    return out


def _matrix(x, y, z):
    """A quaternion from three unit columns."""
    m = ((x[0], y[0], z[0]), (x[1], y[1], z[1]), (x[2], y[2], z[2]))
    trace = m[0][0]+m[1][1]+m[2][2]
    if trace > 0:
        s = sqrt(trace+1)*2
        return (m[2][1]-m[1][2])/s, (m[0][2]-m[2][0])/s, (m[1][0]-m[0][1])/s, s/4
    i = max(range(3), key=lambda k: m[k][k])
    j, k = (i+1) % 3, (i+2) % 3
    s = sqrt(1+m[i][i]-m[j][j]-m[k][k])*2
    q = [0, 0, 0, (m[k][j]-m[j][k])/s]
    q[i], q[j], q[k] = s/4, (m[j][i]+m[i][j])/s, (m[k][i]+m[i][k])/s
    return tuple(q)


def _file(v):
    return v[0], -v[1], -v[2]


def frame(row):
    """How the weapon is turned, in the file's axes: +z to the tip, +y to the edge."""
    z, y = _file(row["blade"]), _file(row["edge"])
    x = (y[1]*z[2]-y[2]*z[1], y[2]*z[0]-y[0]*z[2], y[0]*z[1]-y[1]*z[0])
    return _matrix(x, y, z)


def place(p):
    """A place in blocks from the feet, in the file's axes."""
    return p[0]*PIXEL, (24-p[1])*PIXEL, -p[2]*PIXEL


def tip(row, weapon):
    return place([g+weapon.length*b for g, b in zip(row["grip"], row["blade"])])


def outline(row, weapon):
    """The corners of the flat in blocks from the feet."""
    q, at = frame(row), place(row["grip"])
    return [tuple(a+b for a, b in zip(at, apply(q, (0, across, along))))
            for along, across in weapon.outline]


@dataclass
class Clip:
    """One node's drawing: its rows at quarter ticks and what the graph says about it."""
    rows: list
    places: list  # the root after each whole tick
    live: tuple
    leave: float  # a saved press goes at this tick
    check: float = None  # the stock hit check, for the tables
    spans: list = None
    markers: dict = field(default_factory=dict)
    air: tuple = ()  # how high the game is assumed to carry the fighter after each tick
    note: str = ""
    loose: bool = False  # the other hand rides on its drawn arm and not on a socket

    @property
    def end(self):
        return (len(self.rows)-1)/RATE

    def root(self, t):
        i = min(len(self.places)-2, int(t))
        u = min(1, t-i)
        return tuple(a+(b-a)*u for a, b in zip(self.places[i], self.places[i+1]))

    def row(self, t):
        return self.rows[round(t*RATE)]


def contacts(clip, feet):
    """Spans from where the baked toes really are: still on the floor is a plant, moving on it
    a slide, anything else free. feet are the sidecar's four tracks."""
    spans = []
    n = len(clip.rows)
    for side in ("right", "left"):
        toe = feet[side+"_toe"]
        room = [tuple(a+b for a, b in zip(toe[i][1:4], clip.root(i/RATE))) for i in range(n)]
        kinds = []
        for i in range(n):
            j, k = max(0, i-1), min(n-1, i+1)
            speed = hypot(room[k][0]-room[j][0], room[k][2]-room[j][2])*RATE/(k-j)
            flown = clip.air[min(len(clip.air)-1, round(i/RATE))] if clip.air else 0
            low = room[i][1] < .7*PIXEL and clip.root(i/RATE)[1] == 0 and flown == 0
            kinds.append("release" if not low else "plant" if speed < .012 else "slide")
        runs, i = [], 0
        while i < n-1:
            kind, j = kinds[i], i
            if kind != "release":
                # As far as the bake allows from where it came down: half a pixel of height,
                # and for a plant two of drift.
                while (j < n-1 and kinds[j+1] == kind
                       and abs(room[j+1][1]-room[i][1]) < .5*PIXEL
                       and (kind == "slide" or hypot(room[j+1][0]-room[i][0],
                                                     room[j+1][2]-room[i][2]) < 2*PIXEL)):
                    j += 1
                # Leave a quarter tick at either end, where the foot arrives and leaves.
                if j-i >= 3*RATE:
                    runs.append((kind, (i+2)/RATE, (j-2)/RATE))
                i = max(j, i+1)
            else:
                i += 1
        last = 0
        for kind, a, b in runs:
            if last < a:
                spans.append({"point": side+"_toe", "mode": "release", "from": last, "to": a})
            spans.append({"point": side+"_toe", "mode": kind, "from": a, "to": b})
            last = b
        if last < clip.end:
            spans.append({"point": side+"_toe", "mode": "release", "from": last, "to": clip.end})
    return spans


def drawing(clip, weapon):
    """The glTF of one node. The weapon is a track of its own, so a fist may slide along it."""
    def pose(t):
        r = clip.row(t)
        x, y, z = r["hips"]
        joints = {"hips": (r["pelvis"], (x/16, (24-y)/16, -z/16))}
        for name in ("chest", "head", "arm_r", "arm_l", "leg_r", "leg_l"):
            joints[name] = r[name]
        for name in ("elbow_r", "elbow_l", "knee_r", "knee_l"):
            joints[name] = (sin(r[name]/2), 0, 0, cos(r[name]/2))
        x, y, z, w = frame(r)
        at = place(r["grip"])
        joints["track_main"] = (x, -y, -z, w), at
        joints["track_stand"] = IDENTITY, ZERO
        return joints

    def own(t):
        r = clip.row(t)

        # Drawing.own reads the hand's local X as the flat and Z as the blade.
        # Its hand track anchors the item at the grip, even while the fist slides.
        x, z = r["view_flat"], r["view_blade"]
        y = (z[1]*x[2]-z[2]*x[1], z[2]*x[0]-z[0]*x[2], z[0]*x[1]-z[1]*x[0])
        turn = _matrix(x, y, z)

        def elbow(at, arm):
            return IDENTITY, tuple(a-.5*b for a, b in zip(at, arm))

        return {"hand_r": (turn, r["view_hand"]),
                "elbow_r": elbow(r["view_hand"], r["view_arm"]),
                "hand_l": (turn, r["view_other"]),
                "elbow_l": elbow(r["view_other"], r["view_other_arm"])}

    def local(t, name):
        r = clip.row(t)
        q = frame(r)
        back = (-q[0], -q[1], -q[2], q[3])
        return apply(back, [a-b for a, b in zip(place(r[name]), place(r["grip"]))]), IDENTITY

    def section(name, radius):
        points = weapon.calibration["sections"][name]
        return dict(track="main", start=points[0], end=points[-1], radius=radius)

    def root(t):
        return clip.root(t), IDENTITY

    spans = clip.spans or [{"point": side+"_toe", "mode": "release", "from": 0, "to": clip.end}
                           for side in ("right", "left")]
    sockets = {"main": ("main", lambda t: local(t, "fist"))}
    if not clip.loose:
        sockets["off"] = ("main", lambda t: local(t, "other"))
    art = support(root, spans=spans, sockets=sockets,
                  strike={"edge": section("edge", .02)}, solid={"blade": section("blade", .1)},
                  entries={"catch": 0}, cosmetic=clip.markers)
    return bake(clip.end, pose, own, RATE, support=art)


def speeds(clip, weapon):
    """The tip's speed in the room at every quarter tick, in blocks a tick."""
    tips = [[a+b for a, b in zip(tip(r, weapon), clip.root(i/RATE))]
            for i, r in enumerate(clip.rows)]
    return [0]+[sqrt(sum((q-p)**2 for p, q in zip(a, b)))*RATE for a, b in zip(tips, tips[1:])]


def floor_gap(row, weapon, height=0):
    """How far the lowest corner of the flat is above the floor, in blocks. Below 0 it is in it."""
    return min(p[1] for p in outline(row, weapon))+height


def ground(clip, weapon):
    """Never through the floor: where a corner of the flat is in it, the weapon is turned up
    about the main fist until it lies on it. Gives the largest turn in degrees. Meant for the
    last degrees of a drawn slam. A stock stroke is left as it is."""
    most = 0
    for i, row in enumerate(clip.rows):
        t = i/RATE
        height = 0
        if clip.air:
            j = min(len(clip.air)-2, int(t))
            height = clip.air[j]+(clip.air[j+1]-clip.air[j])*min(1, t-j)
        if floor_gap(row, weapon, height) >= 0:
            continue
        x, y, z = row["blade"]
        size = hypot(x, z)
        if size < 1e-4:
            continue
        # The level line across the blade: turning about it lifts the tip.
        axis = (-z/size, 0, x/size)

        def turned(angle, row=row, axis=axis):
            q = (*(a*sin(angle/2) for a in axis), cos(angle/2))
            out = dict(row)
            for name in ("blade", "edge"):
                out[name] = apply(q, row[name])
            for name in ("grip", "other", "middle"):
                rel = [a-b for a, b in zip(row[name], row["fist"])]
                out[name] = tuple(a+b for a, b in zip(row["fist"], apply(q, rel)))
            return out

        sign = 1 if turned(.05)["blade"][1] < y else -1
        low, high = 0, radians(60)
        for _ in range(24):
            mid = (low+high)/2
            if floor_gap(turned(sign*mid), weapon, height) >= 0:
                high = mid
            else:
                low = mid
        clip.rows[i] = turned(sign*high)
        if degrees(high) > most:
            most = degrees(high)
            if most > .05:
                clip.note = f"blade lifted off the floor by up to {most:.1f} degrees at {t:g}"
    return most


def between(a, b, u):
    """A row part of the way from one solved row to the next."""
    out = {}
    for name, size in PARTS:
        if size == 1:
            out[name] = a[name]+(b[name]-a[name])*u
            continue
        other = b[name]
        if name in TURNS and sum(p*q for p, q in zip(a[name], other)) < 0:
            other = tuple(-q for q in other)
        made = [p+(q-p)*u for p, q in zip(a[name], other)]
        if name in TURNS or name in ("blade", "edge", "view_blade", "view_flat"):
            size = sqrt(sum(v*v for v in made)) or 1
            made = [v/size for v in made]
        out[name] = tuple(made)
    # The edge stays square to the blade, or the weapon's turn is no turn.
    along = sum(p*q for p, q in zip(out["blade"], out["edge"]))
    edge = [e-along*b for b, e in zip(out["blade"], out["edge"])]
    size = sqrt(sum(v*v for v in edge)) or 1
    out["edge"] = tuple(v/size for v in edge)
    return out


def settle(clip, weapon, ease=.15):
    """No dead time: from where the feet have stopped to where the next press is taken, the
    clip's own movement is laid out again so that the tip never waits. The poses and their
    order stay, and the first and last of them stay where they are: only how long the body
    spends on each changes. A stretch in which the tip stood is passed quickly, the quick
    stretches around it take the time. ease is the speed, in blocks a tick, a standing tip
    is counted as having."""
    first = round((max(s.end for s in spans.passes(clip.live))+1)*RATE)
    last = round(clip.leave*RATE)
    while first < last and clip.root(first/RATE) != clip.root(clip.leave):
        first += 1
    if last-first < 4*RATE:
        return
    fast = speeds(clip, weapon)
    weight = [0]
    for i in range(first+1, last+1):
        weight.append(weight[-1]+fast[i]+ease)
    old = clip.rows[first:last+1]
    new, j = [], 0
    for i in range(len(old)):
        want = weight[-1]*i/(len(old)-1)
        while j < len(old)-2 and weight[j+1] < want:
            j += 1
        u = (want-weight[j])/(weight[j+1]-weight[j])
        new.append(between(old[j], old[j+1], max(0, min(1, u))) | dict(t=old[i]["t"]))
    clip.rows[first:last+1] = new


def hot(clip, weapon):
    """The live span of a stock stroke: the tip's fast run around its peak, and the tick of
    the stock hit check with it."""
    fast = speeds(clip, weapon)
    last = round(clip.leave*RATE)
    peak = max(range(1, last), key=lambda i: fast[i])
    a = b = peak
    while a > 1 and fast[a-1] > fast[peak]/2:
        a -= 1
    while b < last and fast[b+1] > fast[peak]/2:
        b += 1
    return min(floor(a/RATE*4)/4, clip.check-.5), max(ceil((b+1)/RATE*4)/4, clip.check+.25)


COLUMNS = "roll rising falling landed crouch sprint back left right forward still".split()
ID, HEAVY = "sketch:cut", "sketch:heavy"
DATA, ASSETS = "data/sketch/slop_combat", "assets/sketch/slop_combat"


def java(tool, *args):
    done = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", CLASSPATH.read_text(),
                           "io.github.virtuouz.slop.combat.impl.clip."+tool, *map(str, args)],
                          capture_output=True, text=True)
    if done.returncode:
        cause = [s for s in done.stderr.splitlines() if "Exception" in s or "Error" in s]
        raise ValueError(cause[0] if cause else done.stderr)
    return done.stdout


def pack(folder, weapon, clips, steps, heavy, power, landing="supported", motion=None):
    """Bakes the clips and writes the trial as one data and one resource pack tree: a light
    graph of every row and column, the heavy graph beside it, their version 2 profiles, the
    manifest, the calibration and a moveset that binds them to the weapon's own item.

    steps maps a row's name to its cells by column, heavy does the same for the held press:
    each cell names a clip. power maps a clip to (damage, stagger), motion a clip to what its
    nodes' motion says other than nothing."""
    from hashlib import sha256
    import shutil
    from bake import write

    for kind in ("source", "assets", "data", "first"):
        if (folder/kind).exists():
            shutil.rmtree(folder/kind)
    used = {name for row in [*steps.values(), heavy] for name in row.values()}
    # Twice: the soles of the first bake say where the feet are loaded in the second.
    while True:
        for name in used:
            clips[name].spans = None
            write(folder/f"first/source/sketch/{name}.gltf", drawing(clips[name], weapon))
        try:
            java("ClipCompiler", folder/"first/source", folder/"first")
            break
        except ValueError as error:
            # Between two quarter ticks a fast arm can leave the straight line of its socket
            # by more than the bake's pixel. Such a clip keeps its drawn arm.
            name = str(error).split(".gltf")[0].split("/")[-1]
            if "off grip misses fist" not in str(error) or clips[name].loose:
                raise
            clips[name].loose = True
    for name in used:
        feet = json.loads((folder/f"first/{DATA}/support/{name}.json").read_text())["feet"]
        clips[name].spans = contacts(clips[name], feet)
        write(folder/f"source/sketch/{name}.gltf", drawing(clips[name], weapon))
    shutil.rmtree(folder/"first")
    java("ClipCompiler", folder/"source", folder)
    rows = list(steps)
    edge = weapon.calibration["sections"]["edge"]
    budget = dict.fromkeys("damage stagger push exhaustion proc resource wear".split(), 1)
    binding = dict(stance=weapon.stance, rig="sketch:player", main="sketch:coulter", manifest=ID,
                   required=[ID, HEAVY], responses={}, milestones=rows)

    def key(row, column):
        return f"heavy_{column}" if row == "heavy" else f"{row}_{column}"

    def targets(row, air):
        for column in COLUMNS:
            when = [landing] if air and column == "landed" else [column]
            yield dict(when=[] if column == "still" else when,
                       target=dict(graph=HEAVY if row == "heavy" else ID, node=key(row, column),
                                   entry="catch"))

    graphs, profiles = {}, {}
    for which, table in ((ID, steps), (HEAVY, dict(heavy=heavy))):
        first = next(iter(table))
        graph = dict(clock=dict(swing=20/weapon.speed), ways=[dict(to=key(first, "still"))],
                     edges=dict(blade=edge), nodes={})
        rules = dict(binding=binding, nodes={}, openers=list(targets(first, False)))
        for i, (row, cells) in enumerate(table.items()):
            following = rows[0] if row == "heavy" else rows[(i+1) % len(rows)]
            for column in COLUMNS:
                clip, node = clips[cells[column]], key(row, column)
                damage, stagger = power[cells[column]]
                air = column in ("rising", "falling")
                step = [[j/4, *clip.root(j/4)]
                        for j in range(round(clip.end*4)+1)]
                passes = spans.passes(clip.live)
                blows, strokes = [], {}
                for span, share in spans.shares(passes, clip.end):
                    if span.hand != "main":
                        raise ValueError("a single drawn blade needs a main hand blow")
                    name = node if len(passes) == 1 else f"{node}_{span.name}"
                    blows.append(dict(id=name, **span.fields(), track="main", edge="blade",
                                      radius=.02, damage=damage*share, stagger=stagger*share))
                    strokes[name] = dict(hand="main", surface="edge", solid="blade",
                                         share=dict.fromkeys(budget, share))
                link = dict(on="light", open=max(s.end for s in passes), yield_at=clip.leave,
                            late=min(40, ceil(clip.end-clip.leave)))
                exits = [link | t for t in targets(following, air)]
                exits += [link | dict(on="heavy") | t for t in targets("heavy", air)]
                graph["nodes"][node] = dict(
                    # Stock steps stop at bodies. The graph default leaves 70% of blade reach.
                    ticks=clip.end, clip="sketch:"+cells[column], step=step, distance=0,
                    blows=blows,
                    links=[dict(on=e["on"], to=e["target"]["node"]) for e in exits
                           if e["target"]["graph"] == which])
                rules["nodes"][node] = dict(
                    motion=dict(support="sketch:"+cells[column], carry=0, trim=0, air_turn=0,
                                brake=0) | (motion or {}).get(cells[column], {}),
                    exits=exits, roll=[], budget=budget,
                    blows=strokes)
                if which == ID:
                    rules["nodes"][node]["milestone"] = row
        graphs[which], profiles[which] = graph, dict(version=2, rules=rules)
    data, assets = folder/DATA, folder/ASSETS
    (assets/"support").mkdir(parents=True, exist_ok=True)
    stance = weapon.animation.read_bytes()
    digest = sha256(stance+json.dumps([profiles, graphs, weapon.calibration]).encode())
    bakes = {}
    for name in sorted(used):
        clip = (assets/f"clip/{name}.clip").read_bytes()
        sidecar = (data/f"support/{name}.json").read_bytes()
        (assets/f"support/{name}.json").write_bytes(sidecar)
        bakes["sketch:"+name] = dict(clip="sketch:"+name, sha256=sha256(clip).hexdigest(),
                                     ticks=clips[name].end,
                                     sockets=dict(main="sketch:coulter"),
                                     bridges=["catch"])
        digest.update(clip+sidecar)
    manifest = dict(revision=digest.hexdigest()[:16], rig="sketch:player", stance=weapon.stance,
                    stance_sha256=sha256(stance).hexdigest(), support=bakes)
    # Animations.of looks up the resting pose by moveset ID. Override only
    # the data in the trial pack so the stock item keeps its own stance.
    namespace, name = weapon.stance.split(":")
    path = folder/"data"/namespace/"slop_combat/moveset"/(name+".json")
    path.parent.mkdir(parents=True, exist_ok=True)
    style = json.loads(weapon.moveset.read_text())
    style["moves"] = dict(light=ID, heavy=HEAVY)
    path.write_text(json.dumps(style, indent=1)+"\n")
    files = [("graph/cut", graphs[ID]), ("graph/heavy", graphs[HEAVY]),
             ("profile/cut", profiles[ID]), ("profile/heavy", profiles[HEAVY]),
             ("manifest/cut", manifest),
             ("calibration/coulter", weapon.calibration)]
    for name, value in files:
        path = data/(name+".json")
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(value, indent=1)+"\n")
    return manifest["revision"]
