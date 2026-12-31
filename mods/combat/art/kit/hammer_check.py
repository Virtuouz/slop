"""Compare evaluated probes with flat glTF, then with decoded Java samples."""
import json
from math import atan2, degrees, dist

from bake import apply, mul, write
from kit import PIXEL
from kit.export import DATA
from kit.hammer_exchange import FEET, JOINTS, OPTIONAL, PARENT, POINTS, add, angle, inv, limbs
from kit.interchange import buffer, sample, tracks, unit


def read(path):
    return json.loads(path.read_text())


def source_rows(doc, rate):
    body = tracks(doc, buffer(doc), doc["animations"][0])
    art = doc["extras"]["slop_support"]

    def at(keys, t):
        clock = [k[0] for k in keys]
        return sample((clock, [k[1:4] for k in keys], None), t, False)

    clock = body["hips", "translation"][0]
    for i, time in enumerate(clock):
        t = i/rate
        if abs(time*20-t) > .0001:
            raise ValueError(f"glTF clock mismatch at {t}")
        row = {"travel": at(art["root"], t)}
        for name, path in body:
            if path == "rotation":
                pos = body[name, "translation"][1][i] if (name, "translation") in body else (0, 0, 0)
                row[name] = [*pos, *body[name, path][1][i]]
        hammer = row["hammer"] = row.pop("track_main")
        for hand, socket in art["sockets"].items():
            row[hand] = add(hammer[:3], apply(unit(hammer[3:]), at(socket["offset"], t)))
        turns = {k: unit(row[k][3:]) for k in JOINTS+list(OPTIONAL) if k in row}
        row.update(limbs(turns, tuple(x*16*PIXEL for x in row["hips"][:3])))
        yield row


def compare(world, decoded, frames, spans, rate):
    blocks, turns = {}, {}

    def peak(table, name, error):
        if name not in table or error > table[name]["error"]:
            table[name] = dict(error=error, frame=frame, tick=t)

    for i, (expected, row, frame) in enumerate(zip(world, decoded, frames, strict=True)):
        t = i/rate
        root = row["travel"][:3]
        peak(blocks, "travel", dist(root, expected["travel"][:3]))
        hips = add(root, [x*16*PIXEL for x in row["hips"][:3]])
        peak(blocks, "hips", dist(hips, expected["hips"][:3]))
        orientations = {}
        for name in [*JOINTS, *(n for n in OPTIONAL if n in expected), "hammer"]:
            q = unit(row[name][3:])
            if name in PARENT:
                q = mul(orientations[PARENT[name]], q)
            orientations[name] = q
            peak(turns, name, angle(q, expected[name][3:]))
        for name in ("main", "off", "main_fist", "off_fist", "hammer", *FEET):
            if name in row:
                error = dist(add(root, row[name][:3]), expected[name.removesuffix("_fist")][:3])
                peak(blocks, name, error)
                if any(s["point"] == name and s["mode"] != "release"
                       and s["from"] <= t <= s["to"] for s in spans):
                    peak(blocks, "loaded_"+name, error)
        for name, point in POINTS.items():
            target = (expected[name][:3] if name in expected else
                      add(expected["hammer"][:3], apply(unit(expected["hammer"][3:]), point)))
            actual = add(add(root, row["hammer"][:3]), apply(orientations["hammer"], point))
            peak(blocks, name, dist(target, actual))

    def largest(table):
        name = max(table, key=lambda k: table[k]["error"])
        return dict(name=name, **table[name])

    return dict(blocks=blocks, degrees=turns, worst_position=largest(blocks), worst_turn=largest(turns))


def check(folder, compiled=True):
    info = read(folder/"bake.json")
    world = read(folder/"world.json")
    source = read(folder/"source/sketch/cut.gltf")
    frames, rate = info["frames"], info["rate"]
    spans = source["extras"]["slop_support"]["spans"]
    reports = {"gltf": compare(world, source_rows(source, rate), frames, spans, rate)}
    write(folder/"deviation.json", reports)
    if not compiled:
        return reports
    data = folder/DATA
    art = read(data/"support/cut.json")["art"]
    for key in ("spans", "entries", "cosmetic"):
        if art[key] != source["extras"]["slop_support"][key]:
            raise ValueError(f"packed {key} changed")
    node = read(data/"graph/cut.json")["nodes"]["cut"]
    lift = dict(node.get("lift", []))
    for step, root in zip(node["step"], art["root"], strict=True):
        t, x, y, z = step
        if t != root[0] or dist((x, y+lift.get(t, 0), z), root[1:4]) > 1e-5:
            raise ValueError(f"graph and support disagree at tick {t}")
    link = read(data/"profile/cut.json")["rules"]["nodes"]["cut"]["exits"][0]
    events = info["events"]

    def tick(f):
        return (f-frames[0])*info["ticks"]/(frames[-1]-frames[0])

    blow, = node["blows"]
    if (node["ticks"] != info["ticks"] or link["yield_at"] != tick(events["yield"])
            or [*blow["at"], blow["contact"]] != list(map(tick, events["danger"]))):
        raise ValueError("stale graph timing")
    packed = read(folder/"packed.json")
    reports["packed"] = compare(world, packed, frames, spans, rate)
    for layer, report in reports.items():
        print(layer, "blocks", report["worst_position"], "degrees", report["worst_turn"])
    write(folder/"deviation.json", reports)
    if info["demo"]:
        check_demo(folder, info, world, packed)
        # Regression for this fixture only. ClipCompiler reduces position keys
        # within 1/1024 block and rotations within 0.1 degree before quantizing.
        for probe in ("hips", "hammer", "main", "off"):
            error = reports["packed"]["blocks"][probe]
            if error["error"] > 2/1024:
                raise ValueError(f"demo {probe} moved at frame {error['frame']}")
        if reports["packed"]["degrees"]["hammer"]["error"] > .11:
            raise ValueError("demo hammer lost its orientation")
    return reports


def check_demo(folder, info, world, packed):
    """A faithful return of an accidentally stationary control would also have tiny error."""
    doc = read(folder/"drop.gltf")
    original = tracks(doc, buffer(doc), doc["animations"][0])
    step = 1.25 if info["demo"] == "step" else 1
    roll = info["demo"] == "roll"
    for i, frame in enumerate(info["frames"]):
        if frame != int(frame):
            continue
        index = int(frame)
        root = original["travel", "translation"][1][index]
        if dist(packed[i]["travel"][:3], [0, 0, root[2]*step]) > 1e-5:
            raise ValueError(f"wrong demo travel at frame {frame}")
        for name in JOINTS+["hammer"]:
            q = original[name, "rotation"][1][index]
            if name == "hammer" and roll and 16 < frame < 36:
                continue
            if angle(q, packed[i][name][3:]) > .11:
                raise ValueError(f"changed demo rotation {name} at frame {frame}")
        for name in ("hips", "main", "off", "hammer", *FEET):
            local = original[name, "translation"][1][index]
            if dist(add(local, [0, 0, step*root[2]]), world[i][name][:3]) > 1e-5:
                raise ValueError(f"changed demo position {name} at frame {frame}")
    if roll:
        # Accumulate signed shaft roll relative to the untouched glTF at each input frame.
        previous = (0, 0, 0, 1)
        total = 0
        for frame in range(16, 37):
            i = info["frames"].index(frame)
            q = original["hammer", "rotation"][1][frame]
            relative = mul(inv(q), packed[i]["hammer"][3:])
            delta = mul(inv(previous), relative)
            total += (degrees(2*atan2(delta[2], delta[3]))+180) % 360-180
            previous = relative
        if abs(total-360) > .25:
            raise ValueError(f"expected one packed roll, got {total} degrees")
        print("packed roll", total)
