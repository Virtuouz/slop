"""Compare the rigid scene, evaluated Blender probes and packed sword in blocks."""
import argparse
import csv
import json
import os
from math import atan2, degrees, dist, sqrt
from pathlib import Path

from bake import apply, mul
from kit import CALIBRATION, IDENTITY, PIXEL, ZERO
from kit.export import java
from kit.interchange import buffer, sample, scene, tracks, unit


def plus(a, b):
    return tuple(x+y for x, y in zip(a, b))


def landmarks(doc, folder, ticks):
    """Follow actual parents. Without a wrist the fist lies five pixels below the elbow."""
    local = tracks(doc, buffer(doc, folder), doc["animations"][0])
    nodes = {node["name"]: node for node in doc["nodes"]}
    parents = {doc["nodes"][i]["name"]: name for name, node in nodes.items()
               for i in node.get("children", [])}
    length = CALIBRATION["base"]
    for tick in ticks:
        world = {}

        def pose(name):
            if name in world:
                if world[name] is None:
                    raise ValueError(f"cycle in parents at {name}")
                return world[name]
            world[name] = None
            if name in parents:
                pos, turn = pose(parents[name])
            else:
                pos, turn = ZERO, IDENTITY

            def value(path, default):
                track = local.get((name, path))
                return sample(track, tick/20, path == "rotation") if track else nodes[name].get(path, default)

            pos = plus(pos, apply(turn, value("translation", ZERO)))
            world[name] = pos, mul(turn, unit(value("rotation", IDENTITY)))
            return world[name]

        def point(name, offset=ZERO):
            pos, turn = pose(name)
            return plus(pos, apply(turn, offset))

        row = dict(grip=point("blade_r"), tip=point("blade_r", (0, 0, -length)),
                   guard=point("blade_r", (0, .215*length, -.2*length)), hips=point("hips"))
        for side, tag in (("right", "_r"), ("left", "_l")):
            wrist = "wrist"+tag
            row[side] = point(wrist) if wrist in nodes else point("elbow"+tag, (0, -5*PIXEL, 0))
            for part, z in (("_toe", 2), ("_heel", -2)):
                row[side+part] = point("knee"+tag, (0, -6*PIXEL, z*PIXEL))
        yield row


def sword(doc, folder, ticks):
    for row in landmarks(doc, folder, ticks):
        yield row["grip"], row["tip"]


def roll(a, b):
    """Angle of b's guard projected on the plane normal to a's blade."""
    def across(row):
        return tuple(g-.8*h-.2*t for g, h, t in zip(row["guard"], row["grip"], row["tip"]))

    axis = [(t-h)/dist(a["tip"], a["grip"]) for t, h in zip(a["tip"], a["grip"])]
    u, v = across(a), across(b)
    cross = sum(axis[i]*(u[i-2]*v[i-1]-u[i-1]*v[i-2]) for i in range(3))
    return abs(degrees(atan2(cross, sum(x*y for x, y in zip(u, v)))))


def compare(errors, label, a, b):
    for name in a:
        if name in b:
            errors[f"{label}_{name}"] = dist(a[name], b[name])
    if "guard" in a and "guard" in b:
        errors[label+"_roll_deg"] = roll(a, b)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("take", type=Path)
    parser.add_argument("preview", type=Path)
    parser.add_argument("--probes", type=Path, help="evaluated Blender landmarks")
    args = parser.parse_args()
    cut = json.loads((args.preview/"source/sketch/cut.gltf").read_text())
    root = cut["extras"]["slop_support"]["root"]
    ticks = [row[0] for row in root]
    reach = CALIBRATION["base"]
    java("MotionSheet", args.preview, "main", str(reach), "0", str(ticks[-1]))
    packed = json.loads((args.preview/"motion.json").read_text())[::2]
    rigid = landmarks(json.loads(args.take.read_text()), args.take.parent, ticks)
    adapted = landmarks(scene(cut), None, ticks)
    trace = args.preview/"preview.json"
    if not trace.exists() and os.getenv("SKETCH_SWORD_PROBES"):
        raise ValueError("missing preview.json, rerun :mods:combat:prepareSketch")
    preview = json.loads(trace.read_text()) if trace.exists() else [None]*len(ticks)
    probes = json.loads(args.probes.read_text()) if args.probes else [None]*len(ticks)
    rows = []
    for i, (row, source, flat, shown, blender) in enumerate(
            zip(packed, rigid, adapted, preview, probes, strict=True)):
        if row[0] != ticks[i]:
            raise ValueError(f"packed clock differs at frame {i}")
        turn = unit(row[10:14])
        tip = row[1:4]
        grip = plus(tip, apply(turn, (0, 0, -reach)))
        path = dict(grip=grip, tip=tip, guard=plus(grip, apply(turn, (0, .215*reach, .2*reach))),
                    hips=row[4:7])
        errors = dict(root=dist(row[7:10], root[i][1:4]))
        if shown:
            path.update({k.removeprefix("packed_"): v for k, v in shown.items()
                         if k.startswith("packed_")})
            compare(errors, "pack_to_preview", path, shown)
            errors["socket_to_right"] = dist(path["right"], grip)
        compare(errors, "scene_to_flat", source, flat)
        compare(errors, "flat_to_pack", flat, path)
        compare(errors, "scene_to_pack", source, path)
        if blender:
            if isinstance(blender, list):
                # Earlier Blender runs recorded only the grip and tip.
                blender = dict(zip(("grip", "tip"), blender, strict=True))
            compare(errors, "blender_to_scene", blender, source)
            compare(errors, "blender_to_pack", blender, path)
        rows.append(dict(tick=row[0], **errors))
    with (args.preview/"deviation.csv").open("w", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=rows[0])
        writer.writeheader()
        writer.writerows(rows)
    for label in errors:
        worst = max(rows, key=lambda row: row[label])
        rms = sqrt(sum(row[label]**2 for row in rows)/len(rows))
        print(f"{label}: RMS {rms:.8f}, peak {worst[label]:.8f} at frame {worst['tick']*4:g}")


if __name__ == "__main__":
    main()
