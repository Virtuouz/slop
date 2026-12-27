"""The sword's light phrase of docs/combat-moves: wrath cut, middle cut, and after a long "and" the high cut.

A trial for the film stand, not yet a weapon's own. Ticks and model pixels. One clip holds all three clicks and,
from tick 40 on, the way to rest. From tick 60 on it has the heavy "wrath from the shoulder": its first frame is
how the player stands who holds on. Edit the tables and run it; README.md beside it says how to compile."""
from math import cos, exp, hypot, log, pi, radians, sin, sqrt
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, arm, bake, body, curve, edges, look, rot, sleeve, write

END = 80
BLOCK = 16/.9375
# How far the steps have carried the body, in blocks. The graph has the same keys.
STEPS = [[(0, 0), (.5, .04), (3, .7), (8, .7)], [(8, 0), (8.5, .02), (11, .3), (21, .3)],
         [(21, 0), (25, 0), (25.5, .06), (28, .9), (40, .9)],
         [(60, 0), (60.5, .04), (63, .9), (80, .9)]]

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
    (17, 1.0, 11.1, -.5, 34, 48, -4, 4, 9, -1),
    (21, .4, 11.6, -1.3, 20, 34, -10, 2, 6, -4),
    (25.6, .1, 11.7, -1.9, 12, 24, -14, 0, 3, -5),
    (27.4, 0, 10.3, .8, -10, 8, 6, 0, 0, 2),
    (29, -.2, 7.8, 2.9, -22, -14, 32, -2, -2, 9),
    (30.6, -.4, 6.9, 3.2, -26, -26, 40, -3, -4, 12),
    (33.5, -.6, 7.2, 2.8, -22, -32, 33, -4, -5, 9),
    (37, -.4, 9.0, 1.4, -10, -24, 17, -3, -3, 4),
    (40, 0, 10.2, .4, 2, -8, 7, -1, 0, 1),
    (47, .2, 10.8, -.2, 12, 18, 3, 0, 3, 0),
    (56, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
    (60, 1.0, 9.8, -2.2, 42, 72, -6, 6, 10, 0),
    (61.4, 1.0, 9.6, -2.3, 40, 74, -7, 6, 10, 0),
    (62.7, .5, 9.6, .4, -2, 30, 8, 1, 4, 3),
    (64, -.3, 8.4, 2.3, -34, -20, 24, -5, -2, 7),
    (65.5, -.8, 7.8, 2.6, -48, -52, 27, -7, -7, 8),
    (69, -.9, 8.8, 1.4, -46, -62, 14, -5, -8, 4),
    (73, -.2, 10.2, .3, -14, -22, 6, -1, -3, 1),
    (80, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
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
    (21, 48,-12,20,86, 74,102),
    (25.8, 20,-48,12,80, 10,152),
    (27.4, 10,-30,10,58, 6,100),
    (29, 0,33,8,26, 0,5),
    (30.5, -6,57,6,24, -10,-24),
    (33.5, -22,58,4,38, -54,-28),
    (37, -30,40,6,76, -84,26),
    (40, -14,32,12,94, -78,92),
    (47, 26,38,20,82, -108,108),
    (56, 48,42,24,72, -118,114),
    (60, 84,4,24,78, 146,28),
    (61.4, 86,0,24,80, 144,34),
    (62.7, 52,10,24,54, 72,42),
    (64, 6,38,18,26, 0,4),
    (65.4, -30,54,10,24, -78,-24),
    (69, -56,42,4,54, -138,6),
    (73, -34,30,10,86, -112,74),
    (80, 48,42,24,72, -298,66),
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
    (60, -4,16,-20,50),
    (61.4, -2,14,-20,50),
    (64, -62,54,-24,64),
    (65.5, -80,64,-22,48),
    (71, -52,56,-22,60),
    (80, -30,52,-20,62),
]
# Where each foot stands: from and until which tick, to the right and forward from where the phrase began. Between two
# places it is in the air, so high at most.
FEET = [
    [(0, .1, 3.2, -3.4), (2.9, 24.9, 3.4, 17.4), (28, 47.5, 3.0, 38.8), (51.5, 60.3, 3.2, 29), (63, 80, 3.4, 51)],
    [(0, 1.5, -3, 3.4), (4.4, 8.3, -3.2, 7.4), (10.8, 26.2, -3, 13.6), (29.4, 42, -3.2, 25.2), (46.5, 61.7, -3, 35.6), (64.8, 72, -3.2, 42), (76, 80, -3, 51)],
]
LIFT = 2.6

# The own view. Tick, the fist to the right, up and ahead of the eyes in blocks, the blade's heading and
# elevation, and the elbow to the right, up and ahead.
OWN = [
    (0, .54,-.42,.78, 6,76, .72,-.66,.26),
    (1.5, .62,-.22,.76, 60,72, .98,-.44,.42),
    (2.8, .50,-.20,.82, 34,64, .84,-.40,.40),
    (4, .18,-.30,.90, -22,30, .62,-.52,.62),
    (5.4, -.10,-.44,.82, -66,-6, .28,-.80,.50),
    (8, -.24,-.46,.74, -92,18, .10,-.88,.44),
    (9.6, -.24,-.42,.74, -88,28, .12,-.84,.40),
    (10.9, -.08,-.36,.82, -58,20, .30,-.74,.50),
    (12, .16,-.32,.90, -14,20, .54,-.62,.72),
    (13.5, .44,-.32,.84, 52,24, .52,-.80,.52),
    (17, .60,-.26,.78, 58,62, .86,-.56,.36),
    (21, .54,-.18,.74, 30,98, .78,-.40,.26),
    (25.8, .42,-.10,.72, 8,122, .62,-.20,.22),
    (27.4, .32,-.10,.82, 0,88, .54,-.26,.32),
    (29, .16,-.32,.92, -10,28, .48,-.62,.62),
    (30.5, .08,-.48,.86, -24,-8, .34,-.92,.68),
    (33.5, .04,-.50,.78, -50,4, .36,-.90,.56),
    (37, .26,-.44,.76, -30,46, .58,-.72,.38),
    (40, .42,-.42,.77, -10,72, .66,-.68,.28),
    (56, .54,-.42,.78, 6,76, .72,-.66,.26),
    (60, .60,-.10,.66, 78,104, .92,-.34,.26),
    (61.4, .62,-.08,.66, 80,104, .94,-.32,.26),
    (62.7, .50,-.14,.80, 34,70, .82,-.36,.36),
    (64, .16,-.30,.92, -24,28, .62,-.50,.64),
    (65.4, -.12,-.46,.82, -68,-8, .26,-.82,.50),
    (69, -.22,-.46,.74, -92,20, .12,-.88,.44),
    (73, .20,-.44,.76, -30,52, .56,-.72,.34),
    (80, .54,-.42,.78, 6,76, .72,-.66,.26),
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
    (60, -.32,-.42,.70, -.60,-.82,.36),
    (64, -.62,-.64,.56, -.78,-1.02,.22),
    (69, -.54,-.76,.54, -.70,-1.12,.22),
    (80, -.46,-.74,.56, -.62,-1.10,.24),
]


def carried(t):
    """How far ahead the steps have taken the body, in pixels."""
    far = 0
    for keys in STEPS:
        for (a, x), (b, y) in zip(keys, keys[1:]):
            far += (y-x) * max(0, min(1, (t-a)/(b-a)))
    return far * BLOCK


def foot(t, stands):
    """To the right, lift and forward. It leaves the ground before it goes and goes before it lands."""
    for (_, off, x, ahead), (on, _, to_x, to_ahead) in zip(stands, stands[1:]):
        if off < t < on:
            u = (t-off)/(on-off)
            w = max(0, min(1, (u-.1)/.8))
            w = w*w*(3-2*w)
            return x+(to_x-x)*w, LIFT*sin(pi*u)**.6, ahead+(to_ahead-ahead)*w
        if t <= off:
            return x, 0, ahead
    return stands[-1][2], 0, stands[-1][3]


def feet(t):
    gone = carried(t)
    return [(-right, lift, gone-ahead) for right, lift, ahead in (foot(t, stands) for stands in FEET)]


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
    main = (main[0], main[1], rot(main[2], Y(180), Z(ROLL(t)), Y(180)))
    heading, dip, plane, fold = curve(t, LEFT)
    free = sleeve(chest+heading, dip, plane, fold)
    soles = feet(t)
    height = deep(height, right, ahead, hips, soles)
    drawn = body((-right, height, -ahead), Y(hips), rot(Y(chest), X(lean), Z(bank)), rot(Y(head), X(nod)),
                 main, (*free, main[2]), soles)
    del drawn["blade_l"]
    return drawn


def own(t):
    x, y, z, heading, elevation, ex, ey, ez = curve(t, OWN)
    lx, ly, lz, fx, fy, fz = curve(t, OWN_LEFT)
    return {"hand_r": (look(heading, elevation), (-x, y, z)), "elbow_r": ((0, 0, 0, 1), (-ex, ey, ez)),
            "hand_l": (look(-60, 60), (-lx, ly, lz)), "elbow_l": ((0, 0, 0, 1), (-fx, fy, fz))}


if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat_test/sword.gltf", bake(END, pose, own))
