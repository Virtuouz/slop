"""Pair two clock rehearsals by scheduled wall time and slow both to one quarter."""
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile

FFMPEG = os.getenv("FFMPEG", "ffmpeg")


def frames(folder, side, row, stream):
    start = int((folder / f"{row}.start").read_text())
    pictures = sorted((int(p.stem.split("-")[1])-start, p)
                      for p in folder.glob(side+"-*.png"))
    pictures = [(ms, p) for ms, p in pictures if 0 <= ms < 3300]
    if not pictures:
        raise ValueError((folder, side, row))
    for i, (_, picture) in enumerate(pictures):
        end = pictures[i+1][0] if i+1 < len(pictures) else 3300
        begin = pictures[i][0] if i else 0
        stream.write(f"file '{picture.resolve()}'\noption framerate 1000\nduration {(end-begin)*.004}\n")
    stream.write(f"file '{pictures[-1][1].resolve()}'\noption framerate 1000\n")


def compare(before, after, dest):
    dest.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest) as work:
        work = Path(work)
        for row in range(1, int((before/"request").read_text())+1):
            def settings(folder):
                return json.loads((folder/f"{row}.json").read_text())[:4]
            delay, _, _, case = settings(before)
            if settings(before) != settings(after):
                raise ValueError(row)
            if case not in ("clock_sword", "clock_hammer"):
                raise ValueError(case)
            name = case.removeprefix("clock_")
            command = [FFMPEG, "-loglevel", "error", "-y"]
            filters = []
            for i, (folder, side) in enumerate(((before,"Red"), (before,"Blue"),
                                                 (after,"Red"), (after,"Blue"))):
                script = work / f"{i}.txt"
                with script.open("w") as stream:
                    frames(folder, side, row, stream)
                command.extend(["-threads", "1", "-f", "concat", "-safe", "0", "-i", script])
                filters.append(f"[{i}:v]fps=30,scale=640:360[v{i}]")
            title = work / "title.srt"
            title.write_text("1\n00:00:00,000 --> 00:00:13,200\n"
                             f"{name.title()}   {delay} ms RTT   ¼ speed   •   "
                             "Before above, after below   •   Attacker left, observer right\n")
            filters.append("[v0][v1][v2][v3]xstack=inputs=4:layout=0_0|640_0|0_360|640_360,"
                           f"subtitles={title}:force_style='Fontsize=10,MarginV=4',format=yuv420p")
            subprocess.run([*command, "-filter_complex", ";".join(filters), "-threads", "3",
                            "-c:v", "libx264", "-crf", "17", "-maxrate", "12M", "-bufsize", "8M",
                            "-movflags", "+faststart", dest/f"{name}-{delay}.mp4"], check=True)


if __name__ == "__main__":
    compare(*map(Path, sys.argv[1:]))
