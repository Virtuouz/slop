#!/usr/bin/env python3
"""Films every attack and ability for the wiki: one run of each, and a picture and a clip cut from it.
README.md beside this file explains it.

  wiki.py list                          what is there, and what the wiki still lacks
  wiki.py film morwenna 'zombie/*/weak' films those, and leaves a sheet of each to look at
  wiki.py still morwenna/dance          cuts the picture for wiki/clips
  wiki.py clip morwenna/dance           cuts the clip for the release, and the picture
"""
import argparse
import fnmatch
import hashlib
import json
import math
import os
import random
import re
import shutil
import subprocess
import sys
from pathlib import Path

import film

HERE, ROOT, GROUND = film.HERE, film.ROOT, film.GROUND
WIDTH, HEIGHT = 960, 540
CLIPS = ROOT / "wiki/clips"
OUT = ROOT / "testbed/build/film/wiki"
STILL_BYTES = 32_000  # All of them together stay under 11 MB in the repository.
# How much of the end is drawn over the beginning, so that a clip repeats without a jump.
BLEND = 0.4
# How long one start of the game films, and what each entry takes besides its film, in seconds.
# Other work waits for the same slot, so a long list is split, and the game ends in between.
RUN, SETUP = 600, 8
ACTOR = "@e[tag=actor,limit=1]"


def plan():
    """Every entry by name, with what its actor and the defaults say about it."""
    data = json.loads((HERE / "wiki.json").read_text())
    entries = {}
    for actor in data["actors"]:
        for name, own in actor["entries"].items():
            entry = {**data["defaults"], **{k: v for k, v in actor.items() if k != "entries"}, **own}
            entry["id"] = f"{actor['wiki']}/{name}"
            entry["name"] = name.split("/")[-1]
            entries[entry["id"]] = calm(entry)
    return data, entries


def calm(entry):
    """Moves everything back by the `lead`, in which the creature only stands there. Its own times don't count it."""
    lead = entry["lead"]
    entry["ticks"] += lead
    entry["start"] = {str(int(at) + lead): lines for at, lines in (entry["start"] or {"0": []}).items()}
    if "still" in entry:
        entry["still"] = round(entry["still"] + lead / 20, 3)
    if "clip" in entry:
        parts = entry["clip"] if isinstance(entry["clip"][0], list) else [entry["clip"]]
        entry["clip"] = [[round(a + lead / 20, 3), round(b + lead / 20, 3)] for a, b in parts]
    return entry


def chosen(entries, patterns):
    """Those whose name or beginning of the name is one of the patterns."""
    found = [e for id_, e in entries.items() if any(fnmatch.fnmatch(id_, p) or id_.startswith(p + "/") for p in patterns)]
    if not found:
        sys.exit(f"Nothing is called {' or '.join(patterns)}. See: wiki.py list")
    return found


def arena(look):
    """Commands for a round place at night's edge: a floor, and a broken wall behind and beside it."""
    dice, lines = random.Random(7), []
    r = look["radius"]
    far = r + 40
    base, others = look["floor"][0], look["floor"][1:]
    lines.append(f"fill {-far} {GROUND} {-far} {far} {GROUND + 24} {far} air")
    lines.append(f"fill {-far} {GROUND - 1} {-far} {far} {GROUND - 1} {far} {base}")
    for x in range(-r, r + 1):
        for z in range(-r, r + 1):
            if x * x + z * z <= r * r and others and dice.random() < look.get("mixed", 0.3):
                lines.append(f"setblock {x} {GROUND - 1} {z} {dice.choice(others)}")
    if look.get("wall"):
        steps, height = int(r * 4.2), 3
        for i in range(steps):
            # The side towards the camera stays open.
            angle = math.radians(50 + 260 * i / steps)
            x, z = round(r * math.cos(angle)), round(r * math.sin(angle))
            pillar = i % 9 == 0
            height = min(5, max(2, height + dice.randint(-1, 1)))
            top = 9 if pillar else height
            block = look["pillar"] if pillar else dice.choice(look["wall"])
            lines.append(f"fill {x} {GROUND} {z} {x} {GROUND + top - 1} {z} {block}")
            if pillar:
                lines.append(f"setblock {x} {GROUND + top} {z} {look['lamp']}")
    for x in range(-far, far + 1, 4):
        for z in range(-far, far + 1, 4):
            if x * x + z * z <= (r + 8) ** 2:
                lines.append(f"setblock {x} {GROUND + look.get('light_height', 3)} {z} light[level={look.get('light', 15)}]")
    return lines


def camera(entry):
    """The `view` step of the film tool. It stands beside the way from the creature to its target."""
    tall, away = entry["height"], entry["away"]
    set_ = entry.get("camera", {})
    turn, lift = math.radians(set_.get("turn", 60)), math.radians(set_.get("lift", 9))
    far = set_.get("far", max(tall * 1.05 + 1.3, away * 0.6 + 1.5))
    at = set_.get("at", [0, tall * 0.42, away * 0.42])
    eye = [at[0] + far * math.sin(turn) * math.cos(lift), at[1] + far * math.sin(lift), at[2] + far * math.cos(turn) * math.cos(lift)]
    place = lambda p: f"{p[0] + 0.5:.2f} {GROUND + p[1]:.2f} {p[2] + 0.5:.2f}"
    return f"view {place(eye)} {place(at)}"


def script(jobs, data, rate):
    """The steps of BossShots for one game that films all jobs."""
    steps, tick, there = [], 1, None

    def step(line, wait=0):
        nonlocal tick
        steps.append(f"{tick} {line}")
        tick += wait

    for line in ("sendCommandFeedback false", "doMobSpawning false", "mobGriefing false", "doWeatherCycle false", "doDaylightCycle false",
                 "doMobLoot false", "doFireTick false", "keepInventory true", "doImmediateRespawn true", "naturalRegeneration true",
                 "commandModificationBlockLimit 2000000"):
        step("gamerule " + line)
    step("hud off")
    step("flashes off")
    step("steady")
    step(f"gui 1 {WIDTH} {HEIGHT}", 1)
    step(f"tp @a 0.5 {GROUND} 8.5", 60)
    for entry in jobs:
        words = {"{actor}": ACTOR, "{move}": entry.get("move", entry["name"]), "{away}": f"0.5 {GROUND} {0.5 + entry['away']}"}

        def fill(text):
            for word, value in words.items():
                text = text.replace(word, value)
            return re.sub(r"\{at ([-\d.]+) ([-\d.]+) ([-\d.]+)\}",
                          lambda m: f"{0.5 + float(m[1])} {GROUND + float(m[2])} {0.5 + float(m[3])}", text)

        def when(lines, begin):
            for at, list_ in lines.items():
                steps.extend(f"{begin + int(at)} {fill(line)}" for line in list_)

        # Faster than usual, as nobody looks yet.
        step("tick rate 40")
        step("gamemode creative @a")
        step("kill @e[type=!player]", 1)
        step("kill @e[type=!player]", 1)
        # A boss can lie there for longer than the next one takes to come.
        step("tag @e[type=!player] add gone")
        for line in entry.get("config", ["slop_bosses {}", "slop_mob_affixes {}"]):
            step("config " + line, 1)
        # The numbers of a boss's fight are only read again with this.
        step("slop reload", 1)
        look = data["arenas"][entry["arena"]]
        if there != entry["arena"]:
            there = entry["arena"]
            for line in arena(look):
                step(line)
            tick += 20
        step(f"time set {entry.get('time', look['time'])}")
        stand = f"tp @a 0.5 {GROUND} {0.5 + entry['away']} {entry['facing']}"
        step(stand, 30)
        step(fill(f"execute positioned 0.5 {GROUND} 0.5 rotated {entry['yaw']} 0 run {entry['spawn']}"), 2)
        if "type" in entry:
            step(f"tag @e[type={entry['type']},tag=!gone,limit=1] add actor")
            if entry["holds"]:
                step(f"attribute {ACTOR} generic.movement_speed base set 0")
        tick += entry["settle"]
        # As a creative player nobody is after them until now.
        for line in entry.get("before", []):
            step(fill(line), 1)
        # New each time, as armor wears out.
        for slot, piece in (("head", "helmet"), ("chest", "chestplate"), ("legs", "leggings"), ("feet", "boots")):
            step(f"item replace entity @a armor.{slot} with iron_{piece}{entry.get('trim', '')}")
        for line in entry.get("wear", []):
            step(fill(line))
        step(f"item replace entity @a weapon.mainhand with {entry['hand']}")
        step(f"item replace entity @a weapon.offhand with {entry['offhand']}")
        step("effect clear @a")
        step("effect give @a resistance infinite 9 true")
        step("effect give @a saturation infinite 0 true")
        step(stand)
        step(camera(entry), 2)
        begin = tick + entry["wait"] + entry["awake"]
        when(entry.get("early", {}), begin)
        tick += entry["wait"]
        if entry["awake"]:
            step(f"gamemode {entry['player']} @a", entry["awake"])
        tick = begin
        step(stand)
        step(f"tick rate {rate}", 2)
        begin = tick
        steps.append(f"{begin} film wiki/{entry['id']} {entry['ticks']}")
        if not entry["awake"]:
            # In the same tick as the move, or the creature would choose one by itself before.
            steps.append(f"{begin + min(map(int, entry['start']), default=0)} gamemode {entry['player']} @a")
        when(entry["start"], begin)
        for i in range(entry["ticks"]):
            steps.append(f"{begin + i} effect clear @a blindness")
            steps.append(f"{begin + i} effect clear @a darkness")
        tick = begin + entry["ticks"] + 2
        when(entry.get("after", {}), tick)
        tick += 2
    step("tick rate 20")
    step("kill @e[type=!player]", 1)
    return ";".join(steps)


def run(*args):
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", *map(str, args)], check=True)


def seconds(entry):
    return entry["ticks"] / 20


def keep(entry, frames):
    """One file of all pictures, from which everything is cut, and a sheet to look at. The pictures are too large to keep."""
    master = OUT / f"{entry['id']}.mkv"
    master.parent.mkdir(parents=True, exist_ok=True)
    run("-framerate", 60, "-i", frames / "%05d.png", "-c:v", "libx264", "-preset", "fast", "-crf", 8, "-pix_fmt", "yuv444p", "-threads", 4, master)
    sheet(entry)
    shutil.rmtree(frames)


def sheet(entry):
    """16 moments, from left to right and from top to bottom."""
    name = OUT / f"{entry['id']}.png"
    every = seconds(entry) / 16
    run("-i", OUT / f"{entry['id']}.mkv", "-vf", f"fps=1/{every}:round=up,scale=480:-1,tile=4x4:padding=4", "-frames:v", 1, name)
    print(f"{name.relative_to(ROOT)}  a picture every {every:.2f} s")


def runs(jobs, rate):
    """The entries in groups that take RUN seconds at most."""
    groups, full = [], RUN + 1
    for entry in jobs:
        takes = entry["ticks"] / rate + SETUP
        if full + takes > RUN:
            groups.append([])
            full = 0
        groups[-1].append(entry)
        full += takes
    return groups


def shoot(options, data, entries):
    OUT.mkdir(parents=True, exist_ok=True)
    jobs = sorted(chosen(entries, options.names), key=lambda e: list(data["arenas"]).index(e["arena"]))
    for group in runs(jobs, options.rate):
        play(options, data, group)


def play(options, data, jobs):
    lines = script(jobs, data, options.rate)
    # The game reads its script only when it has started, which can be long after this. So nobody else may write to it.
    file = OUT / ("dry.txt" if options.dry else f"script-{os.getpid()}.txt")
    file.write_text(lines)
    if options.dry:
        print(f"{len(jobs)} entries, {sum(e['ticks'] for e in jobs) / 20:.0f} s of film, in {file}")
        return
    game, log, folder = film.play(ROOT, "@" + str(file), OUT)
    failed = game.wait() != 0
    file.unlink()
    log.close()
    said = Path(log.name).read_text(errors="replace")
    for line in sorted(set(re.findall(
            r".*(?:Unknown or incomplete|Incorrect argument|No entity was found|Invalid|Could not|not loaded|can.t use that move|error:|\(film\) ).*", said))):
        print(line[:200])
    for entry in jobs:
        frames = folder / "wiki" / entry["id"]
        if len(list(frames.glob("*.png"))) >= entry["ticks"] * 3:
            keep(entry, frames)
        else:
            print(f"{entry['id']} wasn't filmed to its end")
    if failed:
        sys.exit(f"The game failed, see {log.name}")


def sources(entry):
    """What a picture shows, for the wiki to notice when it changes."""
    mobs = "mods/mob-affixes/src/main/resources/assets/slop_mob_affixes"
    code = "mods/mob-affixes/src/main/java/io/github/virtuouz/slop/mobaffixes/behavior"
    java = [f"{code}/{entry['code']}.java#" + entry.get("class", "".join(w.capitalize() for w in entry["name"].split("_")))] if "code" in entry else []
    if "model" not in entry:
        return entry["from"] + java
    model = entry["model"]
    clip = entry.get("animation", entry["name"])
    animations = f"{mobs}/animations/look/{model}.animation.json"
    found = [f"{mobs}/geo/look/{model}.geo.json", f"{mobs}/textures/entity/look/{model}.png", *entry["from"]]
    # The class of a move is called like the move.
    found += java
    if clip in json.loads((ROOT / animations).read_text())["animations"]:
        found.insert(0, f"{animations}#animations/{clip}")
    return found


def describe(entry, **more):
    file = CLIPS / f"{entry['id']}.json"
    file.parent.mkdir(parents=True, exist_ok=True)
    old = json.loads(file.read_text()) if file.exists() else {}
    new = {"still": f"{entry['name']}.webp", "width": WIDTH, "height": HEIGHT, "filmed": "", "from": sources(entry), "fingerprint": "", **more}
    if "video" in old and "video" not in more:
        print(f"{entry['id']}: its clip is older than the picture now. Cut it again too")
    file.write_text(json.dumps(new, indent=2) + "\n")
    subprocess.run(["node", ROOT / "wiki/clips.mjs", "stamp", entry["id"]], check=True)


def picture(entry):
    if "still" not in entry:
        sys.exit(f"{entry['id']}: say in wiki.json at which second its picture is: \"still\"")
    target = CLIPS / f"{entry['id']}.webp"
    target.parent.mkdir(parents=True, exist_ok=True)
    for quality in range(88, 0, -6):
        run("-ss", entry["still"], "-i", OUT / f"{entry['id']}.mkv", "-frames:v", 1, "-c:v", "libwebp", "-quality", quality, "-compression_level", 6, target)
        # Keep the usual quality floor unless the picture exceeds the wiki limit.
        if target.stat().st_size <= (STILL_BYTES if quality > 46 else 60_000):
            return
    sys.exit(f"{entry['id']}: the picture is over 60 KB")


def still(entry):
    picture(entry)
    describe(entry)


def black(video):
    """When a video is all black for a moment, in seconds, or None."""
    done = subprocess.run([film.ffmpeg(), "-hide_banner", "-i", str(video), "-vf", "blackdetect=d=0.03:pix_th=0.06:pic_th=0.97", "-an", "-f", "null", "-"],
                          check=True, capture_output=True, text=True)
    found = re.search(r"black_start:([\d.]+)", done.stderr)
    return found and float(found[1])


def clip(entry):
    """Cuts the parts out, joins them, and draws the end over the beginning."""
    parts = entry.get("clip", [[0, seconds(entry)]])
    parts = parts if isinstance(parts[0], list) else [parts]
    first = parts[0][0]
    # It begins a little late and ends with what was left out, so the last picture is the one before the first.
    parts = [[first + BLEND, parts[0][1]], *parts[1:], [first, first + BLEND]]
    graph, length = [], 0
    for i, (a, b) in enumerate(parts):
        graph.append(f"[0]trim={a}:{b},setpts=PTS-STARTPTS,fps={entry['fps']},format=yuv420p,settb=1/{entry['fps']}[p{i}]")
    joined = "p0"
    for i, (a, b) in enumerate(parts):
        if i:
            graph.append(f"[{joined}][p{i}]xfade=duration={BLEND}:offset={length - BLEND:.3f}[j{i}]")
            joined = f"j{i}"
        length += b - a - (BLEND if i else 0)
    target = OUT / f"{entry['id']}.mp4"
    # Browsers only play 4:2:0, and joining would make it 4:4:4.
    for crf in range(23, 40, 2):
        run("-i", OUT / f"{entry['id']}.mkv", "-filter_complex", ";".join(graph), "-map", f"[{joined}]", "-an", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-preset", "slow",
            "-crf", crf, "-threads", 4, "-movflags", "+faststart", "-map_metadata", -1, target)
        if target.stat().st_size <= entry["bytes"]:
            break
    at = black(target)
    if at is not None:
        target.unlink()
        sys.exit(f"{entry['id']}: the clip is all black {at:.2f} s after its beginning. Find out why and film it again.")
    sum_ = hashlib.sha256(target.read_bytes()).hexdigest()
    # The number in the name keeps a new clip apart from an old one that a published page still shows.
    asset = f"{sum_[:16]}.mp4" if entry.get("secret") else f"{entry['id'].replace('/', '-')}-{sum_[:8]}.mp4"
    media = OUT / "release"
    media.mkdir(exist_ok=True)
    # The entry names the clip before this one, also if its name tells nothing.
    before = CLIPS / f"{entry['id']}.json"
    if before.exists() and "asset" in (old := json.loads(before.read_text())):
        (media / old["asset"]).unlink(missing_ok=True)
    shutil.copy(target, media / asset)
    picture(entry)
    describe(entry, video=f"{entry['name']}.mp4", asset=asset, sha256=sum_)
    print(f"{asset}: {length:.1f} s, {target.stat().st_size / 1e6:.2f} MB")


def main():
    parse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parse.add_argument("what", choices=("list", "film", "sheet", "still", "clip"))
    parse.add_argument("names", nargs="*", default=["*"], help="such as morwenna, morwenna/dance or 'zombie/*/weak'")
    parse.add_argument("--rate", type=int, default=6, help="ticks a second while filming; lower if pictures are doubled")
    parse.add_argument("--dry", action="store_true", help="only write the script for the game")
    options = parse.parse_args()
    data, entries = plan()
    if options.what == "film":
        shoot(options, data, entries)
        return
    for entry in chosen(entries, options.names):
        if options.what == "list":
            has = [n for n, f in (("filmed", OUT / f"{entry['id']}.mkv"), ("picture", CLIPS / f"{entry['id']}.webp")) if f.exists()]
            print(f"{entry['id']:44} {seconds(entry):4.1f} s  {', '.join(has)}")
        else:
            {"sheet": sheet, "still": still, "clip": clip}[options.what](entry)


if __name__ == "__main__":
    main()
