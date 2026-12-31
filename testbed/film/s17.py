"""Interrupted climb, including the outgoing step and first checked frame."""
import json
import sys

from s03 import PIXELS, costume
from bake import X, Y, Z, curve, rot
from kit import Pose


def tick(frame):
    return (frame - 1470) * 2 / 3


# Frame, world x/z relative to arena centre, hip pixels above floor,
# hip yaw, twist, lean, bank, stride, cape lift.
BODY = [
    (1470, 6, 0, 10, 20, 18, 22, 9, -4, 12),
    (1471, 6, .55, 8, -14, -43, 42, -21, 5, 33),
    (1473, 5.88, 2.36, 9, 30, 52, 48, 18, 6, 64),
    (1475, 5.7, 3.6, 7, 144, 48, 55, 23, 1, 83),
    (1477, 5.55, 5.5, 10, 300, 38, 33, -17, -5, 72),
    (1479, 5.5, 7.35, 8, 405, 39, 52, 27, -3, 59),
    (1481, 5.66, 8.5, 7, 471, 29, 44, 18, 5, 42),
    (1483, 5.82, 8.87, 12, 523, 34, 9, -6, 4, 23),
    (1486, 5.95, 9.04, 31, 557, 25, 17, -26, 3, 15),
    (1490, 6.1, 9.21, 47, 610, 33, 16, -20, 0, 28),
    (1493, 6.16, 9.28, 54, 694, 25, 3, -13, -2, 41),
    (1495, 6.12, 9.34, 56, 749, 45, 17, 18, -4, 53),
    (1498, 6.04, 9.39, 54, 865, 44, 30, 21, -5, 60),
    (1500, 6, 9.4, 50, 961, 32, 32, -8, -4, 48),
    (1503, 5.95, 9.43, 45, 1030, 10, 33, -19, -3, 33),
    (1506, 5.93, 9.44, 42, 1054, 19, 38, -21, -1, 26),
    (1511, 5.91, 9.46, 40, 1059, 14, 31, -17, 3, 19),
    (1512, 5.88, 9.1, 29, 1068, 24, 48, 10, 6, 9),
    (1514, 5.92, 7.74, 11, 1097, 21, 62, 21, 6, -14),
    (1516, 6.02, 6.46, 7, 1114, 34, 49, 19, -4, -21),
    (1519, 6.21, 5.75, 8, 1117, 28, 42, 14, 6, -9),
    (1523, 6.25, 5.54, 9, 1104, 33, 32, 1, 5, 14),
    (1528, 6.27, 5.5, 9.56, 1098, 34, 23, -8, 4, 21),
    (1529, 6.27, 5.5, 9.56, 1097, 28, 7, -7, 4, 18),
]

# Blade headings relative to belt, elevations, right upper arm heading and dip.
# The off hand counters the crest, then the right closes across the belt.
EDGES = [
    (1470, 76, 8, -121, -24, 45, 46),
    (1471, -62, 51, -144, -18, -38, -20),
    (1472, -52, 39, -123, -16, -22, -16),
    (1473, 57, 6, -81, -26, 54, 28),
    (1475, 103, -17, -25, -11, 96, 47),
    (1476, 88, 3, -47, -13, 68, 34),
    (1477, 124, 39, -102, -19, 82, 2),
    (1479, 70, -9, -121, -28, 57, 42),
    (1481, 5, 44, -112, -11, 24, 8),
    (1482, -9, 72, -110, -23, 8, -51),
    (1484, -71, 48, -233, -46, -35, -17),
    (1487, -111, 27, -312, -49, -48, 13),
    (1490, -156, 17, -336, -36, -76, 18),
    (1492, -35, 61, -165, -54, -21, -36),
    (1494, 26, 65, -93, -41, 29, -63),
    (1495, 14, 47, -127, -20, 35, -32),
    (1496, -28, 12, -164, 12, 7, 15),
    (1497, -156, -65, -110, 33, 16, 51),
    (1498, -208, -53, -86, 24, 11, 32),
    (1499, -72, 54, -188, -28, -16, 53),
    (1500, -126, 10, -228, -36, -46, 62),
    (1502, -153, -24, -247, -22, -42, 62),
    (1503, -88, 19, -213, -33, -51, 8),
    (1504, 4, 52, -119, -34, -14, -7),
    (1506, 114, -26, -95, -47, 59, 39),
    (1508, 128, -15, -108, -46, 72, 45),
    (1511, 131, -18, -122, -39, 67, 44),
    (1514, 94, -42, -196, -15, 48, 43),
    (1517, 58, 9, -285, -8, 25, 36),
    (1522, 74, 4, -303, 7, 58, 47),
    (1528, 86, 10, -294, 7, 68, 47),
    (1529, 89, 12, -292, 8, 68, 46),
]

# Thigh and knee angles. The second knee comes through after the first.
TUCK = [
    (1483, -36, 51, 5, 32), (1487, -89, 109, 21, 56),
    (1493, -77, 97, -43, 93), (1498, -22, 64, -104, 117),
    (1503, -53, 97, -76, 96), (1511, -66, 89, -18, 48),
    (1514, -49, 51, 23, 15),
]


def runner():
    f = costume(False)
    for n in range(1470, 1530):
        x, z, h, face, twist, lean, bank, stride, lift = curve(n, BODY)
        a, b, c, d, shoulder, dip = curve(n, EDGES)
        arm = (shoulder, dip, 25, 24 if dip < 0 else 45)
        reach = curve(n, [(1512, -85), (1515, -47), (1519, 28), (1528, 42)])[0]
        free = (max(-130, min(-18, c*.7)) if n < 1512 else reach, 34-d*.57, -22, 34)
        pose = Pose(h, twist, lean, arm, (a, b), (), free=free, face=face,
                    bank=bank, twin=(c, d), head=(-twist*.49, -lean*.3),
                    feet=((-1, 0, stride), (1, 0, -stride)))
        legs = None
        if 1483 <= n <= 1514:
            r, knee, l, other = curve(n, TUCK)
            legs = ((15, r, 12, knee), (-11, l, -9, other))
        t = tick(n)
        f.player(t, pose, legs=legs, pelvis=(0, lean*.22, bank*.38), bank=bank*.4)
        f.tracks['hips'][-1][1:4] = [x*PIXELS, -h, -z*PIXELS]
        # Let the hip fitting trail the turn to clear the closing blade.
        swing, tilt = curve(n, [(1494, -25, 73), (1498, -48, 71), (1499, -128, 72),
                                (1500, -211, 85), (1503, -285, 76), (1512, -385, 73)])
        f.key('warm', t, rot(Y(swing), Z(tilt)), (-3, -2, 3))
        f.key('cape', t, X(lift), (0, 0, 2.6))
    return f


# Frame, hover, yaw, lean, bank, shaft heading/elevation and jaw spread.
ANSWER = [
    (1470, .61, 172, 18, 9, 73, -39, 19),
    (1475, .71, 177, 8, 2, 86, -53, 18),
    (1481, .68, 183, 14, 7, 92, -47, 17),
    (1486, .57, 177, 21, -9, 106, -35, 18),
    (1494, .63, 172, 14, -4, 98, -46, 19),
    (1500, .54, 178, 26, 12, 83, -32, 19),
    (1506, .39, 153, 38, 19, 48, -13, 17),
    (1511, .26, 105, 54, 24, 38, 8, 16),
    (1513, .19, 173, 68, 14, 94, 1, 20),
    (1516, .24, 349, 74, -6, 109, -4, 24),
    (1519, .31, 508, 61, -13, 99, 1, 23),
    (1523, .54, 694, 31, 6, 86, 5, 20),
    (1526, .69, 862, 19, 5, 73, 34, 19),
    (1528, .787, 936, 27, -19, -127, 48, 20),
    (1529, .757, 917, 38, -5, -107, 6, 21),
]


def knight():
    f = costume(True)
    f.key('support', 0, at=(0, 0, 9))
    for n in sorted({k[0] for k in ANSWER} | set(range(1511, 1530))):
        y, face, lean, bank, a, b, spread = curve(n, ANSWER)
        t = tick(n)
        pose = Pose(12, bank, lean, (31, 42-lean*.41, 11, 49), (a, b), (),
                    face=face, bank=bank, head=(-bank, 9-lean*.42))
        f.player(t, pose, legs=((8, -48+lean*.48, 13, 68), (-9, -13+lean*.54, -12, 27)),
                 ankles=((0, 19, 0), (0, 24, 0)), pelvis=(0, lean*.4, bank*.4))
        z = curve(n, [(1512, 10.35), (1518, 9.63), (1528, 9)])[0]
        f.tracks['hips'][-1][1:4] = [5.35*PIXELS, -12-y*PIXELS, -z*PIXELS]
        for name, side in [('left', 1), ('right', -1)]:
            f.key(name, t, rot(Y(16*side), Z(bank*.36+14*side)),
                  (side*spread, -15+side*(2+bank*.12), 3*side))
    return f


# Soft matte in 720-line output pixels, relative to the first handle.
def matte():
    bands = [(29, 29, 8, 10), (30, 30, 23, 25), (31, 31, 34, 36),
             (32, 32, 40, 43), (33, 33, 44, 46), (34, 48, 46, 48),
             (49, 49, 43, 47), (50, 50, 38, 40), (51, 51, 28, 29), (52, 52, 10, 9)]
    filters = []
    for start, end, top, bottom in bands:
        for height, edge in [(top, '0'), (bottom, 'ih-h')]:
            for extra, alpha in [(6, .2), (3, .45), (0, 1)]:
                filters.append(f"drawbox=y={edge}:w=iw:h={height+extra}:color=black@{alpha}"
                               f":t=fill:enable='between(n,{start},{end})'")
    return ','.join(filters)


if __name__ == '__main__':
    if sys.argv[1:] == ['--matte']:
        print(matte())
        sys.exit()
    print('''1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -13;
18 filmset arena 10 80 0;
70 view 6 83 -5 6 81 5;
85 settle;''')
    for i, player in enumerate((runner(), knight())):
        print(90+i, 'figure stage', json.dumps(vars(player), separators=(',', ':'))+';')
    print('95 stage s17 climb;')
