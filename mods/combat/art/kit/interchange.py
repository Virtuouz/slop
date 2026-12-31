"""Round trip a sketch sword cut through a glTF object hierarchy."""
from base64 import b64decode, b64encode
from bisect import bisect_right
from copy import deepcopy
from itertools import product
from math import acos, dist, hypot, isfinite, sin
from struct import pack, unpack_from
from urllib.parse import unquote

from bake import bake, files_axes, mul
from kit import CALIBRATION, IDENTITY, PIXEL, ZERO

PREFIX = "data:application/octet-stream;base64,"


def hierarchy(body):
    """Offsets in model pixels. +Y up, +Z forward. Blades point down local -Z."""
    rig = {"hips": (None, ZERO)}
    if ("waist", "rotation") in body:
        rig["waist"] = ("hips", (0, 4, 0))
        rig["chest"] = ("waist", (0, 4, 0))
        height = 4
    else:
        rig["chest"] = ("hips", (0, 4, 0))
        height = 8
    rig["head"] = ("chest", (0, height, 0))
    for side, tag in ((-1, "_r"), (1, "_l")):
        rig["arm"+tag] = ("chest", (5*side, height-2, 0))
        rig["elbow"+tag] = ("arm"+tag, (side, -4, 0))
        if ("wrist"+tag, "rotation") in body:
            rig["wrist"+tag] = ("elbow"+tag, (0, -5, 0))
        rig["leg"+tag] = ("hips", (1.9*side, 0, 0))
        rig["knee"+tag] = ("leg"+tag, (0, -6, 0))
    rig["blade_r"] = ("wrist_r", ZERO) if "wrist_r" in rig else ("elbow_r", (0, -5, 0))
    return rig


def buffer(doc, folder=None):
    source, = doc["buffers"]
    uri = source["uri"]
    if uri.startswith(PREFIX):
        return bytearray(b64decode(uri[len(PREFIX):], validate=True))
    name = unquote(uri)
    if folder is None or "/" in name or "\\" in name or not name.endswith(".bin"):
        raise ValueError("use embedded glTF or a .bin beside it")
    return (folder/name).read_bytes()


def save(doc, data):
    doc["buffers"] = [dict(byteLength=len(data), uri=PREFIX+b64encode(data).decode())]


def tracks(doc, data, animation):
    """Read float channels. Keep byte offsets for replacing only the kit's body keys."""
    def rows(index, size):
        a = doc["accessors"][index]
        v = doc["bufferViews"][a["bufferView"]]
        if (a["componentType"] != 5126 or a["type"] != ("SCALAR" if size == 1 else f"VEC{size}")
                or "sparse" in a or v["buffer"] != 0 or a["count"] < 1):
            raise ValueError("expected dense float keys")
        stride = v.get("byteStride", size*4)
        start = a.get("byteOffset", 0)
        if start < 0 or stride < size*4 or start+(a["count"]-1)*stride+size*4 > v["byteLength"]:
            raise ValueError("accessor outside view")
        offsets = [v.get("byteOffset", 0)+start+i*stride for i in range(a["count"])]
        values = [unpack_from("<"+"f"*size, data, i) for i in offsets]
        if any(not isfinite(x) for row in values for x in row):
            raise ValueError("non-finite animation key")
        return values, offsets

    result = {}
    for channel in animation["channels"]:
        target = channel["target"]
        key = doc["nodes"][target["node"]]["name"], target["path"]
        sampler = animation["samplers"][channel["sampler"]]
        if key[1] not in ("translation", "rotation", "scale"):
            raise ValueError(f"unsupported channel {key}")
        if key in result or sampler.get("interpolation", "LINEAR") != "LINEAR":
            raise ValueError(f"bake one LINEAR channel for {key}")
        clock, _ = rows(sampler["input"], 1)
        times = [t for t, in clock]
        values, offsets = rows(sampler["output"], 4 if key[1] == "rotation" else 3)
        if len(times) != len(values) or times[0] < 0 or any(a >= b for a, b in zip(times, times[1:])):
            raise ValueError(f"invalid clock for {key}")
        result[key] = times, values, offsets
    return result


def unit(q):
    if len(q) != 4:
        raise ValueError("expected xyzw")
    length = hypot(*q)
    if not abs(length-1) < .001:
        raise ValueError("expected unit quaternion")
    return tuple(x/length for x in q)


def same_side(a, b):
    return tuple(-x for x in b) if sum(x*y for x, y in zip(a, b)) < 0 else b


def sample(track, t, rotation):
    times, values, _ = track
    i = bisect_right(times, t)
    if i == 0 or i == len(times):
        return values[0 if i == 0 else -1]
    a, b = values[i-1:i+1]
    v = (t-times[i-1])/(times[i]-times[i-1])
    u = 1-v
    if rotation:
        a, b = unit(a), same_side(a, unit(b))
        angle = acos(min(1, sum(x*y for x, y in zip(a, b))))
        if angle > .0001:
            u, v = sin(angle*u)/sin(angle), sin(angle*v)/sin(angle)
    return tuple(u*x+v*y for x, y in zip(a, b))


def mesh(doc, data, name, rig):
    """Rigid boxes in each joint's own frame, with the pivot at the joint."""
    positions = []

    def box(center, size, scale=PIXEL):
        corners = [tuple((x+s*d/2)*scale for x, s, d in zip(center, signs, size))
                   for signs in product((-1, 1), repeat=3)]
        for a, b, c, d in ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1),
                           (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)):
            positions.extend(corners[i] for i in (a, b, c, a, c, d))

    paint = 0
    if name == "blade_r":
        paint = 3
        for a, b, width, depth in ((-.2, -.12, .14, .11), (-.12, .18, .08, .07),
                                   (.16, .225, .43, .09), (.225, .32, .19, .065),
                                   (.32, .89, .15, .056), (.89, .95, .105, .05),
                                   (.95, 1, .055, .045)):
            box((0, 0, -(a+b)/2), (depth, width, b-a), CALIBRATION["base"])
    elif name in ("hips", "waist", "chest", "head"):
        height = {"head": 8, "chest": rig["head"][1][1]}.get(name, 4)
        box((0, height/2, 0), (8, height, 8 if name == "head" else 4))
    else:
        paint = 1 if name.endswith("_r") else 2
        center = ((-1 if paint == 1 else 1), -1, 0) if name.startswith("arm") else (0, -3, 0)
        if name.startswith("wrist"):
            box(ZERO, (4, 2, 4))
        elif name.startswith("elbow") and "wrist"+name[-2:] in rig:
            box((0, -2, 0), (4, 4, 4))
        else:
            box(center, (4, 6, 4))
    start = len(data)
    for row in positions:
        data.extend(pack("<3f", *row))
    doc["bufferViews"].append(dict(buffer=0, byteOffset=start, byteLength=len(data)-start, target=34962))
    doc["accessors"].append(dict(bufferView=len(doc["bufferViews"])-1, componentType=5126,
                                 count=len(positions), type="VEC3", min=list(map(min, zip(*positions))),
                                 max=list(map(max, zip(*positions)))))
    primitive = dict(attributes=dict(POSITION=len(doc["accessors"])-1), material=paint)
    doc["meshes"].append(dict(name=name, primitives=[primitive]))
    return len(doc["meshes"])-1


def offset(name, rig):
    return tuple(x*PIXEL for x in rig[name][1])


def scene(source):
    body = tracks(source, buffer(source), source["animations"][0])
    rig = hierarchy(body)
    root = source["extras"]["slop_support"]["root"]
    previous = {}

    def pose(t):
        i = round(t*4)
        result, world = {}, {}
        for name, (parent, _) in rig.items():
            q = unit(body[name, "rotation"][1][i])
            if parent and not name.startswith(("elbow", "knee", "wrist")):
                x, y, z, w = world[parent]
                q = mul((-x, -y, -z, w), q)
            world[name] = mul(world[parent], q) if parent else q
            previous[name] = same_side(previous.get(name, q), q)
            result[name] = files_axes(previous[name])
        travel = root[i][1:4]
        hips = body["hips", "translation"][1][i]
        result["hips"] = result["hips"], tuple(a+b*16*PIXEL for a, b in zip(travel, hips))
        return result

    doc = bake(root[-1][0], pose)
    data = buffer(doc)
    doc["meshes"] = []
    doc["materials"] = [dict(pbrMetallicRoughness=dict(baseColorFactor=[*rgb, 1], metallicFactor=0))
                        for rgb in ((.45, .55, .7), (.8, .16, .07), (.08, .38, .6), (.94, .7, .21))]
    doc["scenes"][0]["nodes"] = [0]
    local = tracks(doc, data, doc["animations"][0])
    for i, node in enumerate(doc["nodes"]):
        name = node["name"]
        node["mesh"] = mesh(doc, data, name, rig)
        parent = rig[name][0]
        if parent:
            doc["nodes"][list(rig).index(parent)].setdefault("children", []).append(i)
            node["translation"] = offset(name, rig)
        for path in ("rotation", "translation"):
            if (name, path) in body:
                # Show the opening pose even when playback is paused.
                node[path] = local[name, path][1][0]
    save(doc, data)
    return doc


def flatten(source, doc, folder=None):
    """Keep the sketch clock and sidecars. Split player travel back out of the hips."""
    body = tracks(source, buffer(source), source["animations"][0])
    rig = hierarchy(body)
    if len(doc["animations"]) != 1:
        raise ValueError("bake the scene as one animation")
    animation, = doc["animations"]
    local = tracks(doc, buffer(doc, folder), animation)
    nodes = {node["name"]: node for node in doc["nodes"]}
    if set(nodes) != set(rig) or len(nodes) != len(doc["nodes"]):
        raise ValueError("export only the fighter, with the original joint names")
    for name, node in nodes.items():
        children = sorted(doc["nodes"][i]["name"] for i in node.get("children", []))
        if "matrix" in node or children != sorted(k for k, (p, _) in rig.items() if p == name):
            raise ValueError(f"keep the original hierarchy and TRS at {name}")
    result = deepcopy(source)
    data = buffer(result)
    root = result["extras"]["slop_support"]["root"]
    if abs(max(times[-1] for times, _, _ in local.values())*20-root[-1][0]) > .001:
        raise ValueError("duration changed, retime the kit move and export again")
    previous = {}
    for i, row in enumerate(root):
        t = body["hips", "translation"][0][i]
        world = {}
        for name, (parent, _) in rig.items():
            def read(path, default):
                if (name, path) in local:
                    return sample(local[name, path], t, path == "rotation")
                return nodes[name].get(path, default)

            def replace(path, values):
                start = body[name, path][2][i]
                data[start:start+4*len(values)] = pack("<"+"f"*len(values), *values)

            if not dist(read("scale", (1, 1, 1)), (1, 1, 1)) < .00001:
                raise ValueError(f"{name} at tick {row[0]} has scale")
            pos = read("translation", ZERO)
            if parent:
                if not dist(pos, offset(name, rig)) < .00001:
                    raise ValueError(f"{name} at tick {row[0]} moved off its pivot")
            else:
                if len(pos) != 3 or not all(map(isfinite, pos)):
                    raise ValueError("invalid hips position")
                replace("translation", [(a-b)/(16*PIXEL) for a, b in zip(pos, row[1:4])])
            q = unit(read("rotation", IDENTITY))
            world[name] = mul(world[parent], q) if parent else q
            if name.startswith(("elbow", "knee")):
                if hypot(q[1], q[2]) > .00001:
                    raise ValueError(f"{name} at tick {row[0]} needs a local X bend")
            elif not name.startswith("wrist"):
                q = world[name]
            previous[name] = same_side(previous.get(name, q), q)
            replace("rotation", previous[name])
    save(result, data)
    return result
