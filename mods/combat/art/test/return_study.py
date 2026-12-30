"""Wrath into middle. Run with Python 3 and a JDK from the repository root."""
from functools import lru_cache
from math import asin, atan2, cos, degrees, dist, sin
from pathlib import Path
import subprocess
import tempfile

import throw
from bake import X, Y, Z, apply, curve, leg, rot
from sword import BLOCK, BODY, carried, pose

OUT = Path("build/review")
# Work in the model's axes, from the floor at wrath's exit. Down and back are positive.
KEYS = [
    (8, "CATCH", "Point low left", "Right heel", "Push off right"),
    (9.5, "DRIVE", "Coil left", "Right drives", "Knees fold"),
    (10.8, "PLANT", "Tip turns in", "Left lands", "Left leads"),
    (12, "CUT", "Across the waist", "Load left", "Left extends"),
    (13, "BRAKE", "Clear right", "Left brakes", "Land left"),
    (17, "GATHER", "Rise on right", "Left holds", "Settle left"),
]


def add(a, b):
    return tuple(x+y for x, y in zip(a, b))


def sub(a, b):
    return tuple(x-y for x, y in zip(a, b))


def limb(origin, turn, joint=0, angle=0, twist=0):
    """Bend over four pixels as in Bend.move."""
    def point(x, y, z):
        s = max(0, y-joint+2)
        u = min(1, s/4)
        if twist:
            x, _, z = apply(Y(twist*u), (x, y, z))
        if angle and s:
            a = angle*u
            r = 4/angle
            tail = max(0, s-4)
            y = joint-2+(r-z)*sin(a)+tail*cos(a)
            z = r-(r-z)*cos(a)+tail*sin(a)
        return add(origin, apply(turn, (x, y, z)))
    return point


def bend(q):
    return 2*atan2(q[0], q[3])


def torso(origin, pelvis, chest):
    x, y, z, w = chest
    lower = rot((-x, -y, -z, w), pelvis)
    _, down, back = apply(lower, (0, 1, 0))
    a = atan2(back, down)
    x, _, z = apply(rot(X(-degrees(a)), lower), (1, 0, 0))
    return limb(origin, chest, 8, a, degrees(atan2(-z, x)))


@lru_cache(None)
def upper(t):
    # Use the actual path for both the grip and the tip, even between baked keys.
    p = pose(t)
    pelvis, _ = p["hips"]
    bank, = curve(t, [(8, 0), (9.5, 9), (10.8, 1), (12, -9), (13, -11), (17, -4)])
    chest = p["chest"] = rot(Z(bank), p["chest"])
    hand, turn = throw.held(t-throw.FROM)

    def steel(length):
        x, y, z = add(hand, apply(turn, (0, 0, length)))
        return x*BLOCK, -y*BLOCK, -z*BLOCK

    arm = p["arm_r"]
    fold = bend(p["elbow_r"])
    shoulder = sub(steel(0), limb((0, 0, 0), arm, 4, fold)(-1, 9, 0))
    neck = sub(shoulder, apply(chest, (-5, 2, 0)))
    hips = torso(neck, pelvis, chest)(0, 12, 0)
    elbow = add(shoulder, limb((0, 0, 0), arm, 4, fold)(-1, 4, 0))
    along = sum(i*j for i, j in zip(sub(steel(0), elbow), sub(steel(.9), steel(0))))
    assert abs(degrees(asin(along/dist(elbow, steel(0))/(.9*BLOCK)))) <= 28
    return p, steel, neck, hips


def legs(t, scale, air):
    hips = upper(t)[3]
    yaw = curve(t, BODY)[3]
    travel = (carried(t)-carried(8))*scale
    height, = curve(t, [(8, 0), (9.5, 4), (10.8, 5), (12, 3), (13, 0)]) if air else (0,)
    root = (0, -height, -travel)
    # The short step still changes lead. Release the trailing foot after the catch.
    reach = scale*.6*BLOCK
    catch = 5.5+reach
    left = curve(t, [(8, -5, 0), (9.5, 3+reach*.45, 2.7), (10.8, catch, 0)])
    right = (3.4, 0)
    if air:
        left = curve(t, [(8, -5, 0), (9.5, 2+reach*.4, 2.5), (10.8, catch-2, 3),
                         (12, catch, 1), (13, catch, 0)])
        right = curve(t, [(8, 3.4, 0), (9.5, -3+reach*.4, 3),
                          (10.8, reach-5, 4), (12, reach-4, 3), (13, reach-3, 2), (17, reach-3, 0)])
    elif t > 10.8:
        right = curve(t, [(10.8, 3.4, 0), (12, 3.4+reach*.2, 1.5), (13, reach-2, 0)])
    feet = []
    for side, (forward, lift) in zip((-1, 1), (right, left)):
        target = (side*3.6, -lift, travel-forward)
        start = add(hips, apply(Y(yaw), (side*1.9, 0, 0)))
        # Anchor the heel in plan while the square sole rolls onto its lowest corner.
        heel = add(target, (0, 0, 1.5))
        anchored = not lift and ((side < 0 and t <= 10.8) or (side > 0 and t >= 10.8))
        for _ in range(12 if anchored else 1):
            thigh, knee = leg((hips[0], -hips[1], hips[2]), yaw, (target[0], lift, target[2]), side)
            foot = limb(start, thigh, 6, bend(knee))
            dx, _, dz = sub(heel, foot(0, 12, 2))
            target = add(target, (dx, 0, dz))
        if anchored:
            assert abs(dx)+abs(dz) < .01, (t, scale, side, dx, dz)
        sole = max((foot(x, 12, z) for x in (-2, 2) for z in (-2, 2)), key=lambda v: v[1])
        assert abs(sole[1]+lift) < .01, (t, scale, air, side, sole, lift, hips)
        feet.append((foot, sole))
    return root, feet


# Java2D supplies antialiasing, fonts and PNG without an extra Python package.
PAINTER = """
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

class Paint {
    public static void main(String[] args) throws Exception {
        var reader = new BufferedReader(new InputStreamReader(System.in));
        for (String name : args) {
            var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
            var g = image.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            String row;
            while (!(row = reader.readLine()).isEmpty()) {
                var s = row.split(" ");
                g.setColor(Color.decode("#" + s[1]));
                int size = Integer.parseInt(s[2]);
                if (s[0].equals("text")) {
                    g.setFont(new Font("SansSerif", Font.BOLD, size));
                    g.drawString(row.split(" ", 6)[5], Integer.parseInt(s[3]), Integer.parseInt(s[4]));
                    continue;
                }
                var poly = new Polygon();
                for (int i = 3; i < s.length; i += 2)
                    poly.addPoint(Integer.parseInt(s[i]), Integer.parseInt(s[i+1]));
                if (size == 0) g.fillPolygon(poly);
                else {
                    g.setStroke(new BasicStroke(size, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.drawPolyline(poly.xpoints, poly.ypoints, poly.npoints);
                }
            }
            g.dispose();
            ImageIO.write(image, "png", new File(name));
        }
    }
}
"""
W, H, M, TOP = 340, 324, 194, 132
WIDTH, HEIGHT = M+6*W, TOP+len(KEYS)*H
INK, WHITE, GOLD, LIVE, MINT = "162130", "f4f5ee", "ffc665", "ff674c", "5ce2c1"


def label(x, y, size, color, title):
    return f"text {color} {size} {x} {y} {title}\n"


def draw(color, width, *points):
    return f"p {color} {width} " + " ".join(str(round(a)) for p in points for a in p[:2])+"\n"


def rect(x, y, w, h, color):
    return draw(color, 0, (x, y), (x+w, y), (x+w, y+h), (x, y+h))


def panel(x, y, side, mirror, t, scale, air):
    root, feet = legs(t, scale, air)
    p, steel, neck, hips = upper(t)
    camera = rot(X(-13), Y(102 if side else -17))

    def project(v):
        i, j, depth = apply(camera, v)
        return x+W/2-mirror*7*(i+(10 if side else -2)), y+278+7*j, depth

    def at(v):
        return project(add(root, v))

    rows = [rect(x+1, y+1, W-3, H-3, "202f40" if air else "243546")]
    for i in range(-8, 33, 8):
        rows.append(draw("3a4e61", 1, project((-11, 0, -i)), project((11, 0, -i))))
    for i in (-10, 0, 10):
        rows.append(draw("46596a", 1, project((i, 0, 10)), project((i, 0, -31))))
    # A fixed practice post with a waist ring.
    target = -1.75*BLOCK
    for a, b, color, width in [(0, -26, "627688", 9), (-12, -21, "8494a0", 26),
                               (-14, -16, "d1b786", 28)]:
        rows.append(draw(color, width, project((0, a, target)), project((0, b, target))))
    faces = []

    def block(point, center, radius, levels, color):
        rings = [[at(point(center+i*radius, h, j*2)) for i, j in
                  [(-1, -1), (1, -1), (1, 1), (-1, 1)]] for h in levels]
        def face(vertices, light):
            shade = "".join(f"{min(255, round(c*light)):02x}" for c in color)
            depth = sum(v[2] for v in vertices)/4
            faces.append((depth, draw(shade, 0, *vertices)+draw(INK, 1, *vertices, vertices[0])))
        face(rings[0], 1.15)
        face(rings[-1], .56)
        for a, b in zip(rings, rings[1:]):
            for i, light in enumerate((.77, .93, 1, .66)):
                face([a[i-1], a[i], b[i], b[i-1]], light)

    for i, (foot, sole) in enumerate(feet):
        block(foot, 0, 2, [0, 4, 6, 8, 12], (118, 159, 195) if i == 0 else (84, 192, 178))
        if abs(add(root, sole)[1]) < .01:
            a, b, _ = at(sole)
            color = MINT if i else GOLD
            rows.append(draw(color, 5, (a-14, b+2), (a+14, b+2)))
    block(torso(neck, p["hips"][0], p["chest"]), 0, 4, [0, 6, 8, 10, 12], (166, 189, 209))
    head = limb(neck, p["head"])
    block(lambda i, j, k: head(i, j, 2*k), 0, 4, [-8, 0], (221, 221, 205))
    for sign, suffix in [(-1, "_r"), (1, "_l")]:
        shoulder = add(neck, apply(p["chest"], (5*sign, 2, 0)))
        arm = limb(shoulder, p["arm"+suffix], 4, bend(p["elbow"+suffix]))
        if sign < 0:
            assert dist(arm(-1, 9, 0), steel(0)) < .001
        block(arm, sign, 2, [-2, 2, 4, 6, 10], (242, 174, 100) if sign < 0 else (92, 183, 173))
    rows.extend(item for _, item in sorted(faces))
    # Trace steel over the figure so that the rear view never loses the edge.
    grip, guard, tip = [at(steel(d)) for d in (0, .2, .9)]
    color = LIVE if 11.2 <= t < 13 else GOLD
    dx, dy = sub(tip, grip)[:2]
    length = dist(grip[:2], tip[:2])
    cross = (-dy*11/length, dx*11/length)
    rows.extend([draw(INK, 10, grip, tip), draw(WHITE, 4, grip, tip),
                 draw(WHITE, 4, sub(guard, cross), add(guard, cross)),
                 draw(color, 6, guard, tip), draw(WHITE, 9, grip, grip),
                 draw(color, 10, tip, tip)])
    return "".join(rows)


def sheet(side, mirror):
    view = "SIDE" if side else "REAR"
    hand = "RIGHT" if mirror == 1 else "LEFT"
    rows = [rect(0, 0, WIDTH, HEIGHT, INK),
            label(20, 40, 24, WHITE, f"V1    /    WRATH   →   MIDDLE      ·      {view}     /     {hand} HAND"),
            label(925, 38, 18, GOLD, "EDGE   0.20–0.90"),
            label(1135, 38, 18, LIVE, "LIVE   11.2 ≤ t < 13"),
            label(1370, 38, 18, WHITE, "White grip   /   fixed post 1.75 blocks   /   floor bars at contact")]
    for col, (name, scale) in enumerate([("FULL", 1), ("HALF", .5), ("DENIED", 0)]):
        x = M+2*W*col
        rows.append(label(x+15, 82, 22, WHITE, f"{name}    /    {scale*.6:.2f} blocks"))
        for air in (False, True):
            u = x+air*W
            rows.append(label(u+15, 118, 18, MINT if air else GOLD, "B    AIR TUCK" if air else "A    GROUND"))
            for i, (t, *_) in enumerate(KEYS):
                rows.append(panel(u, TOP+i*H, side, mirror, t, scale, air))

    def swap(s):
        if mirror == 1:
            return s
        return s.translate(str.maketrans({"R": "L", "L": "R"})) if len(s) == 1 else (
            s.replace("left", "@").replace("right", "left").replace("@", "right")
            .replace("Right", "#").replace("Left", "Right").replace("#", "Left"))

    def direction(angle):
        return f"{abs(round(angle))}°"+swap("R" if angle > 0 else "L")

    for i, (t, beat, edge, plant, tuck) in enumerate(KEYS):
        y = TOP+i*H
        rows.extend([label(16, y+42, 29, WHITE, f"t {t}"),
                     label(16, y+74, 20, LIVE if t == 12 else WHITE, beat),
                     label(16, y+114, 16, GOLD, "A  "+swap(plant)),
                     label(16, y+143, 16, MINT, "B  "+swap(tuck)),
                     label(16, y+187, 17, WHITE, "Hips   "+direction(curve(t, BODY)[3])),
                     label(16, y+216, 17, WHITE, "Chest   "+direction(curve(t+.5, BODY)[4])),
                     label(16, y+259, 16, GOLD, swap(edge))])
    return "".join(rows)+"\n"


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        source = Path(folder)/"Paint.java"
        source.write_text(PAINTER.replace("WIDTH", str(WIDTH)).replace("HEIGHT", str(HEIGHT)))
        pages = {OUT/f"return_{view}_{hand}.png": sheet(view == "side", sign)
                 for view in ("side", "rear") for hand, sign in (("right", 1), ("left", -1))}
        subprocess.run(["java", "-Djava.awt.headless=true", source, *pages],
                       input="".join(pages.values()), text=True, check=True)
