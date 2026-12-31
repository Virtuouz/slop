"""S10. Emit a BossShots rehearsal, with one frame of lead and three of overlap."""
import json
from math import cos, sin
from pathlib import Path
import random
import sys

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "mods/combat/art"))
from bake import X, Y, Z, apply, curve, rot
from kit import Pose
from trial.figure.figure import Figure

ORIGIN = (8.5, 80, .5)
SCALE = 16/.9375
INK, NIGHT, EDGE = 0x20182f, 0x130e24, 0x77ecff


def tick(frame):
    return (frame-899)*2/3


def drawing(f, props=None, first=899, end=1013):
    # The helper passes the script as one argument. Omit constant samples.
    for name, keys in f.tracks.items():
        if all(k[1:] == keys[0][1:] for k in keys):
            f.tracks[name] = keys[:1]
        for k in f.tracks[name]:
            k[:] = [round(v, 5) for v in k]
    return {"clip": vars(f), "props": props or {}, "from": tick(first), "until": tick(end)}


def player(knight=False):
    f = Figure(ORIGIN)
    leg = INK if knight else 0xd8bfe0
    f.colors.update(head=NIGHT if knight else 0x502475, chest=NIGHT, arm_r=INK, arm_l=INK,
                    leg_r=leg, leg_l=leg, foot_r=NIGHT, foot_l=NIGHT)
    f.mount("cape", "chest")
    f.mount("hem", "cape")
    f.box("cape", (0, 4, 0), (9, 8, .9), INK)
    length = 8 if knight else 4
    f.box("hem", (0, length/2, 0), (9, length, .9), NIGHT)
    f.box("hem", (0, length-1, 0), (9.1, 1, 1), 0x645784 if knight else 0xbf326a)
    for s in ("_r", "_l"):
        f.box("foot"+s, (0, 2.4, 0), (4.3, .5, 4.6), 0x685a84 if knight else EDGE)
        f.box("hand"+s, (0, -.7, 0), (4, 3, 4), 0x514566 if knight else 0x362053)
        if knight:
            f.mount("jaw"+s, "hips")
        else:
            f.box("leg"+s, (0, 1, 0), (4.15, 3, 4.15), INK)
        f.mount("prop"+s, "blade"+s)
        f.key("prop"+s, 0, X(90))
    if not knight:
        f.box("cape", (0, 4, .5), (2, 3, .4), EDGE)
        f.mount("pin", "hips")
        f.key("pin", 0, rot(Y(-30), X(75)), (-4, -2, 3))
        f.box("pin", (0, 7, 0), (.65, 15, .65), 0x9745da)
        f.box("pin", (0, 15, 0), (1.6, 1.6, 1.6), 0xffedaa)
    return f


# Frame, X/Z from lane mouth, facing, hip height, chest twist/lean/bank,
# R/L arm dip, R/L blade heading and elevation, foot lead, cape lift.
SLIP = [
    (899, 0, -4.8, 0, 10, -13, 34, 5, 125, 98, 149, -14, -158, -13, 5, 50),
    (901, .12, -4.43, 4, 9, -18, 40, 10, 134, 86, 145, -9, -143, -18, 2, 58),
    (903, .8, -3.77, 17, 7, -28, 52, 21, 113, 56, 130, -6, -102, -12, -3, 67),
    (907, 3.06, -1.84, 51, 6, -37, 58, 18, 60, 112, 88, 4, -142, -9, -6, 84),
    (911, 3.85, -.73, 73, 5.6, -35, 55, 15, 48, 115, 55, 8, -134, -9, -6, 73),
    (915, 4, -.57, 78, 6, -31, 50, 14, 53, 114, 52, 7, -138, -10, -6, 54),
    (920, 4, -.79, 78, 8, -23, 32, 9, 73, 107, 88, -4, -149, -14, -4, 30),
    (925, 4, -.98, 78, 10.8, -13, 12, 3, 96, 99, 114, -22, -177, -20, -2, 15),
    (933, 4, -.98, 78, 11.5, -10, 5, 1, 102, 97, 128, -25, -184, -21, -1, 10),
    (955, 4, -.98, 78, 11.3, -12, 7, 1, 101, 95, 126, -26, -181, -20, -1, 16),
    (980, 4, -.98, 78, 11.5, -10, 5, 1, 102, 97, 128, -25, -184, -21, -1, 11),
    (997, 4, -.98, 78, 11.3, -13, 8, 2, 96, 102, 125, -24, -184, -20, -1, 14),
    (1003, 3.86, -.95, 82, 9.8, -29, 22, 7, 62, 120, 77, -8, -153, -18, 2, 22),
    (1009, 3.46, -.45, 87, 8.2, -48, 39, 12, 24, 136, 46, 6, -146, -6, 5, 35),
    (1012, 2.49, -.38, 104, 7.7, -15, 45, 3, 30, 99, -43, 48, -106, 4, 6, 59),
]


def samples(keys):
    # Keep midpoints through the fast sweeps and sample slow cloth on the hold.
    frames = [row[0] for row in keys]
    return sorted(set(frames + [(a+b)//2 for a, b in zip(frames, frames[1:])] +
                      list(range(935, 980, 6))))


def lead():
    f = player()
    for frame in samples(SLIP):
        t = tick(frame)
        x, z, yaw, h, tw, lean, bank, r, l, a, b, c, d, step, lift = curve(frame, SLIP)
        p = Pose(h, tw, lean, (42, r, 10, 31), (a, b), (), free=(-38, l, -12, 27),
                 twin=(c, d), face=yaw, bank=bank, head=(3, -10),
                 feet=((-2, 0, step), (2, 0, -step)))
        f.player(t, p, pelvis=(tw*.32, 0, 0))
        f.tracks["hips"][-1][1:4] = [x*SCALE, -h, -z*SCALE]
        f.key("cape", t, X(lift-.65*lean), (0, 1, 3))
        f.key("hem", t, Z(-bank), (0, 8, 0))
    return drawing(f, {"prop_r":"arc", "prop_l":"arc"})


# The actor turns away from the firing line before the light contracts.
# Frame, X/Z, facing, hip altitude, twist, lean, shaft yaw/elevation,
# lead reach, knee fold, distance between each jaw and the centre, mantle lift.
BEAM = [
    (899, 0, 0, 180, 25, 24, 14, 160, -26, 47, 36, 1, 45),
    (904, 0, .12, 180, 27, 30, 23, 157, -36, 42, 49, 2, 84),
    (915, 0, .16, 181, 26, 27, 21, 159, -39, 47, 51, 4, 80),
    (933, 0, .16, 182, 25, 24, 19, 158, -38, 49, 46, 5, 76),
    (963, 0, .16, 194, 26, 16, 18, 143, -39, 51, 41, 6, 70),
    (980, 0, .16, 211, 25, 11, 19, 128, -41, 57, 48, 7, 63),
    (985, .2, .12, 233, 24, 7, 28, 76, -67, 45, 65, 11, 42),
    (990, .65, 0, 254, 23, -17, 35, 19, -45, 39, 84, 17, 23),
    (997, 1.04, -.12, 261, 22, -24, 41, -32, -25, 52, 91, 20, 20),
    (1009, 1.25, -.2, 258, 21, -28, 45, -57, -19, 54, 99, 18, 27),
    (1012, 1.27, -.2, 256, 21, -24, 39, -61, -16, 51, 96, 18, 29),
]


def knight():
    f = player(True)
    for frame in samples(BEAM):
        t = tick(frame)
        x, z, yaw, h, tw, lean, a, b, dip, knee, gap, lift = curve(frame, BEAM)
        h += 5  # Keep the low hook visible over the runner's shoulder.
        p = Pose(h, tw, lean, (31, dip, 12, 42), (a, b), (), face=yaw, turn=-86,
                 free=(-15, 9+max(0, frame-980)*1.5, -8, 25), bank=-11, head=(-7, 9))
        f.player(t, p, legs=((12, 15-knee*.6, 9, knee), (-17, 32-knee*.6, -9, knee*.8)))
        f.tracks["hips"][-1][1:4] = [x*SCALE, -h, -z*SCALE]
        for sign, side in ((-1, "_r"), (1, "_l")):
            f.key("jaw"+side, t, rot(Y(sign*14), Z(9*sin(t*.15+sign))),
                  (gap*sign, -14+2*sin(t*.16+sign), -25+gap*1.25))
        f.key("cape", t, X(lift), (0, 1, 3))
        f.key("hem", t, rot(X(12), Z(12*sin(t*.15))), (0, 8, 0))
    return drawing(f, {"head":"mask", "chest":"mail", "prop_r":"scythe", "jaw_r":"jaws", "jaw_l":"jaws"})


def markers():
    """Coverage guides only. Replace these with X05, keep the axis after S turns."""
    camera = json.loads((ROOT / "testbed/src/main/resources/stage/flank.json").read_text())
    for frame, fraction in enumerate((.61, .63, .66, .68, .69, .68), 903):
        a, b = next((a, b) for a, b in zip(camera["camera"], camera["camera"][1:])
                   if a["t"] <= tick(frame) <= b["t"])
        u = (tick(frame)-a["t"])/(b["t"]-a["t"])
        eye = [x+(y-x)*u for x, y in zip(a["eye"], b["eye"])]
        yaw, pitch = [x+(y-x)*u for x, y in zip(a["angles"], b["angles"])]
        # A near white card, with the lower paving open to the camera.
        card = Figure(eye)
        q = rot(Y(yaw), X(pitch))
        card.key("hips", 0, q, apply(q, (0, -20+(fraction-.5)*11, -8)))
        card.box("hips", (0, 0, 0), (40, 40, .1), -1)
        yield drawing(card, first=frame, end=frame+1)
    shaft = Figure(ORIGIN)
    shaft.key("hips", tick(909), at=(0, -30, 26))
    shaft.key("hips", tick(980), at=(0, -30, 26))
    shaft.key("hips", tick(985), at=(0, -30, 134))
    shaft.box("hips", (0, 0, 80), (23, 28, 160), 0x694926-2**24)
    shaft.box("hips", (0, 0, 80), (26, 24, 161), 0xfff6df-2**24)
    yield drawing(shaft, first=909, end=985)
    cloud = Figure(ORIGIN)
    rng = random.Random(1040)
    for i in range(74):
        s = "p"+str(i)
        cloud.mount(s, "hips")
        x, y, z = rng.uniform(-21, 21), rng.uniform(2, 66), rng.uniform(22, 105)
        size = rng.uniform(.7, 2.8)
        cloud.box(s, (0, 0, 0), (size, size, size), rng.choice([0xffedb2, 0xfffbf2, 0xffbc64])-2**24)
        phase = rng.random()*6
        for frame in (905, 951, 1012):
            angle = phase+frame*.042
            cloud.key(s, tick(frame), X(frame*4), (x+6*cos(angle), -y-6*sin(angle), z))
    yield drawing(cloud, {s:"spark" for s in cloud.parents}, first=905)


def departure():
    # Hold the origin while the runner crosses under the flash.
    f = player()
    for name, keys in lead()["clip"]["tracks"].items():
        f.tracks[name] = [min(keys, key=lambda k: abs(k[0]-tick(901)))]
    for name in ("leg_r", "leg_l", "arm_r", "arm_l"):
        f.colors[name] = 0x574e78
    return drawing(f, first=901, end=905)


def emit():
    print("""1 hud off;
2 gamemode spectator @a;
3 gamerule doMobSpawning false;
4 distance 8;
5 tp @a 8 85 -12;
18 filmset arena 0 80 0;
70 view 8.85 83 -10.8 8.5 81 0.5;
88 settle;""")
    cast = [lead(), knight()]
    dressed = [dict(cast[0], **{"from": tick(905)}), cast[1], departure(), *markers()]
    for start, name, group in ((94, "flank-clean", cast), (110, "flank", dressed)):
        print(start, "figure stage", json.dumps(group, separators=(",", ":"), allow_nan=False)+";")
        print(start+1, "stage flank", name+";")
    print("125 figure off;")


if __name__ == "__main__":
    emit()
