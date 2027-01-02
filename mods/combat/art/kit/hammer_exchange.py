"""Evaluated world keys to a single trial. Positions in blocks, +X left, +Y up, +Z ahead."""
from math import acos, degrees, dist, isfinite

from bake import Y, apply, bake, files_axes, mul, support
from kit import IDENTITY, PIXEL, ZERO, Motion, Move, Span, contacts, key
from kit.hammer import DRUM, HAMMER
from kit.interchange import buffer, same_side, tracks, unit
from kit.turn import _pivot

PARENT = {f"{part}_{side}": f"{parent}_{side}" for side in "rl"
          for part, parent in (("elbow", "arm"), ("knee", "leg"), ("wrist", "elbow"))}
JOINTS = "hips chest head arm_r elbow_r arm_l elbow_l leg_r knee_r leg_l knee_l".split()
OPTIONAL = ("waist", "wrist_r", "wrist_l")
FEET = [side+"_"+edge for side in ("right", "left") for edge in ("heel", "toe")]
PROBES = ["travel", "hammer", "main", "off", *FEET]
# Physical face centres and one rim corner, in the painted grip's frame.
_sections = HAMMER.calibration["sections"]
_tip, _cap = HAMMER.head[1:3]
POINTS = dict(butt=tuple(_sections["haft"][0]), crown=(0, 0, _tip),
              face_a=tuple(_sections["face"][0]), face_b=tuple(_sections["face"][-1]),
              a_tip=(0, _cap, _tip), b_tip=(0, -_cap, _tip), rim=(9/32*DRUM, _cap, _tip))


def add(a, b):
    return tuple(x+y for x, y in zip(a, b, strict=True))


def sub(a, b):
    return tuple(x-y for x, y in zip(a, b, strict=True))


def inv(q):
    x, y, z, w = q
    return -x, -y, -z, w


def angle(a, b):
    return degrees(2*acos(min(1, abs(sum(x*y for x, y in zip(unit(a), unit(b)))))))


def limbs(turns, hips):
    """Curved limb endpoints reconstructed from the clip's rotation channels."""
    joints = {k: files_axes(same_side(IDENTITY, q)) for k, q in turns.items()}
    joints["hips"] = joints["hips"], hips

    def pivot(name):
        x, y, z = _pivot(joints, name)
        return add(hips, (x*PIXEL, -y*PIXEL, -z*PIXEL))

    result = dict(main_fist=pivot("hand_r"), off_fist=pivot("hand_l"))
    for side, suffix in (("right", "_r"), ("left", "_l")):
        shin = mul(turns["leg"+suffix], turns["knee"+suffix])
        for edge, z in (("_heel", -2), ("_toe", 2)):
            result[side+edge] = add(pivot("foot"+suffix), apply(shin, (0, 0, z*PIXEL)))
    return result


def fixture(source):
    """Turn the advancing drop into world-oriented empties under a translation root."""
    art = source["extras"]["slop_support"]
    body = tracks(source, buffer(source), source["animations"][0])
    previous = {}

    def pose(t):
        i = round(t*4)
        hips = tuple(x*16*PIXEL for x in body["hips", "translation"][1][i])
        turns = {name: unit(body[name, "rotation"][1][i]) for name in JOINTS}
        points = limbs(turns, hips)
        result = {}

        def put(name, q=IDENTITY, p=None):
            previous[name] = same_side(previous.get(name, q), q)
            turn = files_axes(previous[name])
            result[name] = turn if p is None else (turn, p)

        put("travel", p=art["root"][i][1:4])
        for name, q in turns.items():
            put(name, q, hips if name == "hips" else None)

        q = mul(unit(body["blade_r", "rotation"][1][i]), Y(180))
        grip = points["main_fist"]
        put("hammer", q, grip)
        for hand, socket in art["sockets"].items():
            put(hand, p=add(grip, apply(q, socket["offset"][i][1:4])))
        for name in FEET:
            put(name, p=points[name])
        return result

    doc = bake(art["root"][-1][0], pose)
    nodes = {node["name"]: node for node in doc["nodes"]}
    for i, node in enumerate(doc["nodes"][1:], 1):
        parent = PARENT.get(node["name"], "travel")
        nodes[parent].setdefault("children", []).append(i)
    doc["scenes"][0]["nodes"] = [0]
    return doc


def timeline(spec, end, tick):
    """All marks are source frames, including the designer's trial blow and yield."""
    def at(frame):
        t = tick(frame)
        if not 0 <= t <= end:
            raise ValueError(f"frame {frame} outside take")
        return t

    if set(spec) != {"supports", "markers", "entries", "danger", "yield", "patches"}:
        raise ValueError("expected supports, markers, entries, danger, yield and patches")
    plants = [(name, at(a), at(b), mode) for name, a, b, mode in spec["supports"]]
    motion = Motion(plants=tuple(plants) or (("left_toe", 0, end, "release"),))
    spans = contacts(motion, end, 0, end)
    markers = {name: at(f) for name, f in spec["markers"].items()}
    for name, (point, a, b) in spec["patches"].items():
        if point not in POINTS or not at(a) < at(b):
            raise ValueError(f"invalid patch {name}")
        for prefix, frame in (("pin_", a), ("free_", b)):
            if prefix+name in markers:
                raise ValueError(f"duplicate marker {prefix+name}")
            markers[prefix+name] = at(frame)
    if markers.get("main_half_turn") != 0:
        raise ValueError("keep hammer symmetry at the first frame")
    if ("launch" in markers and "landing" in markers
            and markers["launch"] >= markers["landing"]):
        raise ValueError("landing must follow launch")
    entries = {name: at(f) for name, f in spec["entries"].items()}
    if "catch" not in entries or max(entries.values()) >= end:
        raise ValueError("supply a playable catch entry")
    start, stop, contact = map(at, spec["danger"])
    leave = at(spec["yield"])
    if not start < stop <= leave or not start <= contact <= stop:
        raise ValueError("check danger, contact and yield after retiming")
    move = Move((key(0, "carry"), key(end, "carry")), (Span("cut", start, stop, contact),),
                {}, weapon=HAMMER, leave=leave)
    return move, motion, dict(spans=spans, entries=entries, cosmetic=markers)


def convert(rows, rate, marks, *, shaft_grip=False, times=None, boot=False):
    """Each world row maps name to xyz + xyzw. Only hips and prop translate in the clip."""
    previous = {}
    poses, sockets, roots = {}, {"main": {}, "off": {}}, {}
    for i, row in enumerate(rows):
        t = times[i] if times else i/rate
        if any(len(v) != 7 or not all(map(isfinite, v)) for v in row.values()):
            raise ValueError(f"bad transform at {t}")
        root = row["travel"][:3]
        if (not i and dist((root[0], 0, root[2]), ZERO) > 1e-5) or angle(row["travel"][3:], IDENTITY) > .001:
            raise ValueError(f"travel must start at zero and only translate at {t}")
        roots[t] = (root[0], root[1]-rows[0]["travel"][1], root[2]), IDENTITY
        pose = {"track_stand": (IDENTITY, ZERO)}
        for name in [*JOINTS, *(n for n in OPTIONAL if n in row), "hammer"]:
            q = unit(row[name][3:])
            if name in PARENT:
                q = mul(inv(unit(row[PARENT[name]][3:])), q)
            if name.startswith(("elbow", "knee")) and max(abs(q[1]), abs(q[2])) > 1e-5:
                raise ValueError(f"{name} needs a local X bend at tick {t}")
            if name in previous and angle(previous[name], q) >= 170:
                raise ValueError(f"sample {name} more often at tick {t}")
            previous[name] = same_side(previous.get(name, q), q)
            turn = files_axes(previous[name])
            if name == "hammer":
                pose["track_main"] = turn, sub(row[name][:3], root)
                for hand in sockets:
                    delta = sub(row[hand][:3], row[name][:3])
                    sockets[hand][t] = apply(inv(q), delta), IDENTITY
            elif name == "hips":
                pose[name] = turn, tuple(x/(16*PIXEL) for x in sub(row[name][:3], root))
            else:
                pose[name] = turn
        if boot:
            pose["track_boot"] = IDENTITY, sub(row["right_toe"][:3], root)
        if shaft_grip:
            # Drawing.onPath reads slide from the path, independently of support sockets.
            x, y, z = sockets["main"][t][0]
            if max(abs(x), abs(y)) > 1e-5:
                raise ValueError(f"main fist off shaft at tick {t}")
            pose["track_main_grip"] = IDENTITY, (0, 0, z)
        poses[t] = pose
    parts = HAMMER.art({})
    parts["sockets"] = {name: ("main", track.__getitem__) for name, track in sockets.items()}
    return bake(max(poses), poses.__getitem__, extra=poses,
                support=support(roots.__getitem__, **marks, **parts))


def branches(rows, rate, marks, leave):
    states = {}
    for name, t in [*marks["entries"].items(), ("yield", leave), ("end", (len(rows)-1)/rate)]:
        if name in states or t*rate != round(t*rate):
            raise ValueError(f"duplicate or unsampled branch {name} at {t}, increase sample rate")
        i = round(t*rate)
        a, b = (i, i+1) if name in marks["entries"] else (i-1, i)
        velocity = {k: [x*rate for x in sub(rows[b][k][:3], rows[a][k][:3])]
                    for k in ("travel", "hips", "hammer", "main", "off")}
        loaded = [s["point"] for s in marks["spans"] if s["mode"] != "release"
                  and (s["from"] <= t < s["to"] or i == len(rows)-1 and s["to"] == t)]
        states[name] = dict(tick=t, world=rows[i], support=loaded, velocity=velocity,
                            facing=apply(rows[i]["hips"][3:], (0, 0, 1)))
    return states
