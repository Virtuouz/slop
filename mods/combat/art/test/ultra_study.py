"""Ultra light four. Run with Python 3, libgd and DejaVu Sans. Writes only review art."""
from ctypes import CDLL, c_char_p, c_double, c_int, c_void_p, string_at, byref
from math import asin, cos, degrees, dist, hypot, radians, sin
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Y, apply, leg, rot

OUT = Path(__file__).resolve().parents[4]/"build/review"
# Model pixels, forward and up. Land the left boot and bring the right after it.
# Tick, hips (forward, height, yaw), chest yaw and lean, rear and lead sole (forward, lift),
# right fist from neck (left, up, forward), elevation, yaw left, spacing.
KEYS = [
    (0,    0,10, 12, 12,  7, -3,0,  4,0, -4.5,-3, 3.5, 149,50,4.5),
    (2,   -1, 9, 14, 14,  4, -3,0,  4,0, -5, 0, 5, 122,75,5.5),
    (6,    1,11, 10, 14, -5, -3,0,  8,3, -2.5, 3, 5.5, 100, 8,5.5),
    (8.5,  5,9.4,  3, 12,  7, -3,0, 14,0, -1.5, 2.5, 5.5,  79,  0,5.5),
    (9,    6, 9,  0,   0, 23, -3,0, 14,0, -.5,-1.16, 6.57, 43,  2,5.5),
    (10,   7, 8, -6, -19, 36, -3,0, 14,0, -.51,-6.61, 6.2,  4,  6,5),
    (11,   8, 7,-10, -36, 44, -2,1, 14,0, .96,-6.98, 5.57,-12,  8,5),
    (22,  11, 9,-14, -34, 54,  6,0, 14,0, .71,-7.35, 3.73, -8, 37,4.5),
    (37.5,10,10,-18, -44, 46,  6,0, 14,0, 2.01,-7.13, 2.8,  3, 60,4.5),
]


def add(a, b, k=1):
    return tuple(x+k*y for x, y in zip(a, b))


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def unit(a):
    return tuple(x/hypot(*a) for x in a)


def cross(a, b):
    return tuple(a[i-2]*b[i-1]-a[i-1]*b[i-2] for i in range(3))


def bend(y, joint, angle):
    """Bend.move along the centre of a limb, including the four-pixel curved section."""
    start = joint-2
    if y <= start or not angle:
        return 0, y, 0
    arc = min(4, y-start)*angle/4
    tail = max(0, y-start-4)
    return (0, start+4*sin(arc)/angle+tail*cos(arc), 4*(1-cos(arc))/angle+tail*sin(arc))


def arm(shoulder, fist, axis, side):
    """Invert the nine-pixel arm, including the one-pixel offset to the fist centre."""
    delta = add(fist, shoulder, -1)
    reach = hypot(*delta)
    forward = unit(delta)
    lo, hi = 0, 2.65
    for _ in range(24):
        fold = (lo+hi)/2
        _, y, z = bend(9, 4, fold)
        if hypot(1, y, z) > reach:
            lo = fold
        else:
            hi = fold
    assert abs(hypot(1, y, z)-reach) < .001, (side, reach)
    pole = (side, .6, .5)
    out = unit(add(pole, forward, -dot(pole, forward)))
    around = cross(forward, out)

    def plane(i):
        a = radians(i)
        back = add(tuple(cos(a)*v for v in out), around, sin(a))
        normal = cross(forward, back)
        along = add(tuple(hypot(y, z)/reach*v for v in forward), normal, -side/reach)
        upper = add(along, back, z/y)
        # Rotate the upper direction through the bend toward the fist.
        down = unit(upper)
        inward = unit(cross(down, cross(along, back)))
        wrist = add(tuple(cos(fold)*v for v in down), inward, sin(fold))
        error = abs(degrees(asin(dot(axis, wrist))))
        return max(0, error-25)**2+i*i*.0006, error, down, inward

    _, error, down, inward = min(plane(i) for i in range(-110, 111, 2))

    def point(y):
        _, a, b = bend(y, 4, fold)
        return add(add(shoulder, down, a), inward, b)

    assert dist(add(point(9), cross(inward, down), side), fist) < .001
    return [point(y) for y in (0, 2, 3, 4, 5, 6)] + [fist], error


def pose(key):
    t, z, h, yaw, turn, lean, r, up, l, lift, x, y, f, angle, aside, gap = key
    hips = (0, -h, -z)
    chest = rot(Y(turn), X(lean))
    neck = add(hips, apply(chest, bend(12, 8, -radians(lean))), -1)
    grip = add(neck, (x, -y, -f))
    axis = apply(rot(Y(-aside), X(-angle)), (0, 0, -1))
    arms, legs = [], []
    for side, foot, height in ((-1, r, up), (1, l, lift)):
        shoulder = add(neck, apply(chest, (side*5, 2, 0)))
        fist = grip if side < 0 else add(grip, axis, -gap)
        arms.append(arm(shoulder, fist, axis, side))
        elbow = add(arms[-1][0][3], neck, -1)
        assert side*apply(Y(-turn), elbow)[0] > 0
        root = add(hips, apply(Y(yaw), (side*1.9, 0, 0)))
        thigh, knee = leg((0, h, -z), yaw, (side*3, height, -foot), side)
        k = 2*asin(knee[0])
        points = [add(root, apply(thigh, bend(i, 6, k))) for i in (0, 4, 5, 6, 7, 8, 12)]
        shin = rot(thigh, knee)
        edge = 2*sum(abs(apply(shin, v)[1]) for v in ((1,0,0), (0,0,1)))
        legs.append((points, points[-1][1]+edge+height))
    return hips, neck, arms, legs, grip, axis

# Fast antialiased polygons and type without a Python imaging package.
gd = CDLL("libgd.so.3")
gd.gdImageCreateTrueColor.restype = gd.gdImagePngPtr.restype = c_void_p
gd.gdImageStringFT.restype = c_char_p
INK, PAPER, LINE = 0x172636, 0xF8F4EC, 0xCABFAB
GOLD, SEA, HOT = 0xF4AC46, 0x259F9F, 0xE73520


class Sheet:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.im = c_void_p(gd.gdImageCreateTrueColor(2*w, 2*h))
        self.box(0, 0, w, h, PAPER)

    def box(self, x, y, w, h, color):
        gd.gdImageFilledRectangle(self.im, round(2*x), round(2*y), round(2*(x+w)), round(2*(y+h)), color)

    def poly(self, color, *pts):
        data = (c_int*(2*len(pts)))(*(round(2*v) for p in pts for v in p))
        gd.gdImageFilledPolygon(self.im, data, len(pts), color)

    def line(self, color, a, b, width):
        x, y = unit(add(b, a, -1))
        d = (-y*width/2, x*width/2)
        self.poly(color, add(a,d), add(b,d), add(b,d,-1), add(a,d,-1))

    def label(self, x, y, size, text, color=INK):
        err = gd.gdImageStringFT(self.im, None, color, b"/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", c_double(1.5*size),
                                 c_double(0), 2*x, 2*y, text.encode())
        if err:
            raise ValueError(err)

    def save(self, name):
        w, h = self.w, self.h
        final = c_void_p(gd.gdImageCreateTrueColor(w,h))
        gd.gdImageCopyResampled(final, self.im, 0,0,0,0,w,h,2*w,2*h)
        size = c_int()
        data = c_void_p(gd.gdImagePngPtr(final, byref(size)))
        (OUT/name).write_bytes(string_at(data, size.value))
        gd.gdFree(data)
        gd.gdImageDestroy(final)
        gd.gdImageDestroy(self.im)


def draw(s, key, x, floor, scale):
    hips, neck, arms, legs, grip, axis = pose(key)
    t = key[0]
    live = 9 <= t <= 11

    def screen(p):
        return x-scale*p[2], floor+scale*p[1]

    def limb(points, width, color):
        path = list(map(screen, points))
        for a,b in zip(path, path[1:]):
            if dist(a,b) > .01:
                s.line(color, a, b, width*scale)
        for a,b in path[:-1]:
            d = round(width*scale*2)
            gd.gdImageFilledEllipse(s.im, round(2*a), round(2*b), d, d, color)

    # A pale practice post on the same mark in every panel.
    p = x+45*scale
    s.box(p-2*scale, floor-30*scale, 4*scale, 30*scale, 0xDECFB8)
    for h in (8, 16, 24):
        s.box(p-3*scale, floor-h*scale, 6*scale, 2, 0xB69B79)
    s.box(p-4*scale, floor-2*scale, 8*scale, 2*scale, 0xC4AC8D)
    for i in (1,0):
        pts, error = legs[i]
        assert abs(error) < .001
        color = 0x72889A if i else 0x31465D
        limb(pts, 4, color)
        foot = key[6+2*i]
        base = floor-scale*key[7+2*i]
        s.box(x+(foot-2)*scale, base-3*scale, 4*scale, 3*scale, color)
        s.box(x+(foot-2)*scale, base-scale, 4*scale, scale, INK)
        if not key[7+2*i] and i == int(8.5 <= t < 37.5):
            s.box(x+(foot-2.6)*scale, floor, 5.2*scale, 4, 0xCC7521)

    def sleeve(i):
        pts, error = arms[i]
        assert error <= 28
        limb(pts, 4, 0x487581 if i else 0x405F7B)
        limb(pts[-2:], 3.5, 0x135758 if i else 0x243A52)

    sleeve(1)
    # Keep the belt over both hip joints and the raised shoulder under the chin.
    waist = add(hips, (0,-3,0))
    limb([hips, waist, neck], 5, INK)
    s.box(screen(hips)[0]-3*scale, screen(hips)[1]-scale, 6*scale, 2*scale, 0xAE6536)
    a,b = screen(neck)
    s.box(a-4*scale, b-8*scale, 8*scale, 8*scale, INK)
    s.box(a+scale, b-5*scale, 3*scale, scale, GOLD)
    sleeve(0)

    # Both sockets and the sharpened bevel use the same rigid frame.
    tip = add(grip, axis, 36)
    assert tip[1] < 0
    pommel = add(grip, axis, -7.7)
    assert apply(rot(X(-key[5]), Y(-key[4])), add(pommel, neck, -1))[2] < -2.5
    base, end = screen(grip), screen(tip)
    dx,dy = unit(add(end, base, -1))

    def steel(u, v=0):
        return add(screen(add(grip, axis, u)), (-dy, dx), v*scale)

    s.line(INK, steel(-7.7), steel(3), 1.4*scale)
    s.line(0xA97840, steel(2.5,-4.5), steel(2.5,4.5), scale)
    s.poly(INK, steel(3,-2), steel(26,-2.2), end, steel(30,3), steel(5,2), steel(3,3))
    s.poly(0x859CB0, steel(4,-1.5), steel(26,-1.7), steel(34), steel(5,.3))
    s.poly(HOT if live else 0xBB7855, steel(6,1.3), steel(30,2), end, steel(30,3), steel(6,2))
    for i, u in ((1,-key[-1]), (0,0)):
        assert dist(arms[i][0][-1], add(grip, axis, u)) < .001
        for radius, color in ((2, INK), (1.65, SEA if i else GOLD)):
            s.poly(color, *(steel(u+j*radius, k*radius) for j,k in ((1,1),(-1,1),(-1,-1),(1,-1))))


LABELS = [
    ("Spin exit", "Right foot takes the turn. Hips low, chest wound.", "Edge trails high on the right."),
    ("Lift", "Right knee folds. Hips sit back, chest rises.", "Pommel lifts as the left hand slides down."),
    ("Lock", "Right foot drives. Hips turn, chest follows.", "Edge above the brow. Aim holds from here."),
    ("Plant", "Left heel lands. Hips lead the chest forward.", "Pull the pommel in. Tip still overhead."),
    ("Release", "Left leg braces. Hips square, chest pitches.", "Edge falls from high right. Queue the fifth."),
    ("Drop", "Left knee gives. Hips sink, chest folds.", "Edge crosses the post at the old check."),
    ("Brake", "Left loaded. Rear foot lifts, chest follows hips.", "Edge clears left of the boot. Last live tick."),
    ("Catch", "Left bears weight. Right steps under the hips.", "Chest follows. Carry the edge low left."),
    ("Into five", "Right foot reloads. Hips back, chest coiled.", "Point wraps left for the next sweep."),
]


def sheet(compare):
    w = 1740
    s = Sheet(w, 1740)
    s.box(0,0,w,132,INK)
    s.label(30,53,36,"ULTRA   /   Fourth light     •     "+("Grip comparison" if compare else "Down the seam"),PAPER)
    s.label(32,99,18,"SIDE    /    0.8 speed     •     36 px grip to tip     •     0.6 block step plan     •     Post at 45 px",0xC7D6DF)
    for x, color, label in ((1040,GOLD,"Right"),(1180,SEA,"Left"),(1310,HOT,"Live edge   9–11")):
        s.box(x,46,24,24,color)
        s.label(x+37,66,21,label,PAPER)
    s.label(1040,102,18,"Gold underfoot marks the load",GOLD)
    for i,index in enumerate((2,5,7) if compare else range(9)):
        row = i if compare else i//3
        y = 132+536*row
        for col in (range(2) if compare else [i%3]):
            width = 870 if compare else 580
            x = width*col
            key = KEYS[index]
            if compare and col:
                key = key[:12]+(5 if index == 2 else key[12],)+key[13:-1]+(5.5 if index == 7 else 6,)
            t = key[0]
            title, body, blade = LABELS[index]
            s.box(x,y,1,536,LINE)
            s.box(x,y,width,1,LINE)
            s.box(x+20,y+439,width-40,2,LINE)
            title = f"T {t:g}    {title}"
            if compare:
                title += f"    /    {'B' if col else 'A'}    {key[-1]:g} px apart"
            s.label(x+24,y+37,23,title,HOT if 9<=t<=11 else INK)
            s.label(x+24,y+481,17,body)
            s.label(x+24,y+510,17,blade,0x8C472D)
            scale = 6.25 if not compare or index == 2 else 10
            if compare:
                # Unroll the shaft at the same scale in each panel to show the slide.
                a, b = x+580, y+99
                s.box(a-150,b-4,205,8,INK)
                s.box(a+42,b-39,8,78,0xA97840)
                for d, color in ((0,GOLD),(-key[-1],SEA)):
                    s.box(a+d*19-36,b-36,72,72,INK)
                    s.box(a+d*19-32,b-32,64,64,color)
                s.label(a-150,b+70,16,"Pommel             Guard")
            draw(s,key,x+(220 if compare else 159),y+439,scale)
    s.save("ultra_grips.png" if compare else "ultra_side.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    sheet(False)
    sheet(True)
