"""Compare Stage audit streams, including preroll, and the saved PNG suffix."""
import argparse
import hashlib
import json
import math
import re
from pathlib import Path

FILM = Path("testbed/run/shots/film")
POINTS = ("feet", "head", "left", "right", "butt", "panelMount")


def distance(a, b, aspect):
    return math.hypot((a[0] - b[0]) * aspect, a[1] - b[1])


def read(folder):
    rows = {}
    saved = {}
    indices = {}
    for line in (folder / "audit.jsonl").read_text().splitlines():
        row = json.loads(line)
        key = row["frame"], row["actor"]
        if key in rows:
            raise ValueError(f"{folder} repeated {key}")
        rows[key] = row
        index = row.pop("saved")
        if indices.setdefault(key[0], index) != index:
            raise ValueError(f"{folder} inconsistent saved index on {key}")
        if index >= 0:
            if saved.setdefault(index, key[0]) != key[0]:
                raise ValueError(f"{folder} reused image {index}")
    files = sorted(folder.glob("[0-9]*.png"))
    if not files or [file.name for file in files] != [f"{i:05}.png" for i in sorted(saved)]:
        raise ValueError(f"{folder} missing or stale images")
    images = {}
    duplicates = []
    seen = {}
    for i, path in enumerate(files):
        digest = hashlib.sha256(path.read_bytes()).digest()
        frame = saved[i]
        if frame in images:
            raise ValueError(f"{folder} repeated frame {frame}")
        images[frame] = digest
        if digest in seen:
            duplicates.append((seen[digest], frame))
        seen[digest] = frame
    return rows, images, duplicates


def check(root, scene, label, first, pickup, count):
    actors = {a["name"]: a for a in scene["actors"]}
    w, h = map(int, scene["aspect"].split(":"))
    full, frames, repeats = read(root / (label + "-full"))
    late, suffix, late_repeats = read(root / (label + "-late"))
    expected = {(f, a) for f in range(count) for a in actors}
    if full.keys() != expected or late.keys() != expected:
        raise ValueError(f"{label} missing or extra actor/frame")
    if list(frames) != list(range(count)) or list(suffix) != list(range(pickup, count)):
        raise ValueError(f"{label} wrong saved interval")
    mismatches = [first + f for f in suffix if frames[f] != suffix[f]]
    errors = []
    residual = {}
    events = {}
    flashes = {}
    timing = 0
    for name, actor in actors.items():
        initial = full[0, name]
        # Check the requested wardrobe even if both runs made the same substitution.
        gear = actor.get("gear", {})
        costume = re.search(r'costume:"(\w+)"', gear.get("mainhand", ""))
        if costume and initial.get("skin") != f"slop_testbed:textures/props/{costume[1]}.png":
            errors.append((name, "wrong costume"))
        starts = []
        flashes[name] = []
        reactions = [a for a in actor["actions"] if a["op"] in ("hit", "stagger")]
        for f in range(count):
            a, b = full[f, name], late[f, name]
            stamp = first + f
            timing = max(timing, abs(a["time"] - b["time"]) * scene["fps"] / 20)
            if a != b:
                errors.append((stamp, name, sorted(k for k in a.keys() | b.keys()
                                                   if a.get(k) != b.get(k))))
            if (not a["owned"] or a["requested"] != a["shown"]
                    or any(a.get(k) != initial.get(k) for k in ("uuid", "id", "main", "off", "skin"))):
                errors.append((stamp, name, "identity or route"))
            if actor["type"] == "player":
                if not a.get("excluded") or a.get("skin") != a.get("costume"):
                    errors.append((stamp, name, "mirror or skin"))
                for hand, slot in (("right", "mainhand"), ("left", "offhand")):
                    if slot in actor["gear"] and hand not in a:
                        errors.append((stamp, name, hand))
                if "panelMount" not in a:
                    errors.append((stamp, name, "panelMount"))
            if a["hurt"] and (not f or not full[f-1, name]["hurt"]):
                flashes[name].append(stamp)
            active = any(c["t"] <= a["time"] < c["t"] + (c.get("duration") or 5)
                         for c in reactions)
            if active != bool(a["hurt"]):
                errors.append((stamp, name, "flash"))
            starts.extend(a["starts"])
            height = distance(a["feet"], a["head"], w / h)
            for point in POINTS:
                if point in a and point in b:
                    delta = distance(a[point], b[point], w / h) / height
                    residual[point] = max(residual.get(point, 0), delta)
            delta = distance(a["mark"], a["feet"], w / h) / height
            residual["markToFeet"] = max(residual.get("markToFeet", 0), delta)
        moves = sum(a["op"] in ("move", "hold") for a in actor["actions"])
        events[name] = starts
        if starts != list(range(1, moves + 1)):
            errors.append((name, "visits", starts))
    for key in ("uuid", "id"):
        if len({full[0, a][key] for a in actors}) != len(actors):
            errors.append(("shared", key))
    return dict(probe=label, pickup=first + pickup, saved=len(suffix), visits=events,
                flashFrames=flashes, maxFrameDelta=timing,
                differentImages=mismatches, errors=errors, maxBodyHeights=residual,
                fullDuplicates=[[first+i, first+j] for i, j in repeats],
                lateDuplicates=[[first+i, first+j] for i, j in late_repeats])


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", type=Path, nargs="?", default=FILM)
    args = parser.parse_args()
    failed = False
    for label in ("s1809", "s2247", "w1143"):
        path = Path("testbed/src/main/resources/stage") / f"seek_{label}.json"
        report = check(args.root, json.loads(path.read_text()), label, int(label[1:])-12, 12, 24)
        print(json.dumps(report))
        failed |= bool(report["differentImages"] or report["errors"])
    raise SystemExit(int(failed))


if __name__ == "__main__":
    main()
