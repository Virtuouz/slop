"""Wrath into middle. Run with Python 3 and a JDK from the repository root."""
from functools import lru_cache
from math import asin, atan2, cos, degrees, dist, pi, sin
from pathlib import Path
import subprocess
import tempfile

import throw
from study_notes import Notes
from bake import X, Y, Z, apply, curve, leg, rot
from sword import BLOCK, carried, pose

notes = Notes()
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


# Hips turn, chest turn, forward lean, bank, hip height, forward, left, head nod.
# Each line runs from the drive through the brake. The start and finish are shared.
STANCES = {
    (1, False): [(-24,-51,13,8,10,0,-1,4), (6,-17,25,1,8.6,1,0,10),
                 (26,20,32,-8,8,2,1,12), (36,40,20,-8,8.5,2,1,6)],
    (.5, False): [(-32,-55,10,6,10,0,-1,3), (19,-7,19,0,9,1,0,6),
                  (46,33,22,-7,8.5,1,1,8), (56,51,12,-6,9,1,1,3)],
    (0, False): [(-18,-43,16,8,9,0,-1,6), (3,-20,22,0,8,0,0,9),
                 (20,18,25,-10,7.2,1,1.5,12), (29,37,16,-9,7.5,1,1.5,7)],
    (1, True): [(-36,-60,26,11,10,-1,0,18), (-8,-27,33,6,10,0,0,20),
                (22,16,17,-4,10.5,1,0,5), (34,39,29,-10,7.6,2,1,14)],
    (.5, True): [(-40,-61,24,11,10,-1,0,16), (8,-14,29,5,10,0,0,18),
                 (43,32,11,-6,11,0,0,3), (51,48,22,-9,8,1,1,11)],
    (0, True): [(-28,-53,29,11,10,-1,0,20), (-12,-28,36,4,10,0,0,22),
                (14,12,14,-9,10,0,1,5), (25,33,25,-11,7.2,1,1.5,14)]
}


@lru_cache(None)
def weapon(t):
    hand, turn = throw.held(t-throw.FROM)

    def steel(length, edge=0, flat=0):
        x, y, z = add(hand, apply(turn, (flat, edge, length)))
        return x*BLOCK, -y*BLOCK, -z*BLOCK
    return steel


@lru_cache(None)
def upper(t, scale, air):
    keys = [(-40,-56,17,-5,8.8,1,0,8), *STANCES[scale, air], (34,48,-4,4,11,0,-1,-4)]
    yaw, heading, lean, bank, height, ahead, left, nod = keys[[k[0] for k in KEYS].index(t)]
    p = pose(t)
    pelvis = Y(yaw)
    p["hips"] = (pelvis, None)
    p["head"] = rot(Y(heading*.18), X(nod))
    chest = p["chest"] = rot(Y(heading), X(lean), Z(bank))
    p["arm_l"] = rot(Y(heading), X(lean), Y(-heading), p["arm_l"])
    steel = weapon(t)
    offset = sub(torso((0, 0, 0), pelvis, chest)(0, 12, 0), apply(chest, (-5, 2, 0)))
    # Work backwards from the fixed fist. Fit the elbow and shoulder to the
    # desired weight shift, leaving a little give in the pelvis, none in the blade.
    def fit(v):
        a, b, c, fold = v
        arm = rot(X(a), Y(b), Z(c), p["arm_r"])
        fore = limb((0, 0, 0), arm, 4, -fold*pi/180)
        fist = fore(-1, 9, 0)
        elbow = fore(-1, 4, 0)
        along = sum(i*j for i, j in zip(sub(fist, elbow), sub(steel(.9), steel(0))))
        tilt = abs(degrees(asin(along/dist(elbow, fist)/(.9*BLOCK))))
        shoulder = sub(steel(0), fist)
        hips = add(shoulder, offset)
        score = dist(hips, (left, -height, -ahead))**2 + .1*max(0, tilt-24)**2
        score += 2*max(0, elbow[0]+.3)**2 + max(0, -elbow[1])**2
        score += .00009*sum((i-j)**2 for i, j in zip(v, start))
        return score, arm, shoulder, hips, tilt

    start = [0, 0, 0, -degrees(bend(p["elbow_r"]))]
    def solve(v):
        for step in (20, 10, 5, 2, 1, .5):
            for _ in range(6):
                last = v
                for i in range(4):
                    choices = [v[:i]+[v[i]+d]+v[i+1:] for d in (0, step, -step)]
                    v = min((w for w in choices if 10 <= w[3] <= 146), key=lambda w: fit(w)[0])
                if v == last:
                    break
        return v

    v = min(map(solve, [start, [30, 0, 30, 115], [30, -60, -25, 115], [60, 60, 0, 125]]),
            key=lambda w: fit(w)[0])
    _, arm, shoulder, hips, tilt = fit(v)
    notes.check(tilt <= 28, "wrist tilt", t, tilt)
    p["arm_r"], p["elbow_r"] = arm, X(-v[3])
    neck = sub(shoulder, apply(chest, (-5, 2, 0)))
    return p, steel, neck, hips, yaw, heading, lean


def position(t, scale, air):
    travel = (carried(t)-carried(8))*scale
    height, = curve(t, [(8, 0), (9.5, 5), (10.8, 7), (12, 3), (13, 0)]) if air else (0,)
    return 0, -height, -travel


@lru_cache(None)
def legs(t, scale, air):
    hips, yaw = upper(t, scale, air)[3:5]
    root = position(t, scale, air)
    travel = -root[2]
    reach = scale*.6*BLOCK
    catch = reach+5+1.6*scale
    left = curve(t, [(8, -5, 0), (9.5, 3+reach*.45, 2), (10.8, catch, 0)])
    right = (1.9, 0)
    if air:
        left = curve(t, [(8, -5, 0), (9.5, travel+4, 4), (10.8, reach+4, 4),
                         (12, catch, 0), (13, catch, 0)])
        right = curve(t, [(8, 3.4, 0), (9.5, travel-3, 4),
                          (10.8, reach-3, 3.5), (12, reach-5, 3), (13, reach-4, 1), (17, reach-3, 0)])
    elif t >= 12 and scale == 0:
        right = (-2, 1 if t == 12 else 0)
    if t == 17:
        right = (reach-3, 0)
    feet = []
    for side, (forward, lift) in zip((-1, 1), (right, left)):
        width = 4.2 if side < 0 or t < 10.8 else 5.2
        target = (side*width, -lift, travel-forward)
        start = add(hips, apply(Y(yaw), (side*1.9, 0, 0)))
        # Keep the knees tracking the feet as the pelvis turns.
        facing = yaw*.35
        pivot = sub(start, apply(Y(facing), (side*1.9, 0, 0)))
        anchored = not air and not lift and ((side < 0 and t <= 10.8) or (side > 0 and t >= 10.8))
        heel = add(target, (0, 0, 1.5))
        for _ in range(16 if anchored else 1):
            thigh, knee = leg((pivot[0], -pivot[1], pivot[2]), facing, (target[0], lift, target[2]), side)
            foot = limb(start, thigh, 6, bend(knee))
            dx, _, dz = sub(heel, foot(0, 12, 2))
            target = add(target, (dx, 0, dz))
        if anchored:
            notes.check(abs(dx)+abs(dz) < .01, "plant drift", t, scale, side, dx, dz)
        sole = max((foot(x, 12, z) for x in (-2, 2) for z in (-2, 2)), key=lambda v: v[1])
        notes.check(abs(sole[1]+lift) < .01, "plant height", t, scale, air, side, sole[1], lift, hips)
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
W, H, M, TOP = 410, 438, 0, 114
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
    p, steel, neck, hips, yaw, heading, lean = upper(t, scale, air)
    camera = rot(X(-14), Y(93 if side else 13))

    def project(v):
        i, j, depth = apply(camera, v)
        return x+W/2-mirror*8*(i+(10 if side else 4)), y+338+8*j, depth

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
    rows.append(draw(WHITE, 2, project((-11, 0, 0)), project((11, 0, 0))))
    trace = [project(add(position(u, scale, air), weapon(u)(.9))) for u in (8+i/16 for i in range(145))]
    rows.append(draw("9daab9", 2, *trace))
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
    # Keep the hidden part of the arc visible across the torso.
    rows.append(draw("96a6b7", 1, *trace))
    # The flat faces along X. Pick the leading side of the double edge from tip velocity.
    velocity = sub(weapon(t+.01)(.9), weapon(t-.01)(.9))
    direction = sub(steel(.9, 1), steel(.9))
    lead = 1 if sum(i*j for i, j in zip(velocity, direction)) > 0 else -1

    def blade(z, w=0, depth=0):
        return at(steel(z, lead*w, depth))

    tip = blade(.9)
    rows.extend([draw(INK, 14, blade(-.16), blade(.18)),
                 draw("985634", 9, blade(-.16), blade(.18)),
                 draw(GOLD, 13, blade(-.16), blade(-.16)),
                 draw(INK, 11, blade(.16, -.16), blade(.16, .16)),
                 draw(GOLD, 7, blade(.16, -.16), blade(.16, .16))])
    for sign, color in ((-1, "a5bed4"), (1, WHITE)):
        edge = [blade(.18, sign*.056), blade(.75, sign*.045), tip]
        outline = [blade(.18, 0, .024), *edge]
        rows.extend([draw(INK, 6, *edge), draw(color, 0, *outline), draw(color, 3, *edge)])
    rows.append(draw("627688", 2, blade(.18, 0, .024), tip))
    rows.append(draw(LIVE if 11.2 <= t < 13 else GOLD, 4, blade(.2, .056), blade(.75, .045), tip))
    rows.append(draw(WHITE, 7, blade(0), blade(0)))

    def angle(a):
        return f"{abs(round(a))}°"+("R" if a*mirror > 0 else "L")

    start = x+36 if mirror > 0 else x+W-36
    end = start+mirror*round(-root[2]*8)
    rows.extend([draw(WHITE, 2, (start, y+377), (start, y+393)),
                 draw(MINT, 5, (start, y+385), (end, y+385)),
                 draw(MINT, 9, (end, y+385), (end, y+385)),
                 label(x+(135 if mirror > 0 else 25), y+391, 16, WHITE, f"{-root[2]/BLOCK:.2f} m   /   post {1.75+root[2]/BLOCK:.2f} m"),
                 label(x+20, y+420, 16, WHITE, f"Hip {angle(yaw)}    Chest {angle(heading)}    Lean {lean}°")])
    if air:
        clearance = -max(sole[1]+root[1] for _, sole in feet)/BLOCK
        rows.append(label(x+15, y+25, 15, MINT, f"Feet +{abs(clearance):.2f} m"))
    return "".join(rows)


def sheet(side, mirror):
    view = "SIDE" if side else "REAR"
    hand = "RIGHT" if mirror == 1 else "LEFT"
    rows = [rect(0, 0, WIDTH, HEIGHT, INK),
            label(20, 36, 24, WHITE, f"V1    /    WRATH   →   MIDDLE      ·      {view}     /     {hand} HAND"),
            label(910, 35, 18, GOLD, "EDGE   0.20–0.90"),
            label(1135, 35, 18, LIVE, "LIVE   11.2 ≤ t < 13"),
            label(1380, 35, 18, WHITE, "Grey tip path   /   white start line   /   green travel   /   1 m = 1 block")]

    def swap(s):
        if mirror == 1:
            return s
        return (s.replace("left", "@").replace("right", "left").replace("@", "right")
                .replace("Right", "#").replace("Left", "Right").replace("#", "Left"))

    for col, (t, beat, edge, plant, tuck) in enumerate(KEYS):
        x = col*W
        rows.extend([label(x+14, 74, 21, WHITE, f"t {t}    {beat}"),
                     label(x+14, 100, 17, GOLD, swap(edge))])
        for row, (scale, air) in enumerate(STANCES):
            if row and col in (0, 5):
                continue
            y = TOP+row*H
            rows.append(panel(x, y, side, mirror, t, scale, air))
            rows.append(label(x+W-172, y+25, 16, MINT if air else GOLD, swap(tuck if air else plant)))
    for row, (scale, air) in enumerate(STANCES):
        y = TOP+row*H
        name = {1:"FULL", .5:"HALF", 0:"DENIED"}[scale]
        mode = "AIR" if air else "GROUND"
        if not row:
            rows.append(label(16, y+26, 17, WHITE, "FULL   /   GROUND"))
            continue
        rows.extend([label(40, y+174, 26, WHITE, f"{name}   /   {mode}"),
                     label(40, y+219, 22, MINT, f"{scale*.6:.2f} blocks"),
                     label(40, y+263, 18, GOLD, swap({1:"Extend the rear leg", .5:"Turn through the hips",
                           0:"Drop onto the left thigh"}[scale])),
                     label(5*W+32, y+204, 22, WHITE, f"{name}   /   {mode}"),
                     label(5*W+32, y+242, 18, MINT if air else GOLD,
                           swap("Left knee takes the landing" if air else
                                "Release the right heel" if not scale else "Left foot checks the turn"))])
    return "".join(rows)+"\n"


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=OUT) as folder:
        source = Path(folder)/"Paint.java"
        source.write_text(PAINTER.replace("WIDTH", str(WIDTH)).replace("HEIGHT", str(HEIGHT)))
        pages = {}
        for view in ("side", "rear"):
            for hand, sign in (("right", 1), ("left", -1)):
                path = OUT/f"return_{view}_{hand}.png"
                pages[path] = sheet(view == "side", sign)
                notes.save(path)
        subprocess.run(["java", "-Djava.awt.headless=true", source, *pages],
                       input="".join(pages.values()), text=True, check=True)
