"""Pass behind. Print a BossShots take with one handle on either side."""
import json
from math import cos, radians, sin
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "mods/combat/art"))
from bake import X, Y, Z, rot
from kit import Pose
from trial.figure.figure import Figure

PIXELS = 16 / .9375
INK, IRIS, STEEL, VIOLET = 0x17112F, 0x44186D, 0x393056, 0x7E44BD


def tick(frame):
    return (frame - 254) * 2 / 3


def costume(knight):
    f = Figure((.5, 80, .5))
    f.colors.update(head=INK if knight else IRIS, chest=INK, arm_r=STEEL, arm_l=INK,
                    leg_r=INK if knight else 0xBA90BB, leg_l=STEEL if knight else 0xCCA6CE,
                    foot_r=INK, foot_l=INK)
    if knight:
        for side in ('left', 'right'):
            f.mount(side, 'hips')
        f.props = dict(head='mask', chest='mail', left='jaws', right='jaws', hook='scythe')
        f.mount('hook', 'blade_r')
        f.key('hook', 0, X(90))
        for x in range(-4, 5, 2):
            f.box('head', (x, -2, 4.2), (1.8, 11-abs(x), 1.3), STEEL)
    else:
        f.props = dict(cyan='arc', second='arc', warm='wand')
        for name, hand in [('cyan', 'blade_r'), ('second', 'blade_l')]:
            f.mount(name, hand)
            f.key(name, 0, X(90))
        f.mount('warm', 'hips')
        f.box('head', (0, -3, -4), (8.2, 1, 1), VIOLET)
        for x in range(-4, 5, 2):
            f.box('head', (x, -5, 1), (1.8, 8-abs(x), 8), IRIS if x else VIOLET)
        f.mount('cape', 'chest')
        f.box('cape', (0, 6, 0), (8, 12, .7), INK)
        f.box('cape', (0, 5, .5), (5, 5, .5), 0x903254)
        f.box('cape', (1, 6, .8), (2, 5, .4), 0xE8DFF7)
    return f


# Frame, floor X/Z, hip height, facing, twist/lean/bank, cyan and second blade
# heading/elevation relative to the hips, lead stride and cape lift.
RUNNER = [
    (254,    0, -2.6,  12,    0,   8,  5,   0,  162, -41, -175, -47,  1,  5),
    (255,    0, -2.6,  10,   -8, -26, 22,  -8,  135, -33, -185, -32,  3,  9),
    (256,  .05, -2.4,   8,  -18, -40, 43, -19,  -42,  18, -135, -10,  6, 23),
    # Rush through. Keep one half turn under the crossing edges.
    (257,  .22, -1.1,  10,  -15, -20, 48, -23,  -68,  51, -124, -12,  7, 47),
    (258,  .38,  .42,  12,    8,  28, 39,   9,    3,  48, -105, -21,  6, 72),
    (259,  .56,  1.8,  10,   43,  52, 47,  24,   58,   5,  -56, -30,  4, 85),
    (260,  .68, 2.83,   7,   83,  46, 55,  29,   80, -18,  -14, -20,  2, 80),
    (261,   .7, 3.55,   7,  121,  39, 52,  19,  106, -10,   14,   0, -2, 69),
    (262,   .6, 4.15,   8,  154,  18, 39,  -6,  145,   4,   21,  14, -5, 59),
    (263,  .45, 4.65,   9,  173, -14, 30, -22,  -85,  32,   -2,  12, -5, 49),
    (265,  .21, 5.12,   8,  178, -35, 43, -21, -122,   4,  -42,  -8, -4, 42),
    (269,  .07, 5.42, 6.8,  176, -48, 56, -18, -101, -11, -119, -16, -5, 36),
    (271,  .04, 5.46,   7,  176, -38, 49, -15,  -76, -17, -132, -21, -5, 29),
    # Rise shallow
    (273,  .02, 5.47,   9,  180,  14, 31,  13,   44,  32, -103, -31, -4, 33),
    (276,    0, 5.48,  11,  183,  41, 16,  19,   75,  37,  -61, -49, -2, 31),
    (281,    0, 5.48,  11,  182,  30, 12,  11,   70,  24,  -44, -46, -2, 17),
    (285,    0, 5.48,  10,  174,   8, 19,  -3,   48,   0,  -64, -31, -2,  9),
    # Pair close
    (289, -.06, 5.29,   9,  158, -33, 27, -17,  107, -13, -132, -22,  4, 18),
    (291, -.09, 5.13,   8,  160, -42, 36, -23,    5,  -9,  -95, -23,  5, 24),
    (293, -.11, 5.02,  10,  184,  36, 17,  17,   66,  36,  -86, -16,  4, 38),
    (296, -.12,    5,  11,  196,  28, 11,  11,   51,  28,  -73, -21,  4, 28),
    (298, -.12,    5,  10,  188,  21, 18,   8,   78,  14,  -78, -25,  4, 20),
    (300, -.12,    5,   9,  148, -48, 32, -18,   -9,   5, -117, -21,  3, 37),
    (302, -.14,    5,   8,   76, -58, 39, -24,   16,  -9, -139, -27,  1, 56),
    (304, -.16, 5.04,   7,    0, -43, 41, -19,   86,  -7, -133, -18, -3, 65),
    (306, -.18, 5.06,   7,  -69, -34, 47,   9,   16,  11, -155, -11, -4, 51),
    (309, -.19, 5.07,   8, -134, -25, 33,  17,  -26, -38, -128, -33, -5, 40),
    # Lift folded
    (311,  -.2, 5.07,   7, -168, -29, 36,  12,  -62, -34,  -94, -27, -5, 25),
    (312,  -.2, 5.06,   8, -178,  -8, 25,   4,   13,  16,  -80, -27, -5, 22),
    (313,  -.2, 5.04,  11, -180,  17,  8,  -9,   81,  84,  -76, -32, -4, 29),
    (315,  -.2, 5.04,  11, -178,  24, 11,  -8,   89,  76,  -68, -31, -4, 24),
    (316,  -.2, 5.04,   9, -184, -18, 22,   5,  -65, -29,  -98, -14, -4, 17),
    (318, -.22, 5.03,   8, -201, -26, 31,  17,   86,  26, -173,  -4, -5, 35),
    (320, -.24, 5.02,   7, -220, -37, 46,  23,  122,   4,  -83,  -7, -6, 39),
    (322, -.25, 5.02,   7, -229, -21, 49,  19,  136,  -7,  -67,  -7, -6, 27),
    (333, -.25, 5.02,   7, -229, -21, 49,  19,  136,  -7,  -67,  -7, -6, 27),
    (337, -.25, 5.02,   7, -227, -19, 46,  17,  136,  -7,  -70,  -7, -6, 24),
    (343, -.25, 5.02,   7, -241, -13, 42,  15,  108,   4,  -56,  -4, -6, 21),
    (345, -.25, 5.02,   7, -241, -13, 42,  15,  108,   4,  -56,  -4, -6, 21),
]


# Effect sockets for the next pass, in absolute frames.
# hips 257–261 echo, cyan 257–269 loops and 272–284 rising sheet.
# chest 292/299 pulses, cyan 292–304 brush and 317–321 return.
# Keep arrows moving from hips through the 322–333 arrest.
def runner():
    f = costume(False)
    for n, x, z, h, face, twist, lean, bank, a, b, c, d, step, lift in RUNNER:
        t = tick(n)
        # Offset the shoulder lead from the wrist. Leave the elbow bent in recovery.
        arm = (max(-48, min(113, a*.77)), 38-b*.8, 27, 24 if b > 15 else 51)
        if n >= 320:
            arm = (86, 68, 19, 43)
        free = (c*.8, 43-d*.35, -20, 39) if n < 320 else (-19, 45, -23, 52)
        air = 257 <= n <= 263
        p = Pose(h, twist, lean, arm, (a,b), (), free=free, bank=bank, face=face,
                 head=(-twist*.37, -lean*.25), twin=(c,d),
                 feet=((-1, 3 if air else 0, step), (1, 5 if air else 0, -step)))
        f.player(t, p, pelvis=(0,0,0), bank=bank*.35)
        f.tracks['hips'][-1][1:4] = [x*PIXELS, -h, -z*PIXELS]
        f.key('warm', t, rot(Y(-35), Z(78 if n >= 318 else 63)), (-3, -2, 3))
        f.key('cape', t, X(lift), (0, 0, 2.6))
    return f


# Frame, X/Z, flight, facing, bow, bank, directed hook angle in the
# world XY plane, arm dip, jaw spread. The wheel passes through zero.
KNIGHT = [
    (254,     0,  3.8, .69, 180,  7, -4,  -57, 51, 17),
    (259,     0,  3.8, .73, 180,  4, -3,  -59, 50, 17),
    (264,     0,  3.8, .71, 179,  9,  6,  -60, 46, 17),
    (267,     0,  3.8, .67, 174, 15, 10,  -56, 42, 18),
    (272,     0,  3.8, .73, 172,  8,  4,  -62, 49, 17),
    (277,     0,  3.8, .76, 179,  4, -1,  -63, 52, 17),
    (285,     0,  3.8, .69, 180,  7, -4,  -59, 51, 17),
    (292,     0,  3.8, .74, 178,  6,  0,  -57, 48, 17),
    (294,     0,  3.8,  .7, 174, 12,  8,  -61, 43, 18),
    (298,     0,  3.8, .69, 179,  6,  4,  -66, 45, 17),
    (299,     0,  3.8, .67, 180,  8,  2,  -78, 38, 17),
    (301,     0,  3.8,  .7, 191,  0, -8, -136, 21, 18),
    (302,     0,  3.8, .72, 198, -7, -9, -180, 15, 19),
    (305,     0,  3.8, .73, 209,  4,  5, -270, 25, 19),
    (308,     0,  3.8, .69, 198, 14, 13, -360, 41, 18),
    (310,     0,  3.8, .68, 180,  8,  1, -450, 29, 17),
    (313,     0,  3.8, .72, 168,  0, -9, -513, 12, 18),
    (315,     0,  3.8, .74, 172,  6, -5, -501, 18, 18),
    (318,     0,  3.8, .69, 182, 13,  6, -457, 36, 17),
    (322,     0,  3.8, .66, 186, 11,  5, -415, 48, 17),
    (333,     0,  3.8, .66, 186, 11,  5, -415, 48, 17),
    (334,   -.1, 3.62, .42, 104, 65, 36, -432, 42, 25),
    (336,  -.32,  3.4, .32,  74, 78, 34, -460, 23, 28),
    (338,  -.81, 3.15, .46,  60, 67, 19, -481, 26, 27),
    (341, -1.74, 2.78, .73,  43, 54,  6, -472, 38, 23),
    (344, -2.26, 2.57, .84,  34, 39, -8, -435, 48, 20),
    (345, -2.31, 2.55, .84,  34, 39, -8, -431, 48, 20),
]


# Chest 265–271 glint, back rings 294–296 and 301–303, chips from 334.
# The hook follows the right fist even when the edge crosses the head.
def knight():
    f = costume(True)
    for n, x, z, y, face, lean, bank, angle, dip, spread in KNIGHT:
        t = tick(n)
        a = radians(angle)
        heading = 171+21*sin(a) if 299 <= n <= 333 else 115
        p = Pose(12, bank*.8, lean, (heading, dip, 12, 42), (), (),
                 free=(-65, 56-abs(bank), -24, 35), bank=bank, face=face,
                 head=(bank*.5, 12-lean*.4))
        f.player(t, p, legs=((5,-42+lean*.45,-10,63), (-7,-9+lean*.6,9,26)),
                 ankles=((0,16,0),(0,23,0)), pelvis=(0, lean*.32, bank*.4))
        f.tracks['hips'][-1][1:4] = [x*PIXELS, -12-y*PIXELS, -z*PIXELS]
        f.key('blade_r', t, rot(Z(angle), X(-90+cos(a)*14)))
        for name, s in [('left', 1), ('right', -1)]:
            f.key(name, t, rot(Y(18*s), Z(bank*.5+12*s)),
                  (s*spread*1.14, -15+s*(2+bank*.15), 3*s))
    return f


if __name__ == '__main__':
    print('''1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -13;
18 filmset arena 0 80 0;
70 view 0 83 -6 0 81 4;
85 settle;''')
    for i, player in enumerate((runner(), knight())):
        print(90+i, 'figure stage', json.dumps(vars(player), separators=(',', ':'))+';')
    print('95 stage s03 pass;')
