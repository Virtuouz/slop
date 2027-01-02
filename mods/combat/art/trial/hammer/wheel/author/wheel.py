"""The hammer's wheel as numbers. Pure Python: block.py poses the rig from it.

Ticks of the clip. Fighter space: left, forward, up from the root (the player's feet, which the
game carries through the air). Angles in degrees, counted to the left from straight ahead and
never wrapped: the head starts behind the right hip at -158 and ends there again at 562.

head:  tick, where the head is seen from above (angle, distance), height above the root
turn:  tick, hips, chest
lean:  tick, the way the shoulders tip (angle), how far
sit:   tick, how far the hips sit away from the head, their height
hands: tick, middle of the grip from the neck in the chest's facing (left, ahead, up)
legs:  in the air, tick, angle from the hips' facing, distance, height; on the ground see ROUND
"""
import math
import os

END = 24.5
# The flight belongs to the game. These are the node's numbers: speed up and ahead at the press,
# gravity, and the clip ticks of the highest point, of leaving it and of touchdown.
VY, G, VZ = .10, .06, float(os.getenv("WHEEL_VZ", ".026"))
APEX, FALL, LAND = 1.5, 2.0, 7.0
# Measured in the client: the fighter really touches down 1.2 to 1.7 ticks after the node's clock
# says so (the launch takes hold a tick after the press, on top of what was left of the jump).
# The feet are drawn to catch at TOUCH, so the landing mark stands that much before it.
TOUCH = 8.5
H0 = float(os.getenv("WHEEL_H0", "1.0"))      # height of the feet at the press, for the pictures only
CONTACT = 11.5
DANGER = (10.5, 12.5)
YIELD = 17.0

HEAD = [
    (0, -158, 1.64, .73),
    (1, -150, 1.70, .72),
    (2, -120, 1.90, .85),
    (3, -78, 2.0, 1.45),
    (4, -32, 2.0, 2.0),
    (5, 16, 2.0, 2.25),
    (6, 64, 2.0, 2.30),
    (7, 110, 2.0, 2.05),
    (8, 154, 2.0, 1.60),
    (8.5, 176, 2.0, 1.25),
    (9, 198, 2.0, .88),
    (9.5, 221, 2.0, .60),
    (10, 245, 2.0, .50),
    (10.75, 282, 2.0, .48),
    (11.75, 332, 2.0, .50),
    (12.25, 354, 1.32, .50),
    (12.75, 376, 1.30, .48),
    (13.5, 404, 1.45, .46),
    (14.25, 430, 2.0, .45),
    (16.25, 488, 1.95, .45),
    (18.5, 532, 1.85, .45),
    (21, 556, 1.70, .55),
    (23.5, 562, 1.64, .73),
    (24.5, 562, 1.64, .73),
]
TURN = [
    (0, -36, -72),
    (1, 14, -46),
    (2, 40, -12),
    (3, 56, 22),
    (4, 72, 48),
    (5, 88, 78),
    (6, 112, 108),
    (7, 140, 138),
    (8, 176, 174),
    (8.5, 196, 194),
    (9, 218, 215),
    (10, 265, 262),
    (10.75, 298, 294),
    (11.75, 344, 340),
    (12.75, 382, 378),
    (14.25, 430, 430),
    (16.25, 490, 490),
    (18.5, 556, 550),
    (21, 634, 612),
    (23.5, 680, 645),
    (24.5, 684, 648),
]
LEAN = [
    (0, -72, 8),
    (1, -30, 4),
    (2, 60, 10),
    (3, 102, 18),
    (4, 148, 24),
    (5, 196, 27),
    (6, 244, 27),
    (7, 290, 25),
    (8, 334, 22),
    (8.5, 356, 20),
    (9.5, 401, 20),
    (10.75, 462, 20),
    (11.75, 512, 20),
    (12.75, 556, 18),
    (14.25, 610, 15),
    (16.25, 668, 10),
    (18.5, 690, 7),
    (21, 655, 7),
    (23.5, 648, 8),
    (24.5, 648, 8),
]
SIT = [
    (0, 0, .59),
    (1, .03, .64),
    (2, .08, .69),
    (3, .13, .71),
    (4, .16, .71),
    (7.5, .16, .71),
    (8.5, .14, .64),
    (9.25, .14, .56),
    (10.25, .14, .55),
    (11.75, .14, .56),
    (14.25, .12, .56),
    (16.25, .10, .56),
    (18.5, .06, .57),
    (21, .02, .58),
    (23.5, 0, .59),
    (24.5, 0, .59),
]
HANDS = [
    (0, 0, .35, -.33),
    (1, -.05, .33, -.30),
    (2, -.08, .36, -.22),
    (3, -.06, .44, -.10),
    (4, -.02, .50, .02),
    (5, 0, .50, .12),
    (6.5, 0, .50, .12),
    (8.5, 0, .50, -.08),
    (10, 0, .50, -.20),
    (11.75, 0, .48, -.22),
    (14.25, 0, .46, -.26),
    (18.5, -.02, .40, -.30),
    (21, 0, .36, -.33),
    (24.5, 0, .35, -.33),
]
# Legs in the air, from the hips' facing: the left knee leads the turn, the right leg trails long.
AIR = {
    'l': [(0, 78.3, .297, 0), (1, 40, .36, .30), (2.5, 15, .34, .34), (5.5, 15, .30, .30), (7, 25, .26, .10),
          (8.5, 40, .28, 0)],
    'r': [(0, -71.6, .231, 0), (1, -120, .40, .06), (2.5, -160, .46, .24), (6, -165, .48, .28),
          (8.5, -150, .46, .22), (10.25, -130, .44, .08)],
}
SWING = [(0, 0), (1, .03), (3, .14), (7, .14), (8.5, 0), (24.5, 0)]   # feet carried toward the head
# On the ground the left foot lands where it stands in the carry and turns on its toe to the end.
# The right foot lands wide behind and steps round it, each time to the side away from the head:
# touchdown, then lift-off, landing, angle and distance from the left foot, height of the step.
HOME = {'l': (.20, .22), 'r': (-.22, -.07)}
PIVOT = 8.5
ROUND = [(10.25, 215, .74), (13.0, 15.0, 295, .66, .14), (15.75, 17.75, 385, .60, .12),
         (18.5, 20.5, 480, .54, .11), (21.0, 23.5, 595.4, .51, .09)]
# The hips do not jump with each step: they follow this smooth line between the feet instead.
BETWEEN = [(8.5, 215, .74), (13.0, 215, .74), (15.0, 295, .66), (17.75, 385, .60), (20.5, 480, .54),
           (23.5, 595.4, .51), (24.5, 595.4, .51)]
STANCE = [(8.5, .20), (9.5, .34), (10.25, .46), (11.75, .52), (13.5, .5), (19.5, .45), (23.5, .5), (24.5, .5)]
REACH = (7.0, 8.5)     # the legs leave their place in the air and reach for the ground
# Where the measuring target stands and how it gives: tick, distance, tilt back, lean.
DIST = float(os.getenv("WHEEL_DIST", "2.0"))
LABELS = [(0, 'press in the air'), (1, 'knee and hip throw the turn'), (3, 'head goes out and up'),
          (6, 'high on the far side'), (7, 'falls with the head'), (8.5, 'left foot catches'),
          (10.25, 'right foot plants'), (CONTACT, 'HIT knee sweep'), (12.75, 'carries on round the floor'),
          (18.5, 'head drags, body comes round'), (23.5, 'carry')]


def interp(t, rows):
    if t <= rows[0][0]:
        return list(rows[0])
    for i, (a, b) in enumerate(zip(rows, rows[1:])):
        if t <= b[0]:
            p, n = rows[max(0, i-1)], rows[min(i+2, len(rows)-1)]
            u = (t-a[0])/(b[0]-a[0])

            def slope(x, y, z):
                return 0 if (y-x)*(z-y) <= 0 else 2*(y-x)*(z-y)/(z-x)
            return [y+(z-y)*u*u*(3-2*u)+u*(1-u)*((1-u)*slope(x, y, z)-u*slope(y, z, w))
                    for x, y, z, w in zip(p, a, b, n)]
    return list(rows[-1])


def polar(angle, r):
    a = math.radians(angle)
    return r*math.sin(a), r*math.cos(a)


def real(t):
    """Game ticks since the press for a clip tick, on level ground from H0: the node's own clock."""
    top = VY/G
    whole = top+math.sqrt(VY*VY+2*G*H0)/G
    down = top+min(whole-top, top)*(FALL-APEX)/(TOUCH-APEX)
    marks = [(0, 0), (APEX, top), (FALL, down), (TOUCH, whole)]
    for (a, x), (b, y) in zip(marks, marks[1:]):
        if t <= b:
            return x+(y-x)*(t-a)/(b-a)
    return whole+t-TOUCH


def flight(t):
    """Forward and up of the root for the pictures. The clip itself stays at the root."""
    r = min(real(t), real(TOUCH))
    return VZ*r, max(0, H0+VY*r-G*r*r/2) if t < TOUCH else 0


def head(t):
    _, phi, r, z = interp(t, HEAD)
    return phi, r, z


def air_body(t):
    phi, _, _ = head(t)
    _, belt, twist = interp(t, TURN)
    _, way, lean = interp(t, LEAN)
    _, away, h = interp(t, SIT)
    x, y = polar(phi+180, away)
    return dict(x=x, y=y, h=h, belt=belt, twist=twist, way=way, lean=lean)


def body(t):
    b = air_body(t)
    if t > REACH[0]:
        # Over the feet once they are down, a little to the side away from the head.
        l = foot('l', t)
        _, angle, far = interp(t, BETWEEN)
        r = [p+q for p, q in zip(HOME['l'], polar(angle, far))]
        k = interp(t, STANCE)[1]
        u = min(1, (t-REACH[0])/(PIVOT+.5-REACH[0]))
        e = u*u*(3-2*u)
        b['x'] += (l[0]+(r[0]-l[0])*k-b['x']*.6)*e
        b['y'] += (l[1]+(r[1]-l[1])*k-b['y']*.6)*e
    return b


def hammer(t):
    phi, r, z = head(t)
    x, y = polar(phi, r)
    _, side, push, lift = interp(t, HANDS)
    # Follow the circle's tangent. The cap that leads out of the carry stays in front.
    a = math.radians(phi)
    return side, push, lift, x, y, z, math.cos(a), -math.sin(a), 0


def step(rows, t):
    _, angle, r = rows[0]
    z = 0
    for a, b, to, far, lift in rows[1:]:
        if t < a:
            break
        u = min(1, (t-a)/(b-a))
        e = u*u*(3-2*u)
        angle, r = angle+(to-angle)*e, r+(far-r)*e
        z = lift*math.sin(math.pi*u)**1.3 if u < 1 else 0
    return (*polar(angle, r), z)


def landed(side, t):
    if side == 'l':
        return (*HOME['l'], 0)
    x, y, z = step(ROUND, t)
    return HOME['l'][0]+x, HOME['l'][1]+y, z


def foot(side, t):
    land = PIVOT if side == 'l' else ROUND[0][0]
    b = air_body(min(t, land))
    _, angle, r, z = interp(min(t, land), AIR[side])
    x, y = polar(b['belt']+angle, r)
    phi, _, _ = head(t)
    sx, sy = polar(phi, interp(t, SWING)[1])
    air = (b['x']+x+sx, b['y']+y+sy, z)
    if t <= REACH[0]:
        return air
    ground = landed(side, max(t, land))
    if t >= land:
        return ground
    u = (t-REACH[0])/(land-REACH[0])
    e = u*u*(3-2*u)
    return tuple(p+(q-p)*e for p, q in zip(air, ground))


def target(t):
    """Distance, tilt back and lean of the measuring target. It starts to travel two to four ticks
    after the contact (the game's delay, not drawn here on purpose)."""
    rows = [(0, DIST, 0, 0), (CONTACT, DIST, 0, 0), (CONTACT+.6, DIST, 8, 8), (CONTACT+3, DIST+.05, 10, 4),
            (CONTACT+5, DIST+1.2, 6, 0), (CONTACT+9, DIST+2.2, 0, 0), (END, DIST+2.2, 0, 0)]
    return interp(t, rows)[1:]


def label(t):
    name = ''
    for at, text in LABELS:
        if t >= at:
            name = text
    return name


def cut():
    """Marks for the splitter, in 80 Hz frames."""
    def f(t):
        n = round(t*4)
        if abs(n-t*4) > 1e-6:
            raise ValueError(f"{t} is off the quarter-tick clock")
        return n
    supports = [['left_toe', f(PIVOT), f(END), 'pivot']]
    edges = [ROUND[0][0]]
    for a, b, *_ in ROUND[1:]:
        edges += [a, b]
    edges.append(END)
    supports += [['right_toe', f(a), f(b), 'pivot'] for a, b in zip(edges[::2], edges[1::2])]
    return dict(frames=[0, f(END)], events=dict(
        entries={'catch': 0}, supports=supports, danger=[f(DANGER[0]), f(DANGER[1]), f(CONTACT)],
        markers={'main_half_turn': 0, 'launch': 0, 'landing': f(LAND)}, patches={}, **{'yield': f(YIELD)}),
        flight=dict(launch=[0, 0, VY, VZ], gravity=G, apex=APEX, fall=FALL, landing=LAND))
