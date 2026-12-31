"""Print the summons take. Frame 2237 is the incoming handle, 2326 the outgoing."""
import json
from math import sin, pi
from pathlib import Path
import subprocess
import sys

from s11 import Figure, Pose, PIXELS, X, Y, Z, curve, player, rot

ORIGIN = (-255.5, 80, .5)
FIRST = 2237
LAST = 2326

# Camera eye relative to the hub, yaw, pitch, vertical field.
CAMERA = [
    (2237, 2.8, 2.42, -10.5, -1, 11.2, 60),
    (2240, 2.8, 2.51, -10.5, -1, 11.7, 60),
    (2246, 2.8, 2.51, -10.5, -1, 11.7, 60),
    (2249, 3.52, 2.55, -10.94, 5, 11.2, 61),
    (2251, 4.32, 2.49, -11.58, 10.6, 10.9, 62),
    (2255, 6.21, 2.54, -12.6, 17, 10.2, 61),
    (2261, 6.87, 2.45, -13, 18, 10, 60),
    (2278, 7.15, 2.51, -13.25, 18, 10.3, 60),
    (2286, 6.6, 2.46, -13.36, 17, 10.2, 60),
    (2296, 6.38, 2.45, -13.5, 17, 10.2, 60),
    (2311, 7.2, 2.46, -13.44, 19, 10.4, 60),
    (2326, 7.46, 2.42, -13.2, 20, 10.2, 60),
]

# Hips, heading, shoulder lead, lean, leg spread, edge angle from down.
SLIP = [
    (2237, 3.49, .69, -6.34, 0, 6, 6, 9, 24),
    (2245, 3.49, .68, -6.34, 0, 6, 7, 9, 24),
    (2246, 3.8, .52, -6.68, -32, 9, 31, 24, 46),
    (2248, 6.23, .42, -7.45, -75, 12, 46, 38, 75),
    (2251, 6.44, .38, -8.08, -82, 9, 37, 41, 81),
    (2255, 6.18, .44, -8.55, -68, 14, 24, 34, 70),
    (2260, 6.04, .59, -8.85, -37, 19, 16, 19, 39),
    (2267, 6.12, .68, -8.96, -12, 6, 6, 9, 16),
    (2275, 6.5, .65, -9.12, 21, 24, 10, 13, -31),
    (2279, 6.63, .67, -9.19, 33, 22, 9, 9, -42),
    (2282, 6.32, .6, -9.28, -22, 1, 16, 22, 19),
    (2285, 5.92, .62, -9.29, -61, -7, 15, 17, 63),
    (2291, 5.64, .68, -9.36, -41, 2, 5, 9, 45),
    (2299, 5.84, .64, -9.38, -1, 14, 9, 16, 8),
    (2307, 6.47, .68, -9.4, 22, 19, 6, 10, -39),
    (2313, 6.75, .65, -9.36, 36, 8, 10, 14, -32),
    (2321, 6.86, .68, -9.17, 5, 9, 8, 9, -13),
    (2326, 6.74, .6, -9, -14, -18, 18, 20, 5),
]


def runner(f, t, n):
    x, h, z, face, twist, lean, spread, edge = curve(n, SLIP)
    x -= .23*min(1, max(0, (n-2262)/8))
    low = (0.69-h)/.31
    step = sin((n-2267)*pi/8) if n >= 2267 else 0
    p = Pose(h*PIXELS, twist, lean, (136, 67-31*low, -25, 23), (), (),
             free=(-145, 72-35*low, 21, 26), shift=(x*PIXELS, z*PIXELS),
             head=(-face*.65, -8), face=face, bank=-low*14)
    f.player(t, p, legs=((12, -14-54*low+step*19, spread, 22+49*low),
                         (-12, -6+24*low-step*19, -spread, 12+12*low)))
    for side, lag in (("_r", 0), ("_l", -12)):
        f.key("blade"+side, t, rot(X(25), Z(180-1.16*edge-lag), X(90)))
    f.key("wand", t, rot(Y(-face), X(54-18*low), Z(-edge)), (-4, -2, 3))
    f.key("cape", t, rot(Y(-twist), X(13+47*low)), (0, 0, 3))


def summon(f, t, n):
    # Raise through the left edge, hang by the wrist, wheel down in front.
    h, angle, dip, knee, twist = curve(n, [
        (2237, 1.21, 115, 60, -38, -17), (2238, 1.32, 63, 29, -51, -9),
        (2240, 1.59, 3, -32, -76, 18), (2244, 1.5, -3, -21, -65, 12),
        (2258, 1.46, 2, -18, -60, 13), (2270, 1.54, 0, -24, -66, 8),
        (2280, 1.49, -4, -20, -63, 13), (2283, 1.39, 16, -5, -54, 22),
        (2286, 1.18, 86, 29, -40, 3), (2291, 1.06, 127, 63, -30, -18),
        (2305, 1.19, 115, 56, -39, -12), (2318, 1.13, 119, 60, -46, -13),
        (2326, .99, 103, 47, -59, -33)])
    p = Pose((h+.5)*PIXELS, twist, 7, (12, dip, -21, 32), (), (),
             free=(-61, 32+dip*.32, 34, 39), head=(-9, 7), face=196, bank=5,
             shift=(3.88*PIXELS, -3.27*PIXELS))
    f.player(t, p, legs=((13, knee, 12, 32-knee*.62), (-14, -9, -13, 31)))
    f.key("blade_r", t, rot(Y(-32), Z(angle), X(90), Z(21)))
    for side, sign in (("_r", -1), ("_l", 1)):
        phase = .22*t+sign
        lift = min(1, max(0, (60-dip)/68))
        f.key("jaw"+side, t, rot(Y(sign*19), Z(9*sin(phase))),
              (sign*(25+3*sin(phase)), -12-8*lift+2*sin(phase), 3*sin(.7*phase)))


def tick(n):
    return round((n-FIRST)*2/3, 5)


def vanish(f, start, end):
    # Move off set between adjacent samples. Never interpolate through the floor on camera.
    keys = f.tracks["hips"]
    keys.insert(0, [tick(start-1), 0, 500, 0, 0, 0, 0, 1])
    if end:
        keys.append([tick(end), 0, 500, 0, 0, 0, 0, 1])


def shade(first):
    f = Figure(ORIGIN)
    ink, rim = 0x100A20, 0x291938
    f.box("head", (0, -4, 0), (9, 9, 9), ink)
    f.box("head", (0, -4, -4.6), (6, .6, .3), 0x523367)
    f.box("chest", (0, 6, 0), (3, 13, 3), ink)
    for i in range(3):
        f.box("chest", (0, 2+i*3, 0), (9-i, 2, 4), ink)
    for s in ("_r", "_l"):
        f.box("arm"+s, (0, 5.5, 0), (2.4, 12, 2.4), ink)
        f.box("leg"+s, (0, 8, 0), (2.8, 16, 2.8), ink)
    length = 18 if first else 21
    f.box("blade_r", (0, 0, 2), (7, 2, 2), rim)
    f.box("blade_r", (0, 0, length/2+3), (2.2, 1.3, length), ink)
    f.box("blade_r", (1, 0, length/2+3), (.5, 1.4, length), rim)
    path = ([(2244, 5.91, -3.13, 91), (2256, 5.91, -3.13, 98),
             (2267, 5.91, -3.13, 176), (2286, 6.74, -4.5, 192),
             (2307, 7.16, -6.57, 194), (2326, 7.21, -7.88, 171)] if first else
            [(2244, 0, 0, 91), (2279, 0, 0, 91), (2286, .53, -.56, 146),
             (2307, 2.83, -3.19, 145), (2326, 4.16, -5.36, 132)])
    for n in sorted({2244, 2250, 2256, 2267, 2279, LAST, *range(2267 if first else 2280, LAST, 3)}):
        x, z, face = curve(n, path)
        phase = max(0, n-(2267 if first else 2280))*pi/10
        stride = sin(phase)*25
        reach = max(0, min(1, (n-2294)/25)) if first else 0
        t = tick(n)
        rise = 0 if first else curve(n, [(2308, .5), (2314, 0)])[0]
        f.key("hips", t, Y(face), (x*PIXELS, -16+.05*abs(stride)-rise*PIXELS, -z*PIXELS))
        f.key("chest", t, rot(Y(face-stride*.32), X(7+reach*11)))
        f.key("head", t, Y(face))
        for s, sign in (("_r", 1), ("_l", -1)):
            f.key("leg"+s, t, rot(Y(face), X(sign*stride), Z(sign*5)))
            f.key("arm"+s, t, rot(Y(face), X(-sign*stride-69*reach*(sign == 1)), Z(sign*11)))
        f.key("blade_r", t, rot(Y(face+27-86*reach), X(43+stride*.4-46*reach), Y(180)))
    vanish(f, 2244, None)
    return f


def ghost(start, end, color):
    f = Figure(ORIGIN)
    for n in (start, end-1):
        t = tick(n)
        f.key("hips", t, Y(-11), (3.49*PIXELS, -.66*PIXELS, 6.34*PIXELS))
        f.key("chest", t, rot(Y(-15), X(14)))
        f.key("head", t, Y(-23))
        for side, sign in (("_r", 1), ("_l", -1)):
            f.key("arm"+side, t, rot(X(-14*sign), Z(10*sign)))
            f.key("leg"+side, t, rot(X(9*sign), Z(19*sign)))
    f.box("head", (0, -4, 0), (8, 8, 8), color)
    f.box("head", (0, -.2, 0), (8.1, .55, 8.1), 0xF6DCFF)
    f.box("chest", (0, 6, 0), (8, 12, 4), color)
    for side in ("_r", "_l"):
        f.box("arm"+side, (0, 4, 0), (4, 12, 4), color)
        f.box("leg"+side, (0, 6, 0), (4, 12, 4), color)
    vanish(f, start, end)
    return f


def scene():
    camera = [dict(t=tick(n), eye=[round(a+b, 3) for a, b in zip(ORIGIN, (x, y, z))],
                   angles=[yaw, pitch], fov=fov, linear=True)
              for n, x, y, z, yaw, pitch, fov in CAMERA]
    return dict(fps=30, aspect="4:3", end=60, seed=1054, actors=[], camera=camera)


def pack(track, whole=True):
    """Bound position and rotation error while keeping the script in one argument."""
    if whole and all(key[1:] == track[0][1:] for key in track):
        return track[:1]
    if len(track) <= 2:
        return track
    a, b = track[0], track[-1]
    worst, split = 1, None
    for i, key in enumerate(track[1:-1], 1):
        u = (key[0]-a[0])/(b[0]-a[0])
        # Bound component errors to .03 player pixels and .001 quaternion units.
        for j in range(1, 8):
            error = abs(key[j] - (a[j]*(1-u)+b[j]*u)) / (.03 if j < 4 else .001)
            if error > worst:
                worst, split = error, i
    if split is None:
        return [a, b]
    return pack(track[:split+1], False)[:-1]+pack(track[split:], False)


def cast():
    for draw, name in ((runner, "runner"), (summon, "knight")):
        f = player(draw is summon)
        f.origin = ORIGIN
        if draw is runner:
            f.colors.update(leg_l=0x513671, leg_r=0x513671)
            f.box("cape", (0, 8, .35), (8.4, 8, .4), 0x15132A)
            f.box("cape", (3.9, 6, .55), (1.1, 12, .35), 0xDF1546)
            f.box("cape", (-2, 4, .91), (2, 2, .3), 0x4DCEFF)
        for frame in range(FIRST, LAST+1):
            draw(f, tick(frame), frame)
        if draw is runner:
            for key in f.tracks["hips"]:
                if tick(2246) <= key[0] < tick(2250):
                    key[2] = 500
        yield name, f
    yield "knight", shade(True)
    yield "knight", shade(False)
    yield "runner", ghost(2247, 2254, 0x120A22)
    yield "runner", ghost(2254, 2263, 0xD4C9FF)


def main():
    if sys.argv[1:] == ["--camera"]:
        path = Path(__file__).resolve().parents[1] / "src/main/resources/stage/s24.json"
        data = scene()
        keys = ",\n".join("    "+json.dumps(key) for key in data.pop("camera"))
        path.write_text(json.dumps(data, indent=2)[:-2]+',\n  "camera": [\n'+keys+"\n  ]\n}\n")
        return
    print("0 revision", subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()+";")
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a -253 80 -13;
18 filmset arena -256 80 0;
40 fill -271 79 -15 -241 79 15 cobblestone replace light_blue_glazed_terracotta;""")
    # Half-block step under the summons. Leave the outer lane level for M1.
    for z, width in enumerate((2, 3, 4, 5, 5, 5, 5, 5, 4, 3, 2), -5):
        print(f"42 fill {-256-width} 80 {z} {-256+width} 80 {z} stone_brick_slab;")
        if abs(z) < 4:
            inner = width-2
            print(f"43 fill {-256-inner} 80 {z} {-256+inner} 80 {z} polished_diorite_slab;")
    print("""44 fill -257 80 -1 -255 80 1 deepslate_tile_slab;
70 view -253 82 -10 -253 81 -2;
95 settle;""")
    for name, figure in cast():
        figure.tracks = {joint: pack(keys) for joint, keys in figure.tracks.items()}
        print("100 stagefigure", name, figure.command()[7:]+";")
    print("101 stage s24 summons24 0.66666 59.33333;")


if __name__ == "__main__":
    main()
