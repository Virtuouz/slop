"""Crowded release. Local frames 0 and 47 are pickup handles at 2325 and 2372."""
from math import acos, atan2, degrees, dist, hypot, sin
import subprocess
import sys

from s11 import PIXELS, player
from bake import X, Y, Z, apply, curve, rot
from kit import Pose
from kit.hammer import _bend
from kit.spine import down
from trial.figure.figure import Figure

ORIGIN = (-254, 80, -9)


def body(f, t, root, torso, arms, legs, spread=12):
    x, h, z = root
    face, twist, lean, bank, gaze = torso
    a, b, c, d, e, g = arms
    r, k, l, j = legs
    p = Pose(h*PIXELS, twist, lean, (a, b, -36, c), (), (), free=(d, e, 31, g),
             shift=(x*PIXELS, z*PIXELS), head=(-.5*twist, gaze), face=face, bank=bank,
             waist=(.38*twist, .78*lean, .85*bank))
    f.player(t, p, pelvis=(-.25*twist, .38*lean, .42*bank),
             legs=((14, r, spread, k), (-17, l, -spread, j)))


def runner(f, t, n):
    # Blade azimuth clockwise from high in the image plane. Turn in depth
    # on the two crossings. The hip light lags the changes of direction.
    edge, depth, off, light = curve(n, [
        (0, 158, 42, -165, 17), (3, 102, 7, -210, 39), (4, 86, 8, -231, 42),
        (5, 15, 77, -235, 17), (6, 49, 61, -220, -6), (8, 71, 3, -215, -39),
        (12, 84, 1, -190, -56), (14, 90, 23, -167, -32),
        (15, 190, 80, -132, -12), (16, 244, 18, -103, 19),
        (17, 148, 74, -102, 48), (19, 61, 7, -111, 59),
        (21, 80, 12, -126, 57), (23, 126, 11, -147, 70),
        (25, 168, 25, -156, 22), (26, 77, 61, -165, -22),
        (27, 20, 9, -141, -36), (29, -9, 14, -118, -29),
        (30, 60, 31, -129, 8), (31, 145, 62, -157, 66),
        (32, 65, 9, -139, 87), (34, 96, 13, -155, 82),
        (39, 101, 15, -151, 80), (46, 111, 23, -175, 68), (47, 122, 28, -181, 62)])
    root = curve(n, [
        (0, .42, .68, 0), (4, .48, .53, .17), (8, .41, .53, .63),
        (12, .32, .58, .75), (16, .39, .49, 1.03), (20, .42, .43, 1.14),
        (24, .36, .38, 1.28), (28, .29, .57, 1.63), (31, .31, .39, 1.84),
        (34, .34, .34, 1.9), (46, .38, .39, 1.91), (47, .49, .36, 1.48)])
    torso = curve(n, [
        (0, 0, -8, 12, 1, -5), (4, -36, -44, 26, 12, 0),
        (6, -12, 18, 37, -11, 6), (9, 39, 51, 21, -16, 3),
        (13, 51, 37, 15, -8, 0), (16, -14, -50, 45, 24, 8),
        (20, -56, -23, 42, 31, 4), (24, -65, 8, 57, 7, 16),
        (28, 13, 31, 12, -22, -12), (30, 26, 16, 39, -7, 12),
        (33, -34, -19, 84, 19, 32), (39, -42, -8, 65, 25, 22),
        (46, -31, -16, 60, 24, 18), (47, -18, -6, 42, 18, 7)])
    arms = curve(n, [
        (0, 15, 65, 32, -27, 60, 38), (4, -19, 18, 44, -105, 45, 33),
        (6, 43, -16, 33, -128, 52, 26), (9, 43, -11, 12, -121, 43, 50),
        (13, 38, -6, 14, -109, 53, 47), (16, -51, 8, 15, -84, 44, 27),
        (19, 64, 25, 74, -54, 47, 34), (24, 73, 44, 51, -39, 64, 82),
        (28, 25, -23, 22, -97, 38, 26), (31, 52, 35, 43, -49, 49, 39),
        (33, 94, 29, 27, -41, 39, 37), (47, 81, 45, 49, -28, 51, 54)])
    legs = curve(n, [
        (0, -21, 28, 9, 13), (5, -65, 92, 19, 24), (10, -51, 64, 13, 47),
        (15, 11, 41, -63, 77), (22, 9, 76, -94, 117), (28, -66, 83, 9, 19),
        (33, -93, 132, -8, 86), (46, -84, 124, -5, 83), (47, -48, 87, 19, 69)])
    body(f, t, root, torso, arms, legs, 23)
    # Tip the stroke planes toward the lens on low points so the long
    # blades skim the cobbles even when the hips fold over the lead foot.
    pitch, back = curve(n, [
        (0, 64, 71), (3, 0, 62), (5, 0, 52), (10, 0, 63),
        (13, 0, 72), (15, 61, 58), (16, 0, 31), (17, 61, 32),
        (18, 0, 50), (21, 15, 65), (24, 69, 77), (25, 73, 78),
        (26, 0, 72), (28, 0, 40), (30, 0, 63), (31, 78, 79),
        (32, 0, 78), (39, 0, 81), (47, 53, 85)])
    f.key("blade_r", t, rot(Y(depth), X(pitch), Z(-edge), X(90)))
    wrap, = curve(n, [(0, -28), (13, -31), (16, -71), (22, -42), (29, -16), (47, -4)])
    f.key("blade_l", t, rot(Y(wrap), X(back), Z(-off), X(90)))
    f.key("cape", t, X(17+13*sin(.43*n)), (0, 0, 3))
    f.key("wand", t, rot(Y(-torso[0]), Z(light)), (-4, -4, 3))


def knight(f, t, n):
    root = curve(n, [(0, .28, 1.49, 7.2), (6, .65, 1.13, 6.96), (15, .21, 1.52, 6.73),
                     (26, .05, 1.72, 6.22), (33, .04, 1.62, 5.91), (47, .17, 1.55, 4.44)])
    lean, bank, arm, dip, thigh = curve(n, [
        (0, 22, 11, 48, 38, -46), (6, 43, 26, 19, -21, -82),
        (14, 21, 1, -15, 36, -52), (21, 9, -13, 24, -23, -27),
        (26, 19, 12, 72, -12, -19), (30, 33, 17, 98, 6, -24),
        (47, 24, -11, 117, 37, -65)])
    body(f, t, root, (180, 12, lean, bank, 8), (arm, dip, 24, -74, 22, 42),
         (thigh, 69, -16, 34))
    for side, sign in (("_r", -1), ("_l", 1)):
        phase = .14*n+sign
        f.key("jaw"+side, t, rot(Y(sign*17), Z(8*sin(phase))),
              (sign*(19+sin(phase)), -9+2*sin(phase), 2*sin(phase*.7)))
    # The blade pivot stays in the fist. After release compensate for hand
    # movement so the pole can travel on its own world path.
    angle, yaw = curve(n, [(0, -139, 21), (4, -48, 41), (9, -116, 12),
                           (16, -81, 59), (24, -76, 4), (28, -91, 0),
                           (35, -82, -12), (43, -83, -20), (47, -73, -19)])
    q = rot(Y(yaw), Z(180-angle))
    f.key("blade_r", t)
    offset = (0, 0, 0)
    if n > 26:
        shift = curve(n, [(25, -.16, 0, -.1), (26, 0, 0, 0), (30, .93, -.18, .84),
                          (34, 2.19, -.29, 2.18), (39, 2.61, -.34, 3.96),
                          (44, 1.71, -.25, 5.72), (47, .77, -.09, 7.19)])
        offset = tuple(a+b*PIXELS-c for a, b, c in zip(grip(f, 26), shift, grip(f, n)))
    f.key("scythe", t, q, offset)


def grip(f, frame):
    def turn(name):
        return f.tracks[name][frame][4:]
    spine = down(turn("chest"), turn("waist"), turn("hips"))
    shoulder = apply(turn("chest"), (-5, 2, 0))
    bend = turn("elbow_r")
    hand = apply(turn("arm_r"), _bend(2*atan2(bend[0], bend[3]), 4, 0, (-1, 9, 0)))
    return tuple(h-s+a+b for h, s, a, b in zip(f.tracks["hips"][frame][1:4], spine, shoulder, hand))


def guard(f, t, n, near):
    # Separate clocks for the initial check and the shared lift.
    if near:
        root = curve(n, [(0, 2.02, .74, 3.67), (4, 1.57, .69, 2.64),
                         (10, .62, .63, 2.84), (19, .91, .64, 2.85),
                         (24, .97, .58, 2.6), (28, 1.13, .69, 2.98),
                         (33, 1.17, .59, 3.43), (47, 1.12, .58, 3.52)])
        face, bend, bank, look, sword, dip = curve(n, [
            (0, 154, 11, 1, 4, -96, 21), (3, 162, 19, 5, 7, -71, 7),
            (5, 189, -35, -19, -34, -54, -5), (9, 216, 77, -47, 24, -38, 12),
            (12, 201, 31, -29, 15, -23, 29), (14, 205, 49, 17, -7, -83, 37),
            (16, 228, 81, 47, 41, -91, 46), (21, 194, 33, 18, 9, -97, 28),
            (23, 183, 21, 10, 4, -119, 42), (25, 164, -28, -32, -34, -58, -11),
            (29, 155, 46, -51, 22, -64, 36), (32, 168, 62, -31, 27, -39, 25),
            (37, 192, 29, 33, 5, -99, 42), (47, 187, 34, 27, 14, -112, 58)])
    else:
        root = curve(n, [(0, -.68, .71, 6.61), (12, -.41, .68, 4.94),
                         (23, -.26, .65, 3.05), (27, -.27, .72, 3.45),
                         (32, -.08, .56, 3.62), (37, -.06, .64, 4.18),
                         (47, -.09, .68, 4.29)])
        face, bend, bank, look, sword, dip = curve(n, [
            (0, 193, 9, 4, 0, -133, 68), (12, 189, 13, -6, 4, -101, 48),
            (19, 199, 16, 4, 11, -77, 32), (23, 194, 19, 5, 6, -113, 23),
            (25, 209, -31, 28, -41, 61, -17), (29, 218, 48, 46, 27, 113, 23),
            (32, 209, 65, 39, 32, 143, 18), (36, 184, -18, -22, -21, 92, 27),
            (47, 201, 10, 14, 6, 124, 44)])
    stride = 31*sin(.51*n+1)*max(0, min(1, ((5 if near else 25)-n)/4))
    body(f, t, root, (face, bank*.45, bend, bank, look),
         (53 if near else 24, dip, 14, -35-bank, 52+stride, 9),
         (stride-13, 26, -stride-16, 31), 13)
    f.key("blade_r", t, rot(Y(17), Z(-sword), X(90)))


def visible(f, name, start, end, at):
    for n, pos in ((start-.1, (0, 900, 0)), (start, at), (end, at), (end+.1, (0, 900, 0))):
        f.key(name, n*2/3, at=pos)


def armour(f, near):
    # Narrow rigid limbs on the player skeleton. Overlay the checked parts in red.
    for joint, center, size in [
        ("head", (0, -4, 0), (8, 8, 8)), ("chest", (0, 6, 0), (7, 11, 3)),
        ("arm_r", (0, 5, 0), (2, 11, 2)), ("arm_l", (0, 5, 0), (2, 11, 2)),
        ("leg_r", (0, 6, 0), (2, 12, 2)), ("leg_l", (0, 6, 0), (2, 12, 2))]:
        f.box(joint, center, size, 0x201834)
        name = "hurt_"+joint
        f.mount(name, joint)
        visible(f, name, 4 if near else 24, 43, center)
        f.box(name, (0, 0, 0), tuple(v+.14 for v in size), 0x80112A)
    for y in (2, 5, 8):
        f.box("chest", (0, y, 0), (8, 1, 4), 0x342544)
    for x in (-2, 2):
        f.box("head", (x, -4, -4.2), (2, 1, .5), 0x050514)
    f.box("blade_r", (0, 0, 7), (2.1, 1, 19), 0x211830)
    f.box("blade_r", (0, 0, 3), (6, 1, 1), 0x403754)
    f.box("blade_r", (1, 0, 10), (.6, 1, 13), 0x857BA1)


def contacts(f):
    # Temporary X12 guides in world space. Each toothed rim has a different centre.
    for index, (start, stop, x, h, z, radius, teeth) in enumerate([
        (7, 9, .94, 1.14, 2.07, 11, 0), (15, 17, .95, 1.09, 2.21, 14, 0),
        (26, 30, 1.15, 1.13, 2.38, 9, 8), (26, 29, -.14, 1.26, 2.46, 7, 6),
        (31, 36, 1.2, 1.03, 2.64, 10, 8), (31, 35, -.09, 1.39, 2.87, 8, 6)]):
        name = "rim"+str(index)
        f.mount(name, "hips")
        visible(f, name, start, stop, (x*PIXELS, -h*PIXELS, -z*PIXELS))
        for i in range(48):
            point = apply(Z(i*7.5), (0, radius, 0))
            f.box(name, point, (radius*.14, radius*.14, .36), 0x83FFFF if teeth else 0xCAB3FF)
            if teeth and i % (48//teeth) == 0:
                for delta in (1, 2):
                    f.box(name, apply(Z(i*7.5), (0, radius+delta, 0)), (1, 1, .48), 0x8CFFFF)


def simplify(keys):
    """Estimate key error by normalized linear interpolation, in degrees and tenths of a pixel."""
    if len(keys) < 3:
        return keys
    a, b = keys[0], keys[-1]
    sign = 1 if sum(x*y for x, y in zip(a[4:], b[4:])) >= 0 else -1

    def error(key):
        u = (key[0]-a[0])/(b[0]-a[0])
        pos = [(1-u)*x+u*y for x, y in zip(a[1:4], b[1:4])]
        q = [(1-u)*x+sign*u*y for x, y in zip(a[4:], b[4:])]
        dot = abs(sum(x*y for x, y in zip(q, key[4:])))/hypot(*q)
        return max(dist(pos, key[1:4])*10, degrees(2*acos(min(1, dot))))

    worst, i = max((error(keys[i]), i) for i in range(1, len(keys)-1))
    if worst <= 1:
        return [a, b]
    return simplify(keys[:i+1])[:-1]+simplify(keys[i:])


def pack(f):
    for keys in f.tracks.values():
        if all(k[1:] == keys[0][1:] for k in keys):
            del keys[1:]
        elif len(keys) == 48:
            keys[:] = simplify(keys)
        for k in keys:
            k[:] = [int(v) if v == int(v) else round(v, 4) for v in k]


def main():
    print("0 revision", subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()+";")
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a -256 80 -13;
18 filmset arena -256 80 0;
70 view -254 83 -13 -254 81 -6;
95 settle;""")
    for role in ("runner", "knight", "near", "far"):
        f = player(role == "knight") if role in ("runner", "knight") else Figure()
        f.origin = ORIGIN
        if role == "knight":
            del f.tracks["scythe"]
        if role in ("near", "far"):
            armour(f, role == "near")
        for n in range(48):
            t = n*2/3
            if role == "runner":
                runner(f, t, n)
            elif role == "knight":
                knight(f, t, n)
            else:
                guard(f, t, n, role == "near")
        pack(f)
        print("100 stagefigure", role, f.command()[7:]+";")
    if "--guides" in sys.argv:
        marks = Figure(ORIGIN)
        contacts(marks)
        pack(marks)
        print("100 stagefigure marks", marks.command()[7:]+";")
    print("101 stage s25", "split" if "--guides" in sys.argv else "crowd", "0.66666 31.33333;")


if __name__ == "__main__":
    main()
