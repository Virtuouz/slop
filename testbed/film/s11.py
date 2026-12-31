"""Short plunge. Print a BossShots script with both players on the S11 clock."""
from math import sin
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "mods/combat/art"))
from bake import X, Y, Z, curve, rot
from kit import Pose
from trial.figure.figure import Figure

ORIGIN = (-250.5, 80, -6.5)
PIXELS = 16 / .9375

# Hips in blocks relative to the knight's mark. Two pickup keys flank the edit.
PATH = [
    (1009, .09, .66, -3.64), (1012, .17, .51, -2.25), (1015, .06, .48, -1.21),
    (1017, 0, .94, -.88), (1022, -.04, 1.78, -.62), (1024, 0, 2.45, -.5),
    (1029, .18, 3.83, -.38), (1035, .24, 3.96, -.31), (1041, .17, 3.99, -.24),
    (1050, .06, 4.16, -.14), (1057, .02, 4.14, -.09), (1058, .01, 3.31, -.1),
    (1059, -.02, 2.51, -.24), (1060, -.07, 1.64, -.47), (1062, 0, .41, -.83),
    (1064, .04, .32, -.99), (1070, .08, .39, -.97), (1074, .1, .42, -.96),
]

# Point angles clockwise from the top of the stroke plane, then plane tilt.
# Keep separate arcs through the crossing and stack both points for the drop.
EDGES = [
    (1009, -126, -115, 12), (1010, -62, -104, 14), (1012, 32, -65, 17),
    (1014, 123, -103, 8), (1015, 81, -134, 6), (1017, 28, -147, 13),
    (1023, 45, -136, 20), (1026, 6, -153, 30), (1028, 20, -171, 42),
    (1029, 60, -216, 44), (1031, 186, -304, 47), (1032, 211, -290, 47),
    (1033, 274, -259, 47), (1034, 319, -211, 47), (1036, 395, -137, 47),
    (1040, 393, -115, 46), (1043, 444, -109, 38), (1046, 526, -145, 32),
    (1049, 537, -174, 39), (1055, 534, -180, 50), (1058, 533, -181, 53),
    (1059, 580, -166, 47), (1060, 656, -147, 41), (1061, 745, -122, 37),
    (1062, 816, -104, 32), (1064, 818, -96, 38), (1074, 812, -95, 37),
]

# Facing, upper-body twist, lean, bank, gaze pitch.
BODY = [
    (1009, -34, -29, 44, 12, 0), (1012, 26, 32, 52, -18, -6),
    (1015, 69, 22, 38, -26, -11), (1018, 27, -27, -9, 14, -12),
    (1023, 62, -19, 12, 25, 5), (1027, 90, -28, -15, 11, 2),
    (1030, 173, 31, 18, -8, 12), (1032, 266, 24, 34, -17, 8),
    (1035, 343, 18, 4, 13, 18), (1040, 359, -8, 17, 9, 24),
    (1044, 402, 18, 47, -21, 33), (1049, 457, -7, 83, -28, 49),
    (1055, 465, -16, 91, -22, 58), (1058, 466, -16, 87, -18, 49),
    (1060, 410, -27, 68, 29, 24), (1062, 348, -18, 78, 9, 33),
    (1065, 358, 8, 86, -7, 38), (1074, 364, 18, 69, -12, 27),
]

# Right and left reaches in body space, each heading, dip and elbow bend.
ARMS = [
    (1009, -48, 17, 53, -91, 42, 32), (1010, -31, -38, 26, -107, 53, 31),
    (1012, 21, -14, 20, -102, 27, 42), (1014, 45, 44, 36, -67, 51, 63),
    (1017, 5, -61, 17, -131, 48, 29), (1023, 7, -29, 37, -148, 44, 17),
    (1027, 21, -72, 28, -164, 32, 23), (1030, 85, 27, 31, -93, 6, 24),
    (1032, 63, 51, 29, -103, 21, 21), (1034, -26, -61, 34, -63, 28, 40),
    (1037, 47, -44, 36, -94, 24, 19), (1041, 62, -12, 47, -104, 18, 22),
    (1046, 26, 47, 80, -38, 54, 79), (1050, 19, 52, 84, 12, 74, 95),
    (1058, 26, 46, 78, 23, 77, 92), (1060, -22, -32, 42, -73, 43, 34),
    (1062, 99, 24, 16, -95, 27, 18), (1065, 62, 35, 65, -149, 28, 65),
    (1074, 52, 39, 72, -156, 35, 74),
]

# Thigh and knee pitch. Tuck the trailing foot a few frames after takeoff.
LEGS = [
    (1009, -61, 81, 26, 34), (1012, -77, 94, 42, 17),
    (1015, -85, 117, -28, 69), (1019, -66, 103, 21, 55),
    (1024, -102, 132, 8, 83), (1029, -47, 77, -95, 124),
    (1033, 12, 44, -53, 98), (1038, -37, 76, 8, 31),
    (1043, -68, 108, -44, 91), (1051, -16, 123, -97, 129),
    (1058, -23, 117, -98, 122), (1060, -59, 95, 23, 42),
    (1063, -82, 132, -12, 93), (1074, -74, 121, -16, 88),
]


def player(knight):
    ink = 0x18142E
    leg = ink if knight else 0xC689CC
    f = Figure(ORIGIN, colors=dict(head=0xD0ABFF, chest=0xB099F2, arm_r=0xBDA8F5,
               arm_l=0xBDA8F5, leg_r=leg, leg_l=leg, foot_r=ink, foot_l=ink))
    if knight:
        for name, parent in (("mask", "head"), ("mail", "chest"), ("jaw_r", "hips"),
                             ("jaw_l", "hips"), ("scythe", "blade_r")):
            f.mount(name, parent)
        f.key("scythe", 0, X(90))
    else:
        for side in ("_r", "_l"):
            f.mount("arc"+side, "blade"+side)
            f.key("arc"+side, 0, X(90))
            f.box("foot"+side, (0, 2.4, 0), (4.3, .55, 4.6), 0x65D3EF)
        f.mount("wand", "hips")
        # Pale edge on the leading weapon only.
        for i in range(21):
            lip = min(2.5, (21-i)*.5)/2
            f.box("arc_r", (i*i/100-lip, 4+i, 0), (.83, 1.07, 1), 0xCAFFFF)
        f.mount("cape", "chest")
        f.box("cape", (0, 5, 0), (8, 10, .6), 0x9E164C)
        f.box("cape", (0, 5, .4), (7, 10, .4), ink)
        f.box("cape", (0, 4, .7), (5, 2, .2), 0x86E3EA)
        f.box("cape", (0, 4, .85), (2, 5, .2), 0xDAD3F5)
    return f


def runner(f, t, frame):
    x, h, z = curve(frame, PATH)
    face, twist, lean, bank, look = curve(frame, BODY)
    a, b, c, d, e, g = curve(frame, ARMS)
    r, k, l, j = curve(frame, LEGS)
    p = Pose(h*PIXELS, twist, lean, (a, b, -36, c), (), (), free=(d, e, 31, g),
             shift=(x*PIXELS, z*PIXELS), head=(-.45*twist, look), face=face, bank=bank,
             waist=(.36*twist, .76*lean, .82*bank))
    f.player(t, p, pelvis=(-.32*twist, .46*lean, .5*bank),
             legs=((21, r, 23, k), (-28, l, -32, j)),
             ankles=((0, -12, 0), (0, -18, 0)))
    right, left, tilt = curve(frame, EDGES)
    # Sweep the off edge back in depth on landing.
    sweep, = curve(frame, [(1059, 0), (1063, 49), (1074, 56)])
    f.key("blade_r", t, rot(X(tilt), Z(-right), X(90)))
    f.key("blade_l", t, rot(X(tilt), Y(-sweep), Z(-left), X(90)))
    swing, trail = curve(frame, [(1009, 24, 0), (1014, 51, -22), (1023, 8, 14),
                                 (1033, 45, -35), (1042, 14, 9), (1057, 7, -4),
                                 (1062, 85, 21), (1074, 19, 0)])
    drop, across = curve(frame, [(1009, 66, -6), (1026, 48, 6), (1038, 32, 12),
                                 (1048, 4, -10), (1058, 3, -12), (1063, 63, 17),
                                 (1074, 77, 12)])
    f.key("wand", t, rot(Y(across), X(drop)), (-4, -2, 3))
    f.key("cape", t, rot(Y(trail), X(swing)), (0, 0, 3))


def knight(f, t, frame):
    # The chest checks at the gold crossing. Keep the route under the wheel.
    h, lean, look, hook = curve(frame, [
        (1009, 1.18, 17, 6, -117), (1016, 1.11, 23, 9, -109),
        (1019, .96, 38, -6, -128), (1027, 1.03, 28, -32, -118),
        (1039, 1.11, 13, -48, -104), (1057, 1.2, 4, -57, -93),
        (1062, 1.15, 11, 14, -108), (1074, 1.18, 7, 26, -107)])
    p = Pose(h*PIXELS, -13, lean, (36, 65, -24, 44), (), (),
             free=(-32, 46, 29, 59), head=(8, look), face=199, bank=6)
    f.player(t, p, legs=((11, -36, 12, 59), (-14, -8, -9, 25)))
    # Foreshorten the hook during the climb. Curl it around the landing.
    wrap, roll = curve(frame, [(1009, -22, 46), (1023, -41, 55),
                               (1034, -64, 62), (1057, -68, 53),
                               (1063, -58, 21), (1074, -61, 24)])
    f.key("blade_r", t, rot(X(24), Y(wrap), Z(-hook), X(90), Z(roll)))
    for side, sign in (("_r", -1), ("_l", 1)):
        phase = t*.13 + sign
        f.key("jaw"+side, t, rot(Y(sign*17), Z(8*sin(phase))),
              (sign*(17+sin(phase)), -9+2*sin(phase), 2*sin(phase*.7)))


def main():
    print("0 revision", subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()+";")
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a -256 80 -13;
18 filmset arena -256 80 0;
70 view -252 82 -14 -252 81 -7;
95 settle;""")
    for draw, name in ((runner, "runner"), (knight, "knight")):
        figure = player(draw is knight)
        for frame in range(1009, 1075):
            draw(figure, (frame-1009)*2/3, frame)
        # The helper passes the whole take in one argument. Keep static joints constant.
        for keys in figure.tracks.values():
            if all(key[1:] == keys[0][1:] for key in keys):
                del keys[1:]
        print("100 stagefigure", name, figure.command()[7:]+";")
    print("101 stage s11 plunge 0.66666 43.33333;")


if __name__ == "__main__":
    main()
