"""Print the renewed melee for BossShots. One handle on each end, 30 Hz."""
from math import sin, pi
import subprocess

from s11 import Figure, PIXELS, Pose, X, Y, Z, curve, player, rot
from bake import apply

ORIGIN = (-261.5, 80, -8.9)

# Edge elevation from screen right, depth, reach heading, dip, fold, hip light roll.
PAIR = [
    (2446, -164, -22, -42, 48, 65, 18),
    (2448, -82, 56, -14, 27, 30, 8),
    (2450, 14, 12, 44, 16, 17, 32),
    (2453, 3, -14, 57, 29, 32, 45),
    (2456, -15, -26, 38, 34, 38, 22),
    (2459, -148, 65, -30, 24, 20, -24),
    (2462, -204, -16, -73, 36, 56, -34),
    (2466, -340, 21, 9, 54, 80, 4),
    (2468, -390, 0, 18, 44, 46, 24),
    (2471, -295, 2, 50, 9, 26, -39),
    (2472, -260, 8, 56, -6, 20, -45),
    (2473, -182, 22, -32, -5, 45, -6),
    (2476, -323, 10, 58, 3, 24, 49),
    (2478, -377, 12, 44, 57, 54, 66),
    (2483, -366, -9, 16, 66, 31, 62),
    (2494, -368, 6, 28, 59, 44, 59),
    (2497, -380, -7, 18, 44, 57, 37),
    (2500, -478, 52, -45, 22, 48, 54),
]

# Advance, hip height, facing, twist, fold, bank, cape lag.
RUN = [
    (2446, -.18, .66, -19, -38, 19, -9, 32),
    (2450, .02, .54, 22, 42, 42, 21, 62),
    (2455, .15, .56, 36, 14, 31, 8, 41),
    (2460, .34, .55, -33, -50, 37, -24, 58),
    (2466, .47, .53, -27, -11, 32, -9, 26),
    (2472, .62, .68, 16, 36, -5, -12, 17),
    (2473, .66, .62, -14, -41, 12, -13, 23),
    (2476, .8, .49, 22, 53, 51, 28, 63),
    (2481, .87, .53, 19, 27, 39, 17, 44),
    (2494, .92, .61, 6, 12, 21, 6, 13),
    (2496, .92, .65, 4, 4, 16, 0, 14),
    (2498, .85, .58, -8, -19, -17, -14, 32),
    (2500, .84, .6, -22, -31, 10, -6, 25),
]


def runner(f, t, n):
    angle, depth, reach, dip, elbow, light = curve(n, PAIR)
    z, h, face, twist, lean, bank, drag = curve(n, RUN)
    # Opposite boots pass through the two cuts, then stay put through the check.
    right, left, up_r, up_l = curve(n, [
        (2446, -.31, .04, .06, 0), (2450, .07, .04, .12, 0),
        (2454, .38, .04, 0, 0), (2457, .38, .19, 0, .09),
        (2462, .38, .69, 0, 0), (2467, .40, .69, .03, 0),
        (2471, .67, .69, .09, 0), (2476, 1.06, .69, 0, 0)])
    p = Pose(h*PIXELS, face+twist, lean, (face+reach, dip, -30, elbow), (), (),
             free=(face-46-twist*.52, 50-bank, 38, 38), shift=(0, z*PIXELS),
             head=(-.14*face, 0), bank=bank, waist=(face+twist/2, lean/2, bank/2),
             feet=((-1.75, up_r*PIXELS, right*PIXELS), (1.75, up_l*PIXELS, left*PIXELS)))
    f.player(t, p, pelvis=(face, 0, 0))
    f.key("blade_r", t, rot(Y(depth), Z(-90+angle), X(90)))
    f.key("wand", t, rot(Y(-face), Z(light*1.45), X(8)), (3, -4, 1))
    f.key("cape", t, rot(Y(-twist*.45), X(drag)), (0, 0, 3))


# Offset from the catching fist in world blocks, then screen angle and depth.
RECALL = [
    (2446, -1.51, .59, -7.12, -35, -48),
    (2451, -1.67, .71, -7.25, -12, -37),
    (2453, -.77, 1.29, -5.14, 74, 20),
    (2455, -.12, 1.48, -2.51, 105, 46),
    (2460, -.08, 1.21, -1.68, 243, 58),
    (2464, -.17, .64, -.6, 265, 25),
    (2467, 0, 0, 0, 285, 42),
    (2472, 0, 0, 0, 434, 53),
    (2477, 0, 0, 0, 499, 38),
    (2482, 0, 0, 0, 543, 54),
    (2494, 0, 0, 0, 579, 53),
    (2500, 0, 0, 0, 621, 20),
]


def knight(f, t, n):
    x, z, h, lean, arm, dip = curve(n, [
        (2446, -.5, 5.4, .51, 44, 65, 55), (2454, -.38, 5.1, .67, 25, 19, 18),
        (2467, -.31, 4.92, .71, 8, 35, -17), (2474, -.32, 4.12, .76, 12, 50, 18),
        (2482, -.28, 3.67, .69, 24, -6, 11), (2491, -.44, 2.97, .99, 15, -23, -8),
        (2496, -.38, 2.49, .92, 19, -21, -14), (2500, -.41, 2.26, .81, 26, 3, -26)])
    p = Pose((h+.38)*PIXELS, arm*.34, lean, (arm, dip, -20, 37), (), (),
             free=(-28, 38, 21, 46), shift=(x*PIXELS, z*PIXELS), face=180)
    tuck = 26+32*sin((n-2482)*pi/19) if n >= 2482 else 26
    f.player(t, p, legs=((16, -tuck, 13, tuck+19), (-16, 8, -9, tuck)))
    dx, dy, dz, angle, depth = curve(n, RECALL)
    q = rot(Y(depth), Z(angle-90), X(90))
    local = apply((-q[0], -q[1], -q[2], q[3]), (dx*PIXELS, -dy*PIXELS, -dz*PIXELS))
    f.key("blade_r", t, q, local)
    spread, high, close = curve(n, [(2446, 1.02, 1.68, 5.92), (2454, 1.56, 2.18, 4.6),
                                     (2473, 1.41, 1.19, 0), (2500, 1.28, 1.06, 0)])
    for s, side in ((-1, "_r"), (1, "_l")):
        phase = n*.23+s
        f.key("jaw"+side, t, rot(Y(15*s), Z(9*sin(phase))),
              (s*spread*PIXELS, -high*PIXELS+2*sin(phase), -close*PIXELS+2*sin(phase*.7)))


def carrier(f, far):
    coal, rim = 0x110B20, 0x342647
    f.box("head", (0, -4.5, 0), (9, 9, 9), coal)
    for s, side in ((-1, "_r"), (1, "_l")):
        f.box("head", (s*2, -4, -4.6), (2, 1, .5), 0x75589B)
        f.box("arm"+side, (0, 6, 0), (2, 14, 2), coal)
        f.box("leg"+side, (0, 7, 0), (2, 15, 2), coal)
    f.box("chest", (0, 6, 0), (3, 13, 3), coal)
    for y in (2, 5, 8):
        f.box("chest", (0, y, 0), (8, 2, 4), rim)
    f.box("blade_r", (0, 0, 9), (2, 1, 19), rim)
    f.box("blade_r", (1, 0, 11), (.6, 1, 15), 0x878396)
    f.box("blade_r", (0, 0, 3), (6, 2, 1), coal)
    if not far:
        for part, center, size in (("head", (0,-4.5,0), (9.2,9.2,9.2)),
                                   ("chest", (0,5,0), (8.2,9,4.2)),
                                   ("arm_r", (0,6,0), (2.1,14.1,2.1))):
            f.mount("red"+part, part)
            f.box("red"+part, center, size, 0x9F163D)
            for n, y in ((2446, 300), (2447, 0), (2486, 0), (2487, 300)):
                f.key("red"+part, (n-2446)*2/3, at=(0, y, 0))


def march(f, t, n, far):
    x, z, lean, bank, dip = curve(n, [
        (2446, .23, 1.64, 8, 0, 67), (2450, .16, 1.98, -20, 15, 42),
        (2457, .19, 1.89, 5, 4, 69), (2461, .18, 2.13, -19, -13, 56),
        (2467, .16, 2.02, 8, 2, 65), (2474, .14, 2.08, -11, 8, 31),
        (2479, .19, 2.36, -32, 17, -9), (2483, .22, 2.26, -16, 4, 45),
        (2489, .18, 1.95, 6, 0, 71), (2496, .27, 1.71, 11, 5, 55),
        (2500, .35, 1.59, 17, 7, 61)])
    step = sin((n-2482)*.33)*(21 if far or n >= 2482 else 9)
    if far:
        x, z = curve(n, [(2446, .04, 3.34), (2466, .22, 3.06),
                         (2489, .34, 2.74), (2491, .17, 2.62),
                         (2492, -.31, 2.54), (2494, -.37, 2.4), (2500, -.43, 2.1)])
        # Lead with the shoulder as the far carrier steps out.
        bank, = curve(n, [(2490, 0), (2491, 7), (2492, -11), (2495, 0)])
        lean, dip = 8, 69-step
    p = Pose(13.4 if far else 14.7, -bank, lean, (24, dip, 0, 0), (), (), face=180, bank=bank,
             free=(-19, 72+step, 0, 0), shift=(x*PIXELS, z*PIXELS), head=(0, lean*.55))
    f.player(t, p, legs=((0, step, 5, 0), (0, -step, -5, 0)))
    f.key("blade_r", t, rot(Y(-27), Z(90+dip), X(90)))


def main():
    print("0 revision", subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()+";")
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a -256 80 -14;
18 filmset arena -256 80 0;
70 view -256 82 -14 -256 81 -8;
95 settle;""")
    for role in ("runner", "knight", "near", "far"):
        mob = role in ("near", "far")
        f = Figure() if mob else player(role == "knight")
        f.origin = ORIGIN
        if mob:
            carrier(f, role == "far")
        elif role == "runner":
            f.mount("check", "head")
            f.box("check", (0, -4, 0), (8.2, 8.2, 8.2), 0x8B123D)
            f.key("check", (2497-2446)*2/3, at=(0, 300, 0))
            f.key("check", (2498-2446)*2/3)
            del f.parents["arc_l"], f.tracks["arc_l"]
        for n in range(2446, 2501):
            t = (n-2446)*2/3
            if mob:
                march(f, t, n, role == "far")
            else:
                (runner if role == "runner" else knight)(f, t, n)
        for keys in f.tracks.values():
            if all(k[1:] == keys[0][1:] for k in keys):
                del keys[1:]
            for k in keys:
                k[:] = [int(x) if x == int(x) else round(x, 4) for x in k]
        print("100 stagefigure", role, f.command()[7:]+";")
    print("101 stage s27 melee 0.66666 36;")


if __name__ == "__main__":
    main()
