"""Six studies for the player figure. Print a BossShots script."""
from pathlib import Path
import subprocess
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[2]))
from bake import X, Y, Z, rot
from kit import Pose
from trial.figure.figure import Figure

INK, SLATE, PALE = 0x22243B, 0x485071, 0xDAE6FA
GOLD, SEA, WINE = 0xEBA564, 0x44C5D0, 0x9B4045


def dress(f, dark=False):
    f.colors.update(head=SLATE if dark else PALE, chest=INK, arm_r=INK, arm_l=INK,
                    leg_r=SLATE, leg_l=SLATE, foot_r=INK, foot_l=INK)
    for s in ("_r", "_l"):
        f.box("hand"+s, (0, -.7, 0), (4.1, 3.5, 4.1), GOLD if dark else PALE)
    f.box("head", (0, -3.5, -4), (8.1, 2, .4), INK)
    f.box("head", (0, -3.5, -4.25), (5, .65, .3), SEA)
    f.box("head", (0, -7.6, 0), (8.4, 1.5, 8.4), INK if dark else 0xACC2E3)


def cape(f):
    f.mount("cape", "chest")
    f.mount("hem", "cape")
    f.box("cape", (0, 4, 0), (9, 8, .7), WINE)
    f.box("hem", (0, 4, 0), (9, 8, .7), WINE)
    f.box("hem", (0, 7, 0), (9.1, .7, .8), GOLD)


def back(f):
    f.mount("case", "chest")
    f.key("case", 0, Z(-40), (-2, 3, 4))
    f.box("case", (0, 4, 0), (3.8, 15, 3), WINE)
    for y in (-2.85, 10):
        f.box("case", (0, y, 0), (4, 1, 3.2), GOLD)
    f.box("case", (0, 15, 0), (1.9, 7, 1), SEA)


def sword(f, s="blade_r", length=29):
    f.box(s, (0, 0, 0), (1.2, 1.2, 11), SLATE)
    f.box(s, (0, 0, 6.5), (1.8, 6, 1.3), SEA)
    f.box(s, (0, 0, 5+length/2), (1, 2.5, length), PALE)
    f.box(s, (0, 0, 5+length*.43), (1.1, .8, length*.86), 0x87ACDC)
    f.box(s, (0, 0, length+5.8), (.7, 1.2, 1.6), PALE)


def hook(f):
    f.box("blade_r", (0, 0, 0), (1.4, 1.4, 52), SLATE)
    for z in (-22, -12, 7, 18):
        f.box("blade_r", (0, 0, z), (1.6, 1.6, 6), PALE)
    for i in range(6):
        f.box("blade_r", (0, 2*i, 26-i*i*.38), (1, 2.2, 4), SEA)


def poses():
    f = Figure((0, -59.65, 0))
    dress(f, True)
    hook(f)
    cape(f)
    f.player(0, Pose(13, -19, 11, (-73, 51, -18, 56), (91, -48), (),
                     free=(53, -3, -35, 93), head=(12, 15), bank=9, wrist=(8, 19, -15)),
             pelvis=(-17, 4, 11), neck=(0, -.3, -.6), bank=10,
             shoulders=((0, -.8, -1), (0, .6, 0)),
             legs=((10, -23, 19, 27), (-14, 17, 18, 55)),
             ankles=((0, 8, 0), (0, 14, 0)))
    f.key("cape", 0, X(33), (0, 1, 3))
    f.key("hem", 0, Z(22), (0, 8, 0))
    yield f, (0, -59.22, 2.95, 0, -58.56, 0)

    f = Figure()
    dress(f)
    sword(f, length=21)
    f.mount("sheath", "hips")
    f.key("sheath", 0, rot(Y(-55), X(-25)), (4, 0, 0))
    f.box("sheath", (0, 0, 9), (1.4, 1.6, 22), SLATE)
    f.box("sheath", (0, 0, 20), (1.6, 1.8, 1.5), GOLD)
    f.player(0, Pose(9.4, -48, 58, (164, 48, 78, 87), (86, 6), (),
                     free=(-85, 36, 0, 41), bank=-12, head=(-1, 3), turn=36),
             pelvis=(-28, 13, 5), bank=22, targets=(((-4, -3, -2), (-1, 0, -1)), None),
             shoulders=((0, -.8, -1), (0, 0, -.6)),
             legs=((22, -64, 32, 96), (-34, -62, -23, 81)),
             ankles=((0, -34, 8), (0, -14, -3)))
    yield f, (0, -58.14, -2.24, 0, -59.23, 0)

    f = Figure((0, -59, 0))
    dress(f, True)
    cape(f)
    f.player(0, Pose(13, 14, 8, (51, 78, -8, 36), (), (),
                     free=(-10, 79, 0, 50), head=(-12, 8)),
             overall=Z(65), bank=-32, pelvis=(-7, 0, 6),
             legs=((15, -9, 1, 18), (-20, -22, 7, 27)))
    f.key("cape", 0, X(27), (0, 1, 3))
    f.key("hem", 0, Z(16), (0, 8, 0))
    yield f, (0, -57.20, 2.58, 0, -58.35, 0)

    for i, (p, legs) in enumerate([
        (Pose(11.9, -128, 19, (-32, 36, 25, 52), (99, -54), (),
              free=(-124, 8, -15, 68), head=(9, 6), bank=-8, turn=58),
         ((20, -16, 7, 25), (-14, -28, -7, 29))),
        (Pose(10.5, 132, 13, (-168, 30, -47, 78), (-96, -21), (),
              free=(42, 10, 10, 56), head=(-8, 6), turn=51),
         ((45, -54, 18, 74), (-35, -15, -36, 32))),
        (Pose(12, 12, 5, (15, 44, -33, 42), (151, -22), (),
              free=(18, 46, 12, 44), head=(-1, 1), turn=8),
         ((8, -8, -1, 15), (-8, -6, 0, 13)))
    ]):
        f = Figure()
        dress(f)
        back(f)
        sword(f, length=(23, 27, 19)[i])
        target = [((8, -8, 1.5), (1, 1, -1)), ((-3, -5.5, 3), (-1, 1, -1)), None][i]
        f.player(0, p, pelvis=(p.twist*.4, 5, 0), bank=(18, -8, 0)[i],
                 legs=legs, targets=(target, None),
                 shoulders=((0, -.6, -.7), (0, -.4, -.6)),
                 ankles=((0, -legs[0][1]-legs[0][3], 0), (0, -legs[1][1]-legs[1][3], 0)))
        if i < 2:
            f.key("support", 0, at=(0, 0, 4.3 if i == 0 else -4.3))
        yield f, (0, -58.0, -2.4, 0, -59.12, 0)


def flourish():
    """Short unscored rig exercise. Roll out, let the cloth catch up and check the haft."""
    f = Figure((0, -59.55, 0))
    dress(f, True)
    hook(f)
    cape(f)
    # tick, bank, height, chest yaw, cutting line, arm dip, elbow, mantle, hem
    for t, tilt, h, yaw, line, dip, fold, cloth, hem in [
        (0, 62, 14, 11, -8, 71, 29, 42, 18),
        (4, 56, 15, 6, -11, 62, 40, 48, 19),
        (9, 22, 17, -27, -32, 27, 68, 55, 27),
        (12, 3, 16, -42, -60, 18, 80, 42, 40),
        (16, -6, 12, -33, -57, 40, 66, 10, 36),
        (20, 2, 12.4, -18, -46, 54, 54, 18, 8),
        (25, 0, 13, -19, -48, 51, 56, 33, -4),
        (31, 0, 12.9, -19, -48, 51, 56, 26, 4)
    ]:
        u = tilt/62
        p = Pose(h, yaw, 11, (-73, dip, -18, fold), (91, line), (),
                 free=(53, 77*u-3, -35, 93-53*u), head=(12, 15), bank=9,
                 wrist=(8, 19, -15+tilt/2), turn=tilt*.7, slide=4*u)
        f.player(t, p, overall=Z(tilt), pelvis=(-17, 4, 11-u*10),
                 neck=(0, -.3, -.6), bank=10-tilt*.6,
                 shoulders=((0, -.8+u, -1), (0, .6-u, 0)),
                 legs=((10, -23, 19-15*u, 27), (-14, 17-49*u, 18, 55)),
                 ankles=((0, 8-12*u, 0), (0, 14+16*u, 0)))
        f.key("cape", t, X(cloth), (0, 1, 3))
        f.key("hem", t, Z(hem), (0, 8, 0))
    return f


if __name__ == "__main__":
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    print(f"0 revision {revision};")
    print("""4 gui 1 1280 720;
6 gamerule doMobSpawning false;
7 gamerule doDaylightCycle false;
8 time set 11000;
9 tp @a 6 -60 0 0 0;
10 fill -12 -61 -12 12 -61 12 polished_andesite;
11 hud off;
12 steady;
20 settle;""")
    for i, (figure, camera) in enumerate(poses()):
        tick = 32+i*6
        print(tick, "view", *camera, end=";\n")
        print(tick, figure.command(), end=";\n")
        print(tick+4, "shot rig"+str(i), end=";\n")
    print("69 tick rate 5;")
    print("72 view 0 -58.25 3.8 0 -58.54 0;")
    print(75, flourish().command(), end=";\n")
    print("75 film figure 32;112 tick rate 20;114 figure off;")
