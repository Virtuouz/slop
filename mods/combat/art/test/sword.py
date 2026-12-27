"""The sword's light phrase of docs/combat-moves: wrath cut, middle cut, and after a long "and" the high cut.

A trial for the film stand, not yet a weapon's own. Ticks and model pixels. One clip holds all three clicks and,
from tick 40 on, the way to rest. Edit the tables and run it; README.md beside it says how to compile."""
from math import atan2, degrees
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, arm, bake, body, curve, edges, look, rot, sleeve, write

END = 56
BLOCK = 16/.9375
# How far the steps have carried the body, in blocks. The graph has the same keys.
STEPS = [[(0, 0), (.5, .04), (3, .7), (8, .7)], [(8, 0), (8.5, .02), (11, .3), (21, .3)],
         [(21, 0), (25, 0), (25.5, .06), (28, .9), (40, .9)]]

# Tick, to the right, height, forward, hips' and chest's heading (to the right), lean, bank, head's heading, nod.
BODY = [
    (0, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
    (1.5, .9, 10.6, -1.6, 30, 54, -2, 4, 6, 1),
    (2.9, .5, 9.9, .6, -4, 22, 9, 1, 2, 3),
    (4, -.2, 9.2, 1.8, -30, -18, 17, -4, -2, 5),
    (5.5, -.7, 8.9, 2.0, -42, -46, 18, -6, -6, 5),
    (8, -1.1, 9.4, 1.0, -40, -56, 11, -5, -8, 3),
    (9.5, -.8, 9.9, .2, -26, -54, 6, -2, -6, 2),
    (10.9, 0, 10.3, .6, 6, -24, 5, 2, 0, 2),
    (12, .6, 10.4, .9, 28, 14, 6, 4, 5, 2),
    (13.5, 1.0, 10.4, .6, 38, 42, 4, 5, 8, 1),
    (17, 1.0, 11.0, -.5, 34, 48, -4, 4, 9, -1),
    (21, .4, 11.6, -1.3, 20, 34, -10, 2, 6, -4),
    (25.6, .1, 11.7, -1.9, 12, 24, -14, 0, 3, -5),
    (27.4, 0, 10.2, .8, -10, 8, 6, 0, 0, 2),
    (29, -.2, 7.8, 2.9, -22, -14, 32, -2, -2, 9),
    (30.6, -.4, 6.9, 3.2, -26, -26, 40, -3, -4, 12),
    (33.5, -.6, 7.2, 2.8, -22, -32, 33, -4, -5, 9),
    (37, -.4, 9.0, 1.4, -10, -24, 17, -3, -3, 4),
    (40, 0, 10.2, .4, 2, -8, 7, -1, 0, 1),
    (47, .2, 10.8, -.2, 12, 18, 3, 0, 3, 0),
    (56, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
]

# Tick, the upper arm's heading, dip, elbow plane and fold, then the blade's heading and elevation.
RIGHT = [
    (0, 48,42,24,72, 62,66),
    (1.6, 78,18,24,82, 112,58),
    (2.9, 48,22,24,52, 66,40),
    (4, 8,42,18,26, -2,6),
    (5.4, -28,54,10,22, -72,-26),
    (8, -52,44,4,50, -122,-10),
    (9.6, -54,34,2,64, -126,14),
    (10.9, -30,34,6,46, -66,14),
    (12, 6,42,14,24, 0,8),
    (13.5, 44,40,20,24, 74,20),
    (17, 68,16,24,54, 118,58),
    (21, 46,-18,20,84, 66,112),
    (25.6, 22,-46,12,78, 16,146),
    (27.4, 10,-30,10,58, 6,100),
    (29, 0,34,8,26, 0,0),
    (30.5, -6,58,6,22, -10,-40),
    (33.5, -22,58,4,36, -56,-40),
    (37, -30,40,6,76, -84,26),
    (40, -14,32,12,94, -78,92),
    (47, 26,38,20,82, -108,108),
    (56, 48,42,24,72, -118,114),
]
# The same for the free arm, but its heading counts from the chest.
LEFT = [
    (0, -30,52,-20,62),
    (1.6, -6,34,-20,56),
    (4, -58,52,-24,66),
    (5.5, -76,62,-22,52),
    (8, -60,60,-22,58),
    (9.8, -30,50,-20,62),
    (12, -62,42,-24,50),
    (14, -84,46,-24,42),
    (18, -56,48,-22,56),
    (22, -22,26,-20,54),
    (25.6, -10,8,-20,46),
    (27.4, -26,34,-22,62),
    (29, -58,62,-24,70),
    (31, -72,64,-24,52),
    (35, -58,60,-22,52),
    (40, -38,54,-20,62),
    (56, -30,52,-20,62),
]
# Where the feet stand on the ground: to the right, lift and forward from where the phrase began.
FEET = [
    [(0, 3.2,0,-3.4), (.2, 3.2,0,-3.4), (1.6, 3.6,2.6,7), (3, 3.4,0,17.4), (24.9, 3.4,0,17.4), (26.4, 3.4,3,26),
     (28, 3.0,0,38.8), (47, 3.0,0,38.8), (50, 3.2,1.6,34), (53, 3.2,0,29), (56, 3.2,0,29)],
    [(0, -3,0,3.2), (2.1, -3,0,3.2), (3.4, -3.2,1.6,5.4), (4.8, -3.2,0,7), (8.2, -3.2,0,7), (9.6, -3.2,1.8,10),
     (11, -3,0,13.2), (26.6, -3,0,13.2), (28, -3.2,1.8,20), (29.6, -3.2,0,25.6), (42, -3.2,0,25.6),
     (44.5, -3.2,1.8,31), (47, -3,0,35.6), (56, -3,0,35.6)],
]

# The own view. Tick, the fist to the right, up and ahead of the eyes in blocks, the blade's heading and
# elevation, and the elbow to the right, up and ahead.
OWN = [
    (0, .56,-.40,.76, 8,74, .62,-.80,.40),
    (1.6, .66,-.20,.74, 74,66, .86,-.62,.44),
    (2.9, .48,-.22,.82, 48,44, .80,-.62,.44),
    (4, .20,-.34,.88, -4,10, .56,-.72,.52),
    (5.4, -.10,-.46,.80, -66,-10, .30,-.84,.44),
    (8, -.26,-.46,.72, -98,16, .22,-.86,.36),
    (9.6, -.26,-.42,.72, -96,26, .22,-.84,.36),
    (10.9, -.04,-.38,.80, -58,18, .34,-.80,.42),
    (12, .22,-.34,.88, 0,12, .50,-.76,.48),
    (13.5, .46,-.32,.84, 58,22, .66,-.78,.44),
    (17, .62,-.26,.76, 66,60, .80,-.70,.42),
    (21, .54,-.16,.72, 40,102, .74,-.60,.42),
    (25.6, .42,-.08,.70, 18,122, .62,-.54,.44),
    (27.4, .34,-.10,.80, 8,84, .56,-.56,.48),
    (29, .20,-.36,.90, 0,6, .42,-.80,.56),
    (30.5, .10,-.54,.84, -14,-22, .36,-.96,.50),
    (33.5, .04,-.56,.76, -46,-10, .34,-.98,.42),
    (37, .24,-.46,.74, -36,42, .46,-.88,.40),
    (40, .42,-.42,.75, -14,72, .56,-.82,.40),
    (56, .56,-.40,.76, 8,74, .62,-.80,.40),
]
# The free hand comes into sight as it swings against the blade.
OWN_LEFT = [
    (0, -.46,-.74,.56, -.62,-1.10,.24),
    (1.6, -.30,-.46,.70, -.58,-.86,.36),
    (4, -.62,-.62,.56, -.78,-1.0,.22),
    (8, -.56,-.76,.54, -.70,-1.12,.22),
    (10, -.44,-.62,.62, -.64,-1.0,.28),
    (13, -.72,-.56,.56, -.88,-.94,.22),
    (18, -.56,-.60,.58, -.74,-.98,.24),
    (25, -.34,-.34,.70, -.60,-.74,.36),
    (29, -.56,-.70,.56, -.72,-1.08,.24),
    (40, -.48,-.76,.56, -.64,-1.12,.24),
    (56, -.46,-.74,.56, -.62,-1.10,.24),
]


def carried(t):
    """How far ahead the steps have taken the body, in pixels."""
    far = 0
    for keys in STEPS:
        for (a, x), (b, y) in zip(keys, keys[1:]):
            far += (y-x) * max(0, min(1, (t-a)/(b-a)))
    return far * BLOCK


def feet(t):
    gone = carried(t)
    return [(-right, lift, gone-ahead) for right, lift, ahead in (curve(t, keys) for keys in FEET)]


ROLL = edges([k[0] for k in RIGHT], lambda t: arm(t, [(*k, 0) for k in RIGHT]), END)


def pose(t):
    right, height, ahead, hips, chest, lean, bank, head, nod = curve(t, BODY)
    main = arm(t, [(*k, 0) for k in RIGHT])
    main = (main[0], main[1], rot(main[2], Y(180), Z(ROLL(t)), Y(180)))
    heading, dip, plane, fold = curve(t, LEFT)
    free = sleeve(chest+heading, dip, plane, fold)
    drawn = body((-right, height, -ahead), Y(hips), rot(Y(chest), X(lean), Z(bank)), rot(Y(head), X(nod)),
                 main, (*free, main[2]), feet(t))
    del drawn["blade_l"]
    return drawn


def own(t):
    x, y, z, heading, elevation, ex, ey, ez = curve(t, OWN)
    lx, ly, lz, fx, fy, fz = curve(t, OWN_LEFT)
    return {"hand_r": (look(heading, elevation), (-x, y, z)), "elbow_r": ((0, 0, 0, 1), (-ex, ey, ez)),
            "hand_l": (look(-60, 60), (-lx, ly, lz)), "elbow_l": ((0, 0, 0, 1), (-fx, fy, fz))}


if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat_test/sword.gltf", bake(END, pose, own))
