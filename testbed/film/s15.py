"""Pack the counter orbit with one picture of overlap at either end."""
import json
from math import sin, cos, radians
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "mods/combat/art"))
from bake import X, Y, Z, rot, curve
from kit import Pose
from trial.figure.figure import Figure

ORIGIN = (-4.5, 80, .5)
# Camera azimuth around the knight, radius, height, screen-right bias, pitch, lens.
CAMERA = [
    (1338, -5, 11.7, 3.55, .16, 15.5, 62),
    (1341, -4, 11.4, 3.55, .29, 16, 64),
    (1345, -2, 9.9, 3.4, .42, 16, 65),
    (1354, 0, 7.9, 3.1, .48, 16, 63),
    (1364, 2, 7.25, 3, .45, 16, 62),
    (1380, 3, 7.15, 3, .45, 16, 62),
    (1382, 18, 6.8, 2.95, .42, 18, 64),
    (1384, 58, 5.2, 2.7, .32, 20, 68),
    (1386, 99, 4.7, 2.45, .12, 18, 69),
    (1389, 132, 5, 2.45, .19, 17, 65),
    (1393, 144, 5.35, 2.6, .35, 15, 62),
    (1398, 146, 5.45, 2.6, .4, 15, 62),
]

# Frame, world X/Z relative to the knight, facing, hip height in pixels,
# twist, lean, bank, right and left edge headings and elevations, stride.
RUNNER = [
    (1338, -.19, 8.2, 184, 8, -52, 38, -14, -92, 68, -138, -12, -5),
    (1339, -.16, 7.35, 184, 8, -36, 46, -17, -76, 52, -132, -8, -4),
    (1341, -.35, 4.95, 185, 7, 16, 51, 9, 44, 6, -82, -18, 3),
    (1343, -.3, 2.78, 191, 7, 62, 34, 18, 136, -12, -26, -6, 5),
    (1345, -.25, 1.86, 208, 9, 28, 22, 7, 48, 45, -12, 19, 2),
    (1347, -.28, 1.51, 186, 8, -45, 31, -8, -14, 15, -108, -9, -4),
    (1350, -.46, 1.42, 169, 7, -57, 38, -19, -65, -12, -155, -4, -5),
    (1353, -.53, 1.43, 179, 8, -48, 24, -12, -77, 43, -112, -14, -4),
    (1354, -.52, 1.43, 186, 9, -32, 18, -15, -72, 58, -95, 1, -3),
    (1356, -.45, 1.4, 201, 8, 22, 35, 9, 26, 4, -45, -8, 2),
    (1358, -.41, 1.4, 213, 7, 49, 42, 21, 92, -22, -14, -17, 4),
    (1364, -.42, 1.4, 210, 7.6, 36, 35, 14, 104, -14, -22, -9, 4),
    (1373, -.46, 1.42, 199, 9.4, 10, 20, 3, 96, -20, -72, -16, 4),
    (1380, -.5, 1.45, 196, 11, -12, 6, -4, 111, -28, -97, -24, 3),
    (1381, -.51, 1.46, 196, 10, -17, 12, -8, 119, -25, -109, -17, 3),
    (1383, -3.72, -.09, 251, 6, -42, 46, -29, 151, -6, -94, -5, -4),
    (1385, -3.12, -2.36, 276, 5.4, -34, 55, -34, 136, -7, -112, -4, -6),
    (1387, -1.96, -2.53, 295, 5.8, -20, 54, -25, 99, -11, -125, -8, -5),
    (1390, -1.08, -2.65, 311, 6.7, 3, 41, -18, 72, -12, -99, -6, -4),
    (1394, -1.11, -2.04, 308, 8.2, -28, 27, -11, 27, -18, -79, -22, -3),
    (1398, -1.12, -1.82, 316, 10, -43, 19, -5, 4, -8, -65, -19, -3),
]

# Same through bank, then leading hook, free hand heading, knee lift and jaw spread.
KNIGHT = [
    (1338, 0, 0, -8, 20, 12, 9, 4, 67, -42, -44, 29, 20),
    (1342, 0, 0, -8, 19, -2, 14, 8, 59, -46, -32, 32, 19),
    (1345, .03, -.09, -7, 18, 16, -9, -4, 78, -33, -64, 23, 23),
    (1348, .04, -.14, -9, 18.8, 9, -6, 5, 86, -28, -54, 28, 22),
    (1354, 0, -.12, -13, 19.6, 4, 4, 1, 79, -31, -44, 36, 21),
    (1357, .04, -.17, -14, 18, -11, -4, -6, 67, -26, -57, 32, 23),
    (1365, 0, -.11, -15, 19, 11, 7, 6, 74, -39, -49, 28, 19),
    (1371, 0, -.08, -16, 20, 37, 10, 13, 104, -12, -42, 44, 15),
    (1376, 0, -.05, -21, 20.5, 60, 8, 8, 109, 44, -69, 55, 17),
    (1380, 0, 0, -23, 19, 49, 14, -6, 66, 81, -95, 59, 22),
    (1382, -.11, .03, -16, 17, 22, 28, -11, 37, 47, -118, 47, 23),
    (1384, -.27, .08, 12, 14, -16, 41, -19, -8, 6, -122, 32, 25),
    (1386, -.3, .05, 48, 12, -42, 54, -24, 32, -7, -108, 42, 28),
    (1389, -.26, -.09, 89, 10, -12, 66, -14, 88, 6, -136, 57, 25),
    (1393, -.19, -.22, 117, 9, 19, 74, -8, 109, 11, -154, 62, 23),
    (1398, -.16, -.24, 130, 10, 26, 66, -5, 97, 9, -139, 54, 22),
]


def tick(frame):
    return (frame - 1338) * 2 / 3


def camera(frame):
    angle, radius, height, bias, pitch, lens = curve(frame, CAMERA)
    c, s = cos(radians(angle)), sin(radians(angle))
    eye = [ORIGIN[0] - s*radius + c*bias, ORIGIN[1] + height, ORIGIN[2] + c*radius + s*bias]
    return dict(t=tick(frame), eye=[round(v, 5) for v in eye],
                angles=[round(180+angle, 4), round(pitch, 4)], fov=round(lens, 4), linear=True)


def drawing(name):
    boss = name == "S"
    ghost = name == "echo"
    f = Figure(ORIGIN)
    f.colors.update(head=0x231932 if boss else 0x432069, chest=0x141022,
                    arm_r=0x241634, arm_l=0x201633, leg_r=0x312742, leg_l=0x312742,
                    foot_r=0x130d26, foot_l=0x130d26)
    f.mount("cape", "chest")
    f.box("cape", (0, 7, 0), (10, 15, .8), 0x1d1332)
    f.box("cape", (0, 14, 0), (10.2, 1, 1), 0x453459 if boss else 0x982446)
    props = {}
    if ghost:
        f.colors = {key: 0xcbceff for key in f.colors}
        for box in f.boxes:
            box["color"] = 0xbabaff
    elif boss:
        props.update(head="mask", chest="mail", hook="scythe", near="jaws", far="jaws")
        f.mount("hook", "blade_r")
        f.key("hook", 0, X(90))
        for jaw in ("near", "far"):
            f.mount(jaw, "hips")
    else:
        f.box("cape", (0, 5, .55), (5, 4, .5), 0xb6d8ff)
        f.box("cape", (1, 5, .85), (2, 6, .4), 0xae2148)
        for side in ("_r", "_l"):
            f.box("leg"+side, (0, 4, 0), (4.05, 3, 4.05), 0xd6adbe)
            f.box("foot"+side, (0, 2.6, 0), (4.3, .6, 4.6), 0x44dced)
            f.mount("edge"+side, "blade"+side)
            f.key("edge"+side, 0, X(90))
            props["edge"+side] = "arc"
        f.mount("light", "hips")
        f.key("light", 0, rot(Z(68), X(36)), (-4, -2, 3))
        props["light"] = "wand"

    for frame in ([1381] if ghost else range(1338, 1399)):
        t = tick(frame)
        x, z, face, height, twist, lean, bank, yaw, elevation, left, extra, spread = curve(
            frame, KNIGHT if boss else RUNNER)
        roll = bank - twist*.4
        if boss:
            # Keep the hook broadside through the waist cut. Lift the crossing jaw
            # clear of its tip as the camera brakes behind the runner.
            roll, lift, reach = curve(frame, [
                (1338, -53, 0, 0), (1365, -60, 0, 0), (1378, -15, 0, 0),
                (1382, -32, 2, 0), (1386, -63, 6, 20), (1390, -92, 9, 8),
                (1398, -83, 10, 0)])
            legs = ((24, -extra, 16, extra+26), (-13, -extra*.48, -12, extra*.9))
            for sign, jaw in ((1, "near"), (-1, "far")):
                bob = sin(frame*.26 + sign)
                f.key(jaw, t, rot(Y(18*sign), Z(12*bob)),
                      (sign*spread*1.2, -14+3*bob-lift, -7-6*sign*bob-reach))
            free = (left, 32-lean*.48, -28, 36)
        else:
            legs = None
            free = (left*.71, 46+extra*.5-lean*.46, -31, 39)
        arm = (yaw*.68, 35-elevation*.78-lean*.28, 24, 32+abs(twist)*.34)
        pose = Pose(height, twist, lean, arm, (yaw, elevation), (), free=free, bank=bank,
                    face=face, head=(-twist*.38, -lean*.25), twin=() if boss else (left, extra),
                    feet=((-2, 0, spread), (2, 0, -spread)), turn=roll)
        f.player(t, pose, legs=legs, pelvis=(twist*.3, 0, 0))
        # The rig uses model pixels, with forward along negative Z before the stand flip.
        f.tracks["hips"][-1][1:4:2] = [round(v*16/.9375, 5) for v in (x, -z)]
        lag = curve(frame-2, KNIGHT if boss else RUNNER)
        f.key("cape", t, rot(Y((lag[4]-twist)*.55), X(18+lag[5]*.55-lean*.24)), (0, 0, 3))

    for keys in f.tracks.values():
        if all(k[1:] == keys[0][1:] for k in keys):
            del keys[1:]
    return dict(name=name, clip=vars(f), props=props, **({"from": tick(1381)} if ghost else {}))


if __name__ == "__main__":
    scene = dict(seed=1045, fps=30, aspect="4:3", end=tick(1399), actors=[],
                 camera=[camera(frame) for frame in range(1338, 1399)],
                 figures=[drawing(name) for name in ("P", "S", "echo")])
    target = ROOT / "testbed/src/main/resources/stage/s15.json"
    target.write_text(json.dumps(scene, separators=(",", ":"), allow_nan=False)
                      .replace("],[", "],\n[").replace("},{", "},\n{") + "\n")
