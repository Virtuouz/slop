"""Draw S011 and S012 on the stage clock. Inputs are absolute 30 Hz frames."""
import json
from math import cos, dist, radians, sin
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "mods/combat/art"))
from bake import X, Y, Z, curve, rot
from kit import PIXEL, Pose
from kit.haft import nearest, slerp
from trial.figure.figure import Figure

# Include a short overlap on both ends. The take itself is [345,420).
def tick(frame):
    return (frame - 342) * 2 / 3


# Start, full sweep, expiry, hand, plane, azimuth at each guard, projected reach.
# The low hand sweeps twice between high cuts. Keep its old rim through the split.
FANS = [
    (344, 346, 349, "l", -3, -133, 49, 24),
    (347, 349, 352, "l", -6, 49, -125, 24),
    (350, 352, 357, "l", 5, -125, 45, 24),
    (354, 356, 361, "r", 49, 131, -21, 36),
    (357, 359, 366, "l", -41, 45, -110, 24),
    (361, 363, 369, "l", -94, -110, 20, 37),
    (361.5, 363.5, 368, "r", 53, -21, 136, 34),
    (364, 366, 370, "l", -3, 20, -129, 24),
    (368, 370, 374, "l", 6, -129, 39, 25),
    (371, 373, 376, "l", 9, 39, -127, 24),
    (372, 374, 379, "r", 45, 136, -21, 37),
]


def fan_track(hand):
    track = [(342, 0, -103 if hand == "l" else 92)]
    for start, peak, _, side, plane, a, b, _ in FANS:
        if side == hand:
            track.extend([(start, plane, a), (peak, plane, b)])
    if hand == "l":
        return track + [(376, 8, -87), (380, 31, -143), (387, -19, -212), (399, -63, -196)]
    track.insert(1, (349, -16, 93))
    return track + [(377, -12, 72), (381, -23, 144), (390, -32, 126), (399, -49, 139)]


def translate(f, x, y, z):
    hips = f.tracks["hips"][-1]
    for i, d in enumerate((x, -y, -z), 1):
        hips[i] += round(d / PIXEL, 5)


def runner():
    f = Figure()
    ink = 0x12102A
    f.colors.update(head=0x42106A, chest=ink, arm_l=0x16102F, arm_r=ink,
                    leg_l=0xE9B9DB, leg_r=0xE9B9DB, foot_l=ink, foot_r=ink)
    f.box("head", (0, -7, 0), (8.4, 2.4, 8.4), 0x57177F)
    for i in range(4):
        f.box("head", (2*i-3, -3, 4), (2, 6+i%3, .5), (0x3D1169, 0x290D49)[i%2])
    f.box("chest", (0, 6, 2.4), (8.4, 12, 1), ink)
    for x, y, w, h, tint in [(2, 6, 3, 2, 0x57EBFE), (0, 7, 2, 5, 0xFAF6FF),
                              (-2, 7, 2, 3, 0xDA1841), (-4, 10, 1, 8, 0x9A0B37)]:
        f.box("chest", (x, y, 3), (w, h, .3), tint)
    f.mount("case", "hips")
    tracks = {s: fan_track(s) for s in "rl"}
    for s in tracks:
        f.mount("arc_"+s, "blade_"+s)
        f.key("arc_"+s, 0, X(90))
    for n in range(342*4, 424*4+1):
        frame = n / 4
        t = tick(frame)
        x, y, z, height, lean, yaw = curve(frame, [
            (342, .12, 0, .04, 8, 61, -43), (345, 0, 0, 0, 8.4, 52, -28),
            (376, 0, 0, 0, 8.4, 52, -28), (377, 0, 0, 0, 7, 65, -36),
            (379, .05, .13, -1.95, 8, 67, -29), (381, 0, .2, -3.1, 9, 39, -8),
            (385, 0, 0, -3.36, 9.6, 16, 16), (395, 0, 0, -3.38, 11.5, 4, 32),
            (424, 0, 0, -3.38, 11.5, 4, 32)])
        arms = []
        for s, sign in (("r", 1), ("l", -1)):
            plane, sweep = curve(frame, tracks[s])
            f.key("blade_"+s, t, rot(Z(plane), Y(sweep), Y(180)))
            lag = curve(frame-.45, tracks[s])[1]
            lift = sin(radians(sweep))*sin(radians(plane))
            arms.append(curve(frame, [
                (375, -sign*9+.19*lag, 34-32*lift, sign*43, 72-29*lift),
                (379, sign*106, 52, sign*26, 38), (385, sign*86, 69, sign*36, 33),
                (395, sign*142, 77, sign*31, 24)]))
        twist = yaw + .82*(arms[0][0]+arms[1][0])
        p = Pose(height, twist, lean, arms[0], (), (), free=arms[1],
                 bank=-twist*.19, head=(-.12*twist, -13),
                 feet=((-3, 0, 3), (3, 0, -4)),
                 wrist=(8, .35*arms[0][0], 9), off_wrist=(-8, .35*arms[1][0], -9))
        f.player(t, p, pelvis=(yaw*.45, 0, 0))
        translate(f, x, y, z)
        angle, tilt = curve(frame, [(345, 57, 92), (360, 51, 92), (377, 60, 91),
                                    (381, 46, 55), (388, 30, 52), (399, 29, 61)])
        f.key("case", t, rot(Y(-angle), X(tilt)), (1, -2, 4))
    return f, dict(arc_r="ARC", arc_l="ARC", case="WAND")


def knight():
    f = Figure()
    f.colors.update(head=0x17142E, chest=0x100D20, arm_r=0x24213D, arm_l=0x24213D,
                    leg_r=0x262445, leg_l=0x262445, foot_r=0x0D0B20, foot_l=0x0D0B20)
    f.mount("hook", "blade_r")
    f.key("hook", 0, X(90))
    for s in "rl":
        f.mount("jaw_"+s, "hips")
        f.mount("tail_"+s, "chest")
        f.box("tail_"+s, (0, 8, 0), (4, 17, 1), 0x141228)
        f.box("tail_"+s, (0, 15, 0), (4.1, 1, 1.1), 0x474264)
    # Root, chest yaw, fold, bank, leading thigh. Keep the target pinned through the split.
    poses = [
        (342, .85, .9, 2.4, 48, 74, 22, -53), (345, .56, .96, 2.9, 42, 60, 18, -45),
        (352, .13, 1.09, 3.21, 17, 21, 3, -18), (359, -.27, .95, 3, -37, 17, -15, -44),
        (363, -.33, 1.19, 3.15, -19, -8, -19, -55), (368, -.34, 1.22, 3.17, -16, -10, -21, -54),
        (373, -.38, 1.26, 3.29, -6, -22, -26, -49), (377, -.3, 1.23, 3.3, 8, -19, -23, -44),
        (382, -.28, .83, 1.92, 54, 24, 13, -38), (385, -.67, 1.1, .66, -38, 21, -23, -68),
        (389, -.97, 1.25, .86, -94, 4, -36, -54), (392, -.33, 1.05, 1.39, -32, 29, 11, -38),
        (395, .26, 1.84, 2.13, 66, 7, 16, -48), (401, .05, 1.63, 2.64, 78, 11, 7, -68),
        (411, -.04, 1.56, 2.76, 59, 13, 3, -58), (420, -.03, 1.1, 2.81, 12, 8, -3, -29),
        (424, -.02, 1.15, 2.81, 6, 6, -5, -25)]
    # Hero arm and hook angles in the knight's facing. Right arm carries the pole.
    hook = [
        (342, -48, 48, -98, -22, -5), (349, -52, 44, -97, -14, -11),
        (355, -19, -12, -71, 36, 8), (358, 18, -42, 12, 77, 18),
        (364, -52, -29, -100, 53, 85), (376, -54, -27, -115, 44, 95),
        (381, 8, 17, -94, 7, 108), (382, 42, 31, -7, -36, 120), (383, 66, 41, 86, -32, 132),
        (384.5, 2, -7, 7, 5, 152), (386, -71, -32, -81, 46, 175),
        (389, -87, -7, -121, 27, 207), (391, -53, 43, -87, -32, 238),
        (393, 20, 5, 3, -2, 263), (395, 87, -9, 95, 5, 271),
        (403, 89, 1, 106, 4, 278), (412, 83, 3, 92, 0, 282),
        (420, 32, 51, 67, -44, 307), (424, 26, 47, 65, -40, 310)]
    for n in range(342*2, 424*2+1):
        frame = n / 2
        t = tick(frame)
        x, y, z, twist, lean, bank, knee = curve(frame, poses)
        heading, dip, yaw, elevation, roll = curve(frame, hook)
        p = Pose(12, twist, lean, (heading, dip, 42, 37), (yaw, elevation), (),
                 face=180, bank=bank, turn=roll, head=(-.16*twist, 14),
                 free=(-71+twist*.4, 15-lean*.24, -37, 96), wrist=(dip*.2, 10, 7))
        f.player(t, p, pelvis=(twist*.5, lean*.2, bank*.6),
                 legs=((16, knee, 12, 63), (-19, knee*.3, -14, 54+bank)),
                 ankles=((0, 18, 0), (0, 24, 0)))
        translate(f, x, y, z)
        spread, = curve(frame, [(345, 7), (351, 10), (359, 24), (379, 22),
                                (387, 16), (395, 13), (420, 19)])
        for s, sign in (("r", -1), ("l", 1)):
            wave = sin(frame*.23+sign)
            f.key("jaw_"+s, t, rot(Y(sign*18-twist*.5), Z(wave*9)),
                  (sign*spread, -12+wave*2, 4+sign*7*cos(frame*.21)))
            f.key("tail_"+s, t, rot(X(27+wave*7), Z(-sign*19+bank)), (sign*2, 3, 3))
    return f, dict(hook="SCYTHE", head="MASK", chest="MAIL", jaw_r="JAWS", jaw_l="JAWS")


def guide(start, peak, end, hand, length, color):
    return dict(joint="blade_"+hand, start=tick(start), peak=tick(peak),
                end=tick(end), length=length, color=color)


def pack(keys):
    """Keep the script small enough for the helper. Check every discarded sample."""
    if len(keys) <= 2:
        return keys
    a, b = keys[0], keys[-1]
    end = nearest(a[4:], b[4:], False)

    def error(k):
        t = (k[0]-a[0]) / (b[0]-a[0])
        at = [x+(y-x)*t for x, y in zip(a[1:4], b[1:4])]
        q = slerp(a[4:], end, t)
        return max(dist(at, k[1:4])/.04, dist(q, nearest(q, k[4:], False))/.004)

    worst, i = max((error(k), i) for i, k in enumerate(keys[1:-1], 1))
    if worst <= 1:
        return [a, b]
    return pack(keys[:i+1])[:-1] + pack(keys[i:])


def script():
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    print(f"0 revision {revision};")
    print("""2 gamerule doMobSpawning false;
3 gamerule doDaylightCycle false;
4 gamerule doWeatherCycle false;
5 weather clear;
6 time set noon;
7 tp @a 0 -60 -10 0 0;
8 hud off;
9 difficulty peaceful;""")
    if "--arena" in sys.argv:
        print("10 filmset arena -5 -60 2;")
    else:
        print("""10 fill -25 -61 -12 25 -61 24 polished_blackstone_bricks;
11 fill -25 -61 13 25 -61 15 pearlescent_froglight;
12 fill -25 -60 20 25 -40 20 purple_concrete;
13 fill -25 -60 19 25 -40 19 magenta_stained_glass;
14 fill -9 -61 -1 -1 -61 6 polished_andesite;
15 fill -8 -61 0 0 -61 5 polished_basalt;
16 fill -6 -61 1 -4 -61 3 crying_obsidian;
17 fill -2 -61 0 0 -61 5 polished_andesite;
18 fill -1 -61 -1 0 -61 0 polished_basalt;
19 fill -2 -61 1 -1 -61 4 cracked_stone_bricks;
48 fill 0 -61 0 0 -61 5 polished_blackstone_bricks;
49 fill -2 -61 -12 -2 -61 -2 chiseled_polished_blackstone;""")
        for i, x in enumerate(range(-24, 25, 4)):
            print(f"{20+i} fill {x} -60 17 {x} -43 18 blue_terracotta;")
            print(f"{35+i} fill {x} -61 13 {x+1} -61 17 chiseled_polished_blackstone;")
    print("50 view -.67 -57.5 -3.26 0 -59 1;")
    print("80 settle;")
    fans = [guide(a, b, c, side, length, 0x636BFF)
            for a, b, c, side, _, _, _, length in FANS]
    answer = [guide(383, 386, 392, "r", 42, 0x24287E),
              guide(389, 393, 396, "r", 41, 0x24287E),
              guide(393, 395, 404, "r", 45, 0x4541AB)]
    for (figure, props), guides in [(runner(), fans), (knight(), answer)]:
        for joint, keys in figure.tracks.items():
            figure.tracks[joint] = [[round(x, 5) if x else 0 for x in k] for k in pack(keys)]
        data = dict(clip=vars(figure), props=props, guides=guides)
        print("90 figure stage " + json.dumps(data, separators=(",", ":"), allow_nan=False) + ";")
    print("90 stage s04 s04-clean 2 52;")
    print("105 figure guides;")
    print("105 stage s04 s04-guides 2 52;")
    print("120 figure off;")


if __name__ == "__main__":
    script()
