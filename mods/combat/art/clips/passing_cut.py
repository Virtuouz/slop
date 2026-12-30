"""Passing Cut, the sword's ability: a long low step past the enemy with a flat cut that opens them on the way, and the
cut's own swing turns the body round to them.

Ticks and model pixels, drawn in the frame of the move: the engine carries that frame past the enemy and turns it to
them (pass and face in the graph), so nothing here goes forward or turns round by itself. The feet are in that frame
too. Both feet gather before the glide. Then the right foot pushes off and both are off the ground for the glide, the left one
lands under the body as the step ends, and the body turns on it while the right one swings round and lands. From tick 22
on it is the way to rest. Edit the tables and run it; README.md beside it says how to compile."""
from math import exp, hypot, log, pi, radians, sin, cos, sqrt
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, arm, bake, body, curve, edges, forearms, look, rot, sleeve, stock_roll, write

END = 28

# Tick, to the right, height, forward, hips' and chest's heading (to the right), lean, bank, head's heading, nod.
BODY = [
    (0, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
    (2.2, .8, 10.3, -1.3, -16, -30, 4, -3, 0, 2),
    (4.5, 1.0, 9.1, -2.0, -38, -62, 8, -5, 2, 4),
    (5.6, .9, 8.8, -1.4, -34, -58, 12, -5, 8, 5),
    (6.6, .4, 8.4, 1.0, -18, -30, 17, -2, 20, 6),
    (7.4, 0, 8.2, 2.0, 0, 0, 19, 2, 36, 6),
    (8.3, -.4, 8.3, 2.2, 16, 28, 17, 5, 52, 5),
    (9.2, -.6, 8.6, 1.8, 26, 44, 13, 6, 60, 4),
    (10.5, -.4, 9.2, 1.0, 30, 50, 8, 5, 60, 3),
    (12, -.2, 9.6, .6, 30, 48, 6, 4, 50, 2),
    (14, 0, 10.0, .2, 28, 44, 4, 3, 24, 1),
    (18, .2, 10.8, -.3, 20, 32, 3, 0, 6, 0),
    (22, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
    (28, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
]

# Tick, the upper arm's heading, dip, elbow plane and fold, then the blade's heading and elevation. The move turns to
# the enemy by itself from tick 6 on, by 20 degrees a tick: these count from where it faces then.
RIGHT = [
    (0, 48,42,24,72, 62,66),
    (2.2, -8,40,12,72, -36,58),
    (4.5, -54,36,2,66, -128,12),
    (5.6, -54,34,3,58, -123,8),
    (6.6, -44,30,6,42, -80,8),
    (7.4, -12,33,14,20, -21,4),
    (8.3, 28,34,20,20, 55,6),
    (9.2, 52,26,24,30, 97,10),
    (10.5, 62,20,24,44, 101,18),
    (14, 58,24,24,60, 85,40),
    (18, 54,38,24,70, 70,60),
    (22, 48,42,24,72, 62,66),
    (28, 48,42,24,72, 62,66),
]
# The same for the free arm, but its heading counts from the chest.
LEFT = [
    (0, -30,52,-20,62),
    (2.2, -14,38,-20,58),
    (4.5, -6,28,-20,52),
    (6.6, -30,40,-22,58),
    (8.3, -70,56,-24,56),
    (10.5, -84,50,-24,44),
    (16, -50,50,-22,58),
    (22, -30,52,-20,62),
    (28, -30,52,-20,62),
]
# Each foot: tick, to the right, forward, and how high off the ground.
FEET = [
    [(0, 3, -1.6, 0), (3.2, 3, -1.6, 0), (4.7, 3.2, -4.5, 1.8), (7.5, 3.4, -7.5, 2.4), (10.5, 4.2, -6.5, 1.8),
     (13.5, 5.2, -3.6, 1.7), (17, 3, -1.6, 0), (22, 3, -1.6, 0), (28, 3, -1.6, 0)],
    [(0, -3, 2.4, 0), (3, -3, 2.4, 0), (4.7, -3, 4.5, 1.6), (8, -2.6, 7.0, 1.8), (10, -1.5, 1.8, 1.4), (11.4, -.65, .25, 0),
     (17.5, -.65, .25, 0), (19, -2.2, 1.6, .9), (20.5, -3, 2.4, 0), (28, -3, 2.4, 0)],
]

# The own view. Tick, the fist to the right, up and ahead of the eyes in blocks, and the blade's heading and elevation.
OWN = [
    (0, .54,-.42,.78, 6,76),
    (2.2, .28,-.47,.80, -36,50),
    (4.5, -.10,-.48,.78, -92,22),
    (5.6, -.10,-.44,.78, -88,24),
    (6.6, .02,-.38,.84, -64,40),
    (7.4, .24,-.35,.88, -20,34),
    (8.3, .44,-.35,.84, 44,44),
    (9.2, .56,-.34,.80, 70,32),
    (10.5, .64,-.32,.76, 76,46),
    (14, .62,-.34,.76, 50,60),
    (18, .56,-.40,.78, 18,72),
    (22, .54,-.42,.78, 6,76),
    (28, .54,-.42,.78, 6,76),
]
# The free hand comes into sight as it reaches ahead of the wind-up.
OWN_LEFT = [
    (0, -.46,-.74,.56, -.62,-1.10,.24),
    (4.5, -.30,-.46,.70, -.58,-.86,.36),
    (9, -.62,-.64,.56, -.78,-1.02,.22),
    (16, -.48,-.76,.56, -.64,-1.12,.24),
    (22, -.46,-.74,.56, -.62,-1.10,.24),
    (28, -.46,-.74,.56, -.62,-1.10,.24),
]


def feet(t):
    return [(-right, max(0, lift), -ahead) for right, ahead, lift in (curve(t, keys) for keys in FEET)]


def deep(height, right, ahead, hips, soles):
    """The hips sink as far as a standing foot needs to stay where it is."""
    for side, (x, lift, z) in zip((1, -1), soles):
        a = radians(hips)
        far = hypot(-x-right-1.9*side*cos(a), -z-ahead+1.9*side*sin(a))
        reach = sqrt(max(1, 11.9**2-far**2)) + far/7 + lift
        # Softly, or the knee would snap.
        height -= .35*log(1+exp((height-reach)/.35))
    return height


ROLL = edges([k[0] for k in RIGHT], lambda t: arm(t, [(*k, 0) for k in RIGHT]), END)


def pose(t):
    right, height, ahead, hips, chest, lean, bank, head, nod = curve(t, BODY)
    # Hips, chest, arm: each a little after the one before it.
    chest = curve(t+.5, BODY)[4]
    main = arm(t, [(*k, 0) for k in RIGHT])
    main = (main[0], main[1], rot(main[2], Z(ROLL(t))))
    heading, dip, plane, fold = curve(t, LEFT)
    free = sleeve(chest+heading, dip, plane, fold)
    soles = feet(t)
    height = deep(height, right, ahead, hips, soles)
    drawn = body((-right, height, -ahead), Y(hips), rot(Y(chest), X(lean), Z(bank)), rot(Y(head), X(nod)),
                 main, (*free, main[2]), soles)
    del drawn["blade_l"]
    return drawn


def held(t):
    x, y, z, heading, elevation = curve(t, OWN)
    a, b = radians(heading), radians(elevation)
    return (x, y, z), (sin(a)*cos(b), sin(b), cos(a)*cos(b))


def own(t):
    x, y, z, heading, elevation = curve(t, OWN)
    ex, ey, ez = ELBOW(t)
    lx, ly, lz, fx, fy, fz = curve(t, OWN_LEFT)
    return {"hand_r": (look(heading, elevation), (-x, y, z)), "elbow_r": ((0, 0, 0, 1), (-ex, ey, ez)),
            "hand_l": (look(-60, 60), (-lx, ly, lz)), "elbow_l": ((0, 0, 0, 1), (-fx, fy, fz))}


ELBOW = forearms(END, held)

if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat/passing_cut.gltf", bake(END, stock_roll(pose, ROLL), own))
