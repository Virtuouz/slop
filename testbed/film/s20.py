"""High dive. Print the two packed figures and the arena take for BossShots."""
import json
import math
import sys

from s03 import PIXELS, Pose, X, Y, Z, costume, rot
from bake import apply


def tick(frame):
    return (frame - 1690) * 2 / 3


def curve(keys, frame):
    """Nonuniform cubic Hermite, preserving extrema and level passages."""
    i = 0
    while i + 2 < len(keys) and keys[i+1][0] < frame:
        i += 1
    a, b = keys[i:i+2]
    dt = b[0] - a[0]
    u = min(1, max(0, (frame-a[0])/dt))

    def value(j):
        slope = (b[j]-a[j])/dt

        def tangent(l, r):
            if l < 0 or r >= len(keys):
                return slope
            adj = (keys[r][j]-keys[l][j])/(keys[r][0]-keys[l][0])
            return 2*slope*adj/(slope+adj) if adj*slope > 0 else 0

        return (a[j] + (b[j]-a[j])*u*u*(3-2*u)
                + dt*u*(1-u)*((1-u)*tangent(i-1, i)-u*tangent(i+1, i+2)))

    return tuple(value(j) for j in range(1, len(a)))


# World X, hip height, Z from the drawing origin. Body yaw, forward tumble, bank.
FLIGHT = [
    (1690, 0, 4.40, .48, 182, 0, -4),
    (1727, .03, 5.20, .48, 175, 0, 3),
    (1765, 0, 5.32, .48, 182, 0, -2),
    (1775, 0, 5.39, .48, 186, 0, 1),
    (1789, 0, 5.37, .48, 194, 4, -6),
    (1804, -.12, 5.39, .48, 202, 12, -15),
    (1809, -.24, 5.44, .41, 200, 31, -24),
    (1813, -.57, 5.38, .18, 177, 78, -30),
    (1819, -1.16, 4.59, -.51, 164, 130, -17),
    (1824, -1.43, 3.1, -1.69, 158, 166, 3),
    (1827, -1.39, 1.98, -2.86, 139, 199, 17),
    (1831, -.96, 1.03, -4.13, 87, 251, 28),
    (1834, -.12, .94, -5.01, 48, 274, 26),
    (1837, .98, 1.23, -4.83, 24, 288, 18),
    (1842, 1.27, 1.92, -3.15, -91, 304, 12),
    (1850, 1.41, 2.59, -1.99, -122, 318, -5),
    (1855, 1.55, 2.71, -1.56, -149, 350, -13),
    (1862, 1.83, 2.11, -1.38, -155, 366, 8),
    (1871, 1.85, 1.63, -1.35, -144, 360, -3),
    (1884, 1.85, 1.7, -1.35, -143, 360, 1),
    (1894, 1.85, 1.65, -1.35, -143, 360, -2),
]

# Right and left reach (heading, dip, fold), right and left thigh, chest, chin.
VEIL = [
    (1690, -48, 49, 104, 48, 43, 105, -30, -8, 18, 25),
    (1750, -44, 50, 102, 47, 44, 104, -26, -11, 16, 23),
    (1765, -51, 47, 110, 52, 45, 107, -34, -12, 21, 29),
    (1771, 65, 31, 41, -61, 25, 36, -53, -8, 8, 9),
    (1789, 86, 16, 25, -82, 9, 21, -65, -4, 6, 7),
    (1807, 96, 8, 18, -82, -11, 9, -70, -2, 13, -9),
    (1814, 118, 41, 16, -115, 45, 12, -17, 8, 12, -35),
    (1824, 133, 64, 48, -136, 61, 45, 4, -17, 13, -24),
    (1832, 112, 60, 35, -67, 40, 61, -27, -4, 15, 22),
    (1843, 92, 35, 26, -57, 31, 48, -52, 13, 6, 29),
    (1851, 87, 57, 42, -16, 37, 84, -56, -6, 5, 19),
    (1856, 33, -3, 38, 24, 29, 87, -72, -7, -6, 10),
    (1860, 12, -31, 20, 37, 36, 98, -69, -13, -11, 1),
    (1865, 71, 17, 33, 22, 47, 72, -43, -11, 12, 16),
    (1871, 60, 51, 47, -27, 60, 44, -54, -9, 9, 7),
    (1894, 58, 50, 46, -25, 62, 47, -51, -7, 7, 9),
]

# Shaft elevation in an inclined wheel, with a continuous cutting end.
MILL = [(1851, -125, 12), (1854, -64, 30), (1857, 28, 59),
        (1860, 151, 55), (1863, 260, 17), (1866, 242, 8), (1894, 246, 6)]


LEFT = [(1824, .4, 4.4, -1), (1829, .75, 2.65, -2.3),
        (1834, .98, 1.51, -4.6), (1838, 1.85, 1.46, -4.17),
        (1844, 3.2, 2.35, -3.32), (1850, 3.5, 3.03, -2.84)]
RIGHT = [(1824, -2.64, 4.35, -.8), (1829, -2.49, 2.38, -3.66),
         (1834, -1.39, 1.32, -6.09), (1838, -.58, 1.39, -5.12),
         (1844, 1.48, 1.95, -4.18), (1850, 2.22, 2.46, -2.64)]


def inverse(q):
    x, y, z, w = q
    return -x, -y, -z, w


def pack(f, samples):
    # Stand half a block left so the seal is visible beside the runner.
    f.origin = (1, 80, .5)
    for name, keys in f.tracks.items():
        kept = []
        for key in keys:
            if round(key[0]*1.5)+1690 not in samples:
                continue
            row = [round(v, 6) or 0 for v in key]
            if len(kept) > 1 and kept[-2][1:] == kept[-1][1:] == row[1:]:
                kept.pop()
            kept.append(row)
        f.tracks[name] = kept
    return f


def knight():
    f = costume(True)
    f.tracks.pop('hook')
    for s in (-1, 1):
        # Dark pinpricks for the first two frames, then full heads.
        jaw = 'left' if s == 1 else 'right'
        f.mount(jaw+'_bud', 'hips')
        f.box(jaw+'_bud', (0, 0, 0), (3, 4, 3), 0x1A1331)
        f.box(jaw, (0, -2, .8), (10.8, 6.7, 9), 0x18132E)
        f.box(jaw, (0, -4, .7), (9.8, 3.8, 8.4), 0x34305A)
        f.box(jaw, (0, 4.5, 0), (9, 2, 8), 0x292443)
        for tooth in (-3, -1, 1, 3):
            f.box(jaw, (tooth, 2, -3.8), (1, 1.4, 1), 0xF7EFFF)
        for i in range(4):
            f.box('chest', (s*(3+i*.74), i*2, 4), (3.8, 9-i, 3), 0x171129)
            f.box('chest', (s*(3.2+i*.74), i*2+3, 4), (4, .7, 3.1), 0x483F65)
            f.box('chest', (s*1.7, 2+i*2, -3.45), (2.8, .82, 1), 0x978EB8)
        # A layered mantle follows the upper arm when the shoulders open.
        arm = 'arm_r' if s < 0 else 'arm_l'
        for i in range(4):
            f.box(arm, (s*(2+i*.38), 1+i*1.4, 1+i*.35),
                  (3.7-i*.5, 3, 5-i*.6), 0x201835 if i % 2 else 0x15112B)
        f.box('head', (2*s, -4, -4.3), (1.5, .8, .4), 0xFFCFDF)
        name = 'hem'+str(s)
        f.mount(name, 'hips')
        f.box(name, (0, 7, 0), (3, 15, 1), 0x211739)
        f.box(name, (0, 12, 0), (3.1, 1, 1.1), 0x625783)
    for n in range(1690, 1895):
        t = tick(n)
        x, h, z, yaw, dive, bank = curve(FLIGHT, n)
        a, b, c, d, e, g, knee, other, lean, chin = curve(VEIL, n)
        body = rot(Y(yaw), X(dive), Z(bank))
        p = Pose(h*PIXELS, 0, lean, (a, b, 15, c), (), (), head=(0, chin),
                 free=(d, e, -14, g), shift=(x*PIXELS, z*PIXELS))
        f.player(t, p, overall=body, legs=((6, knee, -10, 45-knee*.43),
                 (-8, other, 9, 26)), ankles=((0, 20, 0), (0, 24, 0)))
        angle, tilt = curve(MILL, n)
        blade = rot(Y(-37), Z(-46), Y(tilt), Z(46+angle+90), X(-90))
        f.key('blade_r', t, blade)
        # Hide inside the floor until the prop is drawn. Skip hidden frames when sampling trails.
        f.key('hook', t, X(90), apply(inverse(blade), (0, 200, 0)) if n < 1851 else (0, 0, 0))
        for name, s in [('left', 1), ('right', -1)]:
            lag = curve(FLIGHT, n-(2 if s == 1 else 4))
            spread = 1.74 + .12*math.sin(n*.13+s)
            side = math.radians(lag[3])
            dx = spread*s*math.cos(side)
            dz = -spread*s*math.sin(side)
            up = .72+.18*math.sin(n*.17+s)
            jx, jy, jz = lag[0]+dx, lag[1]+up, lag[2]+dz
            if 1824 < n < 1856:
                # Follow separate paths around the planted runner.
                path = LEFT if s < 0 else RIGHT
                u = min(1, (n-1824)/5, (1856-n)/6)
                jx, jy, jz = (a+(b-a)*u for a, b in zip((jx, jy, jz), curve(path, n)))
            offset = (jx-x, h-jy, z-jz)
            q = rot(Y(lag[3]-s*17), X(10*math.sin(t*.21)), Z(s*12))
            at = apply(inverse(body), tuple(v*PIXELS for v in offset))
            hidden = apply(inverse(body), (0, 170, 0))
            f.key(name+'_bud', t, at=at if 1766 <= n < 1768 else hidden)
            f.key(name, t, rot(inverse(body), q), at if n >= 1768 else hidden)
            f.key('hem'+str(s), t, rot(X(22+18*math.sin(t*.18+s)), Z(s*15+bank)),
                  (s*3, 0, 3))
    return pack(f, {1690, 1704, 1716, 1727, 1740, 1750, 1761, 1765, 1766, 1767,
                    1768, 1771, 1777, 1783, 1789, 1795, 1801, 1805, 1809,
                    *range(1810, 1871), 1871, 1878, 1884, 1890, 1894})


# Pivot on the near lip. Eyes lead the shoulders, then the feet switch.
STEP = [(1690, 0, 0, 0, -24), (1809, 0, 0, 6, -28), (1823, 12, 9, 17, -12),
        (1830, 32, 16, 20, 5), (1834, 22, 7, 15, 13), (1838, -12, -11, -18, 4),
        (1846, -42, -7, -11, -13), (1854, -36, 4, 0, -9), (1894, -36, 2, 0, -4)]


def runner():
    f = costume(False)
    for n in range(1690, 1895):
        face, twist, look, tilt = curve(STEP, n)
        t = tick(n)
        pivot = math.sin(math.pi*min(1, max(0, (n-1827)/17)))
        heading, = curve([(1690, 126), (1829, 126), (1842, 206), (1894, 161)], n)
        p = Pose(11.5-pivot, twist, 4+pivot*10, (132, 77, 17, 21),
                 (heading-twist, -19), (), free=(-129, 75, -13, 19), twin=(heading-16, -21),
                 face=face, head=(look, tilt),
                 feet=((-1, pivot*2, 2), (1, 0, -2)))
        f.player(t, p)
        f.tracks['hips'][-1][3] = 4*PIXELS
        f.key('warm', t, rot(Y(16+heading-126), X(57), Z(24)), (-3, -2, 3))
        f.key('cape', t, X(8+pivot*32+2*math.sin(t*.11)), (0, 0, 2.6))
    return pack(f, {1690, 1710, 1730, 1750, 1770, 1790, 1809, 1816, 1823,
                    1827, 1830, 1832, 1834, 1836, 1838, 1841, 1844, 1846,
                    1850, 1854, 1874, 1894})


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
    print('95 stage s20', sys.argv[1] if len(sys.argv) > 1 else 'dive', end=';\n')
