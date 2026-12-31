"""Review packed routes side by side in the kit or in a disposable BossShots world."""
import argparse
from dataclasses import dataclass
import json
import math
import os
from pathlib import Path
import subprocess
import sys
import time

from kit import CALIBRATION, ROOT
from kit.chain import route
from kit.export import java, prepare
from kit.table import moveset
from sketch import stage

sys.path.insert(0, str(ROOT/"testbed/film"))
from combat import HUSK

VIEWS = {
    "side": "follow -6.25 2 .25 0 1.6 .25",
    "rear": "follow -4.2 3.6 -4.5 0 1.9 .45",
    "front": "follow 1.65 2.5 6.1 0 1.9 .25",
    "eye": "view own",
    "legs": "follow 1.85 .75 .12 0 .76 .12",
    "ortho": "follow -10 4 .45 0 1.8 .45",
}
RAW = ROOT/"testbed/run/shots/film"
OUTPUT = ROOT/"build/review"


@dataclass
class Take:
    nodes: list[str]
    visits: list[tuple[str, str, str]]
    gap: float
    x: float = 0

    @property
    def name(self):
        return "-".join(self.nodes)

    def inputs(self):
        """Buffer the next tap shortly before the route yields. Check the actual choice later."""
        tick = 8
        keys = []
        for i, (node, start, end) in enumerate(self.visits):
            row, context = node.split("_", 1)
            press = round(tick) - (2 if i else 0)
            held = 7 if row == "heavy" else 0
            keys.append((press, "attack", held))
            if context == "sprint":
                keys.extend((press-6, k, 7+held) for k in ("forward", "sprint"))
            elif context in ("forward", "back", "left", "right", "crouch"):
                key = "sneak" if context == "crouch" else context
                keys.append((press-3, key, 6+held))
            elif context in ("rising", "falling", "landed"):
                # On a link the preceding leap supplies the landing.
                if not i or context != "landed":
                    before = {"rising": 3, "falling": 8, "landed": 13}[context]
                    keys.append((press-before, "jump", 2))
            elif context != "still":
                raise ValueError(f"no key recipe for {context}")
            tick += float(end)-float(start) + (6 if held else 0)
        lead = max(0, 2-min(t for t, _, _ in keys))
        return math.ceil(tick)+lead+8, [(t+lead, k, n) for t, k, n in keys]


def shots(takes, item, rate, session):
    steps = []

    def add(t, command):
        steps.append((t, command))

    add(0, "revision "+subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip())
    for tick, command in enumerate([
            "packs file/sketch", "gamerule sendCommandFeedback false", "gamerule doMobLoot false",
            "gamerule doDaylightCycle false", "gamerule doMobSpawning false",
            "gamerule doWeatherCycle false", "time set 5000", "weather clear", "steady",
            'config slop_mob_affixes {"enabled":false}', "gui 1 854 480", "gamemode survival @a",
            "effect give @a resistance infinite 9 true", "tp @a 0 -60 0 0 0",
            'config slop_combat_client {"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}',
            "fill -16 -61 -12 16 -61 32 polished_andesite", "pack sketch on"], 1):
        add(tick, command)
    t = 260
    for take in takes:
        length, keys = take.inputs()
        for view, camera in VIEWS.items():
            add(t, "tick rate 20")
            add(t+1, "tp @e[type=!player] 0 -60 -40")
            add(t+2, "kill @e[type=!player]")
            add(t+3, "item replace entity @a weapon.mainhand with air")
            add(t+4, "tp @a 0.0 -60 0.0 0 0")
            add(t+5, "fill 2 -60 -12 2 -55 32 air")
            z = math.floor(take.gap)
            for j in range(6):
                block = "cyan_concrete" if j%2 else "white_concrete"
                add(t+6, f"setblock 2 {j-60} {z} {block}")
            add(t+10, f"item replace entity @a weapon.mainhand with {item}")
            add(t+11, f"summon husk {take.x} -60 {take.gap} {HUSK}")
            add(t+12, "hud on" if view == "eye" else "hud off")
            add(t+13, camera)
            add(t+14, "ortho 6" if view == "ortho" else "ortho 0")
            add(t+33, f"tick rate {rate}")
            t += 37
            add(t, f"film {session}/{take.name}/{view} {length} clip")
            for offset, key, duration in keys:
                add(t+offset, f"press key.{key} {duration}")
            t += length+2
    for i, command in enumerate(["tick rate 20", "ortho 0", "kill @e[type=!player]",
                                  "config slop_combat_client {}", "pack sketch off"]):
        add(t+2*i, command)
    add(t+70, "time set 5000")
    return ";\n".join(f"{t} {line}" for t, line in sorted(steps, key=lambda step: step[0]))


def take_for(folder, spec, client):
    path, _, gap = spec.partition("@")
    nodes = path.split("+")
    gap, _, lateral = gap.partition(",")
    distance = float(gap)
    x = float(lateral or 0)
    if not math.isfinite(distance) or not math.isfinite(x):
        raise ValueError("supply a finite target distance in blocks")
    # A later light row is not an opener. Keep its lead-in on film.
    row = nodes[0].split("_", 1)[0]
    if client and row != "s1" and row.startswith("s") and row[1:].isdigit():
        # Validate before expanding a numeric row supplied at the command line.
        list(route(folder, nodes))
        nodes = [f"s{i}_still" for i in range(1, int(row[1:]))] + nodes
    return Take(nodes, list(route(folder, nodes)), distance, x)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=["kit", "client"])
    parser.add_argument("source", type=Path)
    parser.add_argument("takes", nargs="+", help="node names linked by +, then @target distance")
    parser.add_argument("--helper", type=Path)
    parser.add_argument("--item", default="minecraft:mace")
    parser.add_argument("--rate", type=int, default=6)
    parser.add_argument("--again", help="re-encode a saved client session")
    args = parser.parse_args()
    if args.again and (args.mode != "client" or not args.again.removeprefix("review-").isdigit()
                       or not args.again.startswith("review-")):
        parser.error("--again requires a review-<number> client session")
    if args.mode == "client" and not (args.helper or args.again):
        parser.error("client needs --helper")
    folder = ROOT/"build/sketch"/args.source.stem/"set"
    if not args.again:
        prepare(args.helper)
        moveset(args.source)
    try:
        takes = [take_for(folder, spec, args.mode == "client") for spec in args.takes]
    except ValueError as error:
        parser.error(f"{error} (expected node[+node...]@distance)")
    if len({t.name for t in takes}) != len(takes):
        parser.error("give each route once")
    out = OUTPUT/args.source.stem/args.mode
    out.mkdir(parents=True, exist_ok=True)
    if args.mode == "client":
        session = args.again or f"review-{time.time_ns()}"
        if not args.again:
            script = ROOT/"build/film"/(session+".shots")
            script.parent.mkdir(parents=True, exist_ok=True)
            script.write_text(shots(takes, args.item, args.rate, session))
            stage(folder)
            print(script, flush=True)
            result = subprocess.run([sys.executable, args.helper, "film", script.relative_to(ROOT)],
                                    cwd=ROOT, capture_output=True, text=True)
            if result.returncode:
                sys.exit((result.stdout+result.stderr)[-2000:])
            print("Capture complete", session, flush=True)
        for take in takes:
            client(RAW/session/take.name, out, take)
    else:
        for take in takes:
            os.environ["SKETCH_REVIEW"] = str(take.gap)
            os.environ["SKETCH_TARGET_X"] = str(take.x)
            java("Preview", folder, "false", "--chain", str(CALIBRATION["base"]),
                 *(arg for visit in take.visits for arg in visit))
            encode(folder/"chain.mp4", out, take, 80)


def ffmpeg(*args, cwd=None):
    subprocess.run([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error", "-y",
                    "-filter_complex_threads", "2", *args], cwd=cwd, check=True)


def labels(folder, view, take):
    # Use 40 ms per picture during subtitling so centisecond rounding cannot move a label.
    def stamp(n):
        minutes, ms = divmod(n*40, 60000)
        return f"{minutes//60:02}:{minutes%60:02}:{ms//1000:02},{ms%1000:03}"

    count = 0
    visits = []
    lines = []
    for line in (folder/view/"trace.jsonl").read_text().splitlines():
        row = json.loads(line)
        n = row.get("pictures", 0)
        if not n:
            continue
        title = "carry"
        if "node" in row:
            node = row["node"]
            if not visits or node != visits[-1]:
                visits.append(node)
            title = f"{node}   /   {row['clipTick']:.2f} t"
        lines.append(f"{len(lines)+1}\n{stamp(count)} --> {stamp(count+n)}\n"
                     f"{view.upper()}     {title}\n\n")
        count += n
    expected = take.inputs()[0]*3
    if count != expected:
        raise ValueError(f"{view}: incomplete capture, got {count} pictures")
    (folder/(view+".srt")).write_text("".join(lines))
    if visits != take.nodes:
        print(f"WARNING {take.name}/{view}: saw {visits}", file=sys.stderr)
    return visits


def client(folder, out, take):
    inputs, filters = [], []
    visits = {}
    for i, view in enumerate(VIEWS):
        visits[view] = labels(folder, view, take)
        inputs.extend(["-threads", "2", "-framerate", "60", "-i", f"{view}/%05d.png"])
        pictures = list((folder/view).glob("[0-9]*.png"))
        if len(pictures) != take.inputs()[0]*3:
            raise ValueError(f"missing numbered pictures in {folder/view}")
        size = "scale=426:240,pad=426:320:0:40" if view == "eye" else "crop=640:480,scale=426:320"
        filters.append(f"[{i}:v]{size},pad=426:360:0:40:0x101723,settb=1/25,setpts=N,"
                       f"subtitles={view}.srt:force_style='FontName=DejaVu Sans,Fontsize=16,"
                       f"Bold=1,Alignment=6,MarginV=6',settb=1/60,setpts=N[v{i}]")
    filters.append("".join(f"[v{i}]" for i in range(6))+"xstack=inputs=6:grid=3x2")
    (out/(take.name+".json")).write_text(json.dumps(visits, indent=2)+"\n")
    ffmpeg(*inputs, "-filter_complex", ";".join(filters), "-threads", "3", "-r", "60",
           "-preset", "veryfast", "-crf", "16", "-pix_fmt", "yuv420p", "angles.mp4", cwd=folder)
    encode(folder/"angles.mp4", out, take, 60)


def encode(source, out, take, rate):
    # Keep the same frames even on a long route. Split at frame boundaries if necessary.
    def part(first, stop, suffix):
        name = take.name+suffix
        films = []
        for speed, fps in (("", rate), ("-quarter", rate//4)):
            film = out/(name+speed+".mp4")
            ffmpeg("-i", source, "-vf", f"trim=start_frame={first}:end_frame={stop},"
                   f"pad=1280:720,settb=1/{fps},setpts=N", "-r", str(fps),
                   "-threads", "3", "-preset", "veryfast", "-pix_fmt", "yuv420p", film)
            films.append(film)
            if film.stat().st_size >= 28_000_000:
                if stop-first <= 1:
                    raise ValueError(f"one frame exceeds the file budget in {film}")
                for path in films:
                    path.unlink()
                mid = (first+stop)//2
                part(first, mid, suffix+"-a")
                part(mid, stop, suffix+"-b")
                return
        frames = "+".join(f"eq(n\\,{round((stop-first-1)*i/5)})" for i in range(6))
        ffmpeg("-i", films[0], "-vf", f"select={frames},scale=640:360,tile=2x3",
               "-frames:v", "1", out/(name+".png"))
        print(out/name)

    info = subprocess.check_output([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error",
                                    "-progress", "pipe:1", "-i", source,
                                    "-f", "null", "-"], text=True)
    count = int(info.rsplit("frame=", 1)[1].splitlines()[0])
    if not count:
        raise ValueError(f"no frames in {source}")
    part(0, count, "")


if __name__ == "__main__":
    main()
