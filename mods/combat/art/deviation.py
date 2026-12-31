"""Compare the edited rigid scene and optional Blender probes with the packed sword."""
import argparse
import csv
import json
from math import dist, sqrt
from pathlib import Path

from bake import apply, mul
from kit import CALIBRATION, IDENTITY, ZERO
from kit.export import java
from kit.interchange import buffer, sample, tracks, unit


def plus(a, b):
    return tuple(x+y for x, y in zip(a, b))


def sword(doc, folder, ticks):
    """Follow the returned glTF's actual parents, including an optional wrist."""
    local = tracks(doc, buffer(doc, folder), doc["animations"][0])
    parents = {child: i for i, node in enumerate(doc["nodes"]) for child in node.get("children", [])}
    i = next(i for i, node in enumerate(doc["nodes"]) if node["name"] == "blade_r")
    chain = []
    while i is not None:
        if len(chain) >= len(doc["nodes"]):
            raise ValueError("cycle in sword parents")
        chain.append(doc["nodes"][i])
        i = parents.get(i)
    for tick in ticks:
        grip, turn = ZERO, IDENTITY
        for node in reversed(chain):
            def value(path, default):
                track = local.get((node["name"], path))
                return sample(track, tick/20, path == "rotation") if track else node.get(path, default)

            grip = plus(grip, apply(turn, value("translation", ZERO)))
            turn = mul(turn, unit(value("rotation", IDENTITY)))
        yield grip, plus(grip, apply(turn, (0, 0, -CALIBRATION["base"])))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("take", type=Path)
    parser.add_argument("preview", type=Path)
    parser.add_argument("--probes", type=Path, help="evaluated Blender grips and tips")
    args = parser.parse_args()
    cut = json.loads((args.preview/"source/sketch/cut.gltf").read_text())
    ticks = [row[0] for row in cut["extras"]["slop_support"]["root"]]
    reach = CALIBRATION["base"]
    java("MotionSheet", args.preview, "main", str(reach), "0", str(ticks[-1]))
    packed = json.loads((args.preview/"motion.json").read_text())[::2]
    scene = sword(json.loads(args.take.read_text()), args.take.parent, ticks)
    probes = json.loads(args.probes.read_text()) if args.probes else None
    if probes is not None and len(probes) != len(ticks):
        raise ValueError("expected a Blender probe per quarter tick")
    labels = ["scene_to_pack_grip", "scene_to_pack_tip"]
    if probes is not None:
        labels.extend(["blender_to_scene_grip", "blender_to_scene_tip",
                       "blender_to_pack_grip", "blender_to_pack_tip"])
    rows = []
    for i, (tick, row, (grip, tip)) in enumerate(zip(ticks, packed, scene, strict=True)):
        if row[0] != tick:
            raise ValueError("packed clock differs")
        end = row[1:4]
        start = plus(end, apply(unit(row[10:14]), (0, 0, -reach)))
        errors = [dist(grip, start), dist(tip, end)]
        if probes is not None:
            hand, point = probes[i]
            errors.extend([dist(hand, grip), dist(point, tip), dist(hand, start), dist(point, end)])
        rows.append([tick, *errors])
    with (args.preview/"deviation.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["tick", *labels])
        writer.writerows(rows)
    for j, label in enumerate(labels, 1):
        worst = max(rows, key=lambda row: row[j])
        rms = sqrt(sum(row[j]**2 for row in rows)/len(rows))
        print(f"{label}: RMS {rms:.7f} blocks, peak {worst[j]:.7f} at tick {worst[0]}")


if __name__ == "__main__":
    main()
