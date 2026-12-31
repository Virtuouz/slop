"""One glancing drop and a rising return. Run after :mods:combat:prepareSketch."""
from dataclasses import replace
import json
from math import acos, dist, sin
import os
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from bake import apply
from kit import Move, PIXEL, ROOT, blend
from kit.export import DATA
from kit.hammer import HAMMER, REACH, STYLE
from kit.paths import Path as HeadPath, solve
from sketch import sketch


def swing():
    return HeadPath(
        [(27, 26, -6), (24, 37, -9), (17, 48, -5), (9, 52, 6), (4, 49, 20),
         (0, 40, 33), (-6, 26, 40), (-14, 20, 40), (-24, 19, 35),
         (-30, 24, 28), (-31, 28, 25), (-24, 30, 29), (-7, 33, 37),
         (9, 46, 26), (21, 45, 16), (30, 35, 13)],
        [(0, 0), (9, 1), (17, 2), (21, 1), (27, 5), (31, 8),
         (36, 5.2), (41, 4.9), (46, 3), (55, 0)])


def poses(keys):
    """Give the pose animator the same silhouettes on the same beats.
    Ease the gather and recovery, pass through both blows."""
    beats = [(0, "pass"), (14, "wind"), (21, "settle"), (24, "wind"), (27, "pass"),
             (31, "pass"), (33, "pass"), (35, "pass"), (38, "pass"), (41, "pass"),
             (45, "pass"), (55, "strike")]
    return tuple(replace(keys[t*4], ease=ease) for t, ease in beats)


def samples(rows):
    """The compiler drops redundant samples. Recreate Track's lerp and shortest slerp."""
    i = 0
    for frame in range(round(rows[-1][0]*4)+1):
        t = frame/4
        while rows[i+1][0] < t:
            i += 1
        a, b = rows[i:i+2]
        u = (t-a[0])/(b[0]-a[0])
        q, r = a[4:], b[4:]
        dot = sum(x*y for x, y in zip(q, r))
        if dot < 0:
            r = [-v for v in r]
        angle = acos(min(1, abs(dot)))
        v, w = 1-u, u
        if angle > 1e-5:
            v, w = sin(v*angle)/sin(angle), sin(w*angle)/sin(angle)
        yield t, *blend(tuple(a[1:4]), tuple(b[1:4]), u), *(v*x+w*y for x, y in zip(q, r))


def measure(folder, path):
    rows = json.loads((folder/DATA/"path/cut.json").read_text())["tracks"]["main"]
    errors = []
    speeds = []
    last = None
    with (folder/"head.tsv").open("w") as out:
        print("tick", "right", "up", "forward", "error", "px/tick", sep="\t", file=out)
        for t, x, y, z, *q in samples(rows):
            dx, dy, dz = apply(q, (0, 0, REACH*PIXEL))
            point = -(x+dx)/PIXEL, (y+dy)/PIXEL, (z+dz)/PIXEL
            errors.append(dist(point, path(t)))
            speed = dist(point, last)/(t-previous) if last else 0
            speeds.append(speed)
            print(t, *point, errors[-1], speed, sep="\t", file=out)
            last, previous = point, t
    print(f"Head error in model pixels, mean {sum(errors)/len(errors):.3f}, max {max(errors):.3f}")
    print((folder/"clearance.txt").read_text().split(" rows")[0])

    return speeds


def charts(curves):
    """Both packed speeds on one scale. White marks the current quarter tick."""
    peak = max(map(max, curves))
    count = len(curves[0])
    background = bytearray(bytes.fromhex("101926")*(1280*80))
    for column, speeds in enumerate(curves):
        for x in range(600):
            value = speeds[round(x*(count-1)/599)]
            for y in range(72-round(value/peak*64), 73):
                i = 3*(y*1280+column*640+20+x)
                background[i:i+3] = bytes.fromhex("52bccc" if not column else "e29952")
    for frame in range(count):
        pixels = background.copy()
        for y in range(80):
            for left in (20, 660):
                i = 3*(y*1280+left+round(frame*599/(count-1)))
                pixels[i:i+6] = b"\xff"*6
        yield pixels


def render():
    path = swing()
    keys, motion = solve(path)
    os.environ["SKETCH_ZOOM"] = ".36"
    sources = []
    curves = []
    for name, drawing in (("paths", keys), ("poses", poses(keys))):
        move = Move(drawing, live=(29, 42), weapon=HAMMER, style=STYLE, open=True, quiet=True,
                    versions={"still": motion})
        folder = sketch(Path(name), move, "still", False, (25, 29, 34, 43))
        curves.append(measure(folder, path))
        sources.extend(["-i", folder/"quarter.mp4"])
    review = ROOT/"build/review"
    review.mkdir(exist_ok=True, parents=True)
    # Side views above, shoulder views below. Play once at speed then at a quarter.
    views = "".join(f"[{i}:v]crop=720:272:0:0,split[a{i}][b{i}];"
                    f"[a{i}]crop=360:222:0:0[top{i}];[b{i}]crop=360:222:360:0[bottom{i}];"
                    f"[top{i}][bottom{i}]vstack,scale=520:640,setsar=1,pad=640:640:60:0:0x192433[col{i}];"
                    for i in range(2))
    graph = (views+"[col0][col1]hstack[actors];[actors][2:v]vstack=shortest=1,split[fast][slow];"
             "[fast]settb=1/240,setpts=PTS/4,fps=60[normal];[slow]fps=60[review];"
             "[normal][review]concat=n=2:v=1:a=0")
    command = [os.environ.get("FFMPEG", "ffmpeg"), "-loglevel", "error", "-y", *sources,
               "-f", "rawvideo", "-pixel_format", "rgb24", "-video_size", "1280x80",
               "-framerate", "20", "-i", "-", "-filter_complex", graph, "-threads", "2",
               "-pix_fmt", "yuv420p", review/"paths.mp4"]
    with subprocess.Popen(command, stdin=subprocess.PIPE) as encoder:
        for pixels in charts(curves):
            encoder.stdin.write(pixels)
    if encoder.returncode:
        raise subprocess.CalledProcessError(encoder.returncode, command)


if __name__ == "__main__":
    render()
