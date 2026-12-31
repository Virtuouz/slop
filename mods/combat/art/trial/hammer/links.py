"""Measure the standard H1 slice in third-person BossShots takes, in game ticks.

Pass the folders containing ticks.jsonl and trace.jsonl. Use the default grip, full
clips with catch at zero, no hit stop and no attack speed effects. For matched links
use --entries to read the actual server phases in events.jsonl. Include only
uninterrupted chains. A fresh attack after a missed link is a different measurement.
"""
from math import ceil, dist
from pathlib import Path
import json
import runpy
import sys

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parents[1]))
from kit.table import table


def windows():
    spec = runpy.run_path(str(HERE/"slice.py"))
    _, cells, errors = table(HERE/"slice.py", spec["steps"], spec["dash"], spec["heavy"])
    if errors:
        raise ValueError(errors)
    rows = dict(one="s1", two="s2", three="s3", heavy="heavy")
    return {rows[row]+"_"+col: (move.live[1], move.leave)
            for (row, col), (_, move, _) in cells.items()}


def visits(ticks, side):
    last = None
    for tick in ticks:
        if tick["side"] != side:
            continue
        node = tick.get("node")
        # The two air cells share the wheel. A correction can switch them in place.
        if node and node.endswith("_falling"):
            node = node.removesuffix("_falling")+"_rising"
        if node and node != last:
            yield node, tick["tick"]-tick["age"], tick["tick"]
        last = node


def centres(trace):
    for row in trace:
        body = row.get("body", {})
        if "right_tip" in body:
            # At the stock study grip the centre is 48 of 60 texels along the haft.
            yield row["t"], tuple(.8*t+.2*g for t, g in zip(body["right_tip"], body["right_grip"]))


def at(samples, time):
    for (a, start), (b, end) in zip(samples, samples[1:]):
        if a <= time < b:
            u = (time-a)/(b-a)
            return tuple(x+u*(y-x) for x, y in zip(start, end))
    raise ValueError(f"missing head position at {time}")


def measure(folder, exits, entries=False):
    def read(name):
        return map(json.loads, (folder/(name+".jsonl")).read_text().splitlines())

    ticks = list(read("ticks"))
    server = list(visits(ticks, "server"))
    client = list(visits(ticks, "client"))
    if [r[0] for r in server] != [r[0] for r in client]:
        raise ValueError(f"visits disagree in {folder}")
    samples = list(centres(read("trace")))
    phases = [e["sample"]["phase"] for e in read("events")
              if e["id"]["kind"] == "entry" and e["sample"]["view"] == "server"] if entries else [0]*len(server)
    if len(phases) != len(server):
        raise ValueError(f"missing entry phases in {folder}")
    phases = iter(phases)
    for (node, start, _), (target, entry, _), (_, _, seen) in zip(server, server[1:], client[1:]):
        opened, leave = exits[node]
        skip = next(phases)
        opened, leave = opened-skip, leave-skip
        due = start+leave
        # Separate receipt of a node from visible displacement during the pickup.
        begin = max(due, seen)
        origin = at(samples, begin)
        first = next((t for t, p in samples if t > begin and dist(p, origin) >= .05), None)
        speeds = [dist(at(samples, due+i), at(samples, due+i+1))
                  for i in range(-2, ceil(begin+4-due))]
        yield (folder.name, node, target, start, opened, leave, due, entry, entry-due,
               seen, round(first-due, 2) if first is not None else "still", sum(x < .1 for x in speeds),
               " ".join(f"{x:.3f}" for x in speeds))


if __name__ == "__main__":
    exits = windows()
    print("take from to start open leave due entry wait seen motion slow speeds")
    entries = "--entries" in sys.argv
    for folder in sys.argv[1:]:
        if folder == "--entries":
            continue
        for row in measure(Path(folder), exits, entries):
            print(*row)
