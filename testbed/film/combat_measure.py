"""What a combo's trace says, in the numbers of docs/combat-bar.md. A trace is written by Trace.java while a film is made,
or by MoveSamples.java from a move's files without the game. combat.py calls this.

Lengths are in pixels of the player's model, 32 of which are a player's height, and times in ticks of 50 ms.
"""
import json
import math

PIXEL = 0.9375 / 16
STEP = 0.1
SIDES = ("right", "left")
# A weapon strikes while its tip has more than this part of the blow's highest speed.
STRIKING = 0.5
# A foot stands while a corner of its sole is this near to the floor.
STANDS = 0.7
# Slower than this, in pixels a tick, a tip seems to stand.
RESTS = 2
VIEW = math.tan(math.radians(35)), math.tan(math.radians(35)) * 16 / 9


def sub(a, b):
    return [x - y for x, y in zip(a, b)]


def add(a, b, much=1):
    return [x + y * much for x, y in zip(a, b)]


def dot(a, b):
    return sum(x * y for x, y in zip(a, b))


def size(a):
    return math.sqrt(dot(a, a))


def angle(a, b):
    return math.degrees(math.acos(max(-1, min(1, dot(a, b) / (size(a) * size(b) or 1)))))


def mean(points):
    return [sum(p) / len(points) for p in zip(*points)]


class Trace:
    """Everything at any time: straight lines between the frames, as the game draws them between its ticks."""

    def __init__(self, lines):
        frames, self.hurts, self.events, self.recording = [], [], [], {}
        for line in lines:
            line = json.loads(line) if isinstance(line, str) else line
            if "recording" in line:
                self.recording = line["recording"]
            if "event" in line:
                self.events.append(line)
                if "hurt" not in line:
                    continue
            if "hurt" in line:
                self.hurts.append(line)
            elif not frames or line["t"] > frames[-1]["t"] + 1e-6:
                frames.append(line)
        if len(frames) < 3:
            raise ValueError("The trace has no frames")
        self.frames = frames
        self.start, self.end = frames[0]["t"], frames[-1]["t"]
        self.steps = int((self.end - self.start) / STEP)
        self.targets = [t["id"] for t in frames[len(frames) // 2]["targets"]]

    def times(self):
        return [self.start + i * STEP for i in range(self.steps)]

    def index(self, t):
        return max(0, min(self.steps - 1, round((t - self.start) / STEP)))

    def track(self, get):
        """get(frame) at every step, None where a frame has nothing."""
        out, j = [], 0
        for t in self.times():
            while j + 2 < len(self.frames) and self.frames[j + 1]["t"] <= t:
                j += 1
            a, b = self.frames[j], self.frames[j + 1]
            p, q = get(a), get(b)
            if p is None or q is None:
                out.append(None)
                continue
            s = max(0, min(1, (t - a["t"]) / (b["t"] - a["t"])))
            out.append([x + (y - x) * s for x, y in zip(p, q)])
        return out

    def points(self, part, name):
        track = self.track(lambda f: f.get(part, {}).get(name))
        return track if any(p is not None for p in track) else None

    def target(self, wanted):
        return self.track(lambda f: next((t["at"] for t in f["targets"] if t["id"] == wanted), None))


def speeds(track, per=1.0):
    """Units a tick, over a third of a tick, which is one picture of the film."""
    n = len(track)
    out = []
    for i in range(n):
        a, b = track[max(0, i - 2)], track[min(n - 1, i + 2)]
        steps = min(n - 1, i + 2) - max(0, i - 2)
        out.append(0 if a is None or b is None or not steps else size(sub(b, a)) / (steps * STEP) / per)
    return out


def turned(lefts, rights):
    """How far a pair of shoulders or hips is turned about the upright, in degrees, without jumps at a whole turn."""
    out = []
    for a, b in zip(lefts, rights):
        d = math.degrees(math.atan2(a[2] - b[2], a[0] - b[0]))
        out.append([d if not out else out[-1][0] + (d - out[-1][0] + 180) % 360 - 180])
    return out


def blows(trace, expected):
    """When the server struck: hits of the first target, those of both hands as one."""
    first = trace.targets[0] if trace.targets else None
    hits = []
    for t in sorted(h["t"] for h in trace.hurts if h["hurt"] == first):
        if not hits or t - hits[-1] > 3:
            hits.append(t)
    return hits[:expected]


def enters(a, b, low, high):
    """How far along the line from a to b lies its first point in a box, or None."""
    near, far = 0.0, 1.0
    for i in range(3):
        d = b[i] - a[i]
        if abs(d) < 1e-9:
            if not low[i] <= a[i] <= high[i]:
                return None
            continue
        p, q = sorted(((low[i] - a[i]) / d, (high[i] - a[i]) / d))
        near, far = max(near, p), min(far, q)
    return near if near <= far else None


def gap(a, b, low, high):
    """How far a line stays away from a box, roughly: at 16 places of it."""
    return min(size([max(l - x, 0, x - h) for x, l, h in zip(add(a, sub(b, a), i / 15), low, high)]) for i in range(16))


def beside(a, b, at):
    """How far a blade points past somebody's middle, seen from above, in degrees."""
    turn = math.degrees(math.atan2(b[0] - a[0], b[2] - a[2]) - math.atan2(at[0] - a[0], at[2] - a[2]))
    return abs((turn + 180) % 360 - 180)


def torso(at, height):
    """What one sees of somebody who is hit, a player's or a zombie's trunk, legs and head, and not the wider hitbox."""
    scale = height / 1.95
    return [at[0] - 4 * PIXEL * scale, at[1], at[2] - 2 * PIXEL * scale], [at[0] + 4 * PIXEL * scale, at[1] + 32 * PIXEL * scale,
                                                                            at[2] + 2 * PIXEL * scale]


def heading(v):
    """The way an edge goes, for somebody who looks along z: 0 to the right, 90 up."""
    return math.degrees(math.atan2(v[1], -v[0])) % 360


def named(v):
    if abs(v[2]) > 1.6 * math.hypot(v[0], v[1]):
        return "thrust" if v[2] > 0 else "back"
    names = "right", "up right", "up", "up left", "left", "down left", "down", "down right"
    return names[round(heading(v) / 45) % 8]


def slide(corners, floor, a, b):
    """How far a foot goes over the floor while it stands on it, in pixels."""
    far = 0
    for i in range(a, b):
        steps = [math.hypot(c[i + 1][0] - c[i][0], c[i + 1][2] - c[i][2]) for c in corners
                 if c[i][1] - floor < STANDS * PIXEL and c[i + 1][1] - floor < STANDS * PIXEL]
        far += min(steps, default=0)
    return far / PIXEL


def body(trace, hits, press, hands=()):
    """What others see: one dictionary for each blow, and one for the whole. The hands say which one strikes each."""
    if not trace.points("body", "right_fist"):
        return [], {}
    p = {name: trace.points("body", name) for side in SIDES for name in
         [f"{side}_{part}" for part in ("shoulder", "elbow", "fist", "hip", "knee", "grip", "tip", "sole0", "sole1", "sole2", "sole3")]}
    crown, neck, at = trace.points("body", "crown"), trace.points("body", "neck"), trace.track(lambda f: f["at"])
    armed = [s for s in SIDES if p[s + "_tip"]]
    hips = [mean((a, b)) for a, b in zip(p["left_hip"], p["right_hip"])]
    here = {name: [sub(x, y) for x, y in zip(track, at)] for name, track in p.items() if track}
    middle = [sub(x, y) for x, y in zip(hips, at)]
    hip_turn, chest_turn = turned(p["left_hip"], p["right_hip"]), turned(p["left_shoulder"], p["right_shoulder"])
    tips = {s: speeds(here[s + "_tip"], PIXEL) for s in armed}
    floor = min(c[1] for s in SIDES for i in range(4) for c in p[f"{s}_sole{i}"][:trace.index(press)] or [[0, 0, 0]])
    # The model of somebody who stands straight.
    stands = floor + 32 * PIXEL, floor + 12 * PIXEL
    goal = trace.target(trace.targets[0]) if trace.targets else None
    tall = trace.frames[0]["targets"][0]["height"] if trace.targets else 1.95
    out = []
    for n, hit in enumerate(hits):
        before = hits[n - 1] if n else press
        after = hits[n + 1] if n + 1 < len(hits) else min(hit + 12, trace.end - 0.5)
        # What the picture shows counts, which may be a little before the server's word: when the edge is nearest to whom
        # it hits.
        a, b = trace.index(hit - 2.5), trace.index(hit + 1)
        nearest, peaks = {}, {}
        for s in armed:
            nearest[s] = trace.index(hit)
            if goal:
                inside = lambda i: enters(p[s + "_grip"][i], p[s + "_tip"][i], *torso(goal[i], tall)) is not None
                through = [i for i in range(a, b + 1) if inside(i)]
                if not through:
                    # The box that the server strikes is wider, so a blade may be seen to arrive only now.
                    through = [i for i in range(b + 1, trace.index(hit + 3) + 1) if inside(i)][:1]
                if through:
                    nearest[s] = max(through, key=lambda i: tips[s][i])
                else:
                    away = {i: gap(p[s + "_grip"][i], p[s + "_tip"][i], *torso(goal[i], tall)) for i in range(a, b + 1)}
                    nearest[s] = min((i for i in away if away[i] < min(away.values()) + 2 * PIXEL),
                                     key=lambda i: beside(p[s + "_grip"][i], p[s + "_tip"][i], goal[i]))
            peaks[s] = max(range(max(0, nearest[s] - 10), min(trace.steps, nearest[s] + 9)), key=lambda i: tips[s][i])
        strikes = hands[n] if n < len(hands) else "both"
        both = [s for s in armed if strikes in (s, "both")] or armed
        main = max(both, key=lambda s: tips[s][nearest[s]])
        top, peak, h = tips[main][peaks[main]], peaks[main], nearest[main]
        first = peak
        while first > 0 and tips[main][first - 1] > STRIKING * top:
            first -= 1
        slows = peak
        while slows < trace.steps - 1 and tips[main][slows + 1] > STRIKING * top:
            slows += 1
        last = max(i for i in range(peak, min(trace.steps, peak + 40)) if tips[main][i] > STRIKING * top)
        t = lambda i: trace.start + i * STEP
        blow = {"hit": hit, "gap": hit - before if n else None, "hand": "both" if len(both) > 1 else main, "begins": t(first), "ends": t(last),
                "passes": t(h), "strike": t(slows) - t(first), "gather": t(first) - out[-1]["ends"] if n else None, "top": top, "peak": t(peak) - t(h)}
        # From the ground up: when is each fastest, and when does it set off, before the edge is fastest.
        window = range(max(0, trace.index(max(before, t(first) - 5))), min(trace.steps, peak + int(2 / STEP)))
        chain = {"hips": [x / STEP for x in rates(hip_turn)], "chest": [x / STEP for x in rates(chest_turn)],
                 "shoulder": speeds([sub(x, y) for x, y in zip(here[main + "_shoulder"], middle)], PIXEL),
                 "hand": speeds(here[main + "_fist"], PIXEL)}
        blow["leads"], blow["starts"], blow["range"] = {}, {}, {}
        for name, speed in chain.items():
            best = max(window, key=lambda i: speed[i])
            begin = best
            while begin > window[0] and speed[begin - 1] > 0.25 * speed[best]:
                begin -= 1
            blow["leads"][name], blow["starts"][name] = (peak - best) * STEP, (peak - begin) * STEP
        span = range(trace.index(before if n else press), trace.index(min(hit + 3, after)) + 1)
        for name, track in (("hips", hip_turn), ("chest", chest_turn)):
            blow["range"][name] = max(track[i][0] for i in span) - min(track[i][0] for i in span)
        for name, track in (("shoulder", here[main + "_shoulder"]), ("hand", here[main + "_fist"]), ("tip", here[main + "_tip"])):
            blow["range"][name] = sum(size(sub(track[i + 1], track[i])) for i in span[:-1]) / PIXEL
        # How low the body gets around the blow, and how far it leans.
        near = range(trace.index(hit - 3), trace.index(min(hit + 4, after)) + 1)
        blow["head_drop"] = (stands[0] - min(crown[i][1] for i in near)) / PIXEL
        blow["hip_drop"] = (stands[1] - min(hips[i][1] for i in near)) / PIXEL
        blow["height"] = (stands[1] - hips[h][1]) / PIXEL
        blow["lean"] = angle(sub(neck[h], hips[h]), [0, 1, 0])
        blow["knee"] = max(angle(sub(p[s + "_knee"][i], p[s + "_hip"][i]), sub(mean([p[f"{s}_sole{k}"][i] for k in range(4)]),
                                                                              p[s + "_knee"][i])) for s in SIDES for i in near)
        # Feet over the floor of the world, so that a pushed body doesn't take them along.
        from_, to = trace.index(before + (3 if n else 0)), trace.index(min(hit + 3, after))
        feet = {s: [p[f"{s}_sole{i}"] for i in range(4)] for s in SIDES}
        blow["contact_slide"] = min(slide(feet[s], floor, trace.index(hit - 1), trace.index(hit + 2)) for s in SIDES)
        blow["slide"] = max(slide(feet[s], floor, from_, to) for s in SIDES)
        blow["step"] = max(size(sub(p[f"{s}_sole0"][to], p[f"{s}_sole0"][from_])) for s in SIDES) / PIXEL
        blow["travel"] = size(sub(at[trace.index(after)], at[trace.index(before)]))
        # A joint that is somewhere else at once. The strike itself and the stop at the hit may be as sudden as they like.
        jump, spot = 0, None
        for name in [s + x for s in SIDES for x in ("_fist", "_elbow", "_knee", "_hip", "_shoulder")] + [s + "_tip" for s in armed]:
            for i in range(trace.index(before + 3 if n else press), trace.index(t(first) - 1)):
                much = leap(here[name], i)
                if name.endswith("_tip"):
                    much /= 2
                if much > jump:
                    jump, spot = much, (name, t(i))
        blow["jump"], blow["jump_at"] = jump, spot
        # The arm that others see.
        ends = trace.index(min(t(last), after))
        blow["wrist"], blow["wrist_at"] = 0, None
        blow["elbow"], blow["elbow_at"] = 99, None
        whole = range(trace.index(before if n else press), trace.index(after))
        for s in armed:
            for i in whole:
                forearm, blade = sub(p[s + "_fist"][i], p[s + "_elbow"][i]), sub(p[s + "_tip"][i], p[s + "_grip"][i])
                tilt = abs(angle(forearm, blade) - 90)
                if tilt > blow["wrist"]:
                    blow["wrist"], blow["wrist_at"] = tilt, t(i)
        for s in SIDES:
            for i in whole:
                out_ = sub(p[s + "_shoulder"][i], neck[i])
                across = sub(p["right_shoulder"][i], p["left_shoulder"][i])
                own = dot(sub(p[s + "_elbow"][i], neck[i]), across) / size(across) / PIXEL * (1 if s == "right" else -1)
                if own < blow["elbow"]:
                    blow["elbow"], blow["elbow_at"] = own, (s, t(i))
        # Does the edge pass through whom the server hurts, and when?
        if goal:
            # Hit creatures are where their box is; what one sees of them stands in the middle of it.
            inside, close = None, None
            for i in range(max(0, min(first, h)), min(trace.steps, h + 10)):
                low, high = torso(goal[i], tall)
                for s in both:
                    if enters(p[s + "_grip"][i], p[s + "_tip"][i], low, high) is not None and inside is None:
                        inside = t(i)
                    away = gap(p[s + "_grip"][i], p[s + "_tip"][i], low, high) / PIXEL
                    if close is None or away < close:
                        close = away
            blow["contact"] = (t(h) if inside is None else inside) - hit
            blow["miss"] = 0 if inside is not None else close
            where = enters(p[main + "_grip"][h], p[main + "_tip"][h], *torso(goal[h], tall))
            blow["meets"] = where
        # The way of the edge as it passes whom it hits.
        way = sub(here[main + "_tip"][min(trace.steps - 1, h + 4)], here[main + "_tip"][max(0, h - 4)])
        blow["way"], blow["heading"] = named(way), heading(way) if named(way) not in ("thrust", "back") else None
        blow["at_height"] = here[main + "_tip"][h][1] / PIXEL
        # Between two blows a weapon slows down, but never stops.
        if n:
            between = range(trace.index(before), trace.index(hit) + 1)
            still = longest = 0
            for i in between:
                still = still + 1 if max(tips[s][i] for s in armed) < RESTS else 0
                longest = max(longest, still)
            blow["rest"] = longest * STEP
        out.append(blow)
    whole = {"stands": floor, "lead": sum(b["travel"] for b in out)}
    if len(hits) > 0:
        lowest = min(range(len(out)), key=lambda i: -out[i]["hip_drop"])
        whole["levels"] = max(b["height"] for b in out) - min(b["height"] for b in out)
        whole["lowest"] = lowest + 1
        gaps = [b["gap"] for b in out if b["gap"]]
        whole["uneven"] = max(gaps) / min(gaps) if len(gaps) > 1 else None
        alike = []
        for i, one in enumerate(out):
            for j in range(i):
                other = out[j]
                if one["way"] == other["way"] and abs(one["at_height"] - other["at_height"]) < 5 and abs(one["height"] - other["height"]) < 2 \
                        and one["hand"] == other["hand"]:
                    alike.append((j + 1, i + 1))
        whole["alike"] = alike
        # Until nothing moves faster than breathing does.
        i = trace.steps - 1
        while i > trace.index(hits[-1]) and max(tips[s][i] for s in armed) < 1.5:
            i -= 1
        whole["home"] = trace.start + i * STEP - hits[-1]
    return out, whole


def rates(track):
    """How fast a turn is, over a third of a tick, in degrees for each step."""
    n = len(track)
    return [abs(track[min(n - 1, i + 2)][0] - track[max(0, i - 2)][0]) / max(1, min(n - 1, i + 2) - max(0, i - 2)) for i in range(n)]


def leap(track, i, picture=3):
    """How much further something goes in one picture of the film than in those before and after it, in pixels."""
    if i < picture or i + 2 * picture >= len(track):
        return 0
    way = [size(sub(track[i + k + picture], track[i + k])) for k in (-picture, 0, picture)]
    return (way[1] - max(way[0], way[2])) / PIXEL


def kept(track):
    out, last = [], next(at for at in track if at)
    for at in track:
        last = at or last
        out.append(last)
    return out


def own(trace, hits, press):
    """What the player sees: the tilt in the fist, elbows, and whether the weapon is to be seen at all."""
    fists = {s: trace.points("own", s + "_fist") for s in SIDES}
    arms = {s: trace.points("own", s + "_forearm") for s in SIDES}
    grips = {s: trace.points("own", s + "_grip") for s in SIDES}
    tips = {s: trace.points("own", s + "_tip") for s in SIDES}
    armed = [s for s in SIDES if tips[s]]
    if not armed:
        return []
    # Out of the hand it isn't drawn there. Where it isn't known it stays where it was.
    whole = {s: kept(grips[s]) for s in armed}
    out = []
    for n, hit in enumerate(hits):
        a = trace.index(hits[n - 1] if n else press)
        b = trace.index(hits[n + 1] if n + 1 < len(hits) else min(hit + 12, trace.end))
        blow = {"arms": any(fists.values()), "wrist": None, "wrist_at": None, "stray": None, "stray_at": None, "jump": 0, "jump_at": None}
        unseen = longest = 0
        since = None
        cover = 0
        for i in range(a, b):
            t = trace.start + i * STEP
            for s in SIDES:
                if not fists[s] or fists[s][i] is None or arms[s][i] is None:
                    continue
                weapon = s if tips[s] and tips[s][i] else next((x for x in armed if tips[x][i] and holds(fists[s][i], grips[x][i], tips[x][i])), None)
                if weapon:
                    tilt = abs(angle(arms[s][i], sub(tips[weapon][i], grips[weapon][i])) - 90)
                    if tilt > (blow["wrist"] or -1):
                        blow["wrist"], blow["wrist_at"] = tilt, t
                much = strays(1 if s == "right" else -1, fists[s][i], arms[s][i])
                if much > (blow["stray"] if blow["stray"] is not None else -1):
                    blow["stray"], blow["stray_at"] = much, (s, t)
            shown = any(tips[s][i] and seen(grips[s][i], tips[s][i]) for s in armed)
            unseen = 0 if shown else unseen + 1
            if unseen > longest:
                longest, since = unseen, t
            # Another pose that shows for a moment, as between resting and the move.
            for s in armed:
                much = leap(whole[s], i)
                if much > blow["jump"]:
                    blow["jump"], blow["jump_at"] = much, t
            if abs(t - hit) > 3 and any(tips[s][i] and covers(grips[s][i], tips[s][i]) for s in armed):
                cover += 1
        blow["unseen"], blow["unseen_at"], blow["cover"] = longest * STEP, since, cover * STEP
        out.append(blow)
    return out


def holds(fist, grip, tip):
    """Whether a hand is at the weapon that lies in the other one, and not just empty."""
    along = sub(tip, grip)
    length = size(along)
    if not length:
        return False
    # A long haft goes on behind the main hand.
    u = max(-1, min(1, sum(a * b for a, b in zip(sub(fist, grip), along)) / length**2))
    return size(sub(fist, add(grip, along, u))) < 0.25


def places(grip, tip):
    """Places along the outer part of a blade, as seen on the screen: right and up, 1 at the edge."""
    for i in range(3, 16):
        at = add(grip, sub(tip, grip), i / 15)
        if at[2] < -0.05:
            yield at[0] / -at[2] / VIEW[1], at[1] / -at[2] / VIEW[0]


def seen(grip, tip):
    return any(abs(x) < 1 and abs(y) < 1 for x, y in places(grip, tip))


def covers(grip, tip):
    """Whether it lies over what the player aims at."""
    return any(abs(x) < 0.05 and abs(y) < 0.09 for x, y in places(grip, tip))


def strays(side, fist, forearm):
    """How far an elbow, half a block behind its fist, is beyond the breastbone or above the fist, in blocks."""
    if -fist[1] > 0.85 * -fist[2]:
        return 0
    elbow = add(fist, forearm, -0.5)
    return max(0, -0.1 - side * elbow[0]) + max(0, elbow[1] - fist[1])
