#!/usr/bin/env python3
"""Measures every animation of every boss and mob and writes docs/animation-table.md. The verdicts of those who looked
are in verdicts.json. A move without one is judged by the numbers alone, by judge() below, and the table says so.

  measure.py                   the whole table
  measure.py celophane phase   prints the numbers of the clips whose model and name contain these words
  measure.py --flow celophane hand_left lightning_wave_left lightning_lift_left ...
                               how fast one bone moves through clips that follow each other: where it nearly stops, and
                               whether its speed jumps from one clip to the next. (Not what the game adds to a clip.)
"""
import fnmatch
import json
import math
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent.parent
STEP = 0.05
# Not a boss or mob anyone meets: stand-ins, further things in an arena, and the first models of the minibosses, which the
# looks of Netherite and Nether Star have replaced.
SKIPPED = {"placeholder", "placeholder_mirror", "morwenna_hand", "morwenna_pool", "archsummoner", "bone_sovereign", "gravelord",
           "hexmother", "silk_tyrant", "void_herald", "walking_cataclysm"}
# Bones that carry light, sparks or damage, or only tell the game something: they may jump, and say nothing about the body.
LOOSE = ("glow", "aim_", "spark", "extra_", "light", "mote", "orb", "flame", "ripple", "ring", "particle", "star", "shard", "crack")


def turn(x, y, z):
    """The turn of a bone, as GeckoLib does it: about x, then y, then z, the first two the other way round."""
    a, b, c = (math.radians(v) for v in (-x, -y, z))
    ca, sa, cb, sb, cc, sc = math.cos(a), math.sin(a), math.cos(b), math.sin(b), math.cos(c), math.sin(c)
    return ((cc * cb, cc * sb * sa - sc * ca, cc * sb * ca + sc * sa),
            (sc * cb, sc * sb * sa + cc * ca, sc * sb * ca - cc * sa), (-sb, cb * sa, cb * ca))


def times(a, b):
    return tuple(tuple(sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)) for i in range(3))


def on(m, v):
    return [sum(m[i][k] * v[k] for k in range(3)) for i in range(3)]


def keys(channel):
    """[time, value] of a channel, or None if it is worked out by the game."""
    if isinstance(channel, dict) and "vector" in channel:
        channel = {"0": channel}
    if not isinstance(channel, dict):
        channel = {"0": channel}
    out = []
    for at, value in channel.items():
        if isinstance(value, dict):
            value = value.get("vector", value.get("post", value.get("pre")))
            value = value.get("vector") if isinstance(value, dict) else value
        value = value if isinstance(value, list) else [value] * 3
        if not all(isinstance(v, (int, float)) for v in value):
            return None
        out.append((float(at), value))
    return sorted(out)


def sample(track, t):
    before = track[0]
    for key in track:
        if key[0] > t:
            share = (t - before[0]) / (key[0] - before[0]) if key[0] > before[0] and t > before[0] else 0
            return [a + (b - a) * share for a, b in zip(before[1], key[1])]
        before = key
    return before[1]


class Model:
    def __init__(self, geo):
        self.bones = json.loads(geo.read_text())["minecraft:geometry"][0]["bones"]
        self.at = {b["name"]: b for b in self.bones}
        self.kids = {b.get("parent") for b in self.bones}
        ys = [y for b in self.bones for c in b.get("cubes", []) if not b["name"].startswith(LOOSE)
              for y in (c["origin"][1], c["origin"][1] + c["size"][1])]
        self.height = max(8, max(ys) - max(0, min(ys)))
        self.order, done = [], set()
        while len(self.order) < len(self.bones):
            for b in self.bones:
                if b["name"] not in done and (b.get("parent") not in self.at or b["parent"] in done):
                    self.order.append(b)
                    done.add(b["name"])

    def pose(self, tracks, t):
        """Where the pivots are."""
        world, out = {}, {}
        for b in self.order:
            pivot = b.get("pivot", [0, 0, 0])
            pivot = [-pivot[0], pivot[1], pivot[2]]
            ch = tracks.get(b["name"], {})
            r = [a + c for a, c in zip(b.get("rotation", [0, 0, 0]), sample(ch["rotation"], t) if "rotation" in ch else (0, 0, 0))]
            p = sample(ch["position"], t) if "position" in ch else (0, 0, 0)
            up, base, moved = world.get(b.get("parent"), (((1, 0, 0), (0, 1, 0), (0, 0, 1)), [0, 0, 0], [0, 0, 0]))
            here = [pivot[0] - base[0] - p[0], pivot[1] - base[1] + p[1], pivot[2] - base[2] + p[2]]
            place = [a + c for a, c in zip(on(up, here), moved)]
            world[b["name"]] = (times(up, turn(*r)) if any(r) else up, pivot, place)
            out[b["name"]] = place
        return out


def tracks_of(clip):
    out = {}
    for bone, channels in clip.get("bones", {}).items():
        found = {c: keys(v) for c, v in channels.items() if c in ("rotation", "position", "scale")}
        out[bone] = {c: k for c, k in found.items() if k}
    return out


def range_of(track):
    return max(max(k[1][i] for k in track) - min(k[1][i] for k in track) for i in range(3))


def measure(model, name, clip, idle):
    tracks, length = tracks_of(clip), float(clip.get("animation_length", 0) or 0)
    length = length or max((k[-1][0] for ch in tracks.values() for k in ch.values()), default=0)
    moving = [b for b, ch in tracks.items() if any(range_of(k) > {"rotation": 1, "position": .3, "scale": .02}[c] for c, k in ch.items())]
    body = [b for b in model.at if not b.startswith(LOOSE)]
    n = max(1, round(length / STEP))
    poses = [model.pose(tracks, length * i / n) for i in range(n + 1)]
    speeds = [max((math.dist(a[b], c[b]) for b in body), default=0) / (length / n) / model.height if length else 0
              for a, c in zip(poses, poses[1:])] or [0]
    top = max(speeds)
    peak = speeds.index(top) * length / n
    busy = [i for i, v in enumerate(speeds) if v > top * .08] or [0]
    first, last = busy[0] * length / n, (busy[-1] + 1) * length / n
    # when each bone sets off: how far the first and the last of them are apart
    starts = []
    for b in moving:
        turns = tracks[b].get("rotation")
        if b in body and turns and range_of(turns) > 4:
            begin, whole = turns[0][1], range_of(turns)
            starts.append(next((k[0] for k in turns if max(abs(a - c) for a, c in zip(k[1], begin)) > whole * .1), 0))
    starts.sort()
    spread = starts[int(len(starts) * .9)] - starts[int(len(starts) * .1)] if len(starts) > 3 else 0
    standing = tracks_of(idle) if idle else {}
    gap = lambda pose, still: max((math.dist(pose[b], still[b]) for b in body), default=0) / model.height
    still = model.pose(standing, 0)
    dropped = [b for b, ch in standing.items() if b not in tracks and "rotation" in ch and range_of(ch["rotation"]) > 3]
    return {"clip": name, "length": round(length, 2), "loop": clip.get("loop") is True, "holds": clip.get("loop") == "hold_on_last_frame",
            "bones": len(moving), "all": len(body), "pace": round(top, 2), "ready": round(max(0, peak - first), 2), "after": round(max(0, last - peak), 2),
            "spread": round(spread, 2), "out": round(gap(poses[0], still), 3), "home": round(gap(poses[-1], still), 3), "dropped": len(dropped),
            "height": round(model.height / 16, 1)}


# The least seconds for a move, for its echo and between the first and the last bone to set off, by height in blocks.
LEAST = ((3, .9, .3, .1), (5, 1.2, .4, .15), (12, 1.6, .6, .2), (99, 3, .9, .3))
FLINCH = ("hurt", "_hit")
# Parts of a longer move: they needn't come home by themselves.
PART = ("start", "end", "_in", "_out", "_down", "raise", "_first", "_pass", "charge", "ambush", "rise", "sink", "collapse", "rebuild",
        "stone", "eye_", "pose_", "spawn", "appear", "vanish", "return", "break", "takeoff", "land", "relight", "cocoon", "change",
        "price_paid", "revive", "death", "burnt", "swell", "broken", "farewell", "open", "arrival", "dash")
VERDICTS = {"fine": "Fine", "touch": "Touch up", "anew": "Make anew"}


def judge(c, height):
    """What the numbers say: a verdict and why. They can't see whether a movement is beautiful or fits its boss."""
    name, wrong = c["clip"], []
    _, least, echo, spread = next(row for row in LEAST if height < row[0])
    if c["loop"]:
        if name.startswith("idle") and c["bones"] < 6 and c["all"] > 12:
            wrong.append(f"only {c['bones']} bones move while it stands")
        if abs(c["home"] - c["out"]) > .012:
            wrong.append("jumps where the loop begins again")
        return ("touch" if wrong else "fine"), wrong
    if any(f in name for f in FLINCH):
        if height >= 5 and c["length"] < .6 and c["pace"] > .6:
            wrong.append(f"a jerk of {c['length']} s for {height:g} blocks")
        return ("touch" if wrong else "fine"), wrong
    part = any(p in name for p in PART)
    if c["length"] < (least * .6 if part else least) and "death" not in name:
        wrong.append(f"short for {height:g} blocks")
    if not part and c["after"] < echo:
        wrong.append("no echo")
    if c["bones"] > 6 and c["spread"] < spread:
        wrong.append("all bones set off at once")
    if not part and not c["holds"] and c["home"] > .06:
        wrong.append("doesn't come home")
    return ("fine", "touch", "touch", "anew", "anew")[len(wrong)], wrong


def write(measured):
    seen = json.loads((HERE / "verdicts.json").read_text())
    heights = {k: v["height"] for k, v in json.loads((HERE / "moves.json").read_text())["bosses"].items()}
    count, rows, unused = {}, [], {(b, m) for b, moves in seen["moves"].items() for m in moves}
    for name, clips in measured.items():
        if not clips:
            continue
        height = heights.get(name, clips[0]["height"])
        told = seen["moves"].get(name, {})
        rows += ["", f"## {name.replace('_', ' ').capitalize()}", "", f"{height:g} blocks tall."]
        if name in seen["about"]:
            rows[-1] += " " + seen["about"][name]
        rows += ["", "| Move | Length | Before, after | Bones | Pace | Spread | Left out | Verdict | From | Why |",
                 "| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |"]
        for c in clips:
            match = next((m for m in told if fnmatch.fnmatchcase(c["clip"], m)), None)
            if match:
                unused.discard((name, match))
                verdict, basis, why = told[match]
            else:
                verdict, why = judge(c, height)
                basis, why = "numbers", ", ".join(why)
            count[verdict, basis] = count.get((verdict, basis), 0) + 1
            parts = "loop" if c["loop"] else f"{c['ready']:g}, {c['after']:g}"
            rows.append(f"| `{c['clip']}` | {c['length']:g} s | {parts} | {c['bones']} of {c['all']} | {c['pace']:g} | {c['spread']:g} s | "
                        f"{c['dropped'] or ''} | {VERDICTS[verdict]} | {basis} | {why} |")
    if unused:
        sys.exit(f"verdicts.json names moves that don't exist: {sorted(unused)}")
    head = seen["head"] + ["", "| Verdict | Seen on film | From numbers only |", "| --- | --- | --- |"]
    head += [f"| {VERDICTS[v]} | {count.get((v, 'film'), 0)} | {count.get((v, 'numbers'), 0)} |" for v in VERDICTS]
    (ROOT / "docs/animation-table.md").write_text("\n".join(head + rows) + "\n")


def files():
    bosses = ROOT / "mods/bosses/src/main/resources/assets/slop_bosses"
    mobs = ROOT / "mods/mob-affixes/src/main/resources/assets/slop_mob_affixes"
    for base, group in ((bosses, "entity"), (mobs, "look"), (mobs, "entity")):
        for path in sorted((base / "animations" / group).rglob("*.animation.json")):
            name = path.name.removesuffix(".animation.json")
            geo = next(iter((base / "geo").rglob(name + ".geo.json")), None)
            if name not in SKIPPED:
                yield name, path, geo


def one(job):
    name, path, geo = job
    clips = json.loads(path.read_text())["animations"]
    if geo is None:
        return name, None
    model = Model(geo)
    stand = lambda clip: clips.get("idle_" + clip[-1]) or clips.get("idle") or clips.get("idle_0")
    return name, [measure(model, clip.split(".")[-1], data, stand(clip)) for clip, data in clips.items()]


def flow(name, bone, clips):
    _, path, geo = next(j for j in files() if j[0] == name)
    every, model, step = json.loads(path.read_text())["animations"], Model(geo), .025
    ways, starts = [], []
    for clip in clips:
        tracks, n = tracks_of(every[clip]), round(every[clip]["animation_length"] / step)
        places = [model.pose(tracks, step * i)[bone] for i in range(n + 1)]
        starts.append(len(ways))
        ways += [[(b - a) / step / model.height for a, b in zip(*pair)] for pair in zip(places, places[1:])]
    speeds = [math.hypot(*w) for w in ways]
    for clip, first, end in zip(clips, starts, starts[1:] + [len(ways)]):
        part = speeds[first:end]
        low = part.index(min(part))
        jump = f", {math.dist(ways[first - 1], ways[first]):.2f} apart from the clip before" if first else ""
        print(f"{clip}: {min(part):.2f} at {low * step:.2f} s to {max(part):.2f} at {part.index(max(part)) * step:.2f} s, "
              f"in body heights a second{jump}")
        print("  " + " ".join(f"{v:.2f}" for v in part[::4]))


def main():
    words = sys.argv[1:]
    if words[:1] == ["--flow"]:
        return flow(words[1], words[2], words[3:])
    jobs = [j for j in files() if not words or words[0] in j[0]]
    with ProcessPoolExecutor() as pool:
        measured = dict(pool.map(one, jobs))
    if words:
        for name, clips in measured.items():
            for c in clips or []:
                if all(w in c["clip"] for w in words[1:]):
                    print(name, c)
        return
    write(measured)


if __name__ == "__main__":
    main()
