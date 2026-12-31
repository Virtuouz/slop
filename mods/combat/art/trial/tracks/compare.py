"""Compare the rear take's body relative to the player with the offline chain."""
from bisect import bisect_left
import json
from math import dist
from pathlib import Path
import sys

PIXEL = .9375/16
LANDMARKS = ("neck", "right_fist", "left_fist")


def compare(table, trace):
    visits = {}
    for line in table.read_text().splitlines()[1:]:
        i, t, *points = map(float, line.split())
        visits.setdefault(i, []).append((t, points))
    previous, visit = -1, 0
    for line in trace.read_text().splitlines():
        frame = json.loads(line)
        if "clipTick" not in frame or "body" not in frame:
            continue
        t = frame["clipTick"]
        if t < previous - 1:
            visit += 1
        previous = t
        rows = visits[visit]
        i = bisect_left(rows, (t,))
        if i == len(rows) or t < rows[0][0]:
            continue
        a, start = rows[max(0, i-1)]
        b, end = rows[i]
        u = (t-a)/(b-a) if b > a else 0
        sample = [x+(y-x)*u for x, y in zip(start, end)]
        errors = []
        for j, name in enumerate(LANDMARKS):
            point = [(v-o)/PIXEL for v, o in zip(frame["body"][name], frame["at"])]
            errors.append(dist(point, sample[3*j:3*j+3]))
        yield visit, t, *errors


if __name__ == "__main__":
    print("visit", "tick", *LANDMARKS, sep="\t")
    for row in compare(*map(Path, sys.argv[1:])):
        print(*(round(v, 4) for v in row), sep="\t")
