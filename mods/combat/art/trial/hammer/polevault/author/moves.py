"""The pole vault as numbers. Pure Python: pose.py poses the rig from it.

Ticks. Fighter space: left, forward, up. Forward is counted from where the press came.
body:   tick, hips left, forward, up from the root, belt yaw, pelvis pitch, chest yaw, chest pitch,
        bank, look pitch. Pitch forward is positive.
feet:   tick, 'w', left, forward, up in the world (and the height of the step that arrives there)
        or 'b', swing forward of the pelvis's own down, spread, length: a toe hung from the hip
hammer: tick, hands (left, forward, up from the neck in the chest's frame), alpha, beta, pin. alpha turns the haft in the fighter's plane: 0 ahead, 90 up, 180 behind, -90 down.
        beta tips it to the left. A pinned key lays a rim on SPOT and hangs the body from the haft.

The root is the game's: a run, then a throw that only gravity changes, then the landing place.
"""
import math

SPAN, NEAR, FAR, FLOOR = .165, .276, .517, .03
RUN = .27                    # blocks a tick the sprint brings into the press, measured
L = 8.0                      # the head bites and the feet leave
VY, VZ, G = .390625, .142, .0390625
AIR = 2*VY/G                 # 20 ticks on level ground
LAND = L+AIR
END = LAND+25
ZL = RUN*L
ZLAND = ZL+VZ*AIR


def root(t):
    if t <= L:
        return RUN*max(0, t), 0
    a = min(t, LAND)-L
    return ZL+VZ*a, max(0, VY*a-.5*G*a*a)


def interp(t, rows):
    if t <= rows[0][0]:
        return list(rows[0])
    for i, (a, b) in enumerate(zip(rows, rows[1:])):
        if t <= b[0]:
            p, n = rows[max(0, i-1)], rows[min(i+2, len(rows)-1)]
            u = (t-a[0])/(b[0]-a[0])

            def slope(x, y, z, h0, h1):
                d0, d1 = (y-x)/h0 if h0 else 0, (z-y)/h1 if h1 else 0
                return 0 if d0*d1 <= 0 else 2*d0*d1/(d0+d1)
            h = b[0]-a[0]
            out = []
            for x, y, z, w in zip(p, a, b, n):
                m0 = slope(x, y, z, a[0]-p[0], h)*h
                m1 = slope(y, z, w, h, n[0]-b[0])*h
                out.append((2*u**3-3*u*u+1)*y+(u**3-2*u*u+u)*m0+(-2*u**3+3*u*u)*z+(u**3-u*u)*m1)
            return out
    return list(rows[-1])


def track(t, rows):
    return interp(t, rows)[1:]


HOME = (0, 0, .59, -36, 0, -72, 8, 0, 5)
A = L   # the air clock: A+n is n ticks after the feet leave
BODY = [
    (0, *HOME),
    (2, -.03, .02, .60, -40, 0, -78, 14, -4, 8),
    (4, -.02, .04, .64, -22, 4, -38, 12, -6, 5),
    (6.5, 0, .05, .68, -6, 6, -4, 6, 0, -10),
    (7.5, 0, .05, .70, -2, 6, 2, 0, 0, -18),
    (A+0.75, 0, .03, .73, 0, 5, 6, -8, 0, -25),
    (A+1.25, 0, .12, .68, 0, 15, 4, 0, 0, -15),
    (A+2, -.08, .23, .56, 0, 30, 2, 20, 0, 0),
    (A+2.75, -.13, .33, .45, 0, 45, 0, 45, 0, 15),
    (A+3, -.16, .36, .38, 0, 52, 0, 58, 0, 25),
    (A+4.25, -.08, .36, .45, 0, 52, 0, 30, 0, 5),
    (A+5.5, 0, .25, .50, 0, 40, 0, -5, 0, -15),
    (A+7, 0, .15, .55, 0, 36, 0, -21, 0, -25),
    (A+8, 0, .10, .58, 0, 40, 0, -26, 0, -30),
    (A+9.5, 0, .05, .60, 0, 48, 0, -38, 0, -32),
    (A+12, 0, .05, .62, 0, 30, 0, 15, 0, 15),
    (A+14, 0, .05, .62, 0, -15, 0, 50, 0, 35),
    (A+17, 0, -.18, .52, 0, -5, 0, 48, 0, 30),
    (A+19, .02, .04, .45, 0, 5, 0, 42, 0, 25),
    (A+20, .03, .24, .47, 0, 10, -8, 40, 0, 20),
    (A+21.5, 0, .18, .38, 0, 14, -10, 48, 0, 22),
    (A+24, 0, .18, .42, 0, 12, -10, 44, 0, 20),
    (A+27, 0, .12, .38, -4, 16, -12, 50, 0, 22),
    (A+30.5, .03, -.06, .44, -14, 12, -28, 36, 6, 12),
    (A+33.5, .06, -.04, .50, -26, 8, -52, 24, 9, 8),
    (A+36, .04, -.03, .54, -32, 5, -66, 16, 6, 6),
    (A+38, .01, -.01, .57, -35, 2, -72, 10, 2, 5),
    (A+41, *HOME),
]
FEET = {
    'r': [(0, 'w', -.22, -.07, 0), (.5, 'w', -.22, -.07, 0), (3, 'w', -.24, RUN*3+.40, 0, .14),
          (5.75, 'w', -.24, RUN*3+.40, 0), (A, 'b', 55, 4, .50), (A+1.75, 'b', 20, 4, .62),
          (A+3, 'b', -20, 5, .70), (A+7, 'b', -16, 12, .72), (A+9, 'b', -38, 16, .68),
          (A+14, 'b', 110, 8, .42), (A+17.5, 'b', 70, 10, .55), (A+19, 'b', 6, 16, .67), (A+20, 'w', -.34, ZLAND+.06, 0),
          (A+37.5, 'w', -.34, ZLAND+.06, 0), (A+40.5, 'w', -.22, ZLAND-.07, 0, .06), (END, 'w', -.22, ZLAND-.07, 0)],
    'l': [(0, 'w', .20, .22, 0), (2.5, 'w', .20, .22, 0), (5.75, 'w', .22, RUN*5.75+.25, 0, .16),
          (7.5, 'w', .22, RUN*5.75+.25, 0), (A+0.75, 'b', -22, 4, .75), (A+1.75, 'b', -34, 4, .74), (A+3, 'b', -34, 5, .72),
          (A+7, 'b', -30, 13, .68), (A+9, 'b', -54, 17, .60), (A+14, 'b', 100, 8, .45),
          (A+17.5, 'b', 60, 10, .58), (A+19, 'b', 30, 16, .67), (A+20, 'w', .32, ZLAND+.44, 0), (A+34, 'w', .32, ZLAND+.44, 0),
          (A+37, 'w', .20, ZLAND+.22, 0, .06), (END, 'w', .20, ZLAND+.22, 0)],
}
# The rim that bites, in the world: left and forward.
SPOT = (-.30, ZL+VZ*.75+1.06)
STAND = (-.12, ZLAND+2.50)   # where the cap comes down
CARRY = (-.98, .15, .10)   # where face A looks in the carry the clip starts from
HAMMER = [
    # tick, hands, alpha, beta, pin, patch. No key names a face: see faces().
    (0, (0, 0.35, -0.33), 186.50, -10.00, 0, ''),
    (1.5, (-0.08, 0.3, -0.15), 153.47, -13.48, 0, ''),
    (3, (-0.14, 0.28, 0), 118.28, -39.37, 0, ''),
    (4.5, (-0.12, 0.3, 0.1), 69.80, -43.50, 0, ''),
    (5.75, (-0.05, 0.3, 0.3), 36.99, -20.43, 0, ''),
    (A+0.75, (0, 0.2, 0.52), -34.00, -3.00, 1, 'A.tip'),
    (A+1.25, (0, 0.28, 0.5), -45.00, -2.00, 1, 'A.tip'),
    (A+2, (0, 0.3, 0.3), -60.50, -1.00, 1, 'A.tip'),
    (A+2.75, (0, 0.3, 0), -76.00, 0.00, 1, 'A.tip'),
    (A+3, (0, 0.3, -0.2), -83.00, 0.00, 1, 'A.tip'),
    (A+4.25, (0, 0.22, -0.15), -112.00, 0.00, 0, ''),
    (A+5.25, (0.02, 0.05, 0.15), -150.00, 6.00, 0, ''),
    (A+6.25, (0.05, -0.08, 0.36), -178.00, 15.00, 0, ''),
    (A+7, (0.08, -0.14, 0.44), -190.00, 19.00, 0, ''),
    (A+8.5, (0.08, -0.18, 0.46), -205.00, 20.00, 0, ''),
    (A+10, (0.08, -0.22, 0.46), -222.00, 19.00, 0, ''),
    (A+12, (0.04, -0.02, 0.5), -250.00, -19.57, 0, ''),
    (A+14, (0, 0.25, 0.4), -285.00, -17.62, 0, ''),
    (A+16, (0, 0.38, 0.22), -308.00, -8.81, 0, ''),
    (A+18, (0, 0.42, 0.02), -332.00, -1.96, 0, ''),
    (A+20, (0, 0.42, -0.18), -360.00, 0.00, 1, 'A.near'),
    (A+24, (0, 0.42, -0.18), -360.00, 0.00, 1, 'A.near'),
    (A+27, (0, 0.4, -0.45), -343.00, 0.00, 1, 'A.near'),
    (A+30.5, (-0.1, 0.36, -0.44), -314.82, -35.18, 0, ''),
    (A+33.5, (-0.16, 0.3, -0.44), -270.00, -54.57, 0, ''),
    (A+36, (-0.14, 0.2, -0.42), -225.18, -35.18, 0, ''),
    (A+38, (-0.06, 0.3, -0.38), -208.71, -8.79, 0, ''),
    (A+41, (0, 0.35, -0.33), -173.50, -10.00, 0, ''),
    (END, (0, 0.35, -0.33), -173.50, -10.00, 0, ''),
]
STEP = .125


def faces():
    """Both caps are equally good, so nothing ever turns the head about its haft to show one.
    The head starts as the carry holds it and after that only the haft's own path turns it.
    The low swings round the right side and the pass over the right shoulder in the tuck are
    shaped so that this alone stands the drum in the fighter's plane at the plant, flat at the
    landing and across in the carry."""
    def axis(a, b):
        a, b = math.radians(a), math.radians(b)
        return (math.sin(b), math.cos(b)*math.cos(a), math.cos(b)*math.sin(a))

    def norm(x):
        n = math.sqrt(sum(c*c for c in x))
        return tuple(c/n for c in x)
    keys = [(r[0], r[2], r[3]) for r in HAMMER]
    face, table, fine = CARRY, [], 16
    for i in range(round(END/STEP)*fine+1):
        _, al, be = interp(i*STEP/fine, keys)
        d = axis(al, be)
        dot = sum(x*y for x, y in zip(face, d))
        face = norm(tuple(x-dot*y for x, y in zip(face, d)))
        if i % fine == 0:
            table.append(face)
    return table


FACES = faces()


def body(t):
    return track(t, BODY)


def hammer(t, radius):
    rows = [(r[0], *r[1], r[2], r[3]) for r in HAMMER]
    x = interp(t, rows)
    i = min(max(t, 0), END)/STEP
    k = min(int(i), len(FACES)-2)
    face = [a+(b-a)*(i-k) for a, b in zip(FACES[k], FACES[k+1])]
    pin, patch, spot = 0, 'A.tip', SPOT
    for a, b in zip(HAMMER, HAMMER[1:]):
        if a[0] <= t <= b[0]:
            u = (t-a[0])/(b[0]-a[0])
            if a[4] and b[4]:
                pin, patch = 1, a[5]
            elif b[4]:
                pin, patch = u*u, b[5]         # it arrives with its speed
            elif a[4]:
                pin, patch = (1-u)**2, a[5]    # and tears out
            break
    if t > LAND-8:
        spot = (STAND[0], STAND[1]-radius)
    # Draw in on the descent, then drive the haft out through both hands.
    grip = interp(t, [(0, 0), (LAND-6, 0), (LAND-2.5, -.40),
                      (LAND, .25), (LAND+7, .25), (LAND+12, 0), (END, 0)])[1]
    return dict(hands=x[1:4], alpha=x[4], beta=x[5], face=face, pin=pin, patch=patch,
                spot=(*spot, 0), grip=float(grip))


def foot(side, t, world, hung):
    rows = FEET[side]

    def at(r):
        return world(r[2:5]) if r[1] == 'w' else hung(*r[2:5])
    if t <= rows[0][0]:
        return at(rows[0])
    for a, b in zip(rows, rows[1:]):
        if t <= b[0]:
            u = (t-a[0])/(b[0]-a[0])
            e = u*u*(3-2*u)
            if a[1] == b[1] == 'b':
                p = hung(*(x+(y-x)*e for x, y in zip(a[2:5], b[2:5])))
            else:
                p = at(a).lerp(at(b), e)
            if b[1] == 'w' and len(b) > 5:
                p.z += b[5]*math.sin(math.pi*u)**1.3
            return p
    return at(rows[-1])


def knee(side, t):
    return .5, 1.0, .2


def elbow(side, t):
    return .9, -.3, -.9


LABELS = [(0, 'run, head over the right shoulder'), (L, 'PLANT, feet leave'), (A+2.75, 'pole upright, push off'),
          (A+3.75, 'head torn out'), (A+7, 'ARCH'), (A+9, 'start tuck'), (A+10, 'top'), (A+14, 'tucked'),
          (A+18, 'cap on the target'), (A+20, 'LAND'), (A+24, 'lever onto the near rim'), (A+27, 'haul round'), (A+41, 'carry')]


def label(t):
    name = ''
    for at, text in LABELS:
        if t >= at:
            name = text
    return name


# eye and aim (left, forward, up), and whether it follows the root: as the stand films
CAMERAS = [('Rear', (-2.4, -4.6, 2.8), (0, 1.0, 1.6), True), ('Side', (-5.4, .3, 1.7), (0, .3, 1.6), True),
           ('Wide', (-10, 6.4, 3), (0, 6.4, 2.7), False)]
TARGETS = {'Husk': [(0, 0, ZLAND+2.50, 0, 0), (END, 0, ZLAND+2.50, 0, 0)]}


def cut():
    """Marks for the splitter, in 80 Hz frames."""
    def f(t):
        n = round(t*4)
        if abs(n-t*4) > 1e-6:
            raise ValueError(f"{t} is off the quarter-tick clock")
        return n
    supports = [["right_toe", 0, f(.5), "pivot"], ["right_toe", f(3.5), f(5.75), "pivot"],
                ["right_toe", f(LAND+.5), f(A+37.5), "pivot"], ["right_toe", f(A+40.5), f(END), "pivot"],
                ["left_toe", 0, f(1.75), "pivot"], ["left_toe", f(5.75), f(7), "pivot"],
                ["left_toe", f(LAND+.5), f(A+34), "pivot"], ["left_toe", f(A+37), f(END), "pivot"]]
    events = dict(entries={"catch": 0}, supports=supports, danger=[f(HIT[0]), f(HIT[1]), f(HIT[2])],
                  markers={"main_half_turn": 0, "launch": f(L), "landing": f(LAND)}, patches={},
                  **{"yield": f(LEAVE)})
    return dict(frames=[0, f(END)], events=events,
                throw=dict(launch=[L, 0, VY, VZ], gravity=G, apex=L+AIR/2, fall=L+AIR/2+4, landing=LAND))


HIT = (A+17, A+20.25, A+18)   # the cap is dangerous from, until, and meets a standing target at
LEAVE = A+26
