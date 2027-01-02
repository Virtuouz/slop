"""Key rows of the light chain. See phrase.py for the columns.

body:   tick, travel, left, forward, height, belt, twist, fold, bank
hammer: tick, hands (side, push, lift from the neck in the chest's yaw), aim of the head centre (left,
        forward, up from the root), optional direction of face A
steps:  start (left, forward), then (lift-off tick, landing tick, left, forward, height), in the world
target: tick, left, distance, tilt back, sink, lean

One path carries all three blows. Two travelling steps, then the rise comes up the right side
cap first under the ribs, leaves up and to the left, circles behind the head, comes over the top
and lands cap first on the target's skull. The head lifts off the skull straight back over the
right shoulder, above the fighter's head. From there the hips haul it down and round the right
side into a cross. The cap meets the chest first, the lunge and the hips come in behind it, and
when the target gives the arms throw it off. The head carries past the target line, drops to the
ground on the far side and is dragged low round the front into the carry. It never goes back
overhead. The camera sits behind the right shoulder: behind the fighter the head stays above
head height, and it comes down only once it is forward of the right shoulder.

The target rows hold what the client measured: about .4 block of slide from the first blow,
.3 from the second (see the push shares in hammer_light.py).
"""
H1 = 8.25                # contact of the rise
SQUEEZE = .8             # the loop over the head runs a quarter faster than it was first drawn


def w(t):
    """Old clock of the loop over the head to the clock it has now."""
    return t if t <= H1 else H1+(t-H1)*SQUEEZE if t <= 14.5 else t-(14.5-H1)*(1-SQUEEZE)


Y1, H2 = w(14.5), w(16.5)   # first yield 13.25, contact of the drop 15.25
Y2 = H2+3.75             # second yield: the head is behind the right shoulder, above the head
H3 = Y2+4.5              # contact of the cross
DRIVE = 2.5              # so long the cross stays on the target before the target gives
G2, G3 = 5.0, 2.5        # length of the entries from rest
G3F, BACK = 3.0, -.45    # with forward held the gather steps back: the fighter walked in while waiting
T1, T2, T3 = .73, .86, 1.12   # travel at the first yield, at the second and at the cross
TP = T2+.28                   # and at the standing slam, which steps in after the target
CARRY = (0, .35, -.33, -.62, -1.52, .73, (-.98, .15, .10))
HOME = (0, 0, .59, -36, -72, 8, 0)
# The drum keeps the face its motion brings. A key names a face only where the head has to lie a
# certain way, on the ground or in the carry, and then either end of the head may be the one.
# KEEP marks a yield or a contact: no turn toward a later named face begins before it, so every
# branch shares the same drum up to there.
KEEP = 'keep'


def flat(t, side, push, lift, x, y, z, *_):
    """A key whose drum lies level, face A a quarter turn to the right of the shaft seen from above:
    the side it has in the carry. A follow-through keyed this way never rolls the head over, so it
    needs no roll back before it rests."""
    dx, dy = x-side, y-push
    n = (dx*dx+dy*dy)**.5
    return (t, side, push, lift, x, y, z, (round(dy/n, 3), round(-dx/n, 3), 0))


def at(base, rows):
    return [(base+r[0], *r[1:]) for r in rows]


def warped(rows):
    return [(w(r[0]), *r[1:]) for r in rows]


BODY = warped([
    (10, .52, .04, .05, .64, 27, 30, -8, 2),
    (11.5, .62, -.05, .04, .63, 30, 38, -4, -5),
    (12.8, .68, -.02, .08, .65, 8, 2, 6, 0),
    (13.7, .71, .04, .05, .71, -8, -18, 2, 5),
    (14.5, T1, .01, .03, .70, -6, -10, -10, 2),
    (15.2, .77, 0, .08, .67, -3, -5, 2, 0),
    (15.9, .80, 0, .13, .62, -1, -2, 14, 0),
])+at(H2, [
    (0, .82, 0, .15, .60, 0, 0, 22, 0),
    (.25, .82, 0, .16, .59, 0, 0, 26, 0),
    (.75, .82, 0, .16, .57, 0, 0, 31, 0),
    (1.5, .83, -.02, .10, .61, -10, -18, 14, -2),
    (2.7, .84, -.05, .02, .66, -26, -48, 2, -5),
    (3.75, T2, -.07, -.03, .64, -36, -70, -2, -6),
])
HAMMER = [
    # The rise: low along the right side, then up and in, cap first under the ribs.
    (6.0, 0, .36, -.19, -2.0, .18, .77),
    (6.75, 0, .36, -.16, -1.75, .79, .80),
    (7.5, -.03, .28, -.13, -1.10, 1.06, .86),
    (8.25, -.06, .24, -.10, -.45, 1.27, 1.05),
    (8.7, -.05, .28, -.04, -.36, 1.38, 1.45),
    (9.15, -.03, .34, .05, -.25, 1.50, 1.95),
    (9.5, -.01, .34, .15, .05, 1.45, 2.30),
]+warped([
    (10.25, 0, .30, .28, .42, 1.32, 2.58),
    (11.0, .05, .20, .42, 1.05, .65, 2.75),
    (11.75, .05, .14, .46, 1.10, -.20, 2.72),
    (12.5, .02, .12, .48, .50, -1.0, 2.60),
    (13.2, 0, .10, .50, -.40, -1.15, 2.70),
    (13.85, -.04, .08, .52, -.80, -.85, 3.05),
    (14.5, -.03, .06, .54, -.35, -.40, 3.50, KEEP),
    (15.2, -.01, .16, .56, -.10, .45, 3.55),
    (15.8, 0, .30, .56, 0, 1.26, 3.20),
    (16.2, 0, .40, .50, 0, 1.57, 2.78),
])+at(H2, [
    (0, 0, .46, .42, 0, 1.70, 2.45),
    (.35, 0, .46, .40, 0, 1.71, 2.40),
    # Off the skull, back over the right shoulder above the head.
    (1.0, -.02, .40, .46, -.20, 1.45, 2.85),
    (1.8, -.05, .30, .54, -.55, .95, 3.25),
    (2.7, -.08, .20, .58, -1.00, .05, 3.40),
    (3.25, -.10, .16, .56, -1.50, -.70, 3.30),
    (3.75, -.10, .16, .52, -2.00, -.85, 3.00, KEEP),
])
# As measured in the client: a pushed target starts to slide three to four ticks after the hit.
TARGET = [(0, 0, 2.86, 0, 0, 0), (8.25, 0, 2.86, 0, 0, 0), (8.75, 0, 2.86, 6, 0, 0), (9.5, 0, 2.86, 10, 0, 3),
          (12.0, 0, 2.88, 4, 0, 0), (15.25, 0, 3.17, 0, 0, 0), (15.5, 0, 3.19, 5, .04, 0), (16.2, 0, 3.23, 8, .08, 0),
          (17.6, 0, 3.27, 2, 0, 0), (19.0, 0, 3.27, 0, 0, 0), (22.5, 0, 3.56, 0, 0, 0), (24.0, 0, 3.58, 0, 0, 0)]
STEPS = {'r': [(-.22, -.07), (2.75, 5.25, -.30, .60, .12)],
         'l': [(.20, .22), (.25, 2.5, .24, .52, .14), (w(9.3), w(12.0), .30, 1.24, .16)]}
LABELS = [(0, 'drag, step, step'), (8.25, 'HIT 1 rise'), (w(9), 'lasso'), (Y1, 'drop'), (H2, 'HIT 2 drop'),
          (H2+1.0, 'lifts back over the shoulder'), (Y2, 'behind the shoulder')]

# From rest into the drop: gather, then heave the head up behind the right shoulder.
PRE2_BODY = [
    (0, *HOME),
    (1.4, -.05, -.05, .52, -44, -84, 16, -6),
    (3.0, -.02, 0, .62, -28, -52, 4, -6),
    (4.2, 0, .02, .69, -12, -22, -8, -1),
]
PRE2_HAMMER = [
    (0, *CARRY),
    (1.2, 0, .34, -.30, -.66, -1.56, .70),
    (2.4, -.03, .28, -.05, -.80, -1.50, 1.45),
    (3.4, -.05, .16, .30, -.80, -1.25, 2.45),
    (4.3, -.04, .08, .50, -.60, -.85, 3.20),
]
# From rest into the cross or the plant: the head swings out of the carry, round the right side and up.
PRE3_BODY = [
    (0, *HOME),
    (1.2, -.05, -.04, .57, -38, -76, 8, -4),
]
PRE3_HAMMER = [
    (0, *CARRY),
    (1.2, -.03, .30, 0, -1.20, -1.40, 1.50),
]
PRE3F_BODY = [
    (0, *HOME),
    (1.0, -.03, -.05, .54, -38, -76, 12, -3),
    (2.0, -.06, -.04, .60, -38, -74, 4, -5),
]
PRE3F_HAMMER = [
    (0, *CARRY),
    (1.0, 0, .34, -.25, -.90, -1.50, 1.00),
    (2.0, -.05, .26, .15, -1.40, -1.25, 2.00),
]


def route(name):
    clip = name.startswith('c_')
    if clip:
        name = name[2:]
    body, hammer, target, labels = list(BODY), list(HAMMER), list(TARGET), list(LABELS)
    steps = {k: list(v) for k, v in STEPS.items()}
    pin = None
    forward = name == 'stopf'
    if forward:
        name = 'stop'
    if name == 'single':
        # No second press: the head comes over, falls past the right side and swings back to rest.
        # It shares the first tick and a half with the drop, so a join there can blend.
        body = [r for r in body if r[0] <= Y1]+at(Y1, [
            (.7, T1, 0, .07, .68, -3, -5, 0, 0),
            (1.3, T1, 0, .10, .64, -2, -4, 10, 0),
            (2.2, T1, .02, .06, .58, -14, -28, 16, 2),
            (3.6, T1, 0, -.03, .55, -32, -62, 16, -4),
            (5.0, T1, -.03, -.02, .56, -38, -76, 12, -4),
            (6.8, T1, *HOME),
        ])
        hammer = [r for r in hammer if r[0] <= Y1]+at(Y1, [
            (.7, -.01, .16, .56, -.10, .55, 3.55),
            (1.3, 0, .30, .56, 0, 1.20, 3.25),
            (2.0, -.03, .34, .40, -.35, 1.55, 2.60),
            (2.8, -.06, .36, .14, -.95, 1.45, 1.75),
            (3.6, -.06, .36, -.10, -1.35, .75, 1.00),
            flat(4.5, -.03, .35, -.26, -1.25, -.20, .60),
            flat(5.5, -.01, .35, -.32, -.90, -1.10, .60),
            (6.8, *CARRY),
            (8.5, *CARRY),
        ])
        steps['l'] += [(Y1+2.0, Y1+4.4, .20, T1+.22, .12)]
        steps['r'] += [(Y1+4.4, Y1+6.8, -.22, T1-.07, .08)]
        target = [r for r in target if r[0] <= 14]
        labels = [r for r in labels if r[0] < Y1]+[(Y1, 'no press: falls right, swings back'), (Y1+6.8, 'carry')]
        end = Y1+9
    elif name == 'stop':
        # No third press: the head sinks from behind the shoulder into the carry.
        body += at(Y2, [
            (1.3, T2, -.07, -.04, .60, -38, -76, 4, -5),
            (2.8, T2, -.03, -.02, .58, -37, -74, 8, -2),
            (4.2, T2, *HOME),
        ])
        hammer += at(Y2, [
            (.9, -.08, .22, .30, -1.60, -1.20, 2.30),
            (1.9, -.04, .30, .05, -1.30, -1.45, 1.60),
            (2.9, 0, .35, -.22, -.90, -1.55, 1.00),
            (4.0, *CARRY),
            (5.5, *CARRY),
        ])
        steps['l'] += [(Y2+.4, Y2+2.6, .20, T2+.22, .11)]
        steps['r'] += [(Y2+2.6, Y2+4.0, -.22, T2-.07, .04)]
        labels += [(Y2, 'no press: sinks behind'), (Y2+4.0, 'carry')]
        end = Y2+6
    elif name in ('travel', 'miss'):
        hit = name == 'travel'
        C = H3-Y2           # the contact on this branch's clock
        E = C+DRIVE         # the target gives
        # The hips turn first and haul the head round the right side, down from above the
        # shoulder to the chest. The cap meets the chest before the weight does.
        body += at(Y2, [
            (1.2, .88, -.05, 0, .62, -24, -66, 2, -5),
            (2.4, .93, -.01, .04, .58, -4, -44, 6, -4),
            (3.4, .99, .03, .05, .56, 16, -14, 8, -3),
            (C, 1.03, .05, .03, .54, 28, 10, 8, -2),
        ])
        hammer += at(Y2, [
            (.9, -.10, .20, .40, -2.25, -.40, 2.75),
            (1.8, -.09, .26, .28, -2.20, .15, 2.35),
            (2.65, -.06, .33, .14, -2.00, .68, 1.95),
            (3.3, -.03, .40, .06, -1.70, 1.10, 1.70),
            (3.8, -.02, .45, .02, -1.35, 1.42, 1.55),
            (4.2, -.01, .48, .01, -.95, 1.52, 1.50),
            (C, 0, .50, 0, -.66, 1.56, 1.48, KEEP),
        ])
        steps['l'] += [(Y2+2.5, Y2+C+.5, .32, T3+.58, .16)]
        if hit:
            # The cap stays on the chest while the hips and the back leg come through behind it.
            # When the target gives, the arms throw it off and the head goes with it.
            body += at(Y2, [
                (C+.5, 1.05, .06, .06, .53, 32, 18, 12, -2),
                (C+1.3, 1.09, .07, .15, .49, 38, 30, 20, 0),
                (E, T3, .08, .27, .45, 43, 42, 28, 0),
                (E+1.1, T3+.10, .08, .31, .50, 48, 60, 16, 3),
                (E+2.2, T3+.11, .10, .28, .46, 56, 76, 26, 6),
                (E+3.6, T3+.10, .10, .20, .44, 52, 72, 32, 6),
                (E+5.0, T3+.09, .06, .14, .46, 30, 40, 30, 2),
                (E+7.2, T3+.08, 0, .08, .48, 0, -6, 26, -3),
                (E+9.2, T3+.07, -.05, .02, .50, -26, -48, 20, -5),
                (E+11.2, T3+.06, -.05, -.02, .55, -36, -70, 10, -3),
                (E+13.0, T3+.05, *HOME),
            ])
            hammer += at(Y2, [
                (C+.5, 0, .47, 0, -.65, 1.54, 1.47),
                (C+1.3, -.01, .37, -.01, -.64, 1.50, 1.45),
                (E, -.02, .25, -.02, -.62, 1.46, 1.44, KEEP),
                (E+.5, -.01, .36, 0, -.66, 1.83, 1.46),
                (E+1.1, 0, .46, .04, -.40, 2.14, 1.55),
                # Past the target line: the head drops to the ground on the far side and is dragged
                # round in front of the feet to the right hip.
                (E+2.0, .04, .44, -.04, .35, 2.05, 1.22),
                (E+3.0, .03, .36, -.16, .85, 1.65, .72),
                flat(E+3.8, .02, .33, -.22, 1.00, 1.28, .50),
                flat(E+4.8, .02, .33, -.24, .92, 1.22, .48),
                flat(E+6.4, .03, .38, -.30, .20, 1.55, .47),
                flat(E+8.0, -.02, .38, -.30, -.80, 1.25, .47),
                flat(E+9.6, -.05, .37, -.31, -1.40, .45, .48),
                flat(E+11.0, -.04, .36, -.32, -1.45, -.50, .52),
                flat(E+12.2, -.02, .35, -.33, -1.10, -1.20, .62),
                (E+13.6, *CARRY),
                (E+15.2, *CARRY),
            ])
            steps['r'] += [(Y2+C+.7, Y2+C+2.7, -.36, T3-.06, .05), (Y2+E+9.25, Y2+E+11.75, -.22, T3+.05-.07, .08)]
            steps['l'] += [(Y2+E+6.0, Y2+E+8.75, .20, T3+.05+.22, .11)]
            target += [(H3, 0, 3.58, 0, 0, 0), (H3+.4, 0, 3.58, 8, 0, 6), (H3+DRIVE, 0, 3.60, 14, 0, 8),
                       (H3+DRIVE+1.2, 0, 4.2, 20, 0, 8), (H3+DRIVE+5, 0, 5.9, 10, 0, 0)]
            labels += [(Y2, 'hips haul it round'), (H3, 'HIT 3 cross'), (H3+.5, 'weight comes in behind'),
                       (H3+DRIVE, 'throws it off'), (Y2+E+3.8, 'drops on the far side'), (Y2+E+6, 'dragged round'), (Y2+E+13.6, 'carry')]
            end = Y2+E+15.75
        else:
            # Nothing stops the head: the body is pulled round after it before it can gather.
            body += at(Y2, [
                (C+.8, T3+.04, .10, .20, .46, 56, 76, 22, 4),
                (C+1.8, T3+.08, .12, .14, .47, 70, 100, 12, 10),
                (C+3.0, T3+.10, .08, .04, .58, 58, 92, -4, 8),
                (C+4.4, T3+.10, .03, .04, .58, 26, 40, 6, 2),
                (C+6.0, T3+.08, -.02, .04, .50, -6, -12, 20, -3),
                (C+7.6, T3+.06, -.06, 0, .50, -28, -50, 18, -6),
                (C+9.2, T3+.04, -.05, -.02, .55, -36, -70, 10, -3),
                (C+10.8, T3+.03, *HOME),
            ])
            hammer += at(Y2, [
                (C+.6, 0, .50, 0, -.15, 1.85, 1.46),
                (C+1.2, .05, .40, .02, .65, 1.70, 1.38),
                (C+2.0, .08, .32, -.08, 1.35, .95, 1.02),
                flat(C+2.9, .08, .32, -.22, 1.45, .25, .60),
                flat(C+3.8, .08, .34, -.28, 1.35, .15, .49),
                flat(C+5.0, .06, .37, -.30, .90, 1.00, .48),
                flat(C+6.2, 0, .38, -.30, -.20, 1.45, .47),
                flat(C+7.4, -.04, .38, -.30, -1.10, .95, .47),
                flat(C+8.6, -.05, .37, -.31, -1.45, 0, .50),
                flat(C+9.9, -.02, .36, -.32, -1.25, -.90, .58),
                (C+11.6, *CARRY),
                (C+13, *CARRY),
            ])
            steps['r'] += [(Y2+C-.25, Y2+C+2.0, -.14, T3+.62, .14), (Y2+C+7.8, Y2+C+10.0, -.22, T3+.03-.07, .10)]
            steps['l'] += [(Y2+C+5.0, Y2+C+7.6, .20, T3+.03+.22, .13)]
            target = [(0, 8, 3, 0, 0, 0), (60, 8, 3, 0, 0, 0)]
            labels += [(Y2, 'hips haul it round'), (H3, 'pass, no stop'), (H3+1, 'overrun'), (Y2+C+3.8, 'falls back, swings under'),
                       (Y2+C+11.6, 'carry')]
            end = Y2+C+13.5
    elif name == 'plant':
        # Standing: the head goes on up from behind the shoulder, comes over the top and is driven down onto its far rim.
        body += at(Y2, [
            (1.3, T2+.05, -.06, -.04, .56, -36, -70, 10, -5),
            (2.6, T2+.22, -.02, .02, .68, -14, -26, -10, -2),
            (3.5, T2+.33, 0, .04, .71, -4, -6, -14, 0),
            (4.2, TP, 0, .08, .66, 0, 0, 4, 0),
            (4.9, TP, 0, .10, .60, 0, 0, 14, 0),
            (5.25, TP, 0, .10, .56, 0, 0, 18, 0),
            (6.6, TP, 0, .06, .44, 2, 3, 26, 0),
            (8.0, TP, -.01, .08, .54, -2, -4, 20, -2),
            (9.0, TP, -.05, .04, .54, -16, -30, 24, -6),
            (10.4, TP, -.08, 0, .53, -32, -62, 20, -8),
            (12.0, TP, -.03, 0, .57, -36, -72, 10, -2),
            (13.5, TP, *HOME),
        ])
        hammer += at(Y2, [
            (.8, -.08, .14, .50, -1.20, -.90, 3.20),
            (1.7, -.05, .10, .54, -.70, -.65, 3.42),
            (2.7, -.03, .08, .54, -.35, -.35, 3.50),
            (3.5, -.02, .08, .54, -.12, 0, 3.52),
            (4.1, 0, .20, .50, -.03, .85, 3.25),
            (4.5, 0, .30, .44, 0, 1.50, 2.30),
            (4.9, 0, .30, .34, 0, 1.76, 1.42),
            (5.25, 0, .26, .26, 0, 1.80, .90, (0, .27, .96)),
            (6.6, 0, .30, .10, 0, 1.80, .90, (0, .18, .98)),
            (8.0, 0, .28, .22, 0, 1.80, .92, (0, .26, .96)),
            (8.8, -.03, .32, .10, -.30, 1.62, 1.25),
            (9.8, -.06, .34, -.14, -1.10, .75, .95),
            (10.8, -.03, .35, -.26, -1.15, -.45, .62),
            flat(11.8, 0, .35, -.32, -.72, -1.36, .64),
            (13.0, *CARRY),
            (14.5, *CARRY),
        ])
        pin = (Y2+5.25, Y2+8.0)
        steps['r'] += [(Y2+.6, Y2+3.0, -.36, TP+.30, .16), (Y2+11.4, Y2+13.6, -.22, TP-.07, .11)]
        steps['l'] += [(Y2+2.4, Y2+4.2, .34, TP+.43, .10), (Y2+9.2, Y2+11.4, .20, TP+.22, .11)]
        target = [r for r in target if r[0] <= 22.5]+[
            (Y2+3, 0, 3.56, 0, 0, 0), (Y2+4.55, 0, 3.58, 0, 0, 0), (Y2+5.0, 0, 3.58, 10, .05, 0),
            (Y2+9, 0, 3.6, 14, .05, 0), (Y2+10.5, 0, 4.4, 20, 0, 0)]
        labels += [(Y2, 'on up'), (Y2+3.4, 'over the top'), (Y2+4.6, 'HIT 3 slam'), (Y2+5.3, 'PIN rim'),
                   (Y2+8.0, 'release, drag home'), (Y2+13, 'carry')]
        end = Y2+15
    spec = dict(body=body, hammer=hammer, steps=steps, target=target, labels=labels, end=end, pin=pin)
    if not clip:
        return spec
    return spec | cut('stopf' if forward else name, spec)


def cut(name, spec):
    """Clip-local timeline: an entry from rest, then the flow from the yield of the blow before."""
    start, gather, pre_body, pre_hammer, contact, leave = {
        'single': (0, 0, [], [], H1, Y1),
        'stop': (Y1, G2, PRE2_BODY, PRE2_HAMMER, H2, Y2),
        'stopf': (Y1, G2, PRE2_BODY, PRE2_HAMMER, H2, Y2),
        'travel': (Y2, G3F, PRE3F_BODY, PRE3F_HAMMER, H3, None),
        'miss': (Y2, G3F, PRE3F_BODY, PRE3F_HAMMER, H3, None),
        'plant': (Y2, G3, PRE3_BODY, PRE3_HAMMER, Y2+4.5, None),
    }[name]
    # The blend into a flow entry ends before the contact: until then the pose is still pulled
    # toward the tail it left, and the blow lands late and beside its mark.
    return dict(start=start, gather=gather, pre_body=pre_body, pre_hammer=pre_hammer,
                contact=contact, leave=leave, name=name, blend=1.5,
                back=BACK if name in ('travel', 'miss', 'stopf') else 0)
