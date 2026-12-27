"""The sword's light phrase of docs/combat-moves: wrath cut, middle cut, and after a long "and" the high cut.

A trial for the film stand, not yet a weapon's own. Ticks and model pixels. One clip holds all three clicks and,
from tick 40 on, the way to rest. From tick 60 on it has the heavy "wrath from the shoulder": its first frame is
how the player stands who holds on. Edit the tables and run it; README.md beside it says how to compile."""
from math import cos, exp, hypot, log, pi, radians, sin, sqrt
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, Z, arm, bake, body, curve, edges, forearms, look, rot, sleeve, write

END = 80
BLOCK = 16/.9375
# How far the steps have carried the body, in blocks. The graph has the same keys.
STEPS = [[(0, 0), (.5, .04), (3, .7), (8, .7)], [(8, 0), (8.5, .02), (11, .6), (21, .6)],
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
    (10.9, 0, 10.3, 1.2, 6, -24, 8, 2, 0, 2),
    (12, .6, 10.7, 2.0, 28, 14, 12, 4, 5, 2),
    (13.5, 1.0, 10.7, 1.7, 38, 42, 9, 5, 8, 1),
    (17, 1.0, 11.1, .1, 34, 48, -2, 4, 9, -1),
    (21, .4, 11.6, -1.3, 20, 34, -10, 2, 6, -4),
    (25.6, .1, 11.7, -1.9, 12, 24, -14, 0, 3, -5),
    (27.4, 0, 10.3, .8, -10, 8, 6, 0, 0, 2),
    (29, -.2, 7.6, 2.9, -22, -14, 32, -2, -2, 9),
    (30.6, -.4, 6.9, 3.2, -26, -26, 40, -3, -4, 12),
    (33.5, -.6, 7.2, 2.8, -22, -32, 33, -4, -5, 9),
    (37, -.4, 9.0, 1.4, -10, -24, 17, -3, -3, 4),
    (40, 0, 10.2, .4, 2, -8, 7, -1, 0, 1),
    (44, .2, 10.8, -.2, 10, 14, 3, 0, 3, 0),
    (48, .3, 11.0, -.4, 16, 28, 3, 0, 4, 0),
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
    (10.9, -30,30,6,44, -66,14),
    (12, 6,33,14,20, 0,8),
    (13.5, 44,34,20,22, 74,20),
    (17, 68,16,24,54, 118,58),
    (21, 48,-12,20,86, 74,102),
    (25.8, 20,-48,12,80, 10,152),
    (27.4, 10,-30,10,58, 6,100),
    (29, 0,33,8,26, 0,5),
    (30.5, -6,57,6,24, -10,-24),
    (33.5, -22,58,4,38, -54,-28),
    (37, -30,40,6,76, -84,26),
    (40, -14,32,12,94, -78,92),
    (44, 26,38,20,82, -104,108),
    (48, 48,42,24,72, -118,114),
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
    (48, -30,52,-20,62),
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
    [(0, .1, 3, -1.6), (2.9, 24.9, 3.4, 17.4), (28, 52, 3.0, 43.9), (56, 60.3, 3.2, 34.1), (63, 80, 3.4, 56.1)],
    [(0, 1.5, -3, 2.4), (4.4, 8.3, -3.2, 6.6), (10.8, 26.2, -3, 19.1), (29.4, 40.3, -3.2, 30.3), (43.6, 61.7, -3, 40.7), (64.8, 72, -3.2, 47.1), (76, 80, -3, 56.1)],
]
LIFT = 2.6

# The own view. Tick, the fist to the right, up and ahead of the eyes in blocks, and the blade's heading and elevation.
OWN = [
    (0, .54,-.42,.78, 6,76),
    (1.5, .62,-.22,.76, 60,72),
    (2.8, .50,-.20,.82, 26,72),
    (4, .20,-.32,.88, -36,54),
    (5.4, -.02,-.44,.84, -76,6),
    (8, -.13,-.46,.78, -92,18),
    (9.6, -.13,-.42,.78, -88,28),
    (10.9, .02,-.38,.84, -64,42),
    (12, .20,-.36,.88, -20,58),
    (13.5, .44,-.34,.84, 46,48),
    (17, .60,-.26,.78, 56,66),
    (21, .54,-.18,.74, 30,98),
    (25.8, .42,-.10,.72, 8,122),
    (27.4, .32,-.10,.82, 0,88),
    (29, .18,-.34,.90, -30,50),
    (30.5, .08,-.47,.86, -68,16),
    (33.5, .05,-.49,.80, -76,22),
    (37, .34,-.44,.78, -30,58),
    (40, .42,-.42,.77, -10,72),
    (48, .54,-.42,.78, 6,76),
    (60, .60,-.10,.66, 78,104),
    (61.4, .62,-.08,.66, 80,104),
    (62.7, .50,-.16,.82, 28,76),
    (64, .20,-.32,.90, -36,54),
    (65.4, -.02,-.46,.84, -78,4),
    (69, -.12,-.46,.74, -92,20),
    (73, .20,-.44,.78, -40,56),
    (80, .54,-.42,.78, 6,76),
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
    (48, -.46,-.74,.56, -.62,-1.10,.24),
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
    write(Path(__file__).parent/"slop_combat_test/sword.gltf", bake(END, pose, own))
