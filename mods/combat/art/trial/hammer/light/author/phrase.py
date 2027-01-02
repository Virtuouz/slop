"""The third-pass light phrase as numbers. Pure Python: block.py poses the rig from it.

Ticks. Fighter space: left, forward, up from the travelling root. Angles in degrees.
A route is a continuous performance from the first press. A clip (c_ prefix) is what the game
plays for one press: an entry from rest first, then the flow from the yield of the blow before.
"""
import math
import os

# Pass 2's opening, kept through the first contact (half-tick clock in the first column).
# time, travel, left, push, height, belt, twist, fold, bank, shaft yaw, pitch, roll, reach, lift
START = (0, 0, 0, 0, .59, -36, -72, 8, 0, -171, 94, -84, .35, -.33)
OLD = [START,
       (4, .04, -.09, -.07, .52, -52, -87, 26, -9, -165, 96, -84, .29, -.29),
       (9, .16, -.10, .01, .49, -38, -60, 37, -14, -136, 97, -85, .32, -.26),
       (13, .31, -.06, .03, .53, -9, -26, 29, -10, -87, 90, -79, .37, -.16),
       (17, .42, .03, 0, .58, 16, 9, 11, -5, -35, 79, -66, .39, .01),
       (20, .32, .08, .04, .63, 29, 34, -4, 3, -6, 55, -42, .37, .19),
       (24, .32, .09, -.05, .63, 20, 26, -19, 9, 42, 24, -30, .32, .30)]
SWITCH = float(os.getenv("P3_SWITCH", "6.0"))   # the old drawing owns the hammer up to here
OLDBODY = int(os.getenv("P3_OLDBODY", "5"))
FEET = {'r': (-.22, -.07), 'l': (.20, .22)}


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


def spline(t, rows):
    """Catmull-Rom on uneven keys, for round arcs of the head."""
    if t <= rows[0][0]:
        return list(rows[0])
    for i, (a, b) in enumerate(zip(rows, rows[1:])):
        if t <= b[0]:
            p, n = rows[max(0, i-1)], rows[min(i+2, len(rows)-1)]
            h = b[0]-a[0]
            u = (t-a[0])/h
            out = []
            for x, y, z, w in zip(p, a, b, n):
                m0 = (z-x)/(b[0]-p[0])*h if b[0] > p[0] else 0
                m1 = (w-y)/(n[0]-a[0])*h if n[0] > a[0] else 0
                out.append((2*u**3-3*u*u+1)*y+(u**3-2*u*u+u)*m0+(-2*u**3+3*u*u)*z+(u**3-u*u)*m1)
            return out
    return list(rows[-1])


def faces(ham):
    """Split the keys into the path of the head and the few faces that are named.
    A named face is a place where the drum has to lie a certain way: on the ground or in the
    carry. Everywhere else the drum keeps the face its motion brings (see block.py)."""
    rows = [tuple(r[:7]) for r in ham]
    named = [(r[0], r[7]) for r in ham if len(r) > 7 and r[7] is not None]
    return rows, named


def walk(steps, t):
    x, y = steps[0]
    z = 0
    for a, b, nx, ny, lift in steps[1:]:
        if t < a:
            break
        u = min(1, (t-a)/(b-a))
        e = u*u*(3-2*u)
        x, y = x+(nx-x)*e, y+(ny-y)*e
        z = lift*math.sin(math.pi*u)**1.3 if u < 1 else 0
    return x, y, z


def build(route):
    import importlib
    import moves
    importlib.reload(moves)
    spec = moves.route(route)
    body_rows = [(r[0]/2, *r[1:9]) for r in OLD[:OLDBODY]]+spec['body']
    # The old drawing named the other end of the head than the carry holds. Half a turn about the
    # shaft puts the same drum where it was and lets the opening leave the carry without a swap.
    old_ham = [(r[0]/2, r[9], r[10], r[11]+180, *r[12:]) for r in OLD]

    def travel(t):
        return interp(t, body_rows)[1]

    rows, named = faces(spec['hammer'])
    steps = spec['steps']

    def body(t):
        return interp(t, body_rows)[1:]

    def hammer(t):
        if t < SWITCH:
            return ('old', *interp(t, old_ham)[1:])
        r = spline(t, rows)
        w = interp(t, rows)
        # Round path for the head, plain easing for the hands.
        return ('new', *w[1:4], *r[4:7])

    def foot(side, t):
        return walk(steps[side], t)

    end, labels, target, pin = spec['end'], spec['labels'], spec['target'], spec.get('pin')
    cut = None
    if 'start' in spec:
        S, G = spec['start'], spec['gather']
        d0 = travel(S)
        master = (body, hammer, foot)
        end = G+end-S
        labels = [(0, 'from rest')]*bool(G)+[(max(0, t-S+G), text) for t, text in labels if t > S-3]
        if G:
            labels.insert(1, (G, 'flow entry'))
        target = [(0, 8, 3, 0, 0, 0), (end, 8, 3, 0, 0, 0)]
        pin = pin and (pin[0]-S+G, pin[1]-S+G)
        # A gather may give ground, so that whoever walked in while waiting has room again.
        back = spec.get('back', 0)
        pre_body = [(r[0], back*min(1, r[0]/G)**2*(3-2*min(1, r[0]/G)) if G else 0, *r[1:]) for r in spec['pre_body']]
        pre_body += [(G+k, *master[0](S+k)) for k in (0, .5)]
        pre_body = [(r[0], r[1]-(d0-back if r[0] >= G else 0), *r[2:]) for r in pre_body]
        tail = [(r[0]-S+G, *r[1:]) for r in rows if r[0] >= S-1e-6][:3]
        pre_ham = []
        if G:
            pre_ham = [tuple(r[:7]) for r in spec['pre_hammer']]+tail
        home = dict(FEET)
        gather = {}
        for k, (side, a, b) in enumerate((('l', .12, .50), ('r', .52, .93))):
            x, y, _ = master[2](side, S)
            far = math.hypot(x-home[side][0], y-d0+back-home[side][1])
            gather[side] = [home[side], (a*G, b*G, x, y-d0+back, .13 if far > .12 else .03)]

        def body(t):
            if t >= G:
                b = master[0](S+t-G)
                return [b[0]-d0+back, *b[1:]]
            return interp(t, pre_body)[1:]

        def hammer(t):
            if t >= G:
                return master[1](S+t-G)
            r = spline(t, pre_ham)
            w = interp(t, pre_ham)
            return ('new', *w[1:4], *r[4:7])

        def foot(side, t):
            if t >= G:
                x, y, z = master[2](side, S+t-G)
                return x, y-d0+back, z
            return walk(gather[side], t)

        # Marks for the splitter, in 80 Hz frames of this clip.
        def f(t):
            n = round(t*4)
            if abs(n-t*4) > 1e-6:
                raise ValueError(f"{route}: {t} is off the quarter-tick clock")
            return n

        contact = spec['contact']-S+G
        early = .75 if spec['name'] != 'single' else 1.0
        late = .75 if spec['name'] != 'single' else .5
        leave = end if spec['leave'] is None else spec['leave']-S+G
        release = 0
        air = {'r': [], 'l': []}
        for side in 'rl':
            if G:
                a, b = gather[side][1][:2]
                air[side].append((math.floor(a*4)/4, math.ceil(b*4)/4))
            for a, b, *_ in steps[side][1:]:
                if b > S+1e-6:
                    air[side].append((max(G, math.floor((a-S+G)*4)/4), math.ceil((b-S+G)*4)/4))
            release = max(release, air[side][-1][1] if air[side] else 0)
        supports = []
        for side, name in (('r', 'right_toe'), ('l', 'left_toe')):
            edges = [0]
            for a, b in air[side]:
                edges += [a, b]
            edges.append(release)
            for a, b in zip(edges[::2], edges[1::2]):
                if a < b:
                    supports.append([name, f(a), f(b), 'pivot'])
        entries = {'catch': f(G)}
        if G:
            entries['rest'] = 0
        markers = {'main_half_turn': 0}
        if spec['name'] != 'single':
            markers['blend_end'] = f(G+spec['blend'])
        cut = dict(frames=[0, f(end)], events=dict(
            entries=entries, supports=supports, danger=[f(contact-early), f(contact+late), f(contact)],
            markers=markers, patches={}, **{'yield': f(leave)}), pin=pin and [f(pin[0]), f(pin[1])],
            start=S, gather=G)

    def label(t):
        name = ''
        for at, text in labels:
            if t >= at:
                name = text
        return name

    # The whole performance from the first press, for the drum's turn: every clip reads it from
    # there, so the clips agree at each join. `named` is on that clock, `rest` is the face in the carry.
    whole = master if cut else (body, hammer, foot)
    rest = spec['pre_hammer'][0][7] if cut and cut['gather'] else None
    return dict(end=end, body=body, hammer=hammer, foot=foot, target=target, label=label,
                markers=labels, cut=cut, pin=pin, whole=dict(body=whole[0], hammer=whole[1], foot=whole[2]),
                named=named, whole_end=spec['end'], rest=rest)
