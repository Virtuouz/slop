#!/usr/bin/env python3
"""The stand for combat moves: films a combo in the real game, always the same way, and measures it against the bar in
docs/combat-bar.md.

  combat.py sword pair          films, a picture sheet and a table for each
  combat.py sword --quick       only the side and the own view, against somebody who stands there
  combat.py sword --data        only the table, from the move's files and without the game
  combat.py sword --again       the table and films once more from what was filmed last
  combat.py mine --moves f.json also knows the moves of that file, written like combat.json
  combat.py --bar               the bar as docs/combat-bar.md has it

combat.json has the moves and the bar. The README beside it explains both.
"""
import argparse
import json
import math
import os
import re
import shlex
import shutil
import subprocess
import sys
from pathlib import Path

import combat_measure as measure
from contact_rows import contact_rows
import film

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
WIDE, HIGH = 854, 480
GROUND = -60
LEAD = 6
TAIL = 20
# What is filmed against whom. Every view against the one who stands, and of the others only what they are for.
TAKES = ["stand/own", "stand/shoulder", "stand/side", "stand/front", "walk/own", "walk/side", "group/shoulder", "group/front"]
QUICK = ["stand/own", "stand/side"]
# Eye and what it looks at, from the player's feet: to the left, up and forward. The right hand is nearer to the side view.
VIEWS = {"shoulder": "-1.3 2.1 -2.3 0.1 1.05 1.6", "side": "-3.4 1.3 0.8 0 1.0 0.8", "front": "3.1 1.5 2.9 0 1.0 0.5"}
# Where the targets stand, and how far the walking one goes back in a tick.
TARGETS = {"stand": [(0, 2)], "walk": [(0, 2)], "group": [(0, 2), (1.5, 1.6), (-1.5, 1.6)]}
RETREAT = 0.11
HUSK = ("{NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[180f,0f],Health:1000f,attributes:[{id:\"minecraft:generic.max_health\",base:1000.0d},"
        "{id:\"minecraft:generic.knockback_resistance\",base:1.0d}],"
        # Or a zombie would burn by day.
        "ArmorItems:[{},{},{},{id:\"minecraft:stone_button\"}]}")


def read(path):
    return json.loads(Path(path).read_text())


def combo(move):
    """When each blow of the light combo begins and hits, in ticks from the first, and how long it takes."""
    if "presses" in move:
        presses, hits = move["presses"], move["hits"]
        if len(presses) != len(hits):
            # A continuous move can strike several times from one press.
            presses = [max(p for p in presses if p <= h) for h in hits]
        return with_hands([{"press": p, "hit": h} for p, h in zip(presses, hits)], move), move["length"]
    light = read(ROOT / move["moveset"])["light"]
    if "off" in move:
        light = [light[0], light[0], light[1], light[1], light[2 % len(light)]]
    at, out = 0, []
    for attack in light:
        length = attack["duration"] * 20 / move["speed"]
        hit = min(attack.get("hit_ticks", 200), round(attack["hit_at"] * length))
        out.append({"press": max(0, math.floor(at) - 1), "hit": math.ceil(at - 1e-6) + hit})
        at += length
    return with_hands(out, move), at


def with_hands(blows, move):
    """Which hand strikes. The two of a pair take turns, and both end the combo, unless the move says something else."""
    usual = ["right", "left"] * (len(blows) // 2) + ["both"] if "off" in move else ["right"] * len(blows)
    return [blow | {"hand": hand} for blow, hand in zip(blows, move.get("hands", usual))]


def camera(view, far):
    """A long weapon needs more room: the camera goes back from what it looks at."""
    n = [float(x) for x in VIEWS[view].split()]
    eye = [n[i + 3] + (n[i] - n[i + 3]) * far for i in range(3)]
    return "follow " + " ".join(f"{x:.2f}" for x in [*eye, *n[3:]])


def script(jobs, takes, rate):
    """The steps of BossShots for one game that films all moves."""
    steps, tick = [], 1

    def step(line, wait=0):
        nonlocal tick
        steps.append(f"{tick} {line}")
        tick += wait

    packs = sorted({m["datapack"] for _, m in jobs if "datapack" in m})
    if packs:
        step("packs " + ",".join("file/" + Path(p).name for p in packs))
    for line in ("gamerule sendCommandFeedback false", "gamerule doMobLoot false", "gamerule doDaylightCycle false", "gamerule doWeatherCycle false",
                 "gamerule announceAdvancements false",
                 "time set 5000", "weather clear", "steady", 'config slop_mob_affixes {"enabled":false}', f"gui 1 {WIDE} {HIGH}", "gamemode survival @a", "effect give @a resistance infinite 9 true",
                 f"tp @a 0.0 {GROUND} 0.0 0 0"):
        step(line, 1)
    # Stripes show whether a foot stands or slides.
    for z in range(-6, 46):
        step(f"fill -12 {GROUND - 1} {z} 12 {GROUND - 1} {z} {'smooth_stone' if z % 2 else 'polished_andesite'}")
    tick += 1
    shown = None
    for name, move in jobs:
        blows, length = combo(move)
        ticks = math.ceil(LEAD + length + TAIL)
        for line in move.get("setup", []):
            step(line, 1)
        if move.get("resourcepack") != shown:
            if shown:
                step(f"pack {Path(shown).name} off", 80)
            shown = move.get("resourcepack")
            if shown:
                step(f"pack {Path(shown).name} on", 80)
        for take in takes:
            whom, view = take.split("/")
            step("tick rate 20", 1)
            # Far away, or the smoke would still hang around the next one.
            step("tp @e[type=!player] 0 -60 -40", 1)
            step("kill @e[type=!player]", 1)
            for hand in ("mainhand", "offhand"):
                step(f"item replace entity @a weapon.{hand} with air")
            step(f"tp @a 0.0 {GROUND} 0.0 0 0", 6)
            step(f"item replace entity @a weapon.mainhand with {move['main']}")
            step(f"item replace entity @a weapon.offhand with {move.get('off', 'air')}", 1)
            for x, z in TARGETS[whom]:
                step(f"summon {move.get('target', 'husk')} {x:.1f} {GROUND} {z:.1f} {HUSK}")
            step("hud on" if view == "own" else "hud off")
            step("view own" if view == "own" else camera(view, move.get("far", 1)), 30)
            step(f"tick rate {rate}", 4)
            begin = tick
            step(f"film {name}/{take} {ticks}")
            for press in move.get("presses", [b["press"] for b in blows]):
                steps.append(f"{begin + LEAD + press} press key.attack {move.get('hold', 1)}")
            if whom == "walk":
                step("hold forward 1")
                for i in range(ticks):
                    steps.append(f"{begin + i} execute as @e[type={move.get('target', 'husk')}] at @s run tp @s ~ ~ ~{RETREAT} 180 0")
            tick = begin + ticks + 1
            step("hold forward 0", 2)
    step("tick rate 20", 1)
    step("kill @e[type=!player]", 1)
    return ";".join(steps)


def play(tree, jobs, takes, rate, out):
    """Films all jobs in one game and brings the frames and traces here."""
    run = tree / "testbed/run/shots"
    for kind, folder in (("datapack", "datapacks"), ("resourcepack", "resourcepacks")):
        for _, move in jobs:
            if kind in move:
                to = run / folder / Path(move[kind]).name
                shutil.rmtree(to, ignore_errors=True)
                shutil.copytree(move[kind], to)
    steps = out / "combat.shots"
    steps.write_text(script(jobs, takes, rate))
    game, log, folder = film.play(tree, f"@{steps}", out, {"slop_titles.json": '{"cards":false}'})
    failed = game.wait() != 0
    log.close()
    said = Path(log.name).read_text(errors="replace")
    for line in sorted(set(re.findall(r".*(?:Unknown or incomplete|Incorrect argument|error:|Ignoring|[1-9]\d* of them doubled).*", said))):
        print(line[:220])
    if failed:
        sys.exit(f"The game failed, see {log.name}")
    for name, _ in jobs:
        kept = out / "frames" / name
        shutil.rmtree(kept, ignore_errors=True)
        kept.parent.mkdir(parents=True, exist_ok=True)
        shutil.move(folder / name, kept)
        traces(out, name, takes, kept)
    shutil.rmtree(folder, ignore_errors=True)


def traces(out, name, takes, frames):
    for take in takes:
        to = out / "traces" / name / (take.replace("/", "_") + ".jsonl")
        to.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(frames / take / "trace.jsonl", to)
        info = frames / take / "recording.json"
        if info.exists():
            shutil.copyfile(info, to.with_suffix(".json"))


def data(jobs, out):
    """Traces from the files alone, for the moves whose files say all."""
    known = []
    for name, move in jobs:
        to = out / "traces" / name / "data.jsonl"
        if "profile" in move:
            length = move["length"]
            inputs = move.get("inputs") or [{"tick": LEAD + t, "input": "light"} for t in move["presses"]]
            packs = {key: str(Path(move[key]).resolve()) for key in ("datapack", "resourcepack") if key in move}
            options = {key: move[key] for key in ("version", "off_scale") if key in move}
            known.append({**packs, **options, "profile": move["profile"], "main": move["main"], "inputs": inputs, "ticks": math.ceil(LEAD + length + TAIL),
                          "fixture": move.get("fixture", {}), "speed": move["speed"], "scale": move.get("scale", 1), "out": str(to)})
            continue
        if "animation" not in move:
            to.unlink(missing_ok=True)
            print(f"{name}: nothing is drawn for it, so only a film can measure it")
            continue
        known.append({"moveset": str(ROOT / move["moveset"]), "animation": str(ROOT / move["animation"]), "pair": "off" in move,
                      "speed": move["speed"], "length": move["length_out"], "own_length": move["length_own"], "out": str(to)})
    if not known:
        return
    file = out / "samples.json"
    file.write_text(json.dumps({"jobs": known}))
    gradle = shlex.split(os.environ.get("SLOP_GRADLE", "./gradlew").replace("{tree}", ROOT.name))
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip()
    done = subprocess.run([*gradle, ":testbed:moveSamples", f"-Pjobs={file}", f"-PfilmCommit={commit}", "-q"], cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if done.returncode:
        sys.exit(done.stdout[-3000:])


# How a table shows a measure: what it is called, its unit and digits.
ROWS = {
    "gap": ("From the last hit", 1), "gather": ("Gathering", 1), "strike": ("Edge is fast for", 1), "rest": ("Weapon rests between hits", 1),
    "contact": ("Edge arrives before (−) or after the server's hit", 1), "miss": ("Edge misses the body by, px", 1),
    "meets": ("Meets the body with, 0 grip to 1 tip", 2),
    "hips": ("Hips turn, °", 0), "chest": ("Chest turns, °", 0), "lead_hips": ("Hips fastest before the edge", 1),
    "lead_chest": ("Chest fastest before the edge", 1), "lead_hand": ("Hand fastest before the edge", 1),
    "hip_drop": ("Hips sink, px", 1), "head_drop": ("Head sinks, px", 1), "lean": ("Lean at the hit, °", 0), "step": ("Foot goes, px", 1),
    "contact_slide": ("Standing foot slides at the hit, px", 1), "slide": ("Worst foot slides, px", 1), "jump": ("Worst jump in one picture, px", 1),
    "wrist_own": ("Wrist, own view, °", 0), "wrist": ("Wrist, seen by others, °", 0), "elbow": ("Elbow from the breastbone, px", 1),
    "stray": ("Elbow strays, own view, blocks", 2), "jump_own": ("Worst jump in one picture, own view, px", 1), "unseen": ("Weapon out of the own view", 1), "cover": ("Weapon over the crosshair, not striking", 1),
    "uneven": ("Longest gap by the shortest", 2), "levels": ("Hip height between blows, px", 1), "alike": ("Blows that look alike", 0),
    "home": ("Last hit to rest", 1)}


def flat(blow, seen):
    """One blow's measures by the names of the bar."""
    out = {k: blow.get(k) for k in ("gap", "gather", "strike", "rest", "contact", "miss", "meets", "hip_drop", "head_drop", "lean", "step", "contact_slide",
                                   "slide", "jump", "wrist", "elbow")}
    out.update(hips=blow["range"]["hips"], chest=blow["range"]["chest"], lead_hips=blow["leads"]["hips"], lead_chest=blow["leads"]["chest"],
               lead_hand=blow["leads"]["hand"])
    out.update(own_part(seen))
    return out


def own_part(seen):
    return {"wrist_own": seen["wrist"], "stray": seen["stray"], "unseen": seen["unseen"], "cover": seen["cover"], "jump_own": seen["jump"]} if seen else {}


def off(value, limits):
    """How far a number is outside of its limits, where 1 is as far as the limit itself is wide or large."""
    if value is None or limits is None:
        return 0
    low, high = limits
    scale = (high - low) if low is not None and high is not None else abs(high if low is None else low)
    past = max(low - value if low is not None else 0, value - high if high is not None else 0)
    return max(0, past) / max(scale, 0.5)


def judge(rows, whole, bar):
    """Every number that misses the bar, the furthest first."""
    out = [(off(row.get(key), limits), key, i + 1, row.get(key)) for i, row in enumerate(rows) for key, limits in bar.items()
           if key not in whole]
    out += [(off(whole[key], bar[key]), key, None, whole[key]) for key in bar if whole.get(key) is not None]
    return sorted((o for o in out if o[0] > 0.02), key=lambda o: -o[0])


def contacts(trace, expected=None):
    """Keep all victims and occurrences. Only an independent expectation can establish completeness."""
    if expected is not None:
        return contact_rows(trace, [tuple(pair) for pair in expected])
    return trace.hurts


def hit_times(trace):
    return sorted(row["t"] for row in trace.hurts if trace.targets and row["hurt"] == trace.targets[0])


def strikes(events):
    """One row per active blow, including those with no contact in the sampled interval."""
    rows = {}
    for event in events:
        if "visit" not in event:
            continue
        if event["event"] == "STRIKE":
            key = event["visit"], event["name"]
            rows[key] = {"visit": key[0], "blow": key[1], "t": event["t"], "contacts": []}
        elif event["event"] == "CONTACT":
            rows[event["visit"], event["blow"]]["contacts"].append(event)
    return list(rows.values())


def stationary_blade(trace):
    for key in ("right_tip", "left_tip"):
        relative = {tuple(round(x - y, 5) for x, y in zip(frame["body"][key], frame["at"]))
                    for frame in trace.frames if key in frame["body"]}
        if len(relative) > 1:
            return False
    return True


def verdict(name, move, out, bar, data_only=False):
    """The table of one move, from all takes there are of it."""
    folder = out / "traces" / name
    found = {f.stem: measure.Trace(f.read_text().splitlines()) for f in sorted(folder.glob("data.jsonl" if data_only else "*.jsonl"))}
    if not found:
        return None
    lines = [f"# {name} ({move['class']})", ""]
    result = {"move": name, "class": move["class"], "takes": {}}
    for whom in ("data", "stand", "walk"):
        body_from = found.get("data") if whom == "data" else next((found[f"{whom}_{v}"] for v in ("side", "front", "shoulder") if f"{whom}_{v}" in found), None)
        own_from = found.get("data") if whom == "data" else found.get(f"{whom}_own")
        if not body_from and not own_from:
            continue
        trace = body_from or own_from
        expected = move.get("expected_contacts", {}).get(whom)
        if whom == "data" and body_from.events:
            events = [e for e in trace.events if e["event"] == "CONTACT"]
            if expected is None:
                expected = [(e["hurt"], e["t"]) for e in events]
            blows = [{"hand": "left" if e["side"] == "OFF" else "right"} for e in events]
            hits = [e["t"] for e in events]
            press = next(e["t"] for e in body_from.events if e["event"] == "NODE")
        else:
            blows, _ = combo(move)
            press = LEAD
            hits = hit_times(trace)
        seen_hits = hits if whom == "data" else hit_times(own_from) if own_from else []
        raw = contacts(trace, expected)
        # Server-only fixtures can have a stationary blade and no measurable swing.
        stationary = body_from and hits and stationary_blade(body_from)
        body, whole = measure.body(body_from, hits, press, [b["hand"] for b in blows]) if body_from and not stationary else ([], {})
        seen = measure.own(own_from, seen_hits, press) if own_from else []
        count = max(len(body), len(seen))
        rows = [flat(body[i], seen[i] if i < len(seen) else None) if i < len(body) else own_part(seen[i]) for i in range(count)]
        whole["alike"] = len(whole.get("alike", [])) if body else None
        limits = dict(bar[move["class"]])
        if whom == "data" and not body_from.events:
            limits.pop("contact", None)
            limits.pop("miss", None)
            limits.pop("meets", None)
        if whom == "walk":
            # Whoever walks takes steps, and the target isn't always at the same distance.
            for key in ("slide", "contact_slide", "step", "miss", "meets", "contact", "hip_drop", "head_drop", "levels", "alike"):
                limits.pop(key, None)
        said = judge(rows, whole, limits)
        result["takes"][whom] = {"contacts": raw, "blows": body, "own": seen, "whole": whole, "misses": said}
        title = {"data": "From its files", "stand": "In the game, against one who stands", "walk": "In the game, both walking"}[whom]
        lines += [f"## {title}", ""]
        if stationary:
            lines += ["Stationary blade. Swing measures unavailable.", ""]
        if whom == "data" and body_from.events:
            result["takes"][whom]["events"] = [{k: v for k, v in e.items() if k != "recording"} for e in body_from.events]
            result["takes"][whom]["recording"] = body_from.recording
            active = strikes(body_from.events)
            if active:
                result["takes"][whom]["strikes"] = active
                lines += ["| Visit | Blow | Active from | Contacts (victim at tick) |", "|---:|---|---:|---|"]
                for strike in active:
                    met = ", ".join(f"{e['hurt']} at {e['t']:g}" for e in strike["contacts"])
                    lines.append(f"| {strike['visit']} | {strike['blow']} | {strike['t']:g} | {met or '–'} |")
                lines.append("")
            lines += [" · ".join(f"{e['t']:.2f} {e['event']} {e.get('blow', e.get('name', ''))}".rstrip()
                                for e in body_from.events if e["event"] != "INPUT"), ""]
            for e in body_from.events:
                if "reason" in e:
                    detail = f" (unsupported {e['unsupported']})" if "unsupported" in e else ""
                    lines.append(f"- {e['t']:g} {e.get('input', 'auto')} {e.get('context', '')} — {e['reason']} "
                                 f"{e.get('target', '')} {e.get('entry', '')}".rstrip() + detail)
            lines.append("")
        elif len(hits) < len(blows):
            lines += [f"**The server counted {len(hits)} of {len(blows)} blows.**", ""]
        if not count:
            continue
        lines += ["| | " + " | ".join(str(i + 1) for i in range(count)) + " | Bar |", "|---|" + "---:|" * (count + 1)]
        if body:
            lines.append("| Hand and way | " + " | ".join(f"{b['hand']}, {b['way']}" for b in body) + " | |")
        for key, (words, digits) in ROWS.items():
            if key in whole:
                values = [whole[key]] + [None] * (count - 1)
            else:
                values = [row.get(key) for row in rows]
            if all(v is None for v in values) and key != "contact":
                continue
            cells = []
            for v in values:
                text = "–" if v is None else f"{v:.{digits}f}"
                cells.append(f"**{text}**" if off(v, limits.get(key)) > 0.02 else text)
            lines.append(f"| {words} | " + " | ".join(cells) + f" | {limit(bar[move['class']].get(key)) if key in limits else ''} |")
        lines.append("")
        if said:
            lines += ["Furthest from the bar: " + "; ".join(
                f"{ROWS[key][0][0].lower()}{ROWS[key][0][1:]}{f' in blow {i}' if i else ''} ({value:.{ROWS[key][1]}f})" for _, key, i, value in said[:5]) + ".", ""]
    text = "\n".join(lines)
    (out / f"{name}.md").write_text(text)
    (out / f"{name}.json").write_text(json.dumps(result, indent=1))
    return text, result


def limit(limits):
    if limits is None:
        return ""
    low, high = limits
    return f"{low:g} to {high:g}" if low is not None and high is not None else f"at most {high:g}" if low is None else f"at least {low:g}"


def bar_table(known):
    """The bar for docs/combat-bar.md, so that the page and the tool never differ."""
    bar, why = known["bar"], known["why"]
    lines = ["| | Light | Middle | Heavy | Why |", "|---|---:|---:|---:|---|"]
    for key in ROWS:
        if key in bar["light"]:
            lines.append(f"| {ROWS[key][0]} | " + " | ".join(limit(bar[c].get(key)) for c in ("light", "middle", "heavy")) + f" | {why.get(key, '')} |")
    return "\n".join(lines)


def grid(inputs, takes, tail, options, to):
    """The views of one kind of target beside each other, two in a row."""
    args, graph, cells = [], [], []
    for i, (folder, text) in enumerate(inputs):
        strip = to.with_name(f"{to.stem}.{i}.strip.png")
        film.label(text, WIDE, strip)
        args += ["-framerate", "60", "-i", str(folder / "%05d.png"), "-i", str(strip)]
        graph.append(f"[{2 * i}]scale={WIDE}:{HIGH},pad={WIDE}:{HIGH + 26}:0:26[a{i}];[a{i}][{2 * i + 1}]overlay=0:0[v{i}]")
        cells.append(f"[v{i}]")
    n = len(cells)
    places = "|".join(f"{(i % 2) * WIDE}_{(i // 2) * (HIGH + 26)}" for i in range(n))
    graph.append("".join(cells) + (f"xstack=inputs={n}:layout={places}:fill=black" if n > 1 else "null") + tail)
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", *args, "-filter_complex", ";".join(graph), *options, str(to)], check=True)
    for i in range(n):
        to.with_name(f"{to.stem}.{i}.strip.png").unlink()


def films(name, takes, out):
    """At full speed and at a quarter: first against the one who stands, then the others."""
    parts = []
    for i in range(0, len(takes), 4):
        part = out / f"{name}.part{i}.mp4"
        inputs = [(out / "frames" / name / take, f"{name} {take.replace('/', ' ')}") for take in takes[i:i + 4]]
        pad = "" if len(inputs) > 2 or len(takes) <= 2 else f",pad={2 * WIDE}:{2 * (HIGH + 26)}"
        grid(inputs, takes, pad, ["-c:v", "libx264", "-crf", "20", "-pix_fmt", "yuv420p"], part)
        parts.append(part)
    several = out / f"{name}.parts.txt"
    several.write_text("".join(f"file '{p}'\n" for p in parts))
    whole = out / f"{name}.mp4"
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(several), "-c", "copy", str(whole)], check=True)
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", "-i", str(whole), "-vf", "setpts=4*PTS", "-r", "15", "-c:v", "libx264", "-crf", "20",
                    "-pix_fmt", "yuv420p", str(out / f"{name}_quarter.mp4")], check=True)
    film.recordings(name, {take: out / "frames" / name / take for take in takes}, out)
    for part in [*parts, several]:
        part.unlink()


def sheet(name, takes, out, result):
    """A row for each blow: wound back, passing whom it hits and two ticks later, from the side and in the own view."""
    stand = result["takes"].get("stand")
    views = [t for t in ("stand/side", "stand/front", "stand/own") if t in takes]
    if not stand or not stand["blows"]:
        return
    wide, args, cells = 320, [], []
    for i, blow in enumerate(stand["blows"]):
        for take in views:
            folder = out / "frames" / name / take
            last = len(list(folder.glob("*.png"))) - 1
            for t in (blow["begins"] - 1, blow["passes"], blow["passes"] + 2):
                args += ["-i", str(folder / f"{max(0, min(last, round(t * 3))):05d}.png")]
                near = "" if take == "stand/own" else "crop=iw*0.72:ih*0.72:iw*0.14:ih*0.12,"
                cells.append(f"[{len(cells)}]{near}scale={wide}:{wide * HIGH // WIDE}[c{len(cells)}]")
    each, high = 3 * len(views), wide * HIGH // WIDE
    places = "|".join(f"{(i % each) * (wide + 4)}_{(i // each) * (high + 4)}" for i in range(len(cells)))
    names = "".join(f"[c{i}]" for i in range(len(cells)))
    subprocess.run([film.ffmpeg(), "-y", "-loglevel", "error", *args, "-filter_complex",
                    ";".join(cells) + f";{names}xstack=inputs={len(cells)}:layout={places}:fill=black", "-frames:v", "1", str(out / f"{name}_sheet.png")], check=True)


def main():
    known = read(HERE / "combat.json")
    parse = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parse.add_argument("names", nargs="*", metavar="move")
    how = parse.add_mutually_exclusive_group()
    how.add_argument("--data", action="store_true", help="measure from the files, without the game")
    how.add_argument("--again", action="store_true", help="measure what was filmed before once more")
    parse.add_argument("--quick", action="store_true", help="two takes instead of eight")
    parse.add_argument("--takes", help="which, such as stand/side,group/front")
    parse.add_argument("--moves", type=Path, help="a file with more moves")
    parse.add_argument("--commit", help="film them as they are in this commit")
    parse.add_argument("--rate", type=int, default=5, help="ticks a second while filming; lower if pictures are doubled")
    parse.add_argument("--keep", action="store_true", help="keep the single pictures, some 100 MB a take")
    parse.add_argument("--out", type=Path, default=ROOT / "testbed/build/film/combat")
    parse.add_argument("--bar", action="store_true", help="print the bar")
    options = parse.parse_args()
    if options.bar:
        print(bar_table(known))
        return
    moves = known["moves"] | (read(options.moves)["moves"] if options.moves else {})
    for name in options.names:
        if name not in moves:
            sys.exit(f"No move {name}. Known: {', '.join(moves)}")
    if not options.names:
        sys.exit(f"Which move? Known: {', '.join(moves)}")
    jobs = [(name, moves[name]) for name in options.names]
    out = options.out.resolve()
    out.mkdir(parents=True, exist_ok=True)
    takes = options.takes.split(",") if options.takes else QUICK if options.quick else TAKES
    for take in takes:
        if take.split("/")[0] not in TARGETS or take.split("/")[1] not in (*VIEWS, "own"):
            sys.exit(f"No take {take}: {', '.join(TARGETS)} / own, {', '.join(VIEWS)}")
    if options.data:
        data(jobs, out)
    elif not options.again:
        film.ffmpeg()
        for name, _ in jobs:
            for old in (out / "traces" / name).glob("*_*.jsonl"):
                old.unlink()
        play(film.old_tree(options.commit) if options.commit else ROOT, jobs, takes, options.rate, out)
    for name, move in jobs:
        said = verdict(name, move, out, known["bar"], options.data)
        if not said:
            continue
        print(said[0])
        frames = out / "frames" / name
        if frames.exists() and not options.data:
            filmed = [t for t in takes if (frames / t).exists()]
            films(name, filmed, out)
            sheet(name, filmed, out, said[1])
            if not options.keep:
                shutil.rmtree(frames)
            print(f"{out / name}.mp4, _quarter.mp4 and _sheet.png")


if __name__ == "__main__":
    main()
