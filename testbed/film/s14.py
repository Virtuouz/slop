"""Long guard. Print both players and one frame of handle at each end."""
import json

from s03 import PIXELS, costume
from bake import X, Y, Z, rot
from kit import Pose


# Inclusive effect spans on the shared clock. The old echo stays at its
# S13 origin. X24 continues the ambient arrows through the retreat.
EFFECTS = [
    (1244, 1270, 'P', 'hips', 'fixed echo'),
    (1267, 1269, 'P', 'cyan', 'brush'),
    (1267, 1269, 'P', 'chest', 'blue'),
    (1291, 1294, 'P', 'cyan', 'brush'),
    (1291, 1293, 'P', 'chest', 'blue'),
    (1329, 1335, 'P', 'second', 'flare'),
    (1330, 1343, 'S', 'hips', 'pool'),
    (1334, 1343, 'S', 'hips', 'needles'),
]


def tick(frame):
    return (frame - 1264) * 2 / 3


# World floor Z, pelvis height, torso twist, bow, bank, right elbow line
# (heading, dip, fold), cyan heading and elevation, trailing edge heading,
# warm tip heading, right foot lead and cape lift. Positive heading goes right.
PAIR = [
    (1264, -7.25, 10,  -9,  9,  4,  16, 48, 65, 145,-26, -118, 151,  2,  8),
    (1265, -7.18,  9, -20, 15,  7,  -6, 38, 74, 104, -8, -108, 144,  3, 12),
    (1266, -7.14,  8, -33, 22, 12, -45, 20, 66, -86,  1, -101, 152,  4, 17),
    (1267, -7.12,  8, -12, 16,  4, -18, 13, 44, -99, -9, -103,-171,  5, 24),
    (1268, -7.10,  9,  18, 11, -7,  33,  6, 23,  12,  1, -113,-133,  5, 33),
    (1269, -7.09,  9,  37, 13,-10,  64, -4, 11,  61, 16, -120,-117,  5, 31),
    (1272, -7.09,  9,  42, 14, -8,  71, -2,  9,  76, 12, -122,-118,  5, 16),
    (1282, -7.09,  9,  39, 15, -7,  70,  1, 12,  78,  6, -121,-118,  5,  7),
    (1287, -7.09,  9,  37, 15, -6,  69,  2, 13,  78,  4, -122,-117,  5,  7),
    (1290, -7.05, 10,  31, 11, -5,  62,  0, 21,  84, 10, -124,-116,  5, 10),
    (1291, -7.01, 11,  17,  9, -4,  52, -4, 17,  90, 13, -120,-114,  4, 14),
    (1292, -6.98, 10,   5, 11, -1,  28,  1, 14,  57,  4, -113,-127,  1, 22),
    (1293, -6.96,  9, -19, 17,  6, -29,  5, 11, -51,  1, -135,-149,  0, 38),
    (1294, -6.95,  8, -46, 23, 14, -66, 12, 12, -89,-17, -170, 179,  3, 51),
    (1295, -6.95,  8, -63, 29, 18, -74, 23, 42,-162,-25,  138, 133, -5, 58),
    (1296, -6.95,  8, -72, 33, 19, -95, 33, 70, 126,  9,  111, 110, -5, 47),
    (1298, -6.95,  8, -68, 30, 16,-113, 38, 79,  92, 14,  101, 108, -5, 26),
    (1304, -6.95,  8, -61, 26, 13,-118, 42, 73,  89,  7,  103, 108, -5, 11),
    (1306, -6.95,  9, -41, 19,  9,-104, 45, 68, 108,-21,  118, 117, -4,  7),
    (1308, -6.95, 11, -23,  8,  3, -68, 49, 74, 129,-28,  136, 132, -2,  5),
    (1309, -7.49,  9, -31, 19,  8, -71, 31, 62, 100,  3,  119, 124, -3,  9),
    (1310, -8.54,  6, -49, 51, 17, -90, 27, 46,  79, 19,  112, 113, -5, 22),
    (1311, -9.24,  6, -58, 56, 19, -97, 23, 54,  74, 33,  104, 109, -6, 36),
    (1313, -9.67,  7, -65, 41, 17,-105, 26, 65,  83, 32,  101, 105, -6, 29),
    (1315, -9.78,  8, -67, 29, 16,-110, 35, 71,  87, 15,   99, 103, -6, 17),
    (1317, -9.78,  8, -64, 28, 14,-113, 39, 75,  90,  9,   98, 102, -6,  9),
    (1328, -9.78,  8, -65, 29, 15,-114, 40, 77,  90,  8,   98, 102, -6,  7),
    (1333, -9.78,  8, -66, 31, 16,-117, 42, 82,  93,  4,  100, 103, -6,  8),
    (1337, -9.78,  8, -69, 32, 17,-122, 39, 83,  91,  1,  101, 105, -6, 10),
    (1338, -9.78,  7, -76, 39, 18,-128, 27, 76,  78, 16,   98, 104, -6, 13),
    (1339, -9.52,  7, -58, 48, 13, -75,  7, 47, -31, 49,   94, 101, -6, 21),
]


def runner():
    f = costume(False)
    f.colors.update(arm_r=0x372055, arm_l=0x281341, leg_r=0xEDBCD9, leg_l=0xF1CDEF)
    for side in ('arm_r', 'arm_l'):
        f.box(side, (0, 2, 0), (4.1, 3.5, 4.1), 0xE7BCDF)
    for sign in (-1, 1):
        f.box('head', (sign*3, -8, 1), (1.8, 2.4, 4), 0x6A218A)
        f.box('head', (sign*2.7, -3, 4.2), (1.6, 3, .5), 0x83299E)
    for n, z, h, twist, lean, bank, arm, dip, fold, yaw, up, other, lamp, lead, lift in PAIR:
        t = tick(n)
        coiled = n >= 1295
        # Roll the rear shoulder towards the lens so the hilt clears the cape.
        if coiled:
            twist -= 26
            arm -= 39
            dip += 9
            lead = -lead
        # The near hand carries the top edge as the blades stack.
        high, low = (yaw, up + (23 if coiled else 0)), (other, -6 if coiled else -24)
        main, second = (low, high) if coiled else (high, low)
        p = Pose(h, twist, lean, (arm, dip, 22, fold), main, (),
                 free=(161, 47, -18, 67) if coiled else (-135, 49, -18, 68), bank=bank,
                 head=(-twist*.12, -lean*.28), twin=second,
                 feet=((-2, 0, lead), (2, 0, -lead)), turn=49)
        f.player(t, p, pelvis=(twist*.27, 0, 0), bank=bank*.55, off_turn=-82 if coiled else 75)
        x = 4.0 - max(0, -z-7.25)*.035
        f.tracks['hips'][-1][1:4] = [(x-.5)*PIXELS, -h, (.5-z)*PIXELS]
        f.key('warm', t, rot(Y(lamp), X(-71)), (0, -2, 3))
        f.key('cape', t, X(lift), (0, 0, 2.6))
    return f


# Mantle rise, facing, lean, bank, directed hook (zero down, 90 right),
# arm dip and separation of the floating jaws.
MILL = [
    (1264, .04, 172, 26,  9,  -43, 48, 13),
    (1266, .13, 161, 18,  5,   12, 34, 14),
    (1268, .27, 149, 10, -7,   97, 14, 16),
    (1270, .41, 185,  6,-12,  165, 23, 17),
    (1272, .56, 217, 12,  4,  273, 39, 16),
    (1274, .62, 202, 11,  9,  221, 13, 15),
    (1276, .64, 183,  4,  1,  137,  4, 14),
    (1277, .64, 176,  2, -4,  127,  6, 14),
    (1279, .61, 164,  8,-10,  162, 17, 15),
    (1281, .58, 181, 13,  1,  207, 12, 16),
    (1283, .63, 191,  8,  5,  193,  1, 16),
    (1286, .66, 190,  6,  6,  175,  3, 15),
    (1290, .59, 182, 11,  1,  208, 24, 14),
    (1292, .54, 177, 16, -5,  254, 37, 14),
    (1294, .49, 175, 18, -7,  306, 46, 15),
    (1297, .52, 179,  9, -3,  330, 51, 16),
    (1309, .57, 182,  5,  1,  327, 48, 16),
    (1317, .53, 180,  7,  0,  328, 50, 16),
    (1330, .57, 181,  6,  1,  325, 49, 16),
    (1339, .55, 180,  9, -1,  329, 50, 16),
]


def knight():
    f = costume(True)
    for n, y, face, lean, bank, angle, dip, spread in MILL:
        t = tick(n)
        p = Pose(12, bank, lean, (32+bank, dip, 12, 37), (), (),
                 free=(-55, 45-bank, -22, 39), face=face, bank=bank,
                 head=(180-face, 8-lean*.3))
        f.player(t, p, legs=((7, -42+lean, -10, 60), (-8, -9, 8, 29)),
                 ankles=((0, 16, 0), (0, 23, 0)), pelvis=(0, lean*.3, bank*.4))
        f.tracks['hips'][-1][1:4] = [3.18*PIXELS, -12-(y+.68)*PIXELS, .34*PIXELS]
        f.key('blade_r', t, rot(Z(angle), X(-78)))
        for name, s in [('left', 1), ('right', -1)]:
            f.key(name, t, rot(Y(18*s), Z(bank*.5+12*s)),
                  (s*spread*.76, -15+s*2, 3*s))
    return f


if __name__ == '__main__':
    print('''1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -13;
18 filmset arena 0 80 0;
70 view 3.55 82.16 -10.2 3.55 80 .5;
85 settle;''')
    for i, actor in enumerate((runner(), knight())):
        print(90+i, 'figure stage', json.dumps(vars(actor), separators=(',', ':'))+';')
    print('95 stage s14 s14guard;')
