"""Draw the middle and its guard breakaway. Run with Python 3, libgd and DejaVu Sans."""
import ctypes as c
from math import asin, degrees, radians, sqrt, tan
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import apply, curve, forearms, look

# Right, up, forward from the eye in blocks, then heading, lift and roll.
# Join the existing wrath and high fists. Let the point lag the hand through lock.
MIDDLE = [
    (0, -.13, -.46, .78, -92, 18, 0),
    (1, -.08, -.39, .75, -96, 22, 12),
    (3, .04, -.33, .84, -72, 8, 54),
    (3.2, .06, -.33, .86, -66, 6, 60),
    (4, .18, -.35, .91, -32, 5, 68),
    (5, .33, -.37, .85, 74, 16, 43),
    (7, .49, -.39, .76, 91, 32, 24),
    (9, .58, -.31, .73, 65, 52, 22),
    (13, .54, -.18, .74, 30, 98, 0),
]
FOLD = MIDDLE[:5] + [
    (5, .32, -.38, .79, 16, 19, 55),
    (7, .44, -.36, .68, 46, 56, 50),
    (13, .42, -.39, .70, 34, 64, 46),
]
# Shield grip runs up the plate. Turn the near corner away from the cut.
CARRY = [
    (0, -.69, -.91, .53, 0, 90, -32),
    (3, -.75, -.87, .55, 0, 90, -35),
    (4, -.72, -.79, .55, 0, 90, -32),
    (7, -.63, -.72, .56, 0, 90, -32),
    (13, -.61, -.74, .52, 0, 90, -36),
]
BRACE = CARRY[:3] + [
    (5, -.52, -.48, .63, 0, 90, -23),
    (6, -.39, -.32, .68, 0, 90, -9),
    (7, -.40, -.35, .58, 0, 90, -10),
    (13, -.43, -.37, .62, 0, 90, -14),
]


def add(p, v, scale=1):
    return tuple(x + scale*y for x, y in zip(p, v))


def dot(a, b):
    return sum(x*y for x, y in zip(a, b))


def unit(v):
    return tuple(x/sqrt(dot(v, v)) for x in v)


def cross(a, b):
    x, y, z = a
    i, j, k = b
    return y*k-z*j, z*i-x*k, x*j-y*i


def pose(t, keys):
    x, y, z, heading, lift, roll = curve(t, keys)
    q = look(heading, lift, roll)

    def axis(v):
        a, b, d = apply(q, v)
        return -a, b, d

    return (x, y, z), axis((0, 0, 1)), axis((0, 1, 0))


def track(keys, side, before=None):
    elbow = forearms(13, lambda t: pose(t, keys)[:2], side)

    def sample(t):
        if before and t <= 4:
            return before(t)
        hand, blade, edge = pose(t, keys)
        joint = elbow(t)
        arm = unit(add(hand, joint, -1))
        # The solver can anticipate a different ending. Start both at the same elbow.
        if before and t < 5:
            delta = add(before(4)[3], unit(add(pose(4, keys)[0], elbow(4), -1)), -1)
            arm = unit(add(arm, delta, 5-t))
            joint = add(hand, arm, -.5)
        wrist = degrees(asin(dot(arm, blade)))
        return hand, blade, edge, arm, joint, wrist

    return sample


# libgd draws into one oversize canvas. Clip each view before painting the next.
gd = c.CDLL("libgd.so.3")
gd.gdImageCreateTrueColor.restype = c.c_void_p
gd.gdImagePngPtr.restype = c.c_void_p
gd.gdImageStringFT.restype = c.c_char_p
S = 2
W, H = 480, 270
WIDTH, HEIGHT = 2020, 1390
PAPER, INK, MUTED = 0x10191F, 0xF5F0DC, 0xA5B7BE
GOLD, LIVE, COLD = 0xEDBE74, 0xFF693E, 0x69E3DB
FOCUS = H/2/tan(radians(35))


def canvas(w, h):
    return c.c_void_p(gd.gdImageCreateTrueColor(w, h))


def rect(x, y, w, h, color):
    gd.gdImageFilledRectangle(page, S*x, S*y, S*(x+w)-1, S*(y+h)-1, color)


def label(x, y, string, size=17, color=INK, bold=False):
    font = "/usr/share/fonts/truetype/dejavu/DejaVuSans" + ("-Bold" if bold else "") + ".ttf"
    error = gd.gdImageStringFT(page, None, color, font.encode(), c.c_double(.75*S*size),
                               c.c_double(0), S*x, S*y, string.encode())
    if error:
        raise RuntimeError(error)


def project(p):
    x, y, z = p
    return W/2+FOCUS*x/z, H/2-FOCUS*y/z


def polygon(points, color):
    coords = [round(S*(v+offset)) for p in points for v, offset in zip(p, origin)]
    gd.gdImageFilledPolygon(page, (c.c_int*len(coords))(*coords), len(points), color)


def room(t):
    x, y = origin
    rect(x, y, W, H, 0x32404B)
    rect(x, y+135, W, 135, 0x485158)
    step, = curve(t, [(0, 0), (.5, .02), (3, .6)])
    for i in range(-6, 7):
        for j in range(2, 10):
            polygon([project((i+u, -1.62, j+v-step))
                     for u, v in [(0, 0), (.98, 0), (.98, .98), (0, .98)]],
                    (0x3A464D, 0x354249)[(i+j) % 2])
    # Back wall and a waist band on a practice post.
    for i in range(-5, 6):
        rect(x+W//2+52*i-5, y, 10, 135, 0x293741)
    z = 3.05-step

    def board(color, *points):
        polygon([project((u, v-1.62, z)) for u, v in points], color)

    board(0x202C35, (-.49, 0), (0, .05), (.49, 0), (0, -.04))
    board(0x816654, (-.09, 0), (.09, 0), (.09, 2), (-.09, 2))
    board(0xAF8764, (-.32, 1.6), (-.22, 1.81), (.22, 1.81), (.32, 1.6),
          (.2, .83), (-.2, .83))
    board(0x805847, (0, 1.81), (.22, 1.81), (.32, 1.6), (.2, .83), (0, .83))
    board(0x533E36, (-.22, .94), (.22, .94), (.24, 1.07), (-.24, 1.07))
    board(GOLD, (-.24, 1.03), (.24, 1.03), (.24, 1.06), (-.24, 1.06))
    for r, color in [(.16, 0x503C38), (.12, 0xD79059), (.08, 0x422D29)]:
        board(color, (-r, 1.62), (0, 1.62+r), (r, 1.62), (0, 1.62-r))


def face(color, *points):
    # Keep a circle around the sight free, even before the HUD is painted.
    screen = [project(p) for p in points]
    inside = False
    for i, (x, y) in enumerate(screen):
        a, b = screen[i-1]
        dx, dy = x-a, y-b
        if (y > H/2) != (b > H/2) and a+dx*(H/2-b)/dy > W/2:
            inside = not inside
        u = max(0, min(1, ((W/2-a)*dx+(H/2-b)*dy)/max(.00001, dx*dx+dy*dy)))
        assert (a+u*dx-W/2)**2+(b+u*dy-H/2)**2 > 12**2
    assert not inside
    if drawing:
        polygon(screen, color)


def box(center, axes, sizes, colors):
    for i, axis in enumerate(axes):
        sign = -1 if dot(center, axis) > 0 else 1
        if abs(dot(center, axis)) < sizes[i]:
            continue
        base = add(center, axis, sizes[i]*sign)
        face(colors[i], *(add(add(base, axes[i-1], a*sizes[i-1]), axes[i-2], b*sizes[i-2])
                          for a, b in [(-1, -1), (1, -1), (1, 1), (-1, 1)]))


def arm(sample):
    hand, blade, _, along, _, _ = sample
    side = unit(cross(along, blade))
    thumb = cross(side, along)
    # OwnArm, standard width. Continue the sleeve until it leaves the frame.
    for start, end, width, colors in [
        (-min(1.4, (hand[2]-.18)/along[2]), -.19, .10, (0x345163, 0x527188, 0x1E3444)),
        (-.19, -.14, .107, (0x8F6035, 0xEDC681, 0xBA8C50)),
        (-.14, -.10, .104, (0x322C32, 0x543F35, 0x49332B)),
        (-.10, .10, .10, (0x815338, 0xC58E5F, 0xAC714C)),
    ]:
        box(add(hand, along, (start+end)/2), (side, thumb, along),
            (width, width, (end-start)/2), colors)


def sword(sample, live):
    hand, blade, edge = sample[:3]
    normal = cross(edge, blade)

    def p(z, y=0, x=0):
        return add(add(add(hand, blade, z), edge, y), normal, x)

    # One-handed scale on the graph's .20 to .90 edge. The grip stays in the fist.
    axes = normal, edge, blade
    brass = (0xDAA455, 0xFEE4A8, 0x935832)
    box(p(-.04), axes, (.028, .027, .18), (0x693C29, 0x97663A, 0x52382A))
    box(p(-.22), axes, (.047, .047, .033), brass)
    near = .018 if dot(hand, normal) < 0 else -.018
    for s, shade in [(-1, 0x7997AA), (1, 0xD7EBEE)]:
        face(shade, p(.14, 0, near), p(.14, s*.057), p(.61, s*.035), p(.72), p(.61, 0, near))
    face(LIVE if live else INK, p(.16, .057), p(.61, .035), p(.72),
         p(.60, .019, near*.55), p(.16, .04, near*.45))
    box(p(.143), axes, (.035, .166, .018), brass)
    box(p(.146), axes, (.047, .048, .03), brass)
    arm(sample)


def shield(sample, raised):
    hand, up, edge = sample[:3]
    normal = tuple(-a for a in edge)
    side = cross(up, normal)

    def p(x, y, z=.146):
        return add(add(add(hand, side, x), up, y), normal, z)

    axes = side, up, normal
    box(p(0, 0, .175), axes, (.30, .55, .025), (0x916A48, GOLD, 0x283C49))
    for i in range(-2, 3):
        shade = (0x395061, 0x415D6D)[i % 2]
        box(p(.106*i, 0), axes, (.051, .51, .004), (shade, shade, shade))
    for y in [-.535, .535]:
        box(p(0, y), axes, (.30, .015, .006), (GOLD, INK, COLD if raised else GOLD))
    for x in [-.285, .285]:
        box(p(x, 0), axes, (.015, .52, .006), (GOLD, INK, 0xC79150))
        for y in [-.46, -.23, 0, .23, .46]:
            box(p(x, y, .135), axes, (.009, .009, .009), (GOLD, INK, INK))
    for y in [-.14, .14]:
        box(p(0, y, .07), axes, (.034, .018, .075), (GOLD, INK, 0xAC7946))
    arm(sample)


ROWS = [
    ("01    /    FROM WRATH", GOLD, [
        (0, "Catch left", "Right sole loaded. Point stays left."),
        (1, "Tighten", "Hips turn right. Fist lifts first."),
        (3, "Lock", "Left heel lands. Chest pulls through."),
        (3.2, "Open", "Elbow clears rim. Edge turns right."),
    ]),
    ("02    /    FINISH THE MIDDLE", LIVE, [
        (4, "Pass", "Reach below aim. Slice across the waist."),
        (5, "Last edge", "Left thigh brakes the chest. Tip runs on."),
        (7, "Check", "Left knee sinks. Steel rolls up outside."),
        (13, "Gather high", "Weight left. Point over right shoulder."),
    ]),
    ("03    /    BRACE INSTEAD AT TICK 4", COLD, [
        (4, "Guard now", "Cut ends here. Rim starts from carry."),
        (5, "Fold", "Right elbow bends. Left fist drives up."),
        (7, "Absorb", "Left leg takes load. Rim yields to chest."),
        (13, "Hold", "Hips set. Rim left of aim. Sword ready."),
    ]),
]


def render(t, right, left, guard):
    x, y = origin
    gd.gdImageSetClip(page, S*x, S*y, S*(x+W)-1, S*(y+H)-1)
    room(t)
    shield(left, guard)
    sword(right, not guard and 3.2 <= t <= 5)
    for d in (-10, 4):
        rect(x+W//2+d, y+H//2-1, 7, 2, 0xFFFFFF)
        rect(x+W//2-1, y+H//2+d, 2, 7, 0xFFFFFF)
    rect(x+W//2-1, y+H//2-1, 2, 2, COLD)
    gd.gdImageSetClip(page, 0, 0, S*WIDTH-1, S*HEIGHT-1)


def main():
    global page, origin, drawing
    cut = track(MIDDLE, 1), track(CARRY, -1)
    paths = [cut, (track(FOLD, 1, cut[0]), track(BRACE, -1, cut[1]))]
    margins = []
    drawing = False
    for guard, pair in enumerate(paths):
        for t in sorted([i/8 for i in range(105)] + [3.2]):
            right, left = [sample(t) for sample in pair]
            for side, sample in [(1, right), (-1, left)]:
                hand, _, _, along, joint, wrist = sample
                assert abs(wrist) <= 28 and side*joint[0] >= 0 and min(along[1:]) > 0, (t, sample)
                margins.append((abs(wrist), side*joint[0], hand[1]-joint[1], hand[2]-joint[2]))
            sword(right, False)
            shield(left, guard)

    tilt, side, low, back = zip(*margins)
    drawing = True
    page = canvas(S*WIDTH, S*HEIGHT)
    rect(0, 0, WIDTH, HEIGHT, PAPER)
    label(32, 52, "Middle from the left", 37, INK, True)
    label(503, 50, "OWN VIEW     /     RIGHT HAND     /     70°     /     20 TPS", 17, MUTED, True)
    label(1240, 49, "Orange edge live  3.2–5", 19, LIVE, True)
    label(1540, 49, "Turquoise rim guards immediately", 19, COLD, True)
    for row, (name, color, cards) in enumerate(ROWS):
        y = 110 + row*391
        label(32, y-14, name, 18, color, True)
        for col, (t, title, action) in enumerate(cards):
            x = 32+col*492
            origin = x, y
            guard = row == 2
            right, left = [sample(t) for sample in paths[guard]]
            render(t, right, left, guard)
            label(x, y+H+29, f"T{t}   {title}", 20, color, True)
            label(x+300, y+H+28, f"R {right[-1]:.1f}°   L {left[-1]:.1f}°", 16, MUTED)
            label(x, y+H+56, action, 18)
    rect(32, 1268, WIDTH-64, 1, 0x46606B)
    label(32, 1306, "WRISTS    /    R and L show tilt from square. Limit 28°.", 18, INK, True)
    label(760, 1306, "ELBOWS    /    Stay on their own side, below and behind each fist.", 18, INK, True)
    label(32, 1348, f"Every ⅛ tick    /    Peak tilt {max(tilt):.1f}°    •    Minimum elbow gaps in blocks"
          f"    /    {min(side):.3f} from centre    •    {min(low):.3f} below    •    {min(back):.3f} behind", 17, MUTED)
    label(1260, 1348, "V6    /    Gold band at waist    •    Footwork is intent only    •    No hit test", 17, MUTED)
    out = canvas(WIDTH, HEIGHT)
    gd.gdImageCopyResampled(out, page, 0, 0, 0, 0, WIDTH, HEIGHT, S*WIDTH, S*HEIGHT)
    size = c.c_int()
    data = gd.gdImagePngPtr(out, c.byref(size))
    path = Path(__file__).resolve().parents[4]/"build/review/eye_study.png"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(c.string_at(data, size.value))


if __name__ == "__main__":
    main()
