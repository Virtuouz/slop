"""Two slips under a hanging guard. All drawing marks are absolute 30 Hz frames."""
import json
from math import cos, radians, sin
import subprocess

from s04 import pack, translate
from bake import X, Y, Z, curve, rot
from kit import Pose
from trial.figure.figure import Figure


# S20 ends four blocks north of the hub looking southeast.
YAW = -37


def place(f, x, y, z):
    a = radians(YAW)
    translate(f, x*cos(a)-z*sin(a), y, z*cos(a)+x*sin(a))


def tick(frame):
    return (frame - 1891) * 2 / 3


# X, Z, pelvis height, facing, chest lead, forward bend, bank, stride.
STEPS = [
    (1891, 0, 0, 11.5, 1, 2, 4, 0, 0),
    (1894, 0, 0, 11.5, 1, 2, 4, 0, 0),
    (1900, 0, 0, 11.55, 0, 18, 6, 0, 0),
    (1925, 0, 0, 11.55, 0, 18, 6, 0, 0),
    (1926, 0, 0, 11.15, 0, 16, 11, -4, 0),
    (1927, 4.02, -1.43, 7, -61, 25, 56, -19, 1),
    (1931, 4.1, -.78, 7.6, -29, 46, 54, -29, 1),
    (1935, 3.65, 1, 8.6, 12, 32, 39, -19, .75),
    (1939, 3.55, 1.22, 10, 44, -16, 23, -5, -.32),
    (1944, 3.5, 1.25, 11.55, 51, 13, 6, 1, 0),
    (1949, 3.5, 1.25, 11.55, 51, 13, 6, 1, 0),
    (1950, 3.5, 1.25, 11.2, 51, 10, 10, 5, 0),
    (1951, -.78, -2.24, 7, 99, -27, 58, 23, -1),
    (1955, -.52, -2.02, 7.9, 81, -34, 49, 22, -1),
    (1960, .32, -1.4, 9.2, 42, -31, 35, 15, -.7),
    (1963, .41, -1.28, 10.5, 19, 4, 18, 3, .33),
    (1967, .45, -1.25, 11.55, 6, 13, 5, -2, 0),
    (2014, .45, -1.25, 11.55, 6, 13, 5, -2, 0),
    (2017, .41, -.93, 9, 6, -15, 30, 4, .37),
]

# Sample, first dark picture, bleached, last full opacity, gone.
ECHOES = [(1926, 1928, 1936, 1952, 1955), (1950, 1952, 1960, 1982, 1988)]
# Blue sweeps and detached ivory guides for X10. Length in socket pixels.
WAKES = [(1909, 1912, 1916, 27), (1926, 1930, 1933, 31),
         (1951, 1955, 1958, 32), (1957, 1961, 1966, 33),
         (1966, 1972, 1979, 31), (1984, 1989, 1992, 27)]
IVORY = [(1930, 1935, 1942, 43), (1958, 1962, 1972, 41), (1966, 1970, 1975, 42)]


def runner():
    f = Figure(origin=(.5, 80, -3.5))
    ink = 0x100B26
    f.colors.update(head=0x47106C, chest=ink, arm_r=ink, arm_l=0x17102D,
                    leg_r=0xFBCEDD, leg_l=0xFBCEDD, foot_r=ink, foot_l=ink)
    f.box("head", (0, -7, 0), (8.4, 2.3, 8.4), 0x64138C)
    for i in range(4):
        f.box("head", (2*i-3, -3, 4), (2, 6+i%3, .5), (0x350D60, 0x290C49)[i%2])
    for x, y, w, h, color in [(0, 6, 8, 12, ink), (-4, 9, 1, 13, 0xAC0636),
                              (2, 6, 3, 2, 0x46ECFF), (0, 7, 2, 5, 0xFAF6FF),
                              (-2, 7, 2, 3, 0xF11941)]:
        f.box("chest", (x, y, 3 if color != ink else 2.5), (w, h, .6), color)
    f.mount("warm", "hips")
    for s in "rl":
        f.mount("edge_"+s, "blade_"+s)
        f.key("edge_"+s, 0, X(90))
    for i in range(1891*4, 2017*4+1):
        frame = i/4
        t = tick(frame)
        x, z, h, face, twist, lean, bank, stride = curve(frame, STEPS)
        a, b, dip, angle, pitch = curve(frame, [
            (1925, 193, -171, -33, -12, 66), (1931, 108, -151, -4, -47, 85),
            (1936, 129, -190, -11, -36, 79), (1943, 181, -165, -32, 4, 63),
            (1950, 181, -165, -32, 4, 63), (1956, 163, -102, -6, 42, 89),
            (1961, 187, -117, -18, 37, 75), (1974, 194, -143, -32, 31, 73),
            (2014, 194, -143, -32, 31, 73), (2017, 132, -126, -9, 34, 82)])
        p = Pose(h, twist, lean, (121, 74-41*stride, 23, 24+21*abs(stride)),
                 (a, dip), (), twin=(b, dip), face=YAW+face, bank=bank,
                 free=(-118, 74+43*stride, -27, 24+24*abs(stride)),
                 feet=((-1, max(0, -stride)*3, 2+stride*6),
                       (1, max(0, stride)*3, -2-stride*6)),
                 head=(-.14*twist+36*stride, -11))
        f.player(t, p, pelvis=(twist*.35, 0, bank*.24))
        place(f, x, 0, z)
        f.key("warm", t, rot(Y(angle), X(pitch)), (1, -2, 4))
    return f, dict(warm="WAND", edge_l="ARC", edge_r="ARC")


# Hover X, Y, Z, facing, twist, bend, bank, right thigh pitch.
HOVER = [
    (1891, -.004, .687, 3.478, 0, 0, 7, -2, -51),
    (1894, -.004, .687, 3.478, 0, 0, 7, -2, -51),
    (1906, .07, 1.91, 2.85, 0, 32, 12, 11, -73),
    (1912, .11, 2.12, 2.7, 0, 45, 27, 25, -79),
    (1919, .09, 2.12, 2.7, 0, 59, 22, 21, -74),
    (1925, .04, 1.59, 2.4, 0, 22, 31, -3, -22),
    (1927, .24, 1.14, 1.9, 4, -57, 48, -31, -37),
    (1931, .58, 1.48, 2.3, 26, 49, 32, 29, -69),
    (1936, .97, 1.93, 2.94, 47, 73, 40, 26, -87),
    (1944, 1.13, 1.87, 3.27, 51, 11, 16, -6, -59),
    (1949, 1.14, 1.77, 3.26, 51, -23, 22, -13, -52),
    (1954, 1.48, .97, 2.94, 42, -78, 56, -35, -73),
    (1959, 1.31, .68, 2.94, 19, 55, 28, 11, -18),
    (1964, .82, .81, 3.26, 5, -57, 13, -8, -76),
    (1969, .53, .79, 3.61, 3, -81, 43, 23, -69),
    (1974, .42, .71, 3.84, 3, 66, 28, -22, -33),
    (1979, .39, .65, 3.93, 3, 38, 16, 8, -31),
    (1985, .35, .79, 3.98, 2, 16, 8, 4, -35),
    (1989, -.15, .54, 4, 2, -32, 26, -17, -54),
    (1995, -.15, .62, 4, 2, 14, 10, -5, -34),
    (2014, -.15, .68, 4, 2, 14, 10, -5, -34),
    (2017, -.15, .67, 4, 2, 9, 17, -6, -42),
]

# Angle from screen right, depth tilt, edge roll, carrying arm heading and dip.
# The scoop passes through -90. The return turns in depth through the waist.
HOOK = [
    (1891, 213, 23, 78, -44, 51), (1899, 210, 24, 74, -41, 46),
    (1905, 92, 6, 96, -38, -22), (1907, 84, 8, 103, -31, -28),
    (1910, 204, 13, 87, -60, 23), (1911, 132, 6, 83, -71, -15),
    (1913, 59, 8, 92, -17, -37), (1919, 54, 19, 102, 12, -19),
    (1924, 24, 32, 127, 38, 0), (1926, 146, 21, 99, -43, 9),
    (1927, 221, 7, 93, -61, 32), (1928, 277, 9, 88, -28, 57),
    (1929, 349, 14, 87, 43, 8), (1931, 426, 22, 79, 63, -33),
    (1935, 479, 37, 65, 42, -39), (1942, 500, 51, 55, 16, -14),
    (1947, 446, 11, 97, -6, -29), (1950, 417, 16, 86, 28, -26),
    (1952, 386, 21, 91, 53, -12), (1954, 313, 10, 99, 8, 25),
    (1956, 202, 8, 91, -66, 38), (1958, 181, 54, 36, -52, 17),
    (1960, 177, 171, 12, 67, 9), (1963, 184, 316, 23, -43, 17),
    (1966, 174, 354, 63, -61, 18), (1969, 110, 368, 89, -43, -35),
    (1972, 29, 374, 63, 51, -12), (1975, -7, 475, 42, 28, 7),
    (1979, 5, 360, 87, -37, -19), (1982, 46, 359, 101, -21, -29),
    (1985, 61, 359, 97, -17, -31), (1988, 155, 361, 79, -71, 19),
    (1991, 210, 373, 93, -55, 59), (1996, 213, 382, 83, -44, 51),
]


# Independent plane and phase for the detached strokes. Use the spare
# socket for the stand guide only. X10 can latch the release centre.
RIMS = [
    (1930, 25, -22, 76), (1932, 25, -22, -52), (1935, 25, -22, -258),
    (1958, 53, 27, 88), (1962, 53, 27, -89),
    (1966, 1, -3, 90), (1970, 1, -3, -220),
]


def knight():
    f = Figure(origin=(.5, 80, -3.5))
    f.colors.update(head=0x15132B, chest=0x100C20, arm_r=0x272243, arm_l=0x272243,
                    leg_r=0x292448, leg_l=0x292448, foot_r=0x0D0920, foot_l=0x0D0920)
    f.mount("hook", "blade_r")
    f.key("hook", 0, X(90))
    for side in "rl":
        f.mount("jaw_"+side, "hips")
        f.mount("panel_"+side, "chest")
        f.box("panel_"+side, (0, 9, 0), (4, 18, 1), 0x17102B)
        f.box("panel_"+side, (0, 16, 0), (4.1, 1, 1.1), 0x524575)
    for i in range(1891*4, 2017*4+1):
        frame = i/4
        t = tick(frame)
        x, y, z, face, twist, lean, bank, knee = curve(frame, HOVER)
        angle, depth, roll, heading, dip = curve(frame, HOOK)
        plane, tilt, phase = curve(frame, RIMS)
        f.key("blade_l", t, rot(Y(YAW+face), Z(plane), X(tilt), Y(phase)))
        f.key("blade_r", t, rot(Y(YAW+face), Z(angle), Y(depth-90), Z(roll)))
        p = Pose(12, twist, lean, (heading, dip, 35, 36), (), (),
                 face=180+YAW+face, bank=bank, head=(-.14*twist, 11),
                 free=(-47+twist*.5, 26-lean*.45, -42, 93))
        f.player(t, p, pelvis=(twist*.47, lean*.15, bank*.35),
                 legs=((16, knee, 14, 62), (-21, -67-knee*.79, -16, 47+bank*.3)),
                 ankles=((0, 19, 0), (0, 23, 0)))
        place(f, x, y, z)
        for side, sign in (("r", -1), ("l", 1)):
            wave = sin(frame*.21+sign)
            f.key("jaw_"+side, t, rot(Y(sign*17-twist*.47), Z(wave*12)),
                  (sign*(20+wave), -12+wave*2, sign*6*cos(frame*.24)))
            f.key("panel_"+side, t, rot(X(47+wave*13), Z(-sign*21+bank)), (sign*2, 3, 3))
    return f, dict(head="MASK", chest="MAIL", hook="SCYTHE", jaw_l="JAWS", jaw_r="JAWS")


def drawing(pair, guides=(), echoes=()):
    figure, props = pair
    for name, keys in figure.tracks.items():
        figure.tracks[name] = [[round(x, 3 if i < 4 else 4) if x else 0 for i, x in enumerate(k)] for k in pack(keys)]
    clip = vars(figure)
    clip["remnants"] = [dict(zip(("sample", "start", "pale", "fade", "end"), map(tick, row)))
                        for row in echoes]
    return dict(clip=clip, props=props, guides=guides)


def script():
    print("0 revision " + subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()+";")
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 0 80 -14;
18 filmset arena 0 80 0;
70 view -.6 82.7 -5 0 82 2;
90 settle;""")
    guides = [dict(joint="blade_l" if size > 40 else "blade_r", start=tick(a), peak=tick(b), end=tick(c),
                   length=size, color=0xFFE9D9 if size > 40 else 0x303ABE)
              for a, b, c, size in WAKES + IVORY]
    for data in (drawing(runner(), echoes=ECHOES), drawing(knight(), guides)):
        print("100 figure stage "+json.dumps(data, separators=(",", ":"), allow_nan=False)+";")
    print("""100 stage s21 s21-clean 2 82;
115 figure guides;
115 stage s21 s21-guides 2 82;
130 figure off;""")


if __name__ == "__main__":
    script()
