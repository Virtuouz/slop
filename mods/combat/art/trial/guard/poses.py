"""The poses the guard clips share. Sword in the right hand, as everywhere in the kit.

IDLE is the ready stance every cut begins in. WARD is the sword's guard with an empty other
hand, WALL the guard behind a shield."""
from kit import full

IDLE = full()
# The empty fist sits by the rear hip, on the side turned away from the enemy: nothing in
# it, so nothing of it in front. It leaves only to balance a blow, and says so.
TUCK = (-124, 68, 0, 24)
FLUNG = (-150, 44, 0, 16)
BALANCE = "thrown out behind to balance the blow"
# The cross ward: the sword hand comes across to the far shoulder and the blade stands up
# between the fighter and the blow, leaning out past the head. The sword shoulder leads and
# the weight sits on the rear leg.
WARD = full(height=9.2, twist=-24, lean=-4, shift=(.5, -2), head=(8, 2),
            hand=(-50, 6, 66), blade=(-90, 62), free=TUCK,
            eye=(-.24, -.3, .62, -90, 64), feet=((0, 0, 2.5), (1.5, 0, -2.5)))
# The deflection, which is the load of the counter: the standing blade is slapped flat, a
# level bar out past the far shoulder, and the whole body winds in behind it.
COIL = full(height=8, twist=-54, lean=8, bank=-6, shift=(1.5, -1), head=(32, 4),
            hand=(-36, 14, 86), blade=(-100, 4), free=(-100, 70, 0, 20),
            eye=(-.2, -.3, .6, -86, 6), feet=((0, 0, 2.5), (1.5, 0, -2.5)))
# Where the counter ends: thrown open, up on the lead leg, the blade high on the sword side.
OPEN = full(height=10.6, twist=64, lean=10, bank=8, shift=(-1.5, 2.5), head=(-26, -4),
            hand=(74, -28, 26), blade=(96, 34), free=(-158, 58, 0, 24),
            eye=(.52, -.04, .62, 66, 46), feet=((0, 0, 3), (1.5, 0, -3)))

CARRY = "the arm carries the shield"
# The wall: the shield side leads, the plate stands in front from chin to hip with the
# shoulder behind it, and the sword trails low behind the other hip as its counterweight.
WALL = full(height=8.8, twist=30, lean=7, shift=(-.5, -2), head=(-12, 4),
            hand=(118, 62, 30), blade=(158, -24), free=(8, 22, -20, 78), shield=(0, 84, 0),
            eye=(.8, -.8, .45, 40, -40), eye_off=(-.44, -.44, .5),
            feet=((-1.5, 0, -2.5), (0, 0, 2.5)))
# The ready stance with a shield: the plate hangs at the side, facing out.
READY = full(free=(-100, 70, 0, 30), shield=(-10, 70, 90), eye_off=(-.56, -.56, .5))
# The gather of the shove: everything drawn in behind the plate, over the rear leg.
GATHER = WALL | dict(height=7.6, twist=18, lean=2, shift=(-.5, -3.6), free=(2, 30, -20, 104),
                     shield=(0, 88, 0), eye_off=(-.4, -.5, .42))
# The shove: one stride in, the arm locked out, the shoulder and the rear leg in one line
# behind the plate, and the sword already up for the first cut.
DRIVE = full(height=8.4, twist=52, lean=30, bank=-4, shift=(-1, 3.5), head=(-30, -8),
             hand=(70, -52, 80), blade=(152, 28), free=(-4, 6, -20, 14), shield=(-6, 76, 0),
             eye=(.85, .1, .5, 70, 50), eye_off=(-.3, -.52, .8),
             feet=((-1.5, 0, -4), (0, 0, 4)))


def both(end):
    """Both feet stay where they are for the whole clip."""
    return (("right_toe", 0, end), ("left_toe", 0, end))
