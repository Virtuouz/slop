"""Keep judgements beside the drawing, outside the game files."""
from base64 import b64encode
from html import escape
import os
import re
import subprocess
from tempfile import TemporaryDirectory

from kit import EASE


def observations(folder, move, motion):
    for file in ("reach.txt", "overlaps.txt"):
        path = folder/file
        if path.exists():
            yield from path.read_text().splitlines()
    poses = move.poses(motion)
    end = move.keys[-1].tick
    start, stop = move.window
    if len(poses) == 2:
        yield "two keys, one transition at tick 0"
    if start == 0:
        yield "live from tick 0"
    if stop == end:
        yield f"live through the last tick {end:g}"
    if move.leave is not None and any(s.start <= move.leave < s.end for s in move.spans):
        yield f"link opens during danger at tick {move.leave:g}"
    if poses[0] != poses[-1] and not (move.weapon and move.weapon.same(poses[0], poses[-1])):
        yield f"different exit pose at tick {end:g}"
    for k, p in zip(move.keys, poses):
        if k.note:
            yield k.note
        if k.tick*4 % 1:
            yield f"between packed samples at tick {k.tick:g}"
        if not 0 <= p.arm[3] <= 149:
            yield f"elbow fold {p.arm[3]:g} degrees at tick {k.tick:g}"
    if motion.turn:
        if motion.plants or not motion.tuck:
            yield f"{motion.turn} with contact keys or without tuck at tick {start:g}"
        if motion.turn in ("spin", "flip", "corkscrew"):
            middle = (start+stop)/2
            angle = 360*EASE["settle"](max(0, 1+(start-middle)/min(middle, 8)))
            yield f"turn {angle:.0f} degrees into the revolution at tick {start:g}"
    if move.kind and move.kind.pair and end > 125:
        yield f"trial damage limited to 10 by Profile.Budget, full duration to tick {end:g}"
    if motion.travel:
        height, tick = max((height, t) for t, height, _ in motion.travel)
        yield f"highest requested step {height:g} blocks at tick {tick:g}"
    if motion.dash:
        yield f"dash {motion.step} blocks at tick {start:g}"
    if move.weapon:
        from kit.hammer import TIP
        shift = (move.weapon.head[1]-TIP)*32
        if not 0 <= shift <= 6:
            yield f"grip shifted {shift:g} texels at tick 0"
        path = folder/"clearance.txt"
        if path.exists():
            words = path.read_text().split()
            for i in (1, 5):
                yield f"{words[i]} clearance to {words[i+2]} {words[i+1]} px at tick {words[i+3]}"
            yield f"head above floor {words[10]} px at tick {words[11]}"


def illustrate(folder, lines, move):
    """One strip per observation. Eighth ticks use the closest recorded quarter tick."""
    film = folder/"quarter.mp4"
    rows = {}
    for text in lines:
        match = re.search(r"(?:\btick |^FX  )(\d+(?:\.\d+)?)", text)
        tick = float(match[1]) if match else sum(move.window)/2
        rows.setdefault(min(round(4*move.keys[-1].tick), round(4*tick)), []).append(text)
    page = ['<!doctype html><meta charset="utf-8"><title>Move review</title>',
            '<style>body{background:#101723;color:#e4e8ea;font:18px sans-serif;'
            'margin:2em auto;max-width:1080px}img{width:100%}h2{color:#ffcd64}</style>',
            '<h1>Move review</h1><a style="color:inherit" href="quarter.mp4">Quarter speed</a>']
    if rows:
        with TemporaryDirectory(dir=folder) as tmp:
            select = "+".join(f"eq(n\\,{i})" for i in rows)
            subprocess.run([os.getenv("FFMPEG", "ffmpeg"), "-loglevel", "error", "-i", film,
                            "-vf", "select="+select, "-vsync", "0", "-threads", "1",
                            tmp+"/%d.png"], check=True)
            for number, i in enumerate(sorted(rows), 1):
                with open(f"{tmp}/{number}.png", "rb") as picture:
                    data = b64encode(picture.read()).decode()
                page.append(f"<h2>Tick {i/4:g}</h2>")
                page.extend(f"<p>{escape(line)}</p>" for line in rows[i])
                page.append(f'<img alt="Side, rear and own view" src="data:image/png;base64,{data}">')
    (folder/"review.html").write_text("\n".join(page))
