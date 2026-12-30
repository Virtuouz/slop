"""Draw one integrated CombatTrace take on the two threads' shared monotonic clock."""
import argparse
import json
from pathlib import Path
import subprocess


def mark(row):
    kind = row["id"]["kind"]
    detail = row["detail"]
    command = detail.get("command", "").replace("_", " ")
    reason = row["reason"]
    if kind == "key":
        return ("danger", reason) if reason else ("input", command)
    if kind == "skip":
        return "danger", reason
    if kind in ("ack", "disposition"):
        if detail["result"] != "accepted":
            return "danger", command + " / " + reason
        if kind == "disposition" and command in ("press", "release", "hold"):
            return "input", command
    if kind == "entry":
        return "node", detail["node"]
    if kind == "yield":
        return "node", "to " + (detail["node"] if "request" in detail else reason)
    if kind == "end":
        return "node", reason
    if kind in ("guard", "roll", "cancel", "solid", "defense", "grant", "expire", "gap"):
        return "danger", (kind + " " + detail.get("node", reason)).strip()
    if kind == "contact":
        return "hit", row["id"]["blow"] + " hit"
    if kind == "result" and detail["healthBefore"] >= 0:
        loss = detail["healthBefore"] - detail["healthAfter"]
        return "hit", f"{loss:.2f} HP lost"
    if kind == "milestone":
        return "node", reason


def events(rows):
    if len({r["sample"]["take"] for r in rows}) != 1:
        raise ValueError("Expected one nonempty take")
    owners = {r["sample"]["observer"] for r in rows if r["sample"]["view"] == "owner"}
    if len(owners) != 1:
        raise ValueError("Expected one owner")
    for row in sorted(rows, key=lambda r: r["sample"]["nanos"]):
        sample = row["sample"]
        if row["id"]["kind"] == "gap":
            raise ValueError("Incomplete take: " + row["reason"])
        if row["id"]["visit"]["actor"]["uuid"] in owners and sample["view"] in ("server", "owner"):
            label = mark(row)
            if label:
                yield sample["nanos"], sample["view"], *label


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("trace", type=Path)
    parser.add_argument("png")
    parser.add_argument("--title", default="Combat trace")
    args = parser.parse_args()
    points = list(events([json.loads(line) for line in args.trace.read_text().splitlines()]))
    if {p[1] for p in points} != {"owner", "server"}:
        parser.error("Need both client and server events")
    payload = "".join(f"{(t-points[0][0])/1e9} {view} {color} {label}\n" for t, view, color, label in points)
    subprocess.run(["java", "-Djava.awt.headless=true", str(Path(__file__).with_name("Timeline.java")),
                    args.png, args.title], input=payload, text=True, check=True)
