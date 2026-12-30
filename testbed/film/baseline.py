#!/usr/bin/env python3
"""Write BossShots commands for the combat baseline, then archive the live takes. See baseline/index.md."""
import argparse
import json
import math
import shutil
import subprocess
from pathlib import Path

import combat
import film

OUT = combat.ROOT / "build/review/baseline"
FRAMES = combat.ROOT / "testbed/run/shots/film/baseline"
STAND = combat.read(combat.HERE / "combat.json")
RATE = 4
PLAIN = '{"trail":0,"stop":0,"sparks":0,"shake":0,"reactions":0}'
# Attack commands from film start. The ultra follows coulter.shots, including the directed finish.
CASES = {
    "ultra": ("ultra", 200, [8, 37, 67, 102, 140]),
    "sword": ("sword_rare", 74, [6, 16, 29]),
    "shield": ("sword_rare", 74, [6, 16, 29]),
    "roll": ("sword_rare", 62, [16]),
    "hammer": ("hammer", 86, [6, 33]),
    "pair": ("sword_rare", 100, [6, 19, 32, 45, 58]),
    "daggers": ("dagger", 84, [6, 16, 26, 36, 46]),
    "aveline": ("sword_rare", 124, [12, 22, 35, 72, 82, 95]),
}


def takes(rate):
    for name, (item, length, attacks) in CASES.items():
        move = STAND["moves"][item]
        main = move["main"]
        off = {"pair": main, "daggers": main, "shield": "minecraft:shield"}.get(name, "air")
        keys = []
        if name == "ultra":
            keys.append((140, "forward", 3))
        if name == "roll":
            keys.extend([(4, "forward", 4), (6, "slop_combat.roll", 1)])
        keys.extend((t, "attack", 1) for t in attacks)
        far = {"aveline": 1.65, "roll": 1.4}.get(name, move.get("far", 1))
        cameras = {"behind": combat.camera("shoulder", far), "side": combat.camera("side", far)}
        if name == "ultra":
            # Keep the tip in view at the top of the fourth swing.
            cameras["side"] = "follow -4.9 1.85 0.45 0 1.75 0.45"
        if name in ("ultra", "sword"):
            cameras["own"] = "view own"
        for state in ("off", "on"):
            for view, camera in cameras.items():
                take = dict(main=main, off=off, camera=camera, keys=sorted(keys),
                            ticks=length, weight=move["class"], rate=rate)
                yield f"{name}/{state}/{view}", take
                if name == "ultra" and state == "off" and view == "side":
                    yield "ultra/off/free", take


def script(batch):
    steps = []
    tick = 1

    def step(command, wait=0):
        nonlocal tick
        steps.append(f"{tick} {command}")
        tick += wait

    for command in ("gamerule sendCommandFeedback false", "gamerule announceAdvancements false",
                    "gamerule doMobSpawning false", "gamerule doMobLoot false", "difficulty normal",
                    "gamerule doDaylightCycle false", "time set 5000", "weather clear", "steady",
                    'config slop_mob_affixes {"enabled":false}', 'config slop_titles {"cards":false}',
                    "gui 1 854 480", "gamemode survival @a", "effect give @a resistance infinite 9 true",
                    "tp @a 0 -60 0 0 0"):
        step(command, 1)
    for z in range(-10, 20):
        step(f"fill -12 -61 {z} 12 -61 {z} {'smooth_stone' if z % 2 else 'polished_andesite'}")
    tick += 20
    for path, take in batch.items():
        name, effects, view = path.split("/")
        step("tick rate 20", 1)
        step("tp @e[type=!player] 0 -60 -40", 1)
        step("kill @e[type=!player]", 1)
        step("config slop_combat_client " + ("{}" if effects == "on" else PLAIN))
        step("item replace entity @a weapon.mainhand with air")
        step("item replace entity @a weapon.offhand with air")
        step("tp @a 0 -60 0 0 0", 8)
        step("item replace entity @a weapon.mainhand with " + take["main"])
        step("item replace entity @a weapon.offhand with " + take["off"])
        step("hud on" if view == "own" else "hud off")
        step(take["camera"], 32)
        if name == "aveline":
            step("slop_bosses spawn aveline 0 -60 2.5")
            step("tp @e[type=slop_bosses:aveline] 0 -60 2.5 180 0", 1)
        elif view != "free":
            step(f"summon husk 0 -60 {5 if name == 'roll' else 2} {combat.HUSK}")
        step(f"tick rate {take['rate']}", 5)
        step(f"film baseline/{path} {take['ticks']}")
        for delay, key, hold in take["keys"]:
            steps.append(f"{tick + delay} press key.{key} {hold}")
        tick += take["ticks"] + 3
    step("tick rate 20", 1)
    step("config slop_combat_client {}")
    step("config slop_titles {}")
    step("kill @e[type=!player]", 2)
    return ";".join(steps)


def plan(file, names, rate):
    file.parent.mkdir(parents=True, exist_ok=True)
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=combat.ROOT, text=True).strip()
    batch = {}
    for name in names:
        chosen = {path: take for path, take in takes(rate) if path == name or path.startswith(name + "/")}
        if not chosen:
            raise ValueError(f"No take matches {name}")
        batch.update(chosen)
    file.write_text(script(batch) + "\n")
    file.with_suffix(".json").write_text(json.dumps(dict(commit=commit, takes=batch), indent=2))


def nodes(ticks, side):
    """First observed tick of each run. A new run can repeat a node."""
    runs = []
    last = None
    for tick in ticks:
        if tick["side"] != side:
            continue
        if "node" in tick and (not last or last.get("node") != tick["node"] or last["age"] > tick["age"]):
            runs.append([tick["tick"], tick["node"]])
        last = tick
    return runs


def measures(folder, name, take):
    trace = combat.measure.Trace((folder / "trace.jsonl").read_text().splitlines())
    ticks = [json.loads(row) for row in (folder / "ticks.jsonl").read_text().splitlines()]
    runs = {side: nodes(ticks, side) for side in ("client", "server")}
    pictures = [row.get("pictures", 0) for row in trace.frames]
    if sum(pictures) != take["ticks"] * 3:
        raise ValueError(f"Incomplete trace in {folder}")
    # Aveline's death can outlast the reset, forty blocks behind the stand.
    # Use the nearest mob at film start for both the damage events and the torso.
    start = trace.frames[0]
    targets = sorted(start["targets"], key=lambda mob: math.dist(start["at"], mob["at"]))
    target = targets[0]["id"] if targets else None
    start["targets"] = targets
    trace.targets = [target] if targets else []
    hits = combat.measure.blows(trace, len(trace.hurts))
    first = next(t for t, key, _ in take["keys"] if key == "attack")
    hands = ["right"] * len(hits)
    if name in ("pair", "daggers"):
        hands = ["right", "left", "right", "left", "both"]
    if take["camera"] == "view own":
        details = combat.measure.own(trace, hits, first)
        rows = [combat.own_part(b) for b in details]
        whole = {}
    else:
        details, whole = combat.measure.body(trace, hits, first, hands)
        rows = [combat.flat(b, None) | {"hand": b["hand"], "way": b["way"]} for b in details]
        if "alike" in whole:
            whole["alike"] = len(whole["alike"])
    limits = STAND["bar"][take["weight"]]
    profile = {"ultra": "slop_weapons:ultra_greatsword", "hammer": "slop_combat:hammer",
               "daggers": "slop_combat:dagger"}.get(name, "slop_combat:sword")
    return dict(profile_inferred_from_loadout=profile, observed_nodes=runs, target=target, damage=trace.hurts,
                doubled=sum(max(0, n - 1) for n in pictures), hits=hits, blows=rows, details=details, whole=whole,
                bar=limits, outside_bar=combat.judge(rows, whole, limits))


def archive(file):
    batch = combat.read(file.with_suffix(".json"))
    if file.read_text().strip() != script(batch["takes"]):
        raise ValueError("The shots and their input record disagree")
    for path, take in batch["takes"].items():
        source = FRAMES / path
        dest = OUT / path
        if (source / "trace.jsonl").stat().st_mtime < file.stat().st_mtime:
            raise ValueError(f"Trace predates the plan for {path}")
        dest.mkdir(parents=True, exist_ok=True)
        data = measures(source, path.split("/")[0], take)
        count = take["ticks"] * 3
        if sorted(p.name for p in source.glob("?????.png")) != [f"{i:05d}.png" for i in range(count)]:
            raise ValueError(f"Expected {count} pictures in {source}")
        subprocess.run([film.ffmpeg(), "-v", "error", "-xerror", "-y", "-framerate", "60",
                        "-i", source / "%05d.png", "-threads", "3", "-c:v", "libx264", "-crf", "16",
                        "-pix_fmt", "yuv420p", "-movflags", "+faststart", dest / "film.mp4"], check=True)
        for trace in source.glob("*.jsonl"):
            shutil.copyfile(trace, dest / trace.name)
        record = dict(commit=batch["commit"], take=path, fps=60, **take, **data)
        (dest / "record.json").write_text(json.dumps(record, indent=2, allow_nan=False) + "\n")
        print(path, data["observed_nodes"]["server"], data["hits"], data["doubled"], flush=True)
    shutil.copyfile(combat.HERE / "baseline/index.md", OUT / "index.md")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["plan", "archive"])
    parser.add_argument("file", type=Path)
    parser.add_argument("names", nargs="*", help=", ".join(CASES))
    parser.add_argument("--rate", type=int, default=RATE)
    args = parser.parse_args()
    if args.action == "plan":
        plan(args.file, args.names or CASES, args.rate)
    else:
        archive(args.file)


if __name__ == "__main__":
    main()
