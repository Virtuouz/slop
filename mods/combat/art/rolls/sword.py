"""The sword's roll: small and tucked tight as a fist over the empty hand, the blade held
out to the side as the axle it turns on, and up out of it already loaded."""
from dataclasses import replace

from kit.roll import OFF_HAND, Roll, Shape, grip, level

READY = level(Shape(twist=18, lean=4, arm=(36, 40, 18, 74), blade=(34, 66), free=OFF_HAND,
                    legs=((-10, 6, 12), (14, 6, 16)), eye=(.38, -.32, .8, -20, 64)))
AXLE = (88, 6)  # the blade straight out to the right: a tumble never brings it to the floor
HELD = grip(14, 34, 84, AXLE)


def key(tick, tumble, legs, **more):
    changes = dict(turn=(0, tumble, 0), legs=legs, twist=0, arm=HELD, blade=AXLE,
                   eye=(.5, -.5, .6, 80, 0), eye_l=(-.45, -.7, .5, 15, 50)) | more
    return tick, replace(READY, **changes)


# Forward. Legs are right then left: swing, splay, knee.
FORWARD = Roll(
    keys=(
        (0, READY),
        key(1, 16, ((-14, 6, 34), (56, 6, 78)), lean=22, twist=10, head=(0, 16),
            arm=grip(70, 44, 60, (110, 30)), blade=(110, 30), free=(-8, 62, 0, 14),
            eye=(.6, -.36, .6, 60, 30), eye_l=(-.3, -.5, .7, 15, 50)),
        key(2, 66, ((34, 6, 34), (96, 8, 104)), lean=30, head=(0, 38), free=(-6, 20, 0, 6),
            eye_l=(-.25, -.6, .8, 15, 50)),
        key(3, 128, ((100, 8, 112), (112, 8, 118)), lean=38, head=(0, 44),
            free=(-16, 30, 20, 66)),
        key(4, 196, ((112, 8, 122), (114, 8, 122)), lean=42, head=(0, 46),
            free=(-16, 36, 20, 100)),
        key(5, 268, ((108, 8, 124), (104, 8, 120)), lean=40, head=(0, 40),
            free=(-20, 40, 20, 90)),
        key(6, 336, ((96, 10, 132), (86, 10, 128)), lean=34, head=(0, 6), twist=-24,
            arm=grip(96, 50, 40, (150, 14)), blade=(150, 14), free=(-70, 60, 0, 30),
            eye=(.62, -.5, .55, 110, -6), eye_l=(-.5, -.6, .55, 15, 50)),
        key(7, 356, ((30, 8, 60), (40, 8, 52)), lean=16, twist=-6,
            arm=grip(70, 52, 60, (90, 30)), blade=(90, 30), free=(-100, 66, 0, 24),
            eye=(.5, -.4, .7, 30, 50)),
        (8, replace(READY, turn=(0, 360, 0))),
    ),
    plants=(("foot_r", 0, .75), ("foot_l", .75, 2), ("hand_l", 2, 2.5), ("body", 2.5, 5.5),
            ("foot_r", 5.5, 7.25), ("foot_l", 7.25, 8)),
    protect=(0, 6), cost=25, rest=7, leave=6,
    exits=("after roll",), blade=15.4, way="forward", show=(2, 4, 6),
)

rolls = {"sword forward": FORWARD,
         "sword left": FORWARD.face(-90, (0, 2.5), (5.5, 8), way="left"),
         "sword right": FORWARD.face(90, (0, 2.5), (5.5, 8), way="right"),
         "sword back": FORWARD.reverse(leave=6)}
