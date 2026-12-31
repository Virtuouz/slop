"""Remote cuts. Generate a clean stage take including both edit handles."""
import json
from math import sin

from s03 import PIXELS, costume
from bake import X, Y, Z, curve, rot
from kit import Pose


def tick(n):
    return (n - 1576) * 2 / 3


# X09. Absolute frame, last visible frame, centre in arena blocks.
# The near cut deliberately opens below the paving. No actor follows these marks.
CAGES = [
    (1578, 1591, .7, 2, 9.6), (1584, 1599, -6, 4, 9),
    (1588, 1600, .8, 3.5, 10.6), (1598, 1611, -1, -.4, 7.7),
    (1602, 1618, -2, 5.6, 10), (1606, 1622, 0, 3.8, 10),
    (1612, 1627, -5, 4, 9), (1613, 1627, 5, 2.7, 9),
    (1627, 1640, .8, 2.3, 9.5), (1628, 1642, -3, 3, 7),
    (1642, 1655, 1, 2, 10), (1646, 1660, 3, 2, 9),
    (1653, 1664, 0, 4, 10), (1653, 1665, -3, 2.8, 8),
]

# Frame, right edge heading/elevation, right shoulder heading/dip/fold,
# left edge heading/elevation, left shoulder heading/dip. Front view.
GATHER = [
    (1623,  91, -29, 57, 52, 25, -123, 11, -68, 49),
    (1624,  98, 76, 53, 38, 33, -129, 12, -64, 46),
    (1625,  96,  6, 68, 53, 36, -131, 14, -60, 48),
    (1627,  93, 85, 39, 52, 47, -130, 12, -59, 51),
    (1629,  -41, 71, 12, 49, 54, -144,  8, -47, 56),
    (1631, -76, 32, -17, 48, 59, -163, -4, -31, 58),
    (1633, -81,  1, -26, 56, 62, -181, -8, -20, 57),
    (1636, -60, -6, -34, 58, 74, -201, -14,  7, 56),
    (1641,  -18,  5, -47, 54, 87, -192, -24, 38, 58),
    (1645,   -16,  5, -49, 53, 91, -189, -25, 43, 57),
    (1666,   -16,  5, -48, 54, 90, -188, -26, 42, 58),
    (1671,  -8, -23, -41, 59, 68, -173, -18, 36, 53),
    (1676,  26, -19, 19, 46, 50, -127, -15, -51, 44),
    (1677, -52, 48, -12, 28, 38, -110, -19, -59, 49),
    (1679, -49, -20, -28, 56, 62, -136, -20, -46, 57),
    (1683, -30, -13, -20, 49, 94, -154, -18, -24, 59),
    (1686, -29,  3, -7, 24, 116, -172, -21, 11, 58),
    (1690, -26,  4, -8, 28, 112, -179, -25, 23, 55),
]

# Hip height, chest twist, bow, bank, head pitch and cape delay.
WEIGHT = [
    (1623, 10, -14, 35, 12, 27, 61), (1625, 7, -18, 45,  9, 29, 38),
    (1628,  9, -9, 26,  4, 18, 17), (1633, 9, 17, 19, -7, 15, 11),
    (1642,  9, 28, 25, -4, 24, 6), (1652, 9, 29, 23, -3, 23, 4),
    (1666,  9, 28, 26, -4, 25, 5), (1672, 8, 18, 36, -8, 28, 12),
    (1676,  7, -15, 29, 11, 20, 27), (1678, 8, 19, 18, -13, 15, 32),
    (1683, 10,  7, 11, -4, 12, 14), (1687, 11, -6, 4,  1, 6, 8),
    (1690, 11, -4, 6,  0, 8, 5),
]


def place(f, x, height, z):
    f.tracks['hips'][-1][1:4] = [x*PIXELS, -height, -z*PIXELS]


def runner():
    f = costume(False)
    # A thin lit ridge keeps the cutting side readable edge-on.
    for i in range(4, 25, 2):
        x = (i-4)**2/100
        f.box('cyan', (x-.9, i, -.5), (.62, 2, .34), 0xB8FCFF)
    f.box('chest', (0, 5, -2.2), (3, 9, .6), 0xDBC3DF)
    f.box('head', (0, -2, -4.1), (6, 2, .4), 0xBB95C9)
    # Wheel exit, Hidden above the lens, then the inverted Plunge.
    # Whole-figure pitch is independent of the two world-space blades.
    for n, x, h, z, face, pitch, dip, a, b, c, d in [
        (1576, .6, 4, 10,  23, -16, 37, -79, -17, 78, -57),
        (1577, .6, 14, 10,  23, -16, 37, -79, -17, 78, -57),
        (1616, .3, 11, 2.6, 170, -57, 13,  35,  6, -90, -5),
        (1617, .33, 5.77, 3.94, 180, -12, 12,  -26, -24, -96, -2),
        (1618, .65, 5.22, 3.87, 180, -99, 8,  91, -6, -91,  6),
        (1619, .72, 4.63, 3.65, 180, -118, 14,  88,  7, -93, 11),
        (1620, .6, 2.4, 3.8, 180, -106, 29,  95, -12, -99, 14),
        (1621, .6, 1.8, 4.5, 180, -58, 32,  87, -21, -111, 19),
        (1622, .6, 1.1, 5.0, 180, -14, 44,  92, -37, -120, 14),
    ]:
        p = Pose(12, -12, 22, (75, dip, 13, 29), (), (), face=face,
                 free=(-72, dip, -19, 36), bank=12, head=(6, 22))
        f.player(tick(n), p, overall=X(pitch),
                 legs=((7, -64, 14, 86), (-5, -37, -12, 48)))
        place(f, x, h*PIXELS, z)
        for joint, yaw, elevation in [('blade_r', a, b), ('blade_l', c, d)]:
            f.key(joint, tick(n), rot(Y(180+yaw), X(-elevation), Y(180)))
        f.key('cape', tick(n), X(65), (0, 0, 2.6))

    for n in sorted({key[0] for key in GATHER + WEIGHT} | {1630, 1632, 1638, 1674, 1681}):
        a, b, r, d, k, c, e, l, g = curve(n, GATHER)
        h, twist, bow, bank, nod, lift = curve(n, WEIGHT)
        p = Pose(h, twist, bow, (r, d, 29, k), (a, b), (), face=180,
                 free=(l, g, -26, 62), twin=(c, e), bank=bank, head=(twist*.65, nod*.65),
                 feet=((-2, 0, 4), (2, 0, -4)))
        f.player(tick(n), p, bank=bank*.45)
        place(f, .57, h, 5.5)
        f.key('cape', tick(n), X(lift), (0, 0, 2.6))

    # S20 opens on a different axis at the pad.
    f.player(tick(1691), Pose(11, 0, 9, (41, 64, 19, 45), (137, -38), (),
                               twin=(-141, -42)))
    place(f, 0, 11, -4.4)
    # Only the small warm end shows at the belt in this shot.
    del f.props['warm']
    f.key('warm', 0, at=(6, 1, -2))
    f.box('warm', (0, 0, 0), (2, 3, 2), 0xE7AF55)
    f.box('warm', (0, 0, -1), (1.6, 1.8, .5), 0xFFF3D3)
    return f


def knight():
    f = costume(True)
    for n in [*range(1576, 1666, 6), 1666, 1668, 1670, 1672, 1676, 1680, 1684, 1690, 1691]:
        bow, bank, turn, hook, drop = curve(n, [
            (1576, 7, -4, 0, -43, 0), (1666, 7, -4, 0, -43, 0),
            (1670, 49, 21, 27, -86, .18), (1676, 38, 17, 34, -71, .11),
            (1684, 29, 11, 27, -59, .08), (1690, 24, 9, 23, -55, .06)])
        cut = n == 1691
        if cut:
            bow, bank, turn, hook, drop = 17, 0, 0, -18, 0
        wave = sin((n-1576)*.15)
        p = Pose(12, bank*.6, bow+wave, (98, 51-bow*.4, 18, 48), (), (),
                 face=180+turn, free=(-29, 55, -24, 63), bank=bank,
                 head=(bank*.4, 9+bow*.32))
        f.player(tick(n), p, legs=((5, -49+bow*.4, -9, 65), (-7, -12+bow*.5, 8, 28)),
                 ankles=((0, 16, 0), (0, 23, 0)), pelvis=(0, bow*.32, bank*.4))
        place(f, 0 if cut else .22, (3.55 if cut else 1.85+.055*wave-drop)*PIXELS,
              6 if cut else 9.1)
        f.key('blade_r', tick(n), rot(Z(hook+wave*3), X(-87)), (0, 0, 300 if cut else 0))
        for name, s in [('left', 1), ('right', -1)]:
            f.key(name, tick(n), rot(Y(18*s), Z(10*s+bank*.4)),
                  (s*(21+wave), -13+s*(2+2*wave), 3*s if not cut else -300))
    return f


if __name__ == '__main__':
    print('''1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -13;
18 filmset arena 4 80 3;
70 view 0 87 2 0 82 10;
85 settle;''')
    for i, actor in enumerate((runner(), knight())):
        print(90+i, 'figure stage', json.dumps(vars(actor), separators=(',', ':'))+';')
    print('95 stage s19 remote;')
