"""Join per-process observations and cut a synchronized film from a duel run."""
import csv
import json
import subprocess
import sys
import tempfile
from pathlib import Path

import film


def summary(events):
    def times(*kinds):
        return ",".join(e["ms"] for e in events if e["event"] in kinds) or "-"

    def span(kind):
        values = [e["ms"] for e in events if e["event"] == kind]
        return f"{values[0]}..{values[-1]}" if values else "-"

    def distance(kind):
        return round(sum(float(e["detail"]) for e in events if e["event"] == kind), 4)

    def details(*kinds):
        return ",".join(e["detail"] for e in events if e["event"] in kinds) or "-"

    moves = times("move")
    return [times("input"), moves if moves != "-" else times("swing"),
            times("proposed"), times("estimate"),
            times("truth", "confirmed"), times("damage"), distance("correction"),
            distance("snap"), times("roll"), span("protected"), span("inferred"),
            span("dodge"), times("perfect"), details("swing" if moves == "-" else "move"),
            details("proposed"), details("estimate"), details("truth", "confirmed"),
            details("server_span")]


def report(folder):
    sides = ["server", "Red", "Blue"]
    logs = {}
    for side in sides:
        with (folder / f"{side}.tsv").open() as f:
            logs[side] = list(csv.DictReader(f, delimiter="\t"))
    rows = []
    with (folder / "table.tsv").open("w") as f:
        table = csv.writer(f, delimiter="\t", lineterminator="\n")
        table.writerow("row rtt jitter loss case side input move proposed sweep_estimate contact damage "
                       "mend_blocks snap_blocks roll protected pose_inference dodge perfect "
                       "moves proposals sweep_estimates contacts server_span".split())
        for n in range(1, int((folder / "request").read_text()) + 1):
            delay, jitter, loss, name, _ = json.loads((folder / f"{n}.json").read_text())
            rows.append((int((folder / f"{n}.start").read_text()), name, delay, loss))
            for side in sides:
                events = [e for e in logs[side] if int(e["row"]) == n and 0 <= int(e["ms"]) < 3500]
                table.writerow([n, delay, jitter, loss, name, side, *summary(events)])
    return rows


def cut(folder, rows):
    with tempfile.TemporaryDirectory(dir=folder) as tmp:
        work = Path(tmp)
        frame = 0
        for index, (start, name, delay, loss) in enumerate(rows, 1):
            views = {}
            for side in ("Red", "Blue"):
                views[side] = {int(p.stem.split("-")[1])-start: p
                               for p in folder.glob(f"{side}-*.png")
                               if start <= int(p.stem.split("-")[1]) < start+2000}
                if not views[side]:
                    raise ValueError(f"No frames for {side} in row {index}")
            for ms in range(0, 2000, 200):
                for side, frames in views.items():
                    nearest = min(frames, key=lambda t: abs(t-ms))
                    (work / f"{side}{frame}.png").symlink_to(frames[nearest].resolve())
                film.label(f"{index}  RED    {name}   {delay} MS   LOSS {loss} PCT".ljust(40)
                           + f"BLUE    {ms} MS", 960, work / f"title{frame}.png")
                frame += 1
        inputs = [arg for source in ("Red", "Blue", "title")
                  for arg in ("-framerate", "5", "-i", str(work / f"{source}%d.png"))]
        subprocess.run([film.ffmpeg(), "-loglevel", "error", "-y", *inputs, "-filter_complex",
                        "[0][1]hstack[p];[2][p]vstack", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                        str(folder / "duel.mp4")], check=True)


if __name__ == "__main__":
    path = Path(sys.argv[1])
    cut(path, report(path))
