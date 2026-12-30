"""Plan and archive one stock ultra take. See ultra-control/index.md."""
import json
import math
import shutil
import subprocess
import sys

import baseline

ROOT = baseline.combat.ROOT
OUT = ROOT / "build/review/ultra-control"
CAMERAS = {
    "side": "follow -5.8 1.75 0.45 0 1.65 0.45",
    "behind": "follow -4.8 3.7 -3.2 0 1.3 0.25",
    "own": "view own",
}
# Exactly .6 lets the husk push the player before the first frame.
DISTANCES = {"three": 3.0, "touch": 0.6001}


def path(name):
    gap, move, view = name.split("/")
    if gap not in DISTANCES or view not in CAMERAS or move not in (
            "forward", "left", "right", "back", "point", "hold"):
        raise ValueError(f"Unknown take {name}")
    return ROOT / "build/film" / ("ultra-" + name.replace("/", "-") + ".shots")


def plan(name, rate):
    file = path(name)
    gap, move, view = name.split("/")
    take = dict(baseline.takes(rate))["ultra/off/side"]
    take["camera"] = CAMERAS[view]
    if move == "left" and view == "side":
        # Stay on the attacker's side of the husk through the dash.
        take["camera"] = "follow 5.8 1.75 0.45 0 1.65 0.45"
    if move in ("point", "hold"):
        take.update(keys=[(8, "attack", 9 if move == "point" else 22)], ticks=72)
    else:
        take["keys"] = [(t, move if k == "forward" else k, d) for t, k, d in take["keys"]]
    script = baseline.script({name: take}).replace("film baseline/", "film ultra-control/")
    # Decimal coordinates avoid snapping to the middle of a block.
    script = script.replace("tp @a 0 -60 0 ", "tp @a 0.0 -60 0.0 ")
    summon = f"summon husk 0.0 -60 {DISTANCES[gap]} "
    script = script.replace("summon husk 0 -60 2 ", summon)
    if summon not in script or "film ultra-control/" + name not in script:
        raise ValueError("Check the baseline stand commands")
    file.parent.mkdir(parents=True, exist_ok=True)
    file.write_text(script + "\n")
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    meta = dict(commit=commit, take=name, fps=60, target_distance=DISTANCES[gap],
                settings=json.loads(baseline.PLAIN), **take)
    file.with_suffix(".json").write_text(json.dumps(meta, indent=2))
    print(file.relative_to(ROOT))


def encode(source, dest, count, hit):
    args = [baseline.film.ffmpeg(), "-v", "error", "-xerror", "-y", "-framerate", "60",
            "-i", source / "%05d.png"]
    subprocess.run(args + ["-threads", "3", "-c:v", "libx264", "-crf", "16",
                           "-pix_fmt", "yuv420p", "-movflags", "+faststart", dest / "film.mp4"],
                   check=True)
    center = round(hit * 3)
    samples = [0, 23, 28, 34, 39] if count < 300 else [45, 132, 230, 338, 413]
    samples += [center + i for i in (-12, -8, -5, -3, -2, -1, 0, 1, 2, 3, 5, 8, 12, 18, 30, 48)]
    samples = sorted(set(samples + [count - 3]))
    select = "+".join(f"eq(n\\,{n})" for n in samples)
    subprocess.run(args + ["-vf", f"select={select},scale=240:-2,tile=5x5:padding=1",
                           "-frames:v", "1", dest / "sheet.png"], check=True)
    (dest / "frames.json").write_text(json.dumps(samples))


def archive(name):
    file = path(name)
    meta = json.loads(file.with_suffix(".json").read_text())
    source = ROOT / "testbed/run/shots/film/ultra-control" / name
    rec = json.loads((source / "recording.json").read_text())
    if (rec["commit"] != meta["commit"] or rec["inputs"].strip() != file.read_text().strip()
            or rec["take"] != "ultra-control/" + name or rec["tick_rate"] != meta["rate"]
            or (source / "trace.jsonl").stat().st_mtime < file.stat().st_mtime):
        raise ValueError(f"Recording does not match the plan for {name}")
    if rec["profile"] != "slop_weapons:ultra_greatsword" or rec["route"] != "legacy":
        raise ValueError(f"Expected stock ultra in {name}")
    data = baseline.measures(source, "ultra", meta)
    frames = baseline.combat.measure.Trace((source / "trace.jsonl").read_text().splitlines()).frames
    start = frames[0]
    distance = min(math.dist(start["at"], mob["at"]) for mob in start["targets"])
    repeats = [f["t"] for f in frames if f.get("pictures", 0) > 1]
    count = meta["ticks"] * 3
    if sorted(p.name for p in source.glob("?????.png")) != [f"{i:05d}.png" for i in range(count)]:
        raise ValueError(f"Expected {count} pictures in {source}")
    if abs(distance - meta["target_distance"]) > .00001 or len(data["hits"]) != (5 if count == 600 else 1):
        raise ValueError(f"Check spacing and hits in {name}")
    if any(abs(t - hit) <= 3 for t in repeats for hit in data["hits"]):
        raise ValueError(f"Repeated frame at strike in {name}")
    dest = OUT / name
    dest.mkdir(parents=True, exist_ok=True)
    encode(source, dest, count, data["hits"][-1])
    meta.update(data, recording=rec, packs=rec["packs"], speed=rec["attributes"]["speed"],
                measured_distance=distance, repeated_at=repeats)
    (dest / "record.json").write_text(json.dumps(meta, indent=2, allow_nan=False) + "\n")
    shutil.copyfile(file, dest / "input.shots")
    for f in source.glob("*.json*"):
        shutil.copyfile(f, dest / f.name)
    shutil.copyfile(baseline.combat.HERE / "ultra-control/index.md", OUT / "index.md")
    print(name, distance, data["hits"], repeats, meta["speed"])


if __name__ == "__main__":
    if sys.argv[1] == "archive":
        archive(sys.argv[2])
    else:
        plan(sys.argv[1], int(sys.argv[2]))
