#!/usr/bin/env python3
"""Films moves in the real game: from the front, from the side and through a player's eyes, at full and at a quarter
of the speed, and beside how they were in another commit. docs/animation.md explains it.

  film.py celophane_conduct --old origin/main     a move of moves.json, old above new
  film.py celophane:beam_charge morwenna:phase      single animations of a boss
  film.py zombie_nether_star:cleave                 a move of a mob's boss, as a fight starts it
"""
import argparse
import json
import os
import re
import shlex
import shutil
import struct
import subprocess
import sys
import zlib
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
VIEWS = ("front", "side", "player")
SIZE = 640
GROUND = -60


def ffmpeg():
    found = os.environ.get("FFMPEG") or shutil.which("ffmpeg")
    if not found:
        sys.exit("ffmpeg is missing: install it, or name it in FFMPEG")
    return found


def known(name, moves, places):
    """The move of a name: one of moves.json, or <boss>:<animation>."""
    if name in moves:
        return moves[name]
    boss, _, animation = name.partition(":")
    if boss not in places or not animation:
        sys.exit(f"No move {name}. Known: {', '.join(moves)}, or <{'|'.join(places)}>:<animation>")
    ours, theirs = "mods/bosses/src/main/resources/assets", "mods/mob-affixes/src/main/resources/assets"
    path = places[boss].get("clips", f"{ours}/slop_bosses/animations/entity/{boss}.animation.json")
    clips = json.loads((ROOT / path.replace("{mobs}", f"{theirs}/slop_mob_affixes/animations/look")).read_text())["animations"]
    if animation not in clips:
        sys.exit(f"{boss} has no {animation}. It has {', '.join(clips)}")
    seconds = clips[animation].get("animation_length", 1)
    if "play" in places[boss]:
        return {"boss": boss, "start": {"4": [places[boss]["play"].replace("{move}", animation)]}, "ticks": int(seconds * 20) + 16}
    loops = clips[animation].get("loop") is True
    return {
        "boss": boss,
        "single": True,
        "start": {"4": [f"slop_bosses play {animation}" + (" true" if loops else "")]},
        "ticks": int(seconds * 20) + 16,
        "end": ['slop_bosses play "" false'] if loops else [],
    }


def script(jobs, places, rate, views):
    """The steps of BossShots for one game that films all moves."""
    steps, tick, there = [], 1, None

    def step(line, wait=0):
        nonlocal tick
        steps.append(f"{tick} {line}")
        tick += wait

    for line in ("gamerule sendCommandFeedback false", "gamerule doMobSpawning false", "gamerule mobGriefing false", "gamerule doWeatherCycle false",
                 "hud off", f"gui 1 {SIZE} {SIZE}", "effect give @a minecraft:resistance infinite 9 true"):
        step(line, 1)
    for name, move in jobs:
        place = places.get(move.get("boss"), {}) | {k: move[k] for k in ("height", "stand", "spawn", "setup") if k in move}
        tall, stand = place["height"], place["stand"]
        fill = lambda text: re.sub(r"\{ahead ([\d.]+)(?: (left|right) ([\d.]+))?\}", lambda m:
                                   f"{0.5 + float(m[3] or 0) * (1 if m[2] == 'left' else -1)} {GROUND} {0.5 + float(m[1])}", text)
        # Single animations of one boss are filmed one after the other without spawning it again.
        again = move.get("single") and there == move["boss"]
        there = move["boss"] if move.get("single") else None
        step("tick rate 20", 1)
        if not again:
            step("kill @e[type=!player]", 1)
        for line in move.get("config", []):
            step("config " + line, 1)
        step("time set " + {"night": "18000", "day": "5000"}[move.get("time", "day")], 1)
        step("gamemode creative @a", 1)
        step(f"tp @a 0.5 {GROUND} {0.5 + stand} facing 0.5 {GROUND + tall * 0.55} 0.5", 20)
        spawn = place.get("spawn", f"slop_bosses spawn {move.get('boss')} ~ ~ ~")
        if not again:
            step(f"execute positioned 0.5 {GROUND} 0.5 rotated 180 0 run {spawn}", 110)
        for line in place.get("setup", []):
            step(fill(line), 5)
        for view in views:
            far, at = tall * place.get("back", 1.2) + 1, f"0.5 {GROUND + tall * 0.55} 0.5"
            step({"front": f"view 0.5 {GROUND + tall * 0.5} {0.5 + far} {at}",
                  "side": f"view {0.5 - far} {GROUND + tall * 0.5} 0.5 {at}", "player": "view own",
                  "beside": f"view {0.5 - far * 0.6} {GROUND + tall * 0.12} {0.5 + far * 0.8} {at}"}[view], 10)
            step(f"tick rate {rate}", 3)
            begin = tick
            steps.append(f"{begin} film {name.replace(':', '_')}/{view} {move['ticks']}")
            for when, lines in move["start"].items():
                steps.extend(f"{begin + int(when)} {fill(line)}" for line in lines)
            tick = begin + move["ticks"] + 1
            for line in move.get("end", []):
                step(line, 1)
            step("tick rate 20", move.get("rest", 40))
    step("kill @e[type=!player]", 1)
    return ";".join(steps)


def old_tree(ref):
    """That commit in a folder of its own, with the film tool of this one."""
    trees = Path(os.environ.get("SLOP_FILM_TREES", ROOT / "testbed/build/film/trees"))
    commit = subprocess.check_output(["git", "rev-parse", ref + "^{commit}"], cwd=ROOT, text=True).strip()
    tree = trees / f"film-{commit[:8]}"
    if not tree.exists():
        trees.mkdir(parents=True, exist_ok=True)
        subprocess.run(["git", "worktree", "add", "--detach", str(tree), commit], cwd=ROOT, check=True)
    shutil.rmtree(tree / "testbed/src/client", ignore_errors=True)
    shutil.copytree(ROOT / "testbed/src/client", tree / "testbed/src/client")
    recording = Path("testbed/src/main/java/io/github/virtuouz/slop/testbed/Recording.java")
    (tree / recording).parent.mkdir(parents=True, exist_ok=True)
    for source in (recording, recording.with_name("Duel.java")):
        shutil.copyfile(ROOT / source, tree / source)
    about = tree / "testbed/src/main/resources/fabric.mod.json"
    text = json.loads(about.read_text())
    # Comparisons only copy client mixins. The dedicated duel server stays in the current tree.
    text["mixins"] = [{"config": "slop_testbed.film.mixins.json", "environment": "client"}]
    about.write_text(json.dumps(text, indent=2))
    return tree


def play(tree, steps, out, settings=None):
    """Starts the game of a tree. SLOP_GRADLE may name another way to run Gradle, {tree} being the folder's name. The settings
    are files of the config folder and what is in them, for what a mod only reads as it starts."""
    run = tree / "testbed/run/shots"
    run.mkdir(parents=True, exist_ok=True)
    for old in ("film", "saves", "config"):
        shutil.rmtree(run / old, ignore_errors=True)
    (run / "options.txt").write_text("onboardAccessibility:false\npauseOnLostFocus:false\nrenderDistance:8\n"
                                     "simulationDistance:8\ntutorialStep:none\nmaxFps:260\nenableVsync:false\n"
                                     "guiScale:1\nsoundCategory_master:0.0\nskipMultiplayerWarning:true\n")
    for name, text in (settings or {}).items():
        (run / "config").mkdir(exist_ok=True)
        (run / "config" / name).write_text(text)
    gradle = shlex.split(os.environ.get("SLOP_GRADLE", "./gradlew").replace("{tree}", tree.name))
    log = open(out / f"{tree.name}.log", "w")
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=tree, text=True).strip()
    return subprocess.Popen([*gradle, ":testbed:runBossShots", f"-Pshots={steps}", f"-PfilmCommit={revision}"], cwd=tree, stdout=log,
                            stderr=subprocess.STDOUT), log, run / "film"


# Letters of 5 by 7 pixels, each row a digit of base 32: not every ffmpeg can write text.
LETTERS = dict(zip("ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-:. ", """
EHHVHHH UHUHHHU EHGGGHE UHHHHHU VGUGGGV VGUGGGG EHGNHHF HHVHHHH V44444V 72222IC HIKOKIH GGGGGGV HRLLHHH
HPLJHHH EHHHHHE UHHUGGG EHHHLID UHHUKIH FGGE11U V444444 HHHHHHE HHHHHA4 HHHLLRH HA444AH HA44444 V1248GV
EJLLLPE 4C4444E EH168GV U11E11U 26AIV22 VGU11HE 68GUHHE V124888 EHHEHHE EHHF12C 000V000 0CC0CC0 00000CC
0000000""".split()))


def label(text, width, path):
    """A picture of a strip with a text, twice as large as the letters."""
    rows = [bytearray(b"\x1c\x1c\x20" * width) for _ in range(26)]
    for i, letter in enumerate(text.upper().replace("_", " ")):
        for y, bits in enumerate(LETTERS.get(letter, "0000000")):
            for x in range(5):
                if int(bits, 32) >> (4 - x) & 1:
                    for dy in (0, 1):
                        at = (8 + i * 12 + x * 2) * 3
                        if at + 6 <= width * 3:
                            rows[6 + y * 2 + dy][at:at + 6] = b"\xff" * 6
    chunk = lambda kind, data: struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", width, 26, 8, 2, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(b"".join(b"\0" + r for r in rows))) + chunk(b"IEND", b""))


def recordings(name, takes, out):
    """Keep each take's provenance even when the individual pictures are removed."""
    records = {take: json.loads((folder / "recording.json").read_text()) for take, folder in takes.items()
               if (folder / "recording.json").exists()}
    for suffix, fps in (("", 60), ("_quarter", 15)):
        (out / f"{name}{suffix}.mp4.json").write_text(json.dumps({"playback_fps": fps, "takes": records}, indent=2))


def cut(name, rows, views, out):
    """The clips of one move from its pictures: old above new, the views side by side. And a sheet of single frames."""
    made, graph, inputs, strips = [], [], [], []
    # One view alone needs no title, and can be used as it is.
    top = 26 if len(rows) * len(views) > 1 else 0
    count = min(len(list((folder / view).glob("*.png"))) for _, folder in rows for view in views)
    for title, folder in rows:
        cells = []
        for view in views:
            i = len(inputs)
            strip = out / f"{name}.{i}.png"
            label(f"{title} {view}", SIZE, strip)
            strips.append(strip)
            inputs.append(["-framerate", "60", "-i", str(folder / view / "%05d.png"), "-i", str(strip)])
            graph.append(f"[{2 * i}]scale={SIZE}:{SIZE},pad={SIZE}:{SIZE + top}:0:{top}[a{i}];"
                         f"[a{i}][{2 * i + 1}]overlay=0:{top - 26}[v{i}]")
            cells.append(f"[v{i}]")
        graph.append("".join(cells) + (f"hstack={len(cells)}" if len(cells) > 1 else "null") + f"[r{len(made)}]")
        made.append(f"[r{len(made)}]")
    whole = ";".join(graph) + ";" + "".join(made) + (f"vstack={len(made)}" if len(made) > 1 else "null")
    film = ["-c:v", "libx264", "-crf", "20", "-pix_fmt", "yuv420p"]
    every = max(1, count // 12)
    for suffix, tail, options in (
            (".mp4", "", ["-frames:v", str(count), *film]),
            ("_quarter.mp4", ",setpts=4*PTS", ["-r", "15", "-frames:v", str(count), *film]),
            ("_sheet.png", f",select='not(mod(n,{every}))',scale=iw/2:-1,tile=3x4:padding=6", ["-frames:v", "1"])):
        subprocess.run([ffmpeg(), "-y", "-loglevel", "error", *[a for i in inputs for a in i], "-filter_complex",
                        whole + tail, *options, str(out / (name + suffix))], check=True)
        print(out / (name + suffix))
    recordings(name, {f"{title}/{view}": folder / view for title, folder in rows for view in views}, out)
    for strip in strips:
        strip.unlink()


def main():
    known_moves = json.loads((HERE / "moves.json").read_text())
    moves, places = known_moves["moves"], known_moves["bosses"]
    parse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parse.add_argument("moves", nargs="+")
    parse.add_argument("--old", help="a commit to film the same in, such as origin/main")
    parse.add_argument("--views", default=",".join(VIEWS), help="of front, side, player and beside, which is a little from the side")
    parse.add_argument("--rate", type=int, default=5, help="ticks a second while filming; lower if frames are doubled")
    parse.add_argument("--out", type=Path, default=ROOT / "testbed/build/film")
    options = parse.parse_args()
    ffmpeg()
    views = options.views.split(",")
    out = options.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    jobs = [(name, known(name, moves, places)) for name in options.moves]
    games = [("new", ROOT, jobs)]
    if options.old:
        games.insert(0, ("old", old_tree(options.old), [(name, move | move.get("old", {})) for name, move in jobs]))
    running = [(title, *play(tree, script(list_, places, options.rate, views), out)) for title, tree, list_ in games]
    rows = []
    for title, game, log, folder in running:
        failed = game.wait() != 0
        log.close()
        said = Path(log.name).read_text(errors="replace")
        for line in sorted(set(re.findall(
                r".*(?:Unknown or incomplete|Incorrect argument|No entity was found|can.t use that move|error:|\(film\) ).*", said))):
            print(f"{title}: {line[:200]}")
        if failed:
            sys.exit(f"The {title} game failed, see {log.name}")
        kept = out / "frames" / title
        for name, _ in jobs:
            name = name.replace(":", "_")
            shutil.rmtree(kept / name, ignore_errors=True)
            shutil.copytree(folder / name, kept / name)
        rows.append((title, kept))
    for name, _ in jobs:
        name = name.replace(":", "_")
        cut(name, [(title, kept / name) for title, kept in rows], views, out)


if __name__ == "__main__":
    main()
