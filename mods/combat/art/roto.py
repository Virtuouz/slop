"""Match a packed chain to a private film, one presentation frame at a time."""
import argparse
import csv
import json
from math import dist
import os
from pathlib import Path
import struct
import subprocess

from kit import CALIBRATION, ROOT
from kit.chain import route
from kit.export import CLASSPATH
from kit.lens import basis, fit, interpolate, project, room
from kit.table import moveset


def cameras(shot, size):
    keys = {}
    for n, key in shot["camera"].items():
        if isinstance(key, dict):
            points = key["floor"]
            key = fit(points, size, key.get("fov"))
            camera = basis(key, size[1])
            errors = [dist(project(camera, size, [x, 0, z]), [u, v]) for x, z, u, v in points]
            print("frame", n, "floor RMS px", (sum(e*e for e in errors)/len(errors))**.5, key)
        keys[int(n)] = key
    return keys


def grid(camera, size):
    lines = []
    for i in range(-5, 6):
        for j in range(-5, 5):
            for a, b in (([i, 0, j], [i, 0, j+1]), ([j, 0, i], [j+1, 0, i])):
                p, q = project(camera, size, a), project(camera, size, b)
                if p and q:
                    lines.append([*p, *q])
    return lines


def measure(out, frames, shot, size):
    tracks = {name: {int(n): p for n, p in keys.items()}
              for name, keys in shot.get("marks", {}).items()}
    with (out/"tracks.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow("frame name keyed u v depth source x y z kit_u kit_v error_px".split())
        for i, camera in enumerate(frames):
            pose = json.loads((out/f"pose{i}.json").read_text())
            n = camera["frame"]
            errors = {}
            points = {}
            for name, keys in tracks.items():
                if not min(keys) <= n <= max(keys):
                    continue
                p = interpolate(keys, n)
                points[name] = p[:2]
                kit = pose["marks"].get(name)
                depth = p[2] if len(p) == 3 else kit[2] if kit else None
                xyz = room(camera, size, p, depth) if depth else [""]*3
                if kit:
                    errors[name] = dist(kit[:2], p[:2])
                writer.writerow([n, name, int(n in keys), *p[:2], depth,
                                 "manual" if len(p)==3 else "kit" if kit else "unknown",
                                 *xyz, *(kit[:2] if kit else ["", ""]), errors.get(name)])
            mean = sum(errors.values())/len(errors) if errors else None
            yield dict(frame=n, **pose, points=points, errors=errors, mean=mean,
                       grid=grid(camera, size))


def preview(source, movie, shot, nodes, left):
    first, last = shot["range"]
    fps = shot.get("fps", 30)
    start = shot.get("offset", 0)
    if not (0 < fps <= 80 and 0 <= first <= last and start >= 0):
        raise ValueError("check fps (up to 80), inclusive range and offset")
    if not CLASSPATH.is_file():
        raise ValueError("run :mods:combat:prepareSketch first")
    for name, keys in shot.get("marks", {}).items():
        if {len(p) for p in keys.values()} not in ({2}, {3}):
            raise ValueError(f"use [u,v] or [u,v,depth] consistently for {name}")
        if any(len(p) == 3 and p[2] <= 0 for p in keys.values()):
            raise ValueError(f"depth must be positive for {name}")
    moveset(source)
    folder = ROOT/"build/sketch"/source.stem/"set"
    steps = [arg for visit in route(folder, nodes) for arg in visit]
    out = folder/"roto"
    out.mkdir(exist_ok=True)
    for prefix in ("ref", "mask", "kit", "edge", "pose"):
        suffix = ".json" if prefix == "pose" else ".png"
        for old in out.glob(prefix+"*"+suffix):
            if old.stem[len(prefix):].isdigit():
                old.unlink()
    (out/"index.html").unlink(missing_ok=True)
    subprocess.run([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error", "-i", movie,
                    "-vf", f"select=between(n\\,{first}\\,{last})", "-fps_mode", "passthrough",
                    "-frames:v", str(last-first+1), "-start_number", "0", out/"ref%d.png"], check=True)
    if not (out/f"ref{last-first}.png").exists():
        raise ValueError("reference ends before requested frame")
    size = struct.unpack(">II", (out/"ref0.png").read_bytes()[16:24])
    keys = cameras(shot, size)
    frames = []
    for n in range(first, last+1):
        camera = basis(interpolate(keys, n), size[1])
        camera.update(frame=n, sample=int(start*4+(n-first)*80/fps+.5),
                      key=int(shot.get("background", "000000"), 16),
                      threshold=shot.get("threshold", 40), crop=shot.get("crop", [0, 0, *size]))
        if "plate" in shot:
            camera["plate"] = str(Path(shot["plate"].format(frame=n)).resolve())
        frames.append(camera)
    (out/"frames.json").write_text(json.dumps(frames))
    subprocess.run(["java", "-Djava.awt.headless=true", f"-Dsketch.width={size[0]}",
                    f"-Dsketch.height={size[1]}", "-cp", CLASSPATH.read_text(),
                    "io.github.virtuouz.slop.combat.impl.clip.Preview", folder, str(left),
                    "--roto", str(CALIBRATION["base"]), *steps], check=True)
    rows = list(measure(out, frames, shot, size))
    with (out/"errors.csv").open("w", newline="") as file:
        writer = csv.writer(file)
        writer.writerow(["frame", "node", "tick", "iou", "mean_px", *shot.get("marks", {})])
        for r in rows:
            writer.writerow([r["frame"], r["node"], r["tick"], r.get("iou"), r["mean"],
                             *(r["errors"].get(k) for k in shot.get("marks", {}))])
    template = Path(__file__).with_suffix(".html").read_text()
    data = json.dumps([*size, rows], allow_nan=False).replace("<", r"\u003c")
    (out/"index.html").write_text(template.replace("/*DATA*/", data))
    print(out/"index.html")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("table", type=Path)
    parser.add_argument("movie", type=Path)
    parser.add_argument("shot", type=Path)
    parser.add_argument("nodes", nargs="+")
    parser.add_argument("--left", action="store_true")
    args = parser.parse_args()
    preview(args.table, args.movie, json.loads(args.shot.read_text()), args.nodes, args.left)
