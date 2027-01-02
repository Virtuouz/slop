"""Check the default trial staff against the two-client duel logs."""
import csv
from pathlib import Path
import sys

from duel_report import report


def read(path):
    with path.open() as f:
        return list(csv.DictReader(f, delimiter="\t"))


def check(folder):
    report(folder)
    sides = ("Red", "server")
    logs = {s: read(folder / f"{s}.tsv") for s in sides}
    print("rtt", "case", "side", "z1", "z2", "z3", "mend", "snap", sep="\t")
    failures = []
    for row in read(folder / "table.tsv"):
        side = row["side"]
        if side not in sides:
            continue
        case = row["case"]
        samples = [(int(e["ms"]), float(e["detail"].split("/")[-1]))
                   for e in logs[side] if e["row"] == row["row"] and e["event"] == "pace"]
        z = [round(min(samples, key=lambda pair: abs(pair[0]-ms))[1], 4)
             for ms in (1300, 2300, 3500)]
        print(row["rtt"], case, side, *z, row["mend_blocks"], row["snap_blocks"], sep="\t")
        ok = all(float(row[col]) == 0 for col in ("mend_blocks", "snap_blocks"))
        if case == "recoil":
            ok &= all(abs(a-b) < .002 for a,b in zip(z, (.25, -.15, -1.05)))
        elif case == "channel":
            ok &= abs(z[-1] + 2) < .002
        elif case == "advance":
            ok &= z[-1] > .5
        elif case == "retreat":
            ok &= z[-1] < -1.05
        if not ok:
            failures.append((row["rtt"], case, side))
    if failures:
        raise SystemExit(f"Check recoil in {failures}")


if __name__ == "__main__":
    check(Path(sys.argv[1]))
