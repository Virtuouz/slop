"""Check the original hurt stream or T1 observations before grouping anything for display."""
from collections import Counter, defaultdict
from dataclasses import dataclass


def _check(label, expected, found):
    wanted, actual = Counter(expected), Counter(found)
    if actual != wanted:
        raise ValueError(f"{label}: missing {dict(wanted - actual)}, unexpected {dict(actual - wanted)}")


def contact_rows(trace, expected):
    """Legacy trace.jsonl has only (victim id, frame time), never proof of a miss."""
    _check("hurt rows (victim, t)", expected, ((row["hurt"], row["t"]) for row in trace.hurts))
    return trace.hurts


def actor(value):
    return None if value is None else (value["uuid"], value["life"])


def visit(value):
    return actor(value["actor"]), value["generation"], value["action"], value["visit"]


def event_id(row):
    identity = row["id"]
    return (row["sample"]["take"], visit(identity["visit"]), identity["blow"],
            actor(identity.get("victim")), actor(identity.get("part")),
            identity["kind"], identity["occurrence"])


@dataclass
class Joined:
    # All lists retain source order, including repeated IDs.
    events: dict
    inputs: dict
    phases: dict
    visits: dict


def join(rows, expected=None):
    """Match complete takes. expected lists full server contact/miss IDs, with multiplicity."""
    rows = list(rows)
    visits = defaultdict(list)
    events = defaultdict(list)
    inputs = defaultdict(list)
    phases = defaultdict(list)
    dispositions = {}
    sources = defaultdict(list)
    active = Counter()
    terminals = defaultdict(list)
    outcomes = []
    for row in rows:
        sample = row["sample"]
        take, where, blow, victim, part, kind, occurrence = key = event_id(row)
        view = sample["view"]
        if kind == "gap":
            raise ValueError(f"inconclusive: {row['reason']} at {sample}")
        sources[take, view, sample["observer"]].append(sample)
        if sample["sequence"] >= 0:
            command = take, where[0], sample["sequence"]
            inputs[command].append(row)
            if view == "server" and kind == "disposition":
                if command in dispositions:
                    raise ValueError(f"inconclusive: repeated disposition {command}")
                dispositions[command] = where
        if kind in ("active", "contact", "miss") and occurrence <= 0:
            raise ValueError(f"inconclusive: unassigned event {key}")
        if occurrence > 0:
            events[key].append(row)
        if view == "server" and kind in ("active", "contact", "miss"):
            if not blow or min(where[1:]) <= 0:
                raise ValueError(f"inconclusive: unassigned blow {key}")
            if kind == "active":
                active[key[:3]] += 1
            else:
                if (kind == "miss" and (victim or part)) or (kind == "contact" and not victim):
                    raise ValueError(f"inconclusive: invalid victim {key}")
                terminals[key[:3]].append(kind)
                outcomes.append(key)

    for source, samples in sources.items():
        numbers = [s["row"] for s in samples]
        if any(b != a + 1 for a, b in zip(numbers, numbers[1:])):
            raise ValueError(f"inconclusive: missing or repeated row for {source}")
        frames = sorted({s["frame"] for s in samples if s["frame"] >= 0 and source[1] != "server"})
        if any(b != a + 1 for a, b in zip(frames, frames[1:])):
            raise ValueError(f"inconclusive: missing frame for {source}")

    for command, group in inputs.items():
        if any(r["sample"]["view"] == "owner" and r["id"]["kind"] in ("send", "key")
               and not r["reason"] for r in group) and command not in dispositions:
            raise ValueError(f"inconclusive: unmatched prediction {command}")

    for row in rows:
        sample = row["sample"]
        take, where, blow, _, _, kind, occurrence = event_id(row)
        if sample["view"] == "owner" and not where[2] and sample["sequence"] >= 0:
            where = dispositions.get((take, where[0], sample["sequence"]), where)
        visits[take, where].append(row)
        if blow and (take, where, blow) not in active:
            raise ValueError(f"inconclusive: unmatched blow {(take, where, blow)}")
        if kind in ("frame", "pose", "active") and blow and sample["view"] != "server":
            if sample["frame"] < 0 or sample["phase"] < 0:
                raise ValueError(f"inconclusive: missing frame or phase {sample}")
            phases[take, where, blow, sample["phase"]].append(row)

    if not active:
        # A rejected command can have a terminal disposition without ever starting a blow.
        if not dispositions or any(r["id"]["kind"] == "disposition" and not r["reason"]
                                   for r in rows):
            raise ValueError("inconclusive: missing active blow")
    for blow, count in active.items():
        ends = terminals[blow]
        if count != 1 or not ends or ("miss" in ends and ends != ["miss"]):
            raise ValueError(f"inconclusive: active count {count}, outcomes {ends} for {blow}")

    participants = {}
    for key, group in events.items():
        views = Counter(r["sample"]["view"] for r in group)
        if key[-2] in ("active", "miss", "contact"):
            if views["server"] != 1 or views["owner"] != 1 or not views["remote"]:
                raise ValueError(f"inconclusive: missing or unexpected event {key} {views}")
            observers = [(r["sample"]["view"], r["sample"]["observer"]) for r in group
                         if r["sample"]["view"] in ("owner", "remote")]
            if len(set(observers)) != len(observers):
                raise ValueError(f"inconclusive: repeated observer {key}")
            if participants.setdefault(key[:3], set(observers)) != set(observers):
                raise ValueError(f"inconclusive: missing or unexpected observer {key}")
        elif not views["server"] and key[-2] not in ("frame", "pose"):
            raise ValueError(f"inconclusive: unmatched event {key}")

    for phase, group in phases.items():
        observers = {(r["sample"]["view"], r["sample"]["observer"]) for r in group}
        if not participants[phase[:3]] <= observers:
            raise ValueError(f"inconclusive: unmatched phase {phase}")
    if expected is not None:
        _check("outcomes", expected, outcomes)
    return Joined(dict(events), dict(inputs), dict(phases), dict(visits))


def overlays(joined):
    """One comparison per observer. Never pair by frame number or file order."""
    for key, group in joined.events.items():
        if key[-2] != "active":
            continue
        owner = next(r for r in group if r["sample"]["view"] == "owner")
        for remote in group:
            if remote["sample"]["view"] == "remote":
                if owner["sample"]["phase"] != remote["sample"]["phase"]:
                    raise ValueError(f"inconclusive: unequal active phases {key}")
                yield owner, remote


def overlay(pair, output, title):
    import subprocess
    from pathlib import Path

    owner, remote = pair
    take, (_, generation, action, node), blow, _, _, _, occurrence = event_id(owner)
    lines = [f"{title}   /   {blow} #{occurrence}   /   phase {owner['sample']['phase']:.2f}",
             f"Take {take}   /   generation {generation}   action {action}   visit {node}"]
    for row in pair:
        sample, detail = row["sample"], row["detail"]
        edge = detail["edge"]
        if len(edge) < 2:
            raise ValueError("inconclusive: missing edge endpoints")
        lines += [f"{sample['view'].upper()}     frame {sample['frame']}    row {sample['row']}",
                  f"{detail['hand']} / {detail['surface']}    clip {sample['clip']:.2f}    {sample['revision']}",
                  " ".join(map(str, edge[0] + edge[-1]))]
    subprocess.run(["java", "-Djava.awt.headless=true", str(Path(__file__).with_name("CombatOverlay.java")),
                    str(output)], input="\n".join(lines) + "\n", text=True, check=True)


if __name__ == "__main__":
    import argparse
    import json
    from pathlib import Path

    parser = argparse.ArgumentParser(description="Join captured events and plot each active edge pair")
    parser.add_argument("files", nargs="+", type=Path)
    parser.add_argument("--out", required=True, type=Path)
    parser.add_argument("--title", default="Combat")
    args = parser.parse_args()
    data = [json.loads(line) for file in args.files for line in file.read_text().splitlines()]
    pairs = list(overlays(join(data)))
    args.out.mkdir(parents=True, exist_ok=True)
    for index, pair in enumerate(pairs):
        overlay(pair, args.out / f"edge-{index:04}.png", args.title)
