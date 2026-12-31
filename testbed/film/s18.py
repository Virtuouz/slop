"""Vanishing leap. Frame 1528 and 1577 are joining poses."""
import json

from s03 import PIXELS, Pose, X, Y, Z, costume, rot


def tick(frame):
    return (frame - 1528) * 2 / 3


# X09/X24. Inclusive picture ranges and joints on the uninterrupted drawings.
# Freeze the launch pose at 1549 and leave the cross at the hovering feet.
MARKS = [
    (1528, 1536, 'knight', 'hook', 'tilted wake'),
    (1529, 1533, 'runner', 'chest', 'impact'),
    (1529, 1541, 'runner', 'chest', 'hairline'),
    (1529, 1542, 'runner', 'head', 'red pulse'),
    (1536, 1540, 'runner', 'cyan', 'low sweep'),
    (1536, 1630, 'knight', 'foot_r', 'cross'),
    (1538, 1549, 'knight', 'hips', 'cage'),
    (1549, 1563, 'runner', 'hips', 'launch copy'),
    (1552, 1555, 'runner', 'cyan', 'rising arc'),
    (1570, 1573, 'knight', 'chest', 'glint'),
]


# Frame, hips XYZ in blocks, facing, chest twist/lean/bank, left arc and
# right light in world heading/elevation, stride, mantle lift.
PASS = [
    (1528, .92, .56, 5.5,  18,  34,  23,  -8,   84,   7, 112, -12,  4, 21),
    (1529, .92, .56, 5.5,  17,  28,   7,  -7,   85,   8, 109, -10,  4, 18),
    (1531, .92, .53, 5.5,   6,  17, -24,   6,   84,  16, 108,  -3,  4,  6),
    (1533, .92, .52, 5.5,   2,  14, -19,   5,   80,  12, 110,  -7,  4,  4),
    (1535, .92, .51, 5.5,  -8,  32,   6,   9,   75,   4, 102, -12,  4,  7),
    (1536, .92, .49, 5.5, -18,  14,  21,  12,   15, -15,  95, -15,  4, 11),
    (1537, .92, .52, 5.5, -28, -24,  32,  16,  -76, -10,  91, -15,  4, 22),
    (1539, .92, .58, 5.5, -23, -28,  21,  10, -145,   4,  87, -14,  4, 29),
    (1542, .92, .62, 5.5, -16, -12,  10,   6, -197,   8,  93, -21,  4, 14),
    (1543, .92, .63, 5.5, -12,  -4,   7,   3, -205,   6,  97, -24,  4, 12),
    (1544, .91, .65, 5.4,  -6,   4,   2,   1, -195, -11,  99, -29,  2,  9),
    (1545, .84, .66, 4.8,   7,   8,  -4,   0, -154, -18, 106, -35, -3,  7),
    (1547, .79, .59, 4.1,  19,  -9,  12,  22, -143, -28, 111, -32, -5, 11),
    (1549, .78, .44, 4.0,  27, -16,  44,  38, -150, -29, 118, -21, -6, 19),
    (1550, .77, 1.6, 4.1,  20, -31,   8,  24,  -86, -22, 124, -38, -4,  3),
    (1552, .72, 3.9, 4.4, -11, -32, -14,  16,  -71,  74, 142, -54, -2, -8),
    (1553, .70, 5.2, 4.5, -32, -25,  14,   9,  -67,  42, 134, -33,  0,  4),
    (1554, .68, 4.9, 4.6, -46,  -8,  58,   5,  -88, -35, 124,  -2,  1, 12),
    (1555, .65, 4.7, 4.65, -56,   6,  86, -14,  -90, -35, 104,  19,  2, 23),
    (1557, .61, 4.6, 4.7, -61,  14,  97, -22, -105, -33,  78,  32,  3, 41),
    (1560, .59, 4.4, 4.72, -38,  29,  71,  -8, -136, -29,  83,   1,  4, 38),
    (1563, .58, 4.3, 4.74,  -8,  17,  26,  16, -169, -35, 108, -25,  5, 21),
    (1565, .58, 4.3, 4.74,   8,   2,  17,  24, -131, -44, 128, -32,  5, 17),
    (1567, .58, 4.3, 4.74,  16,  -8,  14,  27, -104, -43, 155, -39,  4, 11),
    (1569, .58, 4.2, 4.84, -12,  14,  21,   6, -166, -66, 153, -36,  2,  8),
    (1570, .57, 4.1, 4.94, -52,  19,  31,  -6, -225, -49, 128, -22, -1, 24),
    (1571, .56, 4.0, 5.1, -96,  18,  42, -16, -273, -17,  95, -23, -3, 41),
    (1573, .53, 3.8, 5.6,-151,  -6,  48, -22, -292, -22,  51, -32, -4, 55),
    (1574, .45, 3.7, 6.6,-194, -17,  53, -18, -318, -24, -13, -37, -5, 67),
    (1575, .32, 3.5, 8.1,-252, -21,  41,  -2, -372, -31, -69, -28, -5, 78),
    (1576, .16, 3.3,10.4,-312, -19,  33,  14, -426, -38,-111, -22, -5, 81),
    (1577, .00, 3.1,12.7,-353, -12,  27,  17, -453, -42,-138, -27, -5, 74),
]


def runner():
    f = costume(False)
    f.mount('cyan', 'blade_l')
    f.mount('second', 'blade_r')
    f.box('cape', (-1, 6, .8), (3, 2, .5), 0x86DEF2)
    f.box('cape', (2, 4, .8), (2, 2, .5), 0xAB244C)
    f.props = dict(cyan='arc', second='wand')
    for n, x, y, z, face, twist, lean, bank, arc, lift, light, dip, step, cape in PASS:
        t = tick(n)
        air = n >= 1550
        # Reach across the chest on the check. Open both elbows on the climb.
        left = 42 if n <= 1535 else (4 if n == 1536 else -54)
        if 1539 <= n <= 1545:
            left = -91
        if 1547 <= n <= 1549:
            left = -27
        if 1555 <= n <= 1560:
            left = -28
        if 1570 <= n <= 1573:
            left = -118
        dive = 1554 <= n <= 1560
        p = Pose(y*PIXELS, twist, lean, (68, 43-dip*.3, 24, 34),
                 (light-face, dip), (), free=(left, 24-lift*.55, -23, 44),
                 twin=(arc-face, lift), bank=bank, face=face,
                 head=(-twist*.5, 8-lean*.35),
                 feet=((-1, 0, step), (1, 0, -step)))
        fold = 95 if n < 1562 else 53 if n < 1570 else 111
        legs = ((8, -fold, -14, fold+9), (-9, -14, 15, 48)) if air else None
        f.player(t, p, pelvis=(0, lean*(.77 if dive else .23), bank*.36), bank=bank*.55, legs=legs,
                 ankles=((0, 18, 0), (0, 27, 0)) if air else ((0, 0, 0),)*2)
        f.tracks['hips'][-1][1:4] = [x*PIXELS, -y*PIXELS, -z*PIXELS]
        f.key('cape', t, X(cape-lean*.86), (0, 0, 2.6))
    return f


# Answer through the check into Float. Jaw separation lags the hook.
def knight():
    f = costume(True)
    for n, h, face, lean, bank, angle, spread in [
        (1528, 1.49, 216, 27, -19,  48, 19),
        (1529, 1.46, 197, 38,  -5,   6, 20),
        (1531, 1.38, 154, 46,  21, -74, 22),
        (1533, 1.39, 147, 32,  19,-133, 21),
        (1536, 1.48, 171, 10,   8,-148, 18),
        (1543, 1.53, 178,  4,   1,-139, 17),
        (1549, 1.47, 194,  8,  -8,-132, 16),
        (1555, 1.41, 184, 19,  -4,-142, 20),
        (1564, 1.46, 178, 14,   4,-138, 19),
        (1570, 1.42, 175, 16,   5,-135, 18),
        (1577, 1.48, 180,  9,   1,-141, 17),
    ]:
        t = tick(n)
        p = Pose(12, bank, lean, (35, 47-lean*.6, 14, 52), (), (),
                 bank=bank, face=face, head=(180-face, 14 if n < 1550 else -24))
        f.player(t, p, legs=((6,-46,-11,68), (-7,-11,9,26)),
                 ankles=((0,16,0),(0,23,0)), pelvis=(0, lean*.32, bank*.4))
        f.tracks['hips'][-1][1:4] = [0, -h*PIXELS, -9*PIXELS]
        f.key('blade_r', t, rot(Z(angle+90), X(-83)))
        for name, side in [('left', 1), ('right', -1)]:
            f.key(name, t, rot(Y(18*side), Z(bank*.5+12*side)),
                  (side*spread, -13+side*(2+bank*.15), 3*side))
    return f


def segment(first, last, red=False):
    # Figure colours are static. Park inactive sections above the lens between samples.
    f = runner()
    if red:
        f.colors = {k: 0xAF2443 for k in f.colors}
        f.colors.update(leg_l=0xFF9390, leg_r=0xF46E71)
        for box in f.boxes:
            box['color'] = 0x860F3B
    for keys in f.tracks.values():
        if len(keys) > 1:
            keys[:] = [k for k in keys if tick(first) <= k[0] <= tick(last)]
    hips = f.tracks['hips']
    if first > 1528:
        hips.insert(0, [tick(first-.01), 0, -900, 0, *hips[0][4:]])
    if last < 1577:
        hips.append([tick(last+.01), 0, -900, 0, *hips[-1][4:]])
    return f


def cast():
    return (knight(), segment(1528, 1528), segment(1529, 1542, True),
            segment(1543, 1549), segment(1553, 1576))


if __name__ == '__main__':
    print('''1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -13;
18 filmset arena 5 80 0;
70 view 0 83 -6 0 81 4;
85 settle;''')
    for i, actor in enumerate(cast()):
        print(90+i, 'figure stage', json.dumps(vars(actor), separators=(',', ':'))+';')
    print('95 stage s18 leap;')
