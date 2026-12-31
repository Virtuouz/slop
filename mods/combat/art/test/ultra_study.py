"""Ultra light four. Run with Python 3, libgd and DejaVu Sans. Writes only review art."""
from ctypes import CDLL, c_char_p, c_double, c_int, c_void_p, string_at, byref
from math import asin, cos, degrees, dist, hypot, radians, sin
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from study_notes import Notes
from bake import X, Y, apply, curve, leg, rot

notes = Notes()

OUT = Path(__file__).resolve().parents[4]/"build/review"
# Model pixels, forward and up. Land the left boot and bring the right after it.
# Tick, hips (forward, height, yaw), chest yaw and lean, rear and lead sole (forward, lift),
# right fist from neck (left, up, forward), elevation, yaw left, spacing.
KEYS = [
    (0,    0,11.9, 12, 12,  7, -3,0,  4,0, -4.5,-3, 4, 149,55,4.5),
    (2,   -1,11.2, 14, 14,  4, -3,0,  4,0, -4, 0, 4.5, 122,55,5.5),
    (6,    0,12.52, 10, 14, -5, -3,0,  5,1, -2.5, 3, 5.5, 100, 8,5.5),
    (8.5,  5,9.4,  3, 12,  7, -3,0, 14,0, -1.5, 2.5, 5.5,  79,  0,5.5),
    (9,    6, 9,  0,   0, 23, -3,0, 14,0, -.5,-1.16, 6.57, 43,  2,5.5),
    (10,   7, 8, -6, -19, 36, -3,0, 14,0, -.51,-6.61, 6.2,  4,  6,5),
    (11,   8, 7,-10, -36, 44, -2,1, 14,0, .96,-6.98, 5.57,-12,  8,5),
    (22,  11, 9.8,-14, -34, 54,  6,0, 14,0, .71,-7.35, 3.73, -8, 37,4.5),
    (37.5,10,11.6,-18, -44, 46,  6,0, 14,0, 2.01,-7.13, 2.8,  3, 60,4.5),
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
    notes.check(abs(hypot(1, y, z)-reach) < .001, "arm reach", side, reach)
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

    notes.check(dist(add(point(9), cross(inward, down), side), fist) < .001, "fist off target", side, fist)
    notes.check(error <= 28, "wrist tilt", side, error)
    # The shoulder pivot is two pixels down the sleeve. The box extends to y=10.
    def ring(y):
        angle = fold*max(0, min(1, (y-2)/4))
        depth = add(tuple(cos(angle)*v for v in inward), down, -sin(angle))
        center = add(point(y), cross(inward, down), side)
        return corners(center, cross(inward, down), depth)

    return [point(0), point(4), fist], ring, fold


def corners(center, width, depth, half=2):
    return [add(add(center, width, x*half), depth, z*2)
            for x,z in ((-1,-1), (1,-1), (1,1), (-1,1))]


def box_limb(root, turn, joint, angle, half=2, twist=0):
    def ring(y):
        fraction = max(0, min(1, (y-joint+2)/4))
        frame = rot(turn, X(degrees(angle)*fraction), Y(twist*fraction))
        center = add(root, apply(turn, bend(y, joint, angle)))
        return corners(center, apply(frame, (1,0,0)), apply(frame, (0,0,1)), half)

    return ring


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
        elbow = add(arms[-1][0][1], neck, -1)
        notes.check(side*apply(Y(-turn), elbow)[0] > 0, "elbow across body", t, side)
        root = add(hips, apply(Y(yaw), (side*1.9, 0, 0)))
        thigh, knee = leg((0, h, -z), yaw, (side*3, height, -foot), side)
        k = 2*asin(knee[0])
        ring = box_limb(root, thigh, 6, k)
        notes.check(abs(max(p[1] for p in ring(12))+height) < .001, "foot height", t, side)
        legs.append(ring)
    torso = box_limb(neck, chest, 8, -radians(lean), 4, yaw-turn)
    return hips, neck, arms, legs, grip, axis, torso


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
        notes.save(OUT/name)
        gd.gdFree(data)
        gd.gdImageDestroy(final)
        gd.gdImageDestroy(self.im)


# #788 ultra/off/side, fa0d14a5a. Nearest trace sample to fourth damage + tick - 10.
# Forward and height in tenths of a model pixel from the player's feet.
# Time, neck, then right and left shoulder/elbow/fist/hip/knee/sole centre, then tip.
STOCK = [
    (105.932, (-29, 226),
     ((-56, 203), (-29, 224), (-31, 267), (-28, 107), (-20, 57), (-54, 11)),
     ((3, 209), (17, 177), (-9, 183), (-12, 107), (36, 72), (52, 17)), (-107, 556)),
    (107.948, (-40, 231),
     ((-57, 209), (-36, 241), (-42, 284), (-29, 113), (-25, 59), (-54, 8)),
     ((-15, 214), (2, 187), (-26, 198), (-17, 113), (34, 81), (56, 28)), (-97, 581)),
    (111.844, (-29, 232),
     ((-38, 211), (-19, 248), (-23, 294), (-13, 115), (-30, 60), (-60, 9)),
     ((-10, 215), (4, 194), (-28, 206), (-3, 115), (52, 92), (86, 44)), (-4, 599)),
    (114.42, (57, 182),
     ((51, 163), (54, 203), (30, 244), (32, 65), (-8, 32), (-66, 17)),
     ((50, 163), (76, 160), (86, 175), (32, 65), (88, 63), (92, 6)), (-165, 484)),
    (114.956, (78, 167),
     ((72, 150), (95, 183), (94, 229), (35, 58), (-8, 29), (-66, 18)),
     ((63, 150), (81, 127), (92, 141), (34, 58), (89, 59), (88, 1)), (99, 538)),
    (115.9, (89, 156),
     ((84, 142), (98, 104), (135, 100), (37, 56), (-9, 28), (-67, 18)),
     ((68, 142), (59, 108), (60, 91), (34, 56), (88, 52), (82, -4)), (442, 139)),
    (116.84, (91, 157),
     ((86, 143), (96, 104), (128, 86), (36, 59), (-9, 30), (-67, 18)),
     ((67, 143), (65, 107), (74, 84), (32, 59), (86, 48), (79, -8)), (437, 99)),
    (127.932, (54, 178),
     ((37, 161), (51, 123), (93, 100), (11, 68), (2, 28), (-52, 19)),
     ((50, 161), (40, 130), (55, 102), (14, 68), (71, 63), (66, 5)), (244, 95)),
    (143.436, (13, 169),
     ((-26, 152), (-29, 112), (0, 75), (-27, 59), (1, 43), (-43, 17)),
     ((37, 152), (70, 136), (111, 109), (-10, 59), (45, 60), (28, 10)), (-117, 138)),
]


def solid(s, project, ring, levels, colors):
    """Project all four corners, even at the toe and along the inside of a bend."""
    for start, end, color in zip(levels, levels[1:], colors):
        for j in range(start, end):
            a, b = [list(map(project, ring(y))) for y in (j, j+1)]
            s.poly(color, *a)
            for i in range(4):
                s.poly(color, a[i-1], a[i], b[i], b[i-1])
            s.poly(color, *b)


def dot_mark(s, p, radius, color):
    gd.gdImageFilledEllipse(s.im, round(2*p[0]), round(2*p[1]), round(4*radius), round(4*radius), color)


def arm_detail(s, x, y, arm, far):
    """Turn the arm's bend plane to the reader so the full sleeve is visible."""
    fold = arm[2]
    color = SEA if far else GOLD
    scale = 7
    q = X(degrees(fold)/2)
    ring = box_limb((0,0,0), q, 4, -fold)

    def screen(p):
        return x+scale*p[1], y+scale*p[2]

    sleeve(s, screen, ring, far)
    for i in (0,4,9):
        p = screen(apply(q, bend(i,4,-fold)))
        dot_mark(s, p, 5, PAPER)
        dot_mark(s, p, 3.5, color if i == 9 else INK)


def sleeve(s, screen, ring, far):
    colors = (0x173440,0x0D2432,0x215364,0x133140) if far else (0x6094BD,0x284861,0x45759D,0x243E58)
    solid(s, screen, ring, [-2,3,4,7,10], colors)


def paths(s, screen, poses):
    # Interpolate the grip and direction separately to keep the tip 36 pixels out.
    grip_keys = [(key[0], *p[4], *p[5]) for key,p in zip(KEYS, poses)]
    for slot, color in ((0, 0x00857F), (4, 0x7E8EA2)):
        keys = []
        for key, pose_at in zip(KEYS, poses):
            p = pose_at[slot]
            if slot == 4:
                p = add(p, pose_at[5], 36)
            keys.append((key[0], *screen(p)))
        for a,b in zip(keys, keys[1:]):
            before = a[1:]
            for j in range(1,33):
                tick = a[0]+(b[0]-a[0])*j/32
                if slot == 4:
                    point = curve(tick, grip_keys)
                    after = screen(add(point[:3], unit(point[3:]), 36))
                else:
                    after = curve(tick, keys)
                if dist(before, after) > .0001:
                    live = slot == 4 and 9 <= a[0] < 11
                    s.line(HOT if live else color, before, after, 2.4 if live else 1.8)
                before = after
        for t,u,v in keys:
            dot_mark(s, (u,v), 3, HOT if slot == 4 and 9 <= t <= 11 else color)


def draw(s, key, poses, index, x, floor, scale):
    hips, neck, arms, legs, grip, axis, torso = poses[index]
    t = key[0]
    live = 9 <= t <= 11

    def screen(p):
        return x-scale*p[2], floor+scale*p[1]

    p = x+45*scale
    s.box(p-2*scale, floor-30*scale, 4*scale, 30*scale, 0xDECFB8)
    for h in (8, 16, 24):
        s.box(p-3*scale, floor-h*scale, 6*scale, 2, 0xB69B79)
    s.box(p-4*scale, floor-2*scale, 8*scale, 2*scale, 0xC4AC8D)

    # Fill the seam between tilted thigh caps and the belt.
    for ring in legs:
        for a,b in zip(ring(0), torso(12)):
            s.poly(INK, screen(hips), screen(a), screen(b))
    for i in (1,0):
        colors = (0x344A61,0x203346,0x2B4052,INK) if i else (0x7892AE,0x46607B,0x57708B,0x233A50)
        solid(s, screen, legs[i], [0,5,6,11,12], colors)
        if i == int(8.5 <= t < 37.5):
            toe = max(legs[i](12), key=lambda p: p[1])
            s.box(screen(toe)[0]-15, floor, 30, 5, 0xD5781A)

    solid(s, screen, torso, [0,6,10,12], (0x30485C,INK,0xB26435))
    a,b = screen(neck)
    s.box(a-4*scale, b-8*scale, 8*scale, 8*scale, INK)
    s.box(a+scale, b-5*scale, 3*scale, scale, GOLD)
    # Show the far sleeve through the body. The insets separate overlapping arms.
    for i in (1,0):
        sleeve(s, screen, arms[i][1], i)

    tip = add(grip, axis, 36)
    notes.check(tip[1] < 0, "tip below floor", key[0])
    pommel = add(grip, axis, -7.7)
    notes.check(apply(rot(X(-key[5]), Y(-key[4])), add(pommel, neck, -1))[2] < -2.5, "pommel near neck", key[0])
    base, end = screen(grip), screen(tip)
    dx,dy = unit(add(end, base, -1))

    def steel(u, v=0):
        return add(screen(add(grip, axis, u)), (-dy, dx), v*scale)

    s.line(INK, steel(-7.7), steel(3), 1.4*scale)
    s.line(0xD9BD92, steel(-7.7), steel(3), .6*scale)
    s.line(0xA97840, steel(2.5,-4.5), steel(2.5,4.5), scale)
    s.poly(INK, steel(3,-2), steel(26,-2.2), end, steel(30,3), steel(5,2), steel(3,3))
    s.poly(0x859CB0, steel(4,-1.5), steel(26,-1.7), steel(34), steel(5,.3))
    s.poly(HOT if live else 0xBB7855, steel(6,1.3), steel(30,2), end, steel(30,3), steel(6,2))

    paths(s, screen, poses)
    for i in (1,0):
        shoulder, elbow, fist = map(screen, arms[i][0])
        color = SEA if i else GOLD
        for a,b in ((shoulder,elbow),(elbow,fist)):
            s.line(color,a,b,2)
        for p in (shoulder,elbow,fist):
            dot_mark(s,p,5,INK)
            dot_mark(s,p,3.5,color)
        dot_mark(s,fist,8,INK)
        dot_mark(s,fist,6,color)
    for p,color in ((screen(hips),0x00857F),(end,HOT if live else INK)):
        dot_mark(s,p,6,PAPER)
        dot_mark(s,p,4,color)
    return arms


def silhouettes(s, y):
    s.box(0,y,s.w,355,0xE8E2D7)
    s.label(28,y+37,24,"TODAY’S FOURTH LIGHT    /    #788   •   Side trace aligned to damage at tick 10")
    s.label(28,y+72,19,"Kept from today’s ultra     •     Quick release     /     Hips lead the chest     /     Changing grip     /     Long recovery",0x7F482E)
    for i, (time, neck, right, left, tip) in enumerate(STOCK):
        x = 240*i+72
        floor = y+303
        scale = 3.35

        def project(p):
            return x+p[0]*scale/10, floor-p[1]*scale/10

        s.box(x-58,floor,210,1,0xA99989)
        a,b = project(neck)
        s.box(a-4*scale,b-8*scale,8*scale,8*scale,INK)
        s.line(INK, (a,b), project(add(right[3],add(left[3],right[3],-1),.5)), 5*scale)
        for side in (right,left):
            for j in (0,1,3,4):
                u,v = project(side[j]),project(side[j+1])
                s.line(INK,u,v,4*scale)
                dot_mark(s,u,2*scale,INK)
            u,v = project(side[2])
            s.box(u-6,v-6,12,12,INK)
        start, end = project(right[2]), project(tip)
        f = unit(add(end,start,-1))
        w = (-f[1], f[0])
        guard = add(start,f,7)
        s.line(INK,add(start,f,-20),guard,4)
        s.line(INK,add(guard,w,12),add(guard,w,-12),3)
        s.poly(INK,add(guard,w,7),add(guard,w,-7),add(add(end,f,-12),w,-6),end,add(add(end,f,-12),w,7))
        s.label(x-25,floor+32,18,f"T {KEYS[i][0]:g}")


LABELS = [
    ("Spin exit", "Right foot takes the turn. Hips tall, chest wound.", "Edge trails high on the right."),
    ("Lift", "Right knee folds. Hips sit back, chest rises.", "Pommel lifts as the left hand slides down."),
    ("Lock", "Right toes drive. Hips rise, chest follows.", "Edge above the brow. Aim holds from here."),
    ("Plant", "Left heel lands. Hips lead the chest forward.", "Pull the pommel in. Tip still overhead."),
    ("Release", "Left leg braces. Hips square, chest pitches.", "Edge falls from high right. Queue the fifth."),
    ("Drop", "Left knee gives. Hips sink, chest folds.", "Edge crosses the post at the old check."),
    ("Brake", "Left loaded. Rear foot lifts, chest follows hips.", "Edge clears left of the boot. Last live tick."),
    ("Catch", "Left bears weight. Right steps under the hips.", "Chest follows. Carry the edge low left."),
    ("Into five", "Right foot reloads. Hips back, chest coiled.", "Point wraps left for the next sweep."),
]


def sheet(compare):
    w = 2160
    row_height = 690
    bottom = 134+3*row_height
    s = Sheet(w, bottom+(0 if compare else 355))
    s.box(0,0,w,134,INK)
    s.label(30,53,36,"ULTRA   /   Fourth light     •     "+("Grip comparison" if compare else "Down the seam"),PAPER)
    s.label(32,99,18,"SIDE    /    0.8 speed     •     36 px grip to tip     •     0.6 block step plan     •     Post at 45 px",0xC7D6DF)
    for x, color, label in ((1040,GOLD,"Right"),(1180,SEA,"Left"),(1310,HOT,"Live edge   9–11"),
                            (1600,0x95A6BB,"Tip path"),(1800,0x00857F,"Hip path")):
        s.box(x,40,24,24,color)
        s.label(x+37,60,21,label,PAPER)
    s.label(1040,102,18,"Gold underfoot marks the load     •     Insets show each arm in its bend plane",GOLD)
    wide = KEYS.copy()
    for i in (2,5,7):
        k = KEYS[i]
        wide[i] = k[:12]+(5 if i == 2 else k[12],)+k[13:-1]+(5.5 if i == 7 else 6,)
    variants = [[pose(k) for k in keys] for keys in (KEYS,wide)]
    for i,index in enumerate((2,5,7) if compare else range(9)):
        row = i if compare else i//3
        y = 134+row_height*row
        floor = y+592
        for col in (range(2) if compare else [i%3]):
            width = 1080 if compare else 720
            x = width*col
            option = col if compare else 0
            key = (KEYS,wide)[option][index]
            t = key[0]
            title, body, blade = LABELS[index]
            s.box(x,y,1,row_height,LINE)
            s.box(x,y,width,1,LINE)
            s.box(x+145,floor,width-165,2,LINE)
            title = f"T {t:g}    {title}"
            if compare:
                title += f"    /    {'B' if col else 'A'}    {key[-1]:g} px apart"
            s.label(x+24,y+40,25,title,HOT if 9<=t<=11 else INK)
            s.label(x+24,floor+42,19,body)
            s.label(x+24,floor+73,19,blade,0x8C472D)
            if compare:
                a,b = x+947,y+330
                s.box(a-185,b-5,250,10,INK)
                s.box(a+54,b-45,10,90,0xA97840)
                for d,color in ((0,GOLD),(-key[-1],SEA)):
                    s.box(a+d*24-47,b-47,94,94,INK)
                    s.box(a+d*24-42,b-42,84,84,color)
                    dot_mark(s,(a+d*24,b),6,INK)
                s.label(a-185,b+82,18,"Pommel                 Guard")
            arms = draw(s,key,variants[option],index,x+243,floor,8.25)
            for j, label in enumerate(("R   /   NEAR", "L   /   FAR")):
                top = floor-232+j*120
                s.label(x+23,top,15,label,0x405367)
                arm_detail(s,x+46,top+43,arms[j],j)
    if not compare:
        silhouettes(s,bottom)
    s.save("ultra_grips.png" if compare else "ultra_side.png")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    sheet(False)
    sheet(True)
