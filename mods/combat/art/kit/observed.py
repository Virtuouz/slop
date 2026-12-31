"""Compare a right-handed standing chain with one target on the film stand."""
import csv
import json
from math import dist, floor

from kit import CALIBRATION


def rows(path):
    with path.open() as stream:
        for line in stream:
            yield json.loads(line)


def crossing(a, b, width, height):
    """First fraction of the chord inside a target box, relative to its feet."""
    start, end = 0, 1
    half = width/2
    for x, y, low, high in zip(a, b, (-half, 0, -half), (half, height, half)):
        if x == y:
            if not low <= x <= high:
                return None
        else:
            near, far = sorted(((low-x)/(y-x), (high-x)/(y-x)))
            start, end = max(start, near), min(end, far)
            if end < start:
                return None
    return start


def axis(body, side, reach):
    grip, tip = body[side+"_grip"], body[side+"_tip"]
    scale = reach/dist(grip, tip)
    return tuple(x+(y-x)*scale for x, y in zip(grip, tip))


def points(move):
    if move.weapon:
        section = move.weapon.calibration["sections"][move.weapon.surface]
        reach = sum(move.weapon.head[:2])/2
    else:
        section = (move.kind.sections if move.kind else CALIBRATION["sections"])["edge"]
        reach = move.kind.base if move.kind else CALIBRATION["base"]
    return reach, (section[0][2]+section[-1][2])/2


def path(take, move, hand):
    """Use film ticks for chords and client nodes for grouping. Keep server time separate."""
    side = "right" if hand == "main" else "left"
    reach, centre = points(move)
    ticks = {r["tick"]: r for r in rows(take/"ticks.jsonl") if r["side"] == "client"}
    previous = None
    for frame in rows(take/"trace.jsonl"):
        if "hurt" in frame:
            continue
        body = frame.get("body", {})
        if len(frame["targets"]) > 1:
            raise ValueError(f"{take} has more than one target")
        if side+"_tip" not in body or not frame["targets"]:
            previous = None
            continue
        target, t = frame["targets"][0], frame["t"]
        head = axis(body, side, reach)
        strike = axis(body, side, centre)
        relative = tuple(x-y for x, y in zip(strike, target["at"]))
        speed = cross = None
        if previous:
            before, point, offset, victim = previous
            if t <= before:
                continue
            speed = dist(point, head)/(t-before)
            if victim == target["id"] and t-before <= .75:
                u = crossing(offset, relative, target["width"], target["height"])
                if u is not None and u > 0:
                    cross = before+u*(t-before)
        previous = t, head, relative, target["id"]
        tick = ticks.get(floor(t), {})
        yield dict(t=t, node=tick.get("node", ""), age=tick.get("age"), target=target["id"],
                   x=head[0], y=head[1], z=head[2], speed=speed, crossing=cross,
                   offset_x=relative[0], offset_y=relative[1], offset_z=relative[2])


def record(take, move, hand, output):
    samples = list(path(take, move, hand))
    if not samples:
        raise ValueError(f"{take} needs a side view of one mob with a {hand} weapon")
    with output.open("w", newline="") as stream:
        writer = csv.DictWriter(stream, fieldnames=samples[0].keys())
        writer.writeheader()
        writer.writerows(samples)
    hurts = [r for r in rows(take/"trace.jsonl") if "hurt" in r]
    return samples, hurts


def summary(samples, hurts):
    """Average over at least a quarter tick so small render intervals don't dominate."""
    peaks = {}
    links = []
    start = 0
    for i, sample in enumerate(samples):
        while start < i and samples[start+1]["t"] <= sample["t"]-.25:
            start += 1
        a = samples[start]
        dt = sample["t"]-a["t"]
        node = sample["node"]
        if i and node and samples[i-1]["node"] and samples[i-1]["node"] != node:
            before = samples[i-1]
            links.append(dict(node=node, t=sample["t"], dt=sample["t"]-before["t"],
                              travel=dist([before[k] for k in "xyz"], [sample[k] for k in "xyz"])))
        if not node or dt < .25 or dt > .75 or a["node"] != node:
            continue
        speed = dist([a[k] for k in "xyz"], [sample[k] for k in "xyz"])/dt
        peaks[node] = max(peaks.get(node, 0), speed)
    return dict(peaks=peaks, links=links,
                crossings=[s["crossing"] for s in samples if s["crossing"] is not None],
                hurts=[h for h in hurts if h["damage"] > 0])


def contacts(take, surface):
    """Keep misses and contact without damage distinct. One target per take."""
    visits = {}
    touches = {}
    for event in rows(take/"events.jsonl"):
        sample, identity, detail = event["sample"], event["id"], event["detail"]
        kind = identity["kind"]
        if kind == "gap":
            raise ValueError(f"incomplete recording in {take}")
        if sample["view"] != "server":
            continue
        visit = identity["visit"]
        key = tuple(visit[k] for k in ("generation", "action", "visit")) + (visit["actor"]["uuid"],)
        if kind == "entry" and detail["graph"] == "sketch:cut":
            visits[key] = dict(node=detail["node"], entry=sample["clip"], contacts=[])
        if key not in visits:
            continue
        blow = key, identity["blow"], (identity.get("victim") or {}).get("uuid")
        if kind == "contact" and detail["surface"] == surface:
            touch = dict(blow=identity["blow"], clip=sample["clip"], health_loss=None)
            touches[blow] = touch
            visits[key]["contacts"].append(touch)
        if kind == "result" and blow in touches:
            touches[blow]["health_loss"] = detail["healthBefore"]-detail["healthAfter"]
    return list(visits.values())


def compare_take(take, moves, surface):
    visits = contacts(take, surface)
    if [v["node"] for v in visits] != [m["hand"]["node"] for m in moves]:
        raise ValueError(f"{take} does not follow the selected chain")
    for visit, move in zip(visits, moves):
        if visit["entry"] != (move["hand"]["entry"] or 0):
            raise ValueError(f"{take} used a different pickup at {visit['node']}")
        draft = move["draft"]
        for hit in visit["contacts"]:
            tick = hit["clip"]
            hit["in_draft"] = any(b["at"][0] <= tick <= b["at"][1]
                                  for b in draft["graph"]["blows"])
            if draft["contacts"]:
                cue = min(draft["contacts"], key=lambda t: abs(t-tick))
                hit["cue_delta"] = tick-cue
    return dict(take=take.name, visits=visits)

def evidence(takes, moves):
    """Report observed contact ranges separately from the untouched motion draft."""
    for i, move in enumerate(moves):
        hits = [hit for take in takes for hit in take["visits"][i]["contacts"]]
        times = [hit["clip"] for hit in hits]
        move["observed"] = dict(takes=len(takes), contacts=len(hits),
                                outside=sum(not h["in_draft"] for h in hits),
                                range=[min(times), max(times)] if times else None)
