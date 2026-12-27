"""Draws the pictures and writes the tables of docs/combat-moves.md from the numbers in data/.

    python3 docs/combat-moves/draw.py

Only the standard library is needed. Run it after every change in data/, then check.py.
"""
import json
import math
from html import escape

from body import end as flown, feet, pose
from path import HERE, curve, gaps, load, place, tip

INK, SOFT, FAINT, GRID = "#191919", "#666666", "#b9b9b9", "#e6e6e6"
HAND = {"main": "#257de0", "off": "#f47230"}
DOC = HERE.parent / "combat-moves.md"
SHOULDER = 1.4
GROUPS = [
    ("One hand", ["sword", "short_sword", "dagger", "hatchet", "mace", "sickle"]),
    ("Two hands", ["hammer", "battle_axe", "greatsword", "ultra_greatsword", "spear", "scythe"]),
    ("One in each hand", ["pair_blades", "pair_daggers", "pair_heads", "pair_sword_dagger"]),
]
WAYS = {"sprint": "Out of a sprint", "jump": "Out of a jump", "roll": "After a roll",
        "perfect_block": "After a perfect block"}


def n(v):
    return f"{v:.1f}".rstrip("0").rstrip(".")


def text(x, y, s, size=12, color=INK, anchor="start", weight=400):
    return (f'<text x="{n(x)}" y="{n(y)}" font-size="{size}" fill="{color}" '
            f'text-anchor="{anchor}" font-weight="{weight}" stroke="#ffffff" stroke-width="3" '
            f'stroke-linejoin="round" paint-order="stroke">{escape(s)}</text>')


def line(x1, y1, x2, y2, color, width=1, more=""):
    return (f'<line x1="{n(x1)}" y1="{n(y1)}" x2="{n(x2)}" y2="{n(y2)}" stroke="{color}" '
            f'stroke-width="{width}" {more}/>')


def svg(w, h, body, title):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {n(w)} {n(h)}" width="{n(w)}" height="{n(h)}" '
            f'font-family="system-ui, Segoe UI, Helvetica, Arial, sans-serif" role="img">\n'
            f"<title>{escape(title)}</title>\n"
            f'<rect width="100%" height="100%" fill="#ffffff"/>\n' + "\n".join(body) + "\n</svg>\n")


# ------------------------------------------------------------------ rhythms

def rhythms(kinds):
    left, unit, row, top = 250, 5.6, 46, 84
    end = 170
    w = left + end * unit + 24
    out = [text(20, 28, "The rhythm of every kind, on one time axis", 17, weight=600),
           text(20, 48, "Each dot is a hit, its area the share of the phrase's damage. Numbers are the ticks between "
                "hits, from 5 up. Pale: the phrase again without a pause. Strokes below: where a click starts the next part.",
                12, SOFT)]
    rows = sum(len(g[1]) for g in GROUPS)
    h = top + rows * row + len(GROUPS) * 26 + 30
    for t in range(0, end + 1, 10):
        x = left + t * unit
        out.append(line(x, top - 6, x, h - 26, GRID))
        if t % 20 == 0:
            out.append(text(x, top - 12, f"{t // 20} s", 11, SOFT, "middle"))
            out.append(text(x, h - 10, str(t), 11, SOFT, "middle"))
    out.append(text(left - 10, h - 10, "ticks", 11, SOFT, "end"))
    y = top
    for name, members in GROUPS:
        y += 26
        out.append(text(20, y - 8, name.upper(), 11, SOFT, weight=600))
        for key in members:
            k = kinds[key]
            mid = y + row / 2 - 4
            out.append(text(20, mid - 1, k["name"].replace(" (two hands)", ""), 13, weight=600))
            out.append(text(20, mid + 14, k["count"], 10.5, SOFT))
            ticks = k["ticks"]
            out.append(line(left, mid, left + min(end, ticks) * unit, mid, FAINT, 1.5))
            again = 0
            while again * ticks < end:
                for b in k["phrase"]:
                    t = again * ticks + b["hit"]
                    if t > end:
                        break
                    r = 3 + 11 * math.sqrt(b["damage"] / k["damage"])
                    x = left + t * unit
                    fill = HAND[b["hand"]]
                    if again:
                        out.append(f'<circle cx="{n(x)}" cy="{n(mid)}" r="{n(r)}" fill="{fill}" fill-opacity="0.16"/>')
                    else:
                        out.append(f'<circle cx="{n(x)}" cy="{n(mid)}" r="{n(r)}" fill="{fill}" '
                                   'stroke="#ffffff" stroke-width="2"/>')
                again += 1
            hit = k["phrase"][0]["hit"]
            for g in gaps(k):
                if g >= 5:
                    out.append(text(left + (hit + g / 2) * unit, mid - 9, n(g), 10, SOFT, "middle"))
                hit += g
            for b, before in zip(k["phrase"], [None, *k["phrase"]]):
                if not before or before["tap"] != b["tap"]:
                    x = left + b["start"] * unit
                    out.append(line(x, mid + 12, x, mid + 18, INK, 1.5))
            out.append(line(left + ticks * unit, mid - 6, left + ticks * unit, mid + 6, SOFT, 1.5))
            y += row
    out.append(f'<circle cx="{w - 268}" cy="24" r="6" fill="{HAND["main"]}"/>')
    out.append(text(w - 258, 28, "weapon hand", 12))
    out.append(f'<circle cx="{w - 150}" cy="24" r="6" fill="{HAND["off"]}"/>')
    out.append(text(w - 140, 28, "other hand", 12))
    return svg(w, h, out, "Rhythms of all kinds of weapons side by side")


# ------------------------------------------------------------------ paths

CELL = 212


def stroke(keys, a, b, view, color, width, more=""):
    count = max(2, int((b - a) * 10))
    pts = [view(tip(keys, a + (b - a) * i / count)) for i in range(count + 1)]
    d = "M" + " L".join(f"{n(x)} {n(y)}" for x, y in pts)
    return f'<path d="{d}" fill="none" stroke="{color}" stroke-width="{width}" stroke-linejoin="round" {more}/>', pts


def arrow(pts, color):
    x, y = pts[-1]
    i = len(pts) - 2
    while i > 0 and math.dist(pts[i], (x, y)) < 5:
        i -= 1
    a = math.atan2(y - pts[i][1], x - pts[i][0])
    p = [(x + 7 * math.cos(a), y + 7 * math.sin(a))]
    p += [(x + 4.5 * math.cos(a + s), y + 4.5 * math.sin(a + s)) for s in (2.2, -2.2)]
    return f'<path d="M{" L".join(f"{n(q[0])} {n(q[1])}" for q in p)} Z" fill="{color}"/>'


def track(keys, start, hit, end, view, color, second=False):
    """Thin and grey to the strike and after it, thick in the strike, a dot every tick."""
    out = []
    a, b = max(start, hit - 2.5), min(end, hit + 1.5)
    if a > start:
        out.append(stroke(keys, start, a, view, SOFT, 1.2, 'stroke-dasharray="3 3"')[0])
    if b < end:
        thin, pts = stroke(keys, b, end, view, SOFT, 1.2)
        out += [thin, arrow(pts, SOFT)]
    thick, _ = stroke(keys, a, b, view, color, 3.5, 'stroke-linecap="round"')
    out.append(thick)
    for t in range(math.ceil(start), math.floor(end) + 1):
        x, y = view(tip(keys, t))
        out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="1.7" fill="{color if a <= t <= b else SOFT}"/>')
    x, y = view(tip(keys, start))
    out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="3.4" fill="#ffffff" stroke="{SOFT}" stroke-width="1.4"/>')
    x, y = view(tip(keys, hit))
    out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="5" fill="{color}" stroke="#ffffff" stroke-width="2"/>')
    return out


def cell(x0, y0, size, title, note, moves, step, reach, loose=None):
    """moves: [keys, start, hit, end, hand, butt] of the hands that strike. size: scale, and the
    heights of the view from above, of its middle and of the view from the side."""
    scale, top, middle, side = size
    out = [text(x0 + 8, y0 + 14, title, 12, weight=600), text(x0 + 8, y0 + 29, note, 10.5, SOFT)]
    cx, cy = x0 + CELL / 2, y0 + 36 + middle
    gx, ground = x0 + CELL * 0.42, y0 + 36 + top + side - 8
    above = lambda p: (cx + p[0] * scale, cy - p[2] * scale)
    beside = lambda p: (gx + p[2] * scale, ground - (p[1] + SHOULDER) * scale)
    # From above: shoulders, head, enemy, step.
    s = scale
    out.append(f'<rect x="{n(cx - .28 * s)}" y="{n(cy - .13 * s)}" width="{n(.56 * s)}" height="{n(.26 * s)}" '
               f'fill="#d9d9d9"/><rect x="{n(cx - .13 * s)}" y="{n(cy - .13 * s)}" width="{n(.26 * s)}" '
               f'height="{n(.26 * s)}" fill="{FAINT}"/>')
    out.append(f'<rect x="{n(cx - .3 * s)}" y="{n(cy - (reach + .45) * s)}" width="{n(.6 * s)}" '
               f'height="{n(.6 * s)}" fill="none" stroke="{FAINT}"/>')
    # From the side: legs and body, head, enemy, ground.
    out.append(line(x0 + 8, ground, x0 + CELL - 8, ground, FAINT))
    out.append(f'<rect x="{n(gx - .12 * s)}" y="{n(ground - 1.4 * s)}" width="{n(.24 * s)}" height="{n(1.4 * s)}" '
               f'fill="#d9d9d9"/><rect x="{n(gx - .22 * s)}" y="{n(ground - 1.85 * s)}" width="{n(.44 * s)}" '
               f'height="{n(.44 * s)}" fill="{FAINT}"/>')
    out.append(f'<rect x="{n(gx + (reach - .15) * s)}" y="{n(ground - 1.8 * s)}" width="{n(.6 * s)}" '
               f'height="{n(1.8 * s)}" fill="none" stroke="{FAINT}"/>')
    d = step["distance"]
    if d:
        out.append(line(cx, cy + (d + .2) * s, cx, cy + .2 * s, INK, 1.6))
        out.append(arrow([(cx, cy + (d + .2) * s), (cx, cy + .2 * s + 3)], INK))
        out.append(text(cx + 5, cy + (d / 2 + .3) * s + 3, n2(d), 10, INK))
    for view in (above, beside):
        for keys, start, hit, end, hand, butt in moves:
            if butt:
                x, y, z = tip(keys, hit)
                a, b = view((0, 0, 0)), view((x * -reach / math.hypot(x, y, z), y * -.6, -z * reach / math.hypot(x, y, z)))
                out.append(line(*a, *b, HAND[hand], 3.5, 'stroke-linecap="round"'))
                out.append(f'<circle cx="{n(b[0])}" cy="{n(b[1])}" r="5" fill="{HAND[hand]}" stroke="#ffffff" stroke-width="2"/>')
                line_, pts = stroke(keys, start, end, view, SOFT, 1.2)
                out += [line_, arrow(pts, SOFT)]
                continue
            a, b = view((0, 0, 0)), view(tip(keys, hit))
            if loose:
                # The shaft turns about a point of its own; the fists stay where they let go.
                x, y, z = tip(keys, hit)
                middle = (0, y, .6 + loose["ahead"])
                a = view((-x, y, 2 * middle[2] - z))
                fx, fy = view((0, y, .6))
                out.append(f'<rect x="{n(fx - 4)}" y="{n(fy - 4)}" width="8" height="8" fill="{INK}"/>')
            out.append(line(*a, *b, HAND[hand], 1.4, 'stroke-opacity="0.45"'))
            out += track(keys, start, hit, end, view, HAND[hand])
    return out


def n2(v):
    return f"{v:.2f}".rstrip("0").rstrip(".")


def moves(k):
    leaps = "flight" in k["heavy"]
    every = [m["path"] for m in (*([] if leaps else [k["heavy"]]), *k["ways_in"].values())] + list(k["path"].values())
    spots = [place(curve(keys, i / 4)) for keys in every for i in range(int(keys[-1][0] * 4) + 1)]
    aside = max(abs(p[0]) for p in spots)
    behind = max(0.9, *(-p[2] for p in spots), *(b["step"]["distance"] + .3 for b in k["phrase"]))
    ahead = max(p[2] for p in spots) + .5
    high = max(2.0, *(p[1] + SHOULDER for p in spots))
    scale = min(44, (CELL / 2 - 10) / aside, CELL * .42 / (behind + .2), CELL * .56 / ahead)
    top, side = (ahead + behind) * scale + 14, high * scale + 22
    size = (scale, top, ahead * scale + 4, side)
    first, second = [], []
    for i, b in enumerate(k["phrase"]):
        first.append((f"{i + 1} {b['name']}", f"tick {n(b['start'])} · hit {n(b['hit'])} · {n(b['end'])}",
                      [[k["path"][b["hand"]], b["start"], b["hit"], b["end"], b["hand"], b.get("edge") == "butt"]],
                      b["step"], b["tip"], b.get("loose")))
    h = k["heavy"]
    if not leaps:
        second.append(("Heavy", f"{h['name']} · hit {n(h['hit'])}",
                       [[h["path"], 0, h["hit"], h["ticks"], "main", False]], h["step"], h["tip"]))
    for key, m in k["ways_in"].items():
        second.append((WAYS[key], f"{m['name']} · hit {n(m['hit'])}",
                       [[m["path"], 0, m["hit"], m["ticks"], m["hand"], m.get("edge") == "butt"]],
                       m["step"], m["tip"]))
    columns = max(len(first), len(second))
    height = 36 + top + side + 16
    w, y = columns * CELL + 24, 62
    out = [text(20, 26, f"{k['name']}: {k['count']}", 16, weight=600),
           text(20, 45, "Way of the weapon's end. Above: from the top, ahead is up. Below: from the side, ahead is right. "
                "Thick = strike, a dot every tick.", 11.5, SOFT)]
    out.append(text(20, 60, "Dashed = gathering, ring = where it starts, arrow = where it goes on. Black arrow = step, in blocks."
                    + (" Blue: weapon hand, orange: other hand." if "pair" in k else ""), 11.5, SOFT))
    y = 74
    for row in (first, second):
        for i, c in enumerate(row):
            out += cell(12 + i * CELL, y, size, *c)
        y += height
        if row is first:
            out.append(line(20, y - 8, w - 20, y - 8, GRID))
    if leaps:
        out.append(line(20, y - 8, w - 20, y - 8, GRID))
        more, deep = leap(h, y, w)
        out += more
        y += deep
    return svg(w, y, out, f"{k['name']}: way of the blade for each blow")


def kept(k):
    """A move that is kept for combat abilities and is in no weapon's combo."""
    keys = k["path"]["main"]
    size = (32, 5.6 * 32, 3.3 * 32, 3 * 32)
    out = [text(20, 26, f"Kept for combat abilities: {k['name'].lower()}", 16, weight=600),
           text(20, 45, "In no weapon's combo. Black square = the fists", 11.5, SOFT),
           text(20, 60, "while the weapon turns by itself.", 11.5, SOFT)]
    for i, b in enumerate(k["phrase"]):
        out += cell(12 + i * CELL, 74, size, b["name"], f"tick {n(b['start'])} · hit {n(b['hit'])} · {n(b['end'])}",
                    [[keys, b["start"], b["hit"], b["end"], "main", False]], b["step"], b["tip"], b.get("loose"))
    return svg(len(k["phrase"]) * CELL + 24, 74 + 36 + size[1] + size[3] + 12, out, f"{k['name']}, kept for combat abilities")


def kept_table(k):
    free = next(b["loose"] for b in k["phrase"] if "loose" in b)
    out = [f"![{k['name']}, in no weapon's combo](combat-moves/pictures/loosed_ring.svg)", "",
           f"{n(k['ticks'])} ticks and {n2(k['damage'])} damage at speed {n2(k['speed'])}. Out of the hands from tick "
           f"{n(free['from'])} to {n(free['to'])}, its middle {n(free['ahead'])} block ahead of the fists at most.", "",
           "| Blow | From / **hit** / to | Step | Damage | Reach | Weapon | What cuts |", "|---|---|---|---|---|---|---|"]
    out += [f"| **{b['name']}** | {times(b)} | {stepped(b)} | {n2(b['damage'])} | {n2(b['tip'])} | {b['how']} | {b['cuts']} |"
            for b in k["phrase"]]
    return "\n".join(out)


def leap(h, y0, w):
    """A heavy attack that leaves the ground: the body at its moments, and below the whole way."""
    f, hit, cuts = h["flight"], h["hit"], [b["at"] for b in h["blows"]]
    out = [text(20, y0 + 16, f"Heavy: {h['name']}", 13, weight=600),
           text(20, y0 + 33, "The body from the side, ahead is right. Blue = the blade cuts, grey = it doesn't. "
                "Dotted: how high the leap is, in blocks.", 11.5, SOFT)]
    moments = [(0, "let go"), (f["launch"] - 1.5, "the blade pulls"), (6.2, "first pass cuts"),
               (f["top"], "top, blade under it"), (12.6, "blade behind and up"), (f["land"], "feet land"),
               (hit, "blade in the ground")]
    wide, s = (w - 24) / len(moments), 33
    ground = y0 + 208
    for i, (t, name) in enumerate(moments):
        ahead, up = feet(h, t)
        q = pose(h, t)
        middle = 12 + wide * (i + .5) - (q["tip"][0] + min(ahead - .3, q["head"][0])) / 2 * s
        at = lambda p: (middle + p[0] * s, ground - p[1] * s)
        out.append(line(12 + wide * i + 8, ground, 12 + wide * (i + 1) - 8, ground, FAINT))
        out.append(text(12 + wide * (i + .5), ground + 18, f"tick {n(t)}", 11.5, anchor="middle", weight=600))
        out.append(text(12 + wide * (i + .5), ground + 33, name, 10.5, SOFT, "middle"))
        if up:
            x, _ = at((ahead, 0))
            out.append(line(x, ground, x, ground - up * s, FAINT, 1, 'stroke-dasharray="2 2"'))
            out.append(text(x + 4, ground - 4, n(up), 10, SOFT))
        out += figure(q, at, any(a <= t <= b for a, b in cuts), s)
    # The whole way in one picture, and from above.
    y1 = ground + 56
    s, left, floor = 44, 150, y1 + 24 + 4.5 * 44
    side = lambda p: (left + p[0] * s, floor - p[1] * s)
    out.append(text(20, y1 + 4, "Way of the blade's end from the side, a dot every tick. Pale: the hip's.", 11.5, SOFT))
    out.append(line(20, floor, left + 6.1 * s, floor, FAINT))

    def way(point, a, b, color, width, more=""):
        count = max(2, int((b - a) * 10))
        d = " L".join("{} {}".format(*map(n, point(a + (b - a) * i / count))) for i in range(count + 1))
        return f'<path d="M{d}" fill="none" stroke="{color}" stroke-width="{width}" {more}/>'

    out.append(way(lambda t: side(pose(h, t)["hip"]), 0, hit, FAINT, 5, 'stroke-opacity="0.55" stroke-linecap="round"'))
    plan = lambda t: (left + 6.7 * s + (feet(h, t)[0] + place(curve(h["path"], t))[2] + 2.6) * s,
                      y1 + 24 + 2.4 * s + place(curve(h["path"], t))[0] * s)
    for view, last in ((lambda t: side(flown(h, t)), hit), (plan, h["ticks"])):
        out.append(way(view, 0, last, SOFT, 1.2, 'stroke-dasharray="3 3"'))
        out += [way(view, a, b, HAND["main"], 4, 'stroke-linecap="round"') for a, b in cuts]
        for t in range(0, last + 1):
            x, y = view(t)
            out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="1.7" fill="{HAND["main"] if any(a <= t <= b for a, b in cuts) else SOFT}"/>')
        for t in (0, *(t for t, _ in moments[1:])) if last == hit else (0, 5, 10, hit, 38, h["ticks"]):
            x, y = view(t)
            out.append(text(x + 6, y - 5, n(t), 10.5, INK))
    x = left + 6.7 * s
    out.append(text(x + .3 * s, y1 + 4, "The same from above, to the end at tick " + n(h["ticks"]), 11.5, SOFT))
    for t, name in ((0, "from"), (hit, "to")):
        cx, cy = x + (feet(h, t)[0] + 2.6) * s, y1 + 24 + 2.4 * s
        out.append(f'<rect x="{n(cx - .13 * s)}" y="{n(cy - .28 * s)}" width="{n(.26 * s)}" height="{n(.56 * s)}" fill="#d9d9d9"/>')
        out.append(text(cx, cy + .28 * s + 12, name, 10, SOFT, "middle"))
    return out, floor + 24 - y0


def figure(q, at, cuts, s):
    out = []
    for a, b in (("hip", "neck"), ("hip", "knee"), ("knee", "foot"), ("neck", "fists")):
        out.append(line(*at(q[a]), *at(q[b]), INK, 3.4, 'stroke-linecap="round"'))
    out.append(line(*at(q["fists"]), *at(q["tip"]), HAND["main"] if cuts else "#8a8a8a", 4.5, 'stroke-linecap="round"'))
    x, y = at(q["head"])
    out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="{n(.2 * s)}" fill="{INK}"/>')
    x, y = at(q["fists"])
    out.append(f'<circle cx="{n(x)}" cy="{n(y)}" r="2.6" fill="#ffffff" stroke="{INK}" stroke-width="1.4"/>')
    return out


# ------------------------------------------------------------------ tables

def times(b):
    return f"{n(b['start'])} / **{n(b['hit'])}** / {n(b['end'])}"


def stepped(m):
    s = m["step"]
    said = f"{n2(s['distance'])} {s['foot']}" if s["distance"] else ("stands" if s["foot"] == "both" else "-")
    if "step_after" in m:
        said += f", then {n2(-m['step_after']['distance'])} back"
    return said


def table(k):
    out = [f"![{k['name']}: the way of each blow](combat-moves/pictures/{k['id']}.svg)", "",
           "| | Blow | From / **hit** / to | Step | Damage | Weight | Leads | Weapon | Into the next |",
           "|---|---|---|---|---|---|---|---|---|"]
    for i, b in enumerate(k["phrase"]):
        name = b["name"] + (", *same click*" if i and k["phrase"][i - 1]["tap"] == b["tap"] else "")
        out.append(f"| {i + 1} | **{name}** | {times(b)} | {stepped(b)} | {100 * b['damage'] / k['damage']:.0f} % | "
                   f"{b['weight']} | {b['leads']} | {b['how']} | {b['next']} |")
    h = k["heavy"]
    out += ["", "| | Move | Stands for | Hit / end | Step | How |", "|---|---|---|---|---|---|",
            f"| Heavy | **{h['name']}** | - | {n(h['hit'])} / {n2(h['ticks'])} | {stepped(h)} | {h['how']} |"]
    for key, m in k["ways_in"].items():
        out.append(f"| {WAYS[key]} | **{m['name']}** | click {m['instead_of_tap']} | {n(m['hit'])} / {n2(m['ticks'])} | "
                   f"{stepped(m)} | {m['how']} |")
    if "flight" in h:
        f, (first, second) = h["flight"], h["blows"]
        free = h["hit"] + h["hold_after"]
        out += ["", f"| {h['name']} | Tick | |", "|---|---|---|",
                "| Let go | 0 | out of the deep crouch |",
                f"| Last moment to roll | {n(f['roll_until'])} | the blade is coming up behind, the feet still stand |",
                f"| Take-off | {n(f['launch'])} | both feet |",
                f"| First pass cuts | {n(first['at'][0])} to {n(first['at'][1])} | damage {n2(first['damage'])} |",
                f"| Top | {n(f['top'])} | {n2(f['up'])} blocks up, body upside down |",
                f"| Feet land | {n(f['land'])} | {n2(h['step']['distance'])} blocks ahead |",
                f"| **Blade in the ground** | **{n(h['hit'])}** | damage {n2(second['damage'])}, "
                f"its end {n(flown(h, h['hit'])[0])} blocks from the start |",
                f"| Blade comes out | {n(free)} | it has rested {n(h['hold_after'])} ticks |",
                f"| Free again | {n2(h['ticks'])} | blade low behind the right side |"]
    cuts = [(b["name"], b["cuts"]) for b in k["phrase"] if "cuts" in b]
    cuts += [(m["name"], m["cuts"]) for m in (h, *k["ways_in"].values()) if "cuts" in m]
    if cuts:
        out += ["", "| Blow | What cuts, and where edge and flat look |", "|---|---|"]
        out += [f"| {name} | {said} |" for name, said in cuts]
    if "steer" in k:
        out += ["", "Steered last blow, in blocks: " + ", ".join(f"{w} {n2(d)}" for w, d in k["steer"].items()) + "."]
    return "\n".join(out)


def overview(kinds):
    out = ["| Kind | Count | Ticks between hits, last one back to the start | Phrase | Clicks | Steps | Reach: first blow, farthest |",
           "|---|---|---|---|---|---|---|"]
    for k in kinds.values():
        steps = sum(b["step"]["distance"] for b in k["phrase"])
        far = max(b["tip"] + b["step"]["distance"] for b in k["phrase"])
        near = k["phrase"][0]["tip"] + k["phrase"][0]["step"]["distance"]
        today = f" (today {n(k['reach_today'][0])}-{n(k['reach_today'][1])})" if "reach_today" in k else ""
        out.append(f"| {k['name']}{'' if k['status'] != 'proposed' else ' *'} | {k['count'].replace('|', '')} | "
                   f"{' '.join(n(g) for g in gaps(k))} | {n2(k['ticks'])} ticks, {n2(k['damage'])} | "
                   f"{k['phrase'][-1]['tap']} | {n(steps)} | {n(near)}, {n(far)}{today} |")
    return "\n".join(out)


def document(kinds, said):
    """The document with its tables made new."""
    for key, body in [("overview", overview(kinds)), *((k, table(v)) for k, v in kinds.items()),
                      ("loosed_ring", kept_table(ring()))]:
        begin, end = f"<!-- numbers:{key} -->", f"<!-- /numbers:{key} -->"
        a, b = said.index(begin) + len(begin), said.index(end)
        said = said[:a] + "\n" + body + "\n" + said[b:]
    return said


def ring():
    return json.loads((HERE / "kept" / "loosed_ring.json").read_text())


def everything():
    kinds = load()
    for key, k in kinds.items():
        k["id"] = key
    files = {HERE / "pictures" / "rhythms.svg": rhythms(kinds)}
    files |= {HERE / "pictures" / f"{key}.svg": moves(k) for key, k in kinds.items()}
    files[HERE / "pictures" / "loosed_ring.svg"] = kept(ring())
    files[DOC] = document(kinds, DOC.read_text())
    return files


if __name__ == "__main__":
    for file, content in everything().items():
        file.write_text(content)
