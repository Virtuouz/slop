"""Pictures of rolls without Java: a small painter with depth, and the review sheet."""
from math import ceil, cos, floor, hypot, radians, sin, sqrt
import struct
import zlib

from bake import apply
from kit.roll import BASE, PER_TICK, PIXEL, corners, report, strongest

GLYPHS = dict(zip("0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ.,:-+/()%='", """
01110/10001/10011/10101/11001/10001/01110 00100/01100/00100/00100/00100/00100/01110
01110/10001/00001/00010/00100/01000/11111 11110/00001/00001/01110/00001/00001/11110
00010/00110/01010/10010/11111/00010/00010 11111/10000/11110/00001/00001/10001/01110
00110/01000/10000/11110/10001/10001/01110 11111/00001/00010/00100/01000/01000/01000
01110/10001/10001/01110/10001/10001/01110 01110/10001/10001/01111/00001/00010/01100
01110/10001/10001/11111/10001/10001/10001 11110/10001/10001/11110/10001/10001/11110
01110/10001/10000/10000/10000/10001/01110 11100/10010/10001/10001/10001/10010/11100
11111/10000/10000/11110/10000/10000/11111 11111/10000/10000/11110/10000/10000/10000
01110/10001/10000/10111/10001/10001/01111 10001/10001/10001/11111/10001/10001/10001
01110/00100/00100/00100/00100/00100/01110 00111/00010/00010/00010/00010/10010/01100
10001/10010/10100/11000/10100/10010/10001 10000/10000/10000/10000/10000/10000/11111
10001/11011/10101/10101/10001/10001/10001 10001/11001/10101/10011/10001/10001/10001
01110/10001/10001/10001/10001/10001/01110 11110/10001/10001/11110/10000/10000/10000
01110/10001/10001/10001/10101/10010/01101 11110/10001/10001/11110/10100/10010/10001
01111/10000/10000/01110/00001/00001/11110 11111/00100/00100/00100/00100/00100/00100
10001/10001/10001/10001/10001/10001/01110 10001/10001/10001/10001/10001/01010/00100
10001/10001/10001/10101/10101/11011/10001 10001/10001/01010/00100/01010/10001/10001
10001/10001/01010/00100/00100/00100/00100 11111/00001/00010/00100/01000/10000/11111
00000/00000/00000/00000/00000/01100/01100 00000/00000/00000/00000/00100/00100/01000
00000/01100/01100/00000/01100/01100/00000 00000/00000/00000/11111/00000/00000/00000
00000/00100/00100/11111/00100/00100/00000 00001/00001/00010/00100/01000/10000/10000
00010/00100/01000/01000/01000/00100/00010 01000/00100/00010/00010/00010/00100/01000
11001/11010/00010/00100/01000/01011/10011 00000/00000/11111/00000/11111/00000/00000
00100/00100/01000/00000/00000/00000/00000
""".split()))

INK, PAPER, FLOOR, WORDS = (0x1c, 0x24, 0x33), (0xd9, 0xde, 0xe6), (0x6b, 0x78, 0x90), (0xe2, 0xea, 0xf5)
PAINT = dict(head=0xe2eaf5, chest=0x8d97ab, hips=0x6f7a90, arm_r=0xd66848, fore_r=0xd66848,
             arm_l=0x5996aa, fore_l=0x5996aa, leg_r=0xbd594a, shin_r=0xbd594a, leg_l=0x5085af,
             shin_l=0x5085af, blade_r=0xc9d3e0, blade_l=0xc9d3e0)
LIVE, HELD, SAFE = 0xffcd64, (0x7b, 0xe0, 0x8a), (0x58, 0xc4, 0xdd)
# What points right on the picture, and what comes toward the eye: in the room's x left,
# y up, z forward.
VIEWS = dict(rear=((-1, 0, 0), (0, 0, -1)), side=((0, 0, 1), (-1, 0, 0)),
             front=((1, 0, 0), (0, 0, 1)),
             # The play view: from behind and 35 degrees round to the right.
             three=((-cos(radians(35)), 0, sin(radians(35))),
                    (-sin(radians(35)), 0, -cos(radians(35)))))


def rgb(colour):
    return colour if isinstance(colour, tuple) else (colour >> 16, colour >> 8 & 255, colour & 255)


class Canvas:
    def __init__(self, w, h, colour=INK):
        self.w, self.h = w, h
        self.px = bytearray(bytes(rgb(colour))*(w*h))
        self.depth = None

    def clear_depth(self):
        self.depth = [-1e9]*(self.w*self.h)

    def rect(self, x, y, w, h, colour):
        x0, y0, x1, y1 = max(0, x), max(0, y), min(self.w, x+w), min(self.h, y+h)
        if x1 <= x0:
            return
        row = bytes(rgb(colour))*(x1-x0)
        for j in range(y0, y1):
            self.px[3*(j*self.w+x0):3*(j*self.w+x1)] = row

    def line(self, x0, y0, x1, y1, colour, width=1):
        n = max(1, int(max(abs(x1-x0), abs(y1-y0))))
        for i in range(n+1):
            self.rect(round(x0+(x1-x0)*i/n-width/2), round(y0+(y1-y0)*i/n-width/2), width,
                      width, colour)

    def text(self, x, y, words, colour=WORDS, size=2):
        for ch in str(words).upper():
            glyph = GLYPHS.get(ch)
            if glyph:
                for j, row in enumerate(glyph.split("/")):
                    for i, bit in enumerate(row):
                        if bit == "1":
                            self.rect(x+i*size, y+j*size, size, size, colour)
            x += 6*size

    def poly(self, pts, colour):
        """A flat convex shape of (x, y, nearness) corners, hidden by whatever is nearer."""
        w, h, px, depth = self.w, self.h, self.px, self.depth
        colour = bytes(rgb(colour))
        ys = [p[1] for p in pts]
        edges = list(zip(pts, pts[1:]+pts[:1]))
        for y in range(max(0, ceil(min(ys))), min(h-1, floor(max(ys)))+1):
            hits = []
            for (ax, ay, az), (bx, by, bz) in edges:
                if ay <= y < by or by <= y < ay:
                    u = (y-ay)/(by-ay)
                    hits.append((ax+(bx-ax)*u, az+(bz-az)*u))
            if len(hits) < 2:
                continue
            (xa, za), (xb, zb) = min(hits), max(hits)
            ia, ib = max(0, ceil(xa)), min(w-1, floor(xb))
            dz = (zb-za)/(xb-xa) if xb > xa else 0
            z = za+(ia-xa)*dz
            at = y*w+ia
            for _ in range(ia, ib+1):
                if z > depth[at]:
                    depth[at] = z
                    px[3*at:3*at+3] = colour
                z += dz
                at += 1

    def paste(self, other, x, y):
        for j in range(other.h):
            if 0 <= y+j < self.h:
                self.px[3*((y+j)*self.w+x):3*((y+j)*self.w+x+other.w)] = (
                    other.px[3*j*other.w:3*(j+1)*other.w])

    def save(self, path):
        raw = b"".join(b"\0"+bytes(self.px[3*j*self.w:3*(j+1)*self.w]) for j in range(self.h))

        def chunk(kind, data):
            return (struct.pack(">I", len(data))+kind+data
                    + struct.pack(">I", zlib.crc32(kind+data) & 0xffffffff))

        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(b"\x89PNG\r\n\x1a\n"
                         + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 2, 0, 0, 0))
                         + chunk(b"IDAT", zlib.compress(raw, 6))+chunk(b"IEND", b""))


FACES = ((0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3))


def camera(view, scale, cx, floor_y, tilt=7):
    right, near = VIEWS[view]
    c, s = cos(radians(tilt)), sin(radians(tilt))

    def project(p):
        a = sum(i*j for i, j in zip(p, right))
        d = sum(i*j for i, j in zip(p, near))
        return cx+scale*a, floor_y-scale*(p[1]*c-d*s), d*c+p[1]*s

    return project


def solid(canvas, project, shapes, flat=None, fade=0):
    """Boxes given as (eight corners in the room, colour)."""
    for pts, colour in shapes:
        seen = [project(p) for p in pts]
        for face in FACES:
            a, b, c = (pts[i] for i in face[:3])
            u, v = [q-p for p, q in zip(a, b)], [q-p for p, q in zip(a, c)]
            n = (u[1]*v[2]-u[2]*v[1], u[2]*v[0]-u[0]*v[2], u[0]*v[1]-u[1]*v[0])
            size = sqrt(sum(i*i for i in n)) or 1
            light = .72+.28*abs(n[0]*.35+n[1]*.85+n[2]*.4)/size
            if flat is not None:
                paint = flat
            else:
                paint = tuple(round(k*light*(1-fade)+INK[i]*fade) for i, k in enumerate(rgb(colour)))
            canvas.poly([seen[i] for i in face], paint)


def body(s, t, live=False):
    """The boxes of the figure at a tick, in the room."""
    i = s.frame(t)
    shapes = []
    for box in s.figs[i]["boxes"]:
        colour = PAINT[box[0]]
        if live and box[0].startswith("blade"):
            colour = LIVE
        shapes.append(([s.room(t, c) for c in corners(box)], colour))
    return shapes


def struck(roll, t):
    return any(st["at"][0] <= t <= st["at"][1] for st in roll.strokes)


def panel(s, t, view, w=196, h=216, scale=3.9, flat=False, follow=True):
    canvas = Canvas(w, h, PAPER if flat else INK)
    canvas.clear_depth()
    i = s.frame(t)
    middle = s.hips[i] if follow else (0, 0, 0)
    floor_y = h-16
    project = camera(view, scale, w/2, floor_y)
    shift = (middle[0], 0, middle[2])
    shapes = [([tuple(a-b for a, b in zip(p, shift)) for p in pts], colour)
              for pts, colour in body(s, t, struck(s.roll, t))]
    # The floor, with a mark at every block of the room so the travel shows.
    canvas.rect(0, floor_y, w, 1 if flat else 2, (0x50, 0x58, 0x66) if flat else FLOOR)
    if not flat:
        right = VIEWS[view][0]
        at = sum(a*b for a, b in zip(shift, right))
        block = 1/PIXEL
        k = floor((at-w/2/scale)/block)
        while k*block-at < w/2/scale:
            canvas.rect(round(w/2+scale*(k*block-at)), floor_y, 1, 6, FLOOR)
            k += 1
        for point, a, b, *brush in s.roll.plants+s.roll.brushes:
            if a <= t <= b:
                x, _, _ = project(tuple(p-q for p, q in zip(s.named(t, point), shift)))
                canvas.rect(round(x)-7, floor_y+3, 14, 3, FLOOR if brush else HELD)
        if s.roll.protect[0] <= t <= s.roll.protect[1]:
            canvas.rect(0, 0, w, 3, SAFE)
    solid(canvas, project, shapes, (0, 0, 0) if flat else None)
    canvas.text(6, 8, f"{t:g}", (0x30, 0x36, 0x44) if flat else WORDS)
    return canvas


def own(s, t, w=196, h=124):
    """The own view: a level horizon, the fists and what they hold."""
    canvas = Canvas(w, h, (0x2a, 0x33, 0x45))
    canvas.clear_depth()
    canvas.rect(0, h//2, w, h//2, (0x23, 0x2a, 0x39))
    canvas.rect(0, h//2, w, 1, FLOOR)
    f = 105
    shape = s.roll.at(t)
    length = s.roll.blade*PIXEL

    def project(p):
        z = max(.08, p[2])
        return w/2+f*p[0]/z, h/2-f*p[1]/z, -hypot(p[0], p[1], p[2])

    def beam(a, b, half, colour):
        along = [q-p for p, q in zip(a, b)]
        size = sqrt(sum(i*i for i in along)) or 1
        along = [i/size for i in along]
        up = (0, 1, 0) if abs(along[1]) < .9 else (1, 0, 0)
        side = (along[1]*up[2]-along[2]*up[1], along[2]*up[0]-along[0]*up[2],
                along[0]*up[1]-along[1]*up[0])
        size = sqrt(sum(i*i for i in side))
        side = [i/size for i in side]
        up = (side[1]*along[2]-side[2]*along[1], side[2]*along[0]-side[0]*along[2],
              side[0]*along[1]-side[1]*along[0])
        pts = [tuple(p[k]+i*half[0]*side[k]+j*half[1]*up[k] for k in range(3))
               for p in (a, b) for i in (-1, 1) for j in (-1, 1)]
        solid(canvas, project, [(pts, colour)])

    for (x, y, z, yaw, pitch), colour, side, armed in (
            (shape.eye, PAINT["arm_r"], 1, True), (shape.eye_l, PAINT["arm_l"], -1, s.roll.twin)):
        fist = (x, y, z)
        elbow = (x+side*.2, y-.35, z-.3)
        beam(elbow, fist, (.07, .07), colour)
        if armed:
            h_, e = radians(yaw), radians(pitch)
            way = (sin(h_)*cos(e), sin(e), cos(h_)*cos(e))
            tip = tuple(p+length*d for p, d in zip(fist, way))
            beam(fist, tip, (.012, .05), LIVE if struck(s.roll, t) else PAINT["blade_r"])
    cx, cy = w//2, h//2
    canvas.rect(cx-4, cy, 9, 1, WORDS)
    canvas.rect(cx, cy-4, 1, 9, WORDS)
    canvas.text(6, 6, f"{t:g}", WORDS, 1)
    return canvas


def flow(s, view, w=600, h=250, scale=3.6):
    """Five moments where they really are, the early ones fainter."""
    canvas = Canvas(w, h, INK)
    floor_y = h-16
    right = VIEWS[view][0]
    end = sum(a*b for a, b in zip((s.root[-1][0], 0, s.root[-1][1]), right))
    spread = min(2.2, (w-150)/max(1, abs(end)*scale))
    project = camera(view, scale, w/2-scale*end*spread/2, floor_y)
    canvas.rect(0, floor_y, w, 2, FLOOR)
    ticks = sorted({0, *strongest(s), s.roll.end})
    for n, t in enumerate(ticks):
        canvas.clear_depth()
        rx, rz = s.root[s.frame(t)]
        push = (rx*(spread-1), 0, rz*(spread-1))
        solid(canvas, project, [([tuple(a+b for a, b in zip(p, push)) for p in pts], colour)
                                for pts, colour in body(s, t, struck(s.roll, t))],
              fade=.5*(1-(n+1)/len(ticks)))
    canvas.text(8, 8, f"five moments, the way between them drawn {spread:.1f} times as long",
                FLOOR, 1)
    return canvas


def ground(s, w=560, h=250):
    """The floor from above: the player's way, each tick, and where hands and feet stand."""
    canvas = Canvas(w, h, (0x15, 0x1b, 0x27))
    tx, tz = s.root[-1]
    far = hypot(tx, tz) or 1
    ax, az = tx/far, tz/far
    scale = min(7.5, (w-110)/far)

    def place(x, z):
        return 55+scale*(x*ax+z*az), h/2+12-scale*(x*az-z*ax)

    block = 1/PIXEL
    for k in range(int(far/block)+2):
        x, _ = place(k*block*ax, k*block*az)
        canvas.rect(round(x), 30, 1, h-40, (0x2c, 0x36, 0x4a))
        canvas.text(round(x)+3, h-14, k, FLOOR, 1)
    last = place(0, 0)
    for i, (x, z) in enumerate(s.root):
        here = place(x, z)
        canvas.line(*last, *here, WORDS, 2)
        last = here
    for i, (hx, _, hz) in enumerate(s.hips):
        canvas.rect(round(place(hx, hz)[0]), round(place(hx, hz)[1]), 1, 1, (0x9a, 0x86, 0x5a))
    for t in range(int(s.roll.end)+1):
        x, y = place(*s.root[s.frame(t)])
        canvas.rect(round(x)-2, round(y)-2, 5, 5, WORDS)
        canvas.text(round(x)-3, round(y)-16, t, WORDS, 1)
    for n, (point, a, b) in enumerate(s.roll.plants):
        px, _, pz = s.named(a if a else b, point) if a else s.named(0, point)
        x, y = place(px, pz)
        colour = PAINT["arm_l" if point.endswith("l") else "arm_r"]
        size = 9 if point.startswith("hand") else 6
        canvas.rect(round(x)-size//2, round(y)-size//2, size, size, colour)
        canvas.text(round(x)-18, round(y)+(10 if n % 2 else -18)+(8 if point.startswith("hand")
                    else 0), f"{point[0]}{point[-1]} {a:g}-{b:g}", colour, 1)
    left, forward = s.travel()
    canvas.text(8, 8, f"floor from above. {s.roll.way} {hypot(left, forward):.2f} blocks. "
                "squares: feet, big: hands, dots: hips", FLOOR, 1)
    return canvas


def block_height(count):
    return 40+216*3+124+250+16*5+14*count


def draw(canvas, top, name, s, view=None):
    """One roll's part of the sheet. Gives its height."""
    roll = s.roll
    telling = view or ("rear" if roll.way in ("left", "right") else "side")
    rows = report(s)
    left, forward = s.travel()
    a, b = roll.protect
    canvas.text(16, top+6, f"{name}", WORDS, 3)
    canvas.text(16+18*len(name)+30, top+4,
                f"{roll.end:g} ticks (base {BASE['ticks']})  {hypot(left, forward):.2f} blocks "
                f"(base {BASE['distance']})  protected {a:g}-{b:g}  cost {roll.cost:g}  "
                f"rest {roll.rest:g}  leave {roll.end if roll.leave is None else roll.leave:g}",
                WORDS, 2)
    canvas.text(16+18*len(name)+30, top+22, "  ".join(
        [f"{p} {a:g}-{b:g}" for p, a, b in roll.plants]
        + [f"brush {p} {a:g}-{b:g}" for p, a, b, _ in roll.brushes]
        + [f"stroke {st['name']} {st['at'][0]:g}-{st['at'][1]:g}" for st in roll.strokes]),
        HELD, 1)
    y = top+40
    n = 10
    ticks = [round(roll.end*i/(n-1)*2)/2 for i in range(n)]
    for label, make, height in (("play", lambda t: panel(s, t, "three"), 216),
                                ("rear", lambda t: panel(s, t, "rear"), 216),
                                ("side", lambda t: panel(s, t, "side"), 216),
                                ("own", lambda t: own(s, t), 124)):
        canvas.text(4, y+height//2, label, FLOOR, 1)
        for k, t in enumerate(ticks):
            canvas.paste(make(t), 40+k*200, y)
        y += height+16
    for k, t in enumerate(strongest(s)):
        canvas.paste(panel(s, t, "three", 240, 250, 4.6, flat=True), 40+k*250, y)
    canvas.paste(flow(s, telling), 40+750+10, y)
    canvas.paste(ground(s), 40+750+10+610, y)
    y += 250+16
    for ok, words in rows:
        canvas.text(40, y, ("ok    " if ok else "FLAG  ")+words, WORDS if ok else (0xff, 0x7a, 0x6a), 1)
        y += 14
    return y-top+16
