"""Compare two BossShots takes on the film clock. No fitting or best-frame search.

    python3 check.py path/to/stock/side path/to/trial/side output.json
"""
import json
from math import dist
from pathlib import Path
import sys


def read(folder, name):
    with (folder/(name+".jsonl")).open() as stream:
        for line in stream:
            yield json.loads(line)


def server(folder):
    ticks, starts, previous = {}, [], None
    for row in read(folder, "ticks"):
        if row["side"] != "server":
            continue
        tick = row["tick"]
        ticks[tick] = row["exact"]
        if "node" in row:
            current = [row["node"], tick-row["age"]]
        elif "freeAt" in row:
            current = ["legacy", row["freeAt"]]
        else:
            continue
        if previous != current:
            # A legacy attack advances freeAt between two END_SERVER_TICK samples.
            starts.append([current[0], tick-1 if current[0] == "legacy" else current[1]])
            previous = current
    hits = [[r["serverTick"], r["damage"]] for r in read(folder, "trace") if "hurt" in r]
    return dict(starts=starts, hits=hits, final=ticks[max(ticks)]), ticks


def pictures(folder):
    for row in read(folder, "trace"):
        view = row.get("own", row.get("body", {}))
        tip = view.get("right_tip")
        if tip and "own" not in row:
            tip = [x-y for x, y in zip(tip, row["at"])]
        for _ in range(row.get("pictures", 0)):
            yield row["t"], tip


def compare(stock, trial):
    # BossShots enables every requested data pack at world creation.
    # Turning off the resource pack alone cannot make a legacy control.
    control, candidate = [json.loads((folder/"recording.json").read_text())
                          for folder in (stock, trial)]
    if control["route"] != "legacy" or "file/sketch" in control["packs"]:
        raise ValueError("record stock in its own session without either sketch pack")
    if "light=sketch:cut" not in candidate["route"] or "file/sketch" not in candidate["packs"]:
        raise ValueError("trial needs the sketch graph and resource pack")
    for key in ("camera", "main", "off", "attributes", "tick_rate", "frames_per_tick"):
        if control[key] != candidate[key]:
            raise ValueError(f"recordings differ in {key}")
    a, x = server(stock)
    b, y = server(trial)
    travel = [[t, x.get(t), y.get(t)] for t in sorted(x.keys() | y.keys())]
    tips = []
    for (ta, pa), (tb, pb) in zip(pictures(stock), pictures(trial), strict=True):
        tips.append([ta, tb, dist(pa, pb) if pa and pb else None])
    if not tips or not travel:
        raise ValueError("empty recording")
    return dict(stock=a, trial=b, starts_equal=[t for _, t in a["starts"]] ==
                [t for _, t in b["starts"]], hits_equal=a["hits"] == b["hits"],
                travel_equal=x == y, final_equal=a["final"] == b["final"],
                travel=travel, tips=tips)


if __name__ == "__main__":
    left, right, output = map(Path, sys.argv[1:])
    result = compare(left, right)
    output.write_text(json.dumps(result)+"\n")
    print({key: value for key, value in result.items() if key.endswith("_equal")})
