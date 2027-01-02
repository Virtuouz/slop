"""Shape the haft's path so that it alone turns the head where the move needs it.

python3 -B mods/combat/art/trial/hammer/polevault/author/tune.py
Both caps of the head are equally good, so no key may turn the head about its haft. A head that is
only carried along still turns when the haft goes round a loop: by the part of the sphere the loop
encloses. This solves three numbers so that the carried head stands in the fighter's plane at the
plant, flat at the landing and across in the carry: how high the head goes over the right shoulder
on the way in, how far to the right it passes in the tuck, and how high it is hauled round on the
way home. It prints the hammer rows for moves.py and where the carried face ends."""
import math
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))
import moves as M

def axis(a, b):
    a, b = math.radians(a), math.radians(b)
    return (math.sin(b), math.cos(b)*math.cos(a), math.cos(b)*math.sin(a))
def norm(x):
    n = math.sqrt(sum(c*c for c in x)); return tuple(c/n for c in x)
def carried(rows, face, t0, t1, n=4000):
    keys = [(r[0], r[2], r[3]) for r in rows]
    for k in range(n+1):
        t = t0+(t1-t0)*k/n
        _, al, be = M.interp(t, keys)
        d = axis(al, be)
        dot = sum(x*y for x, y in zip(face, d))
        face = norm(tuple(x-dot*y for x, y in zip(face, d)))
    return face
def off(face, want):
    c = abs(sum(x*y for x, y in zip(face, norm(want))))
    return math.degrees(math.acos(min(1, c)))
A, END = M.A, M.END
def ab(phi, delta, turn=0):
    p, d = math.radians(phi), math.radians(delta)
    x = (-math.sin(p)*math.cos(d), math.cos(p)*math.cos(d), -math.sin(d))
    a = math.degrees(math.atan2(x[2], x[1]))
    return (a if a >= 0 else a+360)+turn, math.degrees(math.asin(x[0]))
def rows(d1, b2, d3, tilt=20):
    r = [(0, (0, .35, -.33), 186.5, -10, 0, '')]
    for t, hands, phi, k in ((1.5, (-.08, .30, -.15), 165, .6), (3, (-.14, .28, 0), 120, 1), (4.5, (-.12, .30, .10), 70, 1), (5.75, (-.05, .30, .30), 25, .8)):
        r.append((t, hands, *ab(phi, -d1*k), 0, ''))
    r += [(A+0.75, (0, .20, .52), -34, -3, 1, 'A.tip'), (A+1.25, (0, .28, .50), -45, -2, 1, 'A.tip'),
          (A+2, (0, .30, .30), -60.5, -1, 1, 'A.tip'), (A+2.75, (0, .30, 0), -76, 0, 1, 'A.tip'),
          (A+3, (0, .30, -.2), -83, 0, 1, 'A.tip'), (A+4.25, (0, .22, -.15), -112, 0, 0, ''),
          (A+5.25, (.02, .05, .15), -150, tilt*.3, 0, ''), (A+6.25, (.05, -.08, .36), -178, tilt*.75, 0, ''),
          (A+7, (.08, -.14, .44), -190, tilt*.95, 0, ''), (A+8.5, (.08, -.18, .46), -205, tilt, 0, ''),
          (A+10, (.08, -.22, .46), -222, tilt*.95, 0, ''), (A+12, (.04, -.02, .50), -250, b2, 0, ''),
          (A+14, (0, .25, .40), -285, b2*.9, 0, ''), (A+16, (0, .38, .22), -308, b2*.45, 0, ''),
          (A+18, (0, .42, .02), -332, b2*.1, 0, ''), (A+20, (0, .42, -.18), -360, 0, 1, 'A.near'),
          (A+24, (0, .42, -.18), -360, 0, 1, 'A.near'), (A+27, (0, .40, -.45), -360+17, 0, 1, 'A.near')]
    for t, hands, phi, k in ((A+30.5, (-.10, .36, -.44), 45, 1), (A+33.5, (-.16, .30, -.44), 90, 1), (A+36, (-.14, .20, -.42), 135, 1), (A+38, (-.06, .30, -.38), 170, .8)):
        r.append((t, hands, *ab(phi, -d3*k, -360), 0, ''))
    r += [(A+41, (0, .35, -.33), -173.5, -10, 0, ''), (END, (0, .35, -.33), -173.5, -10, 0, '')]
    return r
def bis(fn, lo, hi):
    a = fn(lo)
    for _ in range(40):
        mid = (lo+hi)/2; m = fn(mid)
        if (m > 0) == (a > 0): lo, a = mid, m
        else: hi = mid
    return (lo+hi)/2
d1 = bis(lambda d: carried(rows(d, 0, 0), M.CARRY, 0, A+0.75)[0], 30, 50)
b2 = bis(lambda b: carried(rows(d1, b, 0), (0, .559, .829), A+0.75, A+20)[0], -35, 0)
want = norm((.98, -.15, -.10))
def end(d):
    f = carried(rows(d1, b2, d), (0, 0, 1), A+24, END)
    s = 1 if sum(x*y for x, y in zip(f, want)) > 0 else -1
    return f[2]-s*want[2]
d3 = bis(end, 22, 42)
R = rows(d1, b2, d3)
print('#', d1, b2, d3, 'ends', [round(x, 3) for x in carried(R, M.CARRY, 0, END)], off(carried(R, M.CARRY, 0, END), want))
for r in R:
    off = r[0]-A; name = 'END' if r[0] == END else f"A{off:+g}" if off > 0 else f"{r[0]:g}"
    print(f"    ({name}, {tuple(r[1])}, {r[2]:.2f}, {r[3]:.2f}, {r[4]}, {r[5]!r}),")
