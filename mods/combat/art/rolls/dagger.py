"""The solo dagger's roll: a cartwheel on the empty hand, the knife free all the way over."""
from dataclasses import replace
from math import asin, cos, degrees, radians, sin

from kit.roll import OFF_HAND, Roll, Shape, grip, level

READY = level(Shape(twist=18, lean=6, arm=(28, 48, 12, 62), blade=(8, 52), free=OFF_HAND,
                    legs=((-10, 6, 12), (14, 6, 16))))


def wheel(spoke):
    """The knife arm in the plane of the wheel: degrees up from straight out to the right.
    Gives the arm's heading and dip and the blade lying along the turn, point first."""
    lead = spoke+90
    return (90, -spoke), ((90, lead) if lead <= 90 else (-90, 180-lead))


def post(reach):
    """The empty arm in the plane of the wheel: degrees round from hanging down, through
    straight out to the left at 90, to overhead at 180."""
    return -90, 90-reach


def flat(angle):
    """A blade in the plane of the wheel: degrees round from straight down, through left."""
    return (-90 if sin(radians(angle)) > 0 else 90), degrees(asin(-cos(radians(angle))))


def key(tick, turn, legs, knife=None, hand=None, **more):
    changes = dict(turn=(turn, 0, 0), legs=legs, twist=0, lean=0) | more
    if knife is not None:
        # The blade lies back along the turn, so its point never leads into the floor.
        spoke, fold = knife
        (heading, dip), (way, rise) = wheel(spoke)
        changes |= dict(arm=(heading, dip, 0, fold), blade=(-way, -rise))
    if hand is not None:
        reach, fold = hand
        # A knife in this hand, as the mirrored roll and the pair have it.
        changes |= dict(free=(*post(reach), 0, fold), blade_l=flat(reach-90))
    return tick, replace(READY, **changes)


POINTED = (0, 60)  # the blade while the knife arm points at whoever is ahead
WHY = "the arm is as long as the head is tall, so the wheel hops and the hand only reaches"

# To the left, the side of the empty hand: a quick kick in, a hung open star, a whip down.
# Legs are right then left: swing, splay, knee.
LEFT = Roll(
    keys=(
        (0, READY),
        key(1, 12, ((-6, 4, 26), (4, 24, 32)), twist=8, lean=4, bank=-6,
            arm=(60, 36, 10, 50), blade=(40, 60), free=(-100, 50, 0, 24),
            eye=(.5, -.2, .65, 10, 62), eye_l=(-.55, -.55, .6, 15, 50)),
        key(2, 75, ((10, 45, 2), (-6, 60, 4)), knife=(-20, 8), hand=(40, 10), lean=6, twist=8,
            eye=(.62, .2, .6, 30, 80), eye_l=(-.8, -.62, .6, 15, 50)),
        key(3, 135, ((10, 60, 0), (-10, 62, 0)), knife=(10, 6), hand=(165, 5), lean=8,
            twist=12, head=(0, 18),
            eye=(.5, .5, .62, -30, 66), eye_l=(-.9, -.95, .5, 15, 50)),
        key(4, 172, ((10, 62, 0), (-10, 62, 0)), knife=(32, 5), hand=(176, 4), lean=8,
            twist=12, head=(0, 22),
            eye=(.1, .42, .8, -70, 10), eye_l=(-.9, -.98, .5, 15, 50)),
        key(5, 210, ((10, 62, 0), (-10, 62, 0)), knife=(0, 5), hand=(172, 4), lean=8,
            twist=12, head=(0, 18),
            eye=(-.34, .1, .85, -100, -40), eye_l=(-.9, -.9, .5, 15, 50)),
        key(6, 296, ((4, 50, 2), (-6, 70, 0)), hand=(112, 6), lean=4, twist=6,
            arm=grip(10, 10, 30, POINTED), blade=POINTED,
            eye=(-.1, -.3, .8, -40, 30), eye_l=(-.7, .3, .6, 15, 50)),
        key(7, 350, ((0, 25, 14), (0, 20, 6)), twist=10, lean=6,
            arm=(34, 44, 12, 70), blade=(8, 50), free=(-100, 56, 0, 26),
            eye=(.3, -.34, .7, -18, 46), eye_l=(-.5, -.6, .55, 15, 50)),
        key(8, 362, ((-8, 10, 22), (12, 6, 22)), twist=16, lean=6,
            arm=READY.arm, blade=READY.blade, free=OFF_HAND),
        (9, replace(READY, turn=(360, 0, 0))),
    ),
    plants=(("foot_r", 0, 1), ("foot_l", 1, 2), ("foot_r", 6, 7.5), ("foot_l", 7.5, 9)),
    hops={2: (14.5, .95)}, brushes=(("hand_l", 3.5, 4.75, WHY),),
    protect=(1, 6), cost=25, rest=5, leave=7,
    strokes=(dict(name="over", at=(3, 5.5)),),
    exits=("after roll",), blade=8.5, show=(3, 4.5, 6),
)

# To the right the fist that holds the knife posts on its knuckles, the blade flat on the floor
# ahead, and tears up off it as the feet come down: the cut is on the way out, not in.
RIGHT = LEFT.mirror(strokes=(dict(name="up", at=(4.5, 6.5)),)).edit({
    0: vars(READY), 9: vars(READY) | dict(turn=(-360, 0, 0)),
    1: dict(arm=(84, 52, 0, 30), blade=(70, 30), free=(-70, 44, 0, 30), twist=10,
            legs=((-6, 22, 30), (8, 4, 30)),
            eye=(.6, -.5, .6, 30, 30), eye_l=(-.5, -.4, .6, 15, 50)),
    7: dict(arm=(50, 20, 10, 50), blade=(20, 74), free=(-100, 56, 0, 26),
            legs=((0, 2, 3), (0, 55, 30)),
            eye=(.4, .1, .7, -10, 70), eye_l=(-.5, -.6, .55, 15, 50)),
    8: dict(arm=READY.arm, blade=READY.blade, free=OFF_HAND, twist=18,
            legs=((-8, 4, 20), (12, 12, 20)),
            eye=READY.eye, eye_l=READY.eye_l),
})
# The dagger always wheels over a hand on the floor. Forward and back the body turns a
# quarter first, so the empty hand leads, and turns back as the feet come down.
FORWARD = LEFT.face(90, (0, 1.5), (6.5, 9), way="forward")
BACK = replace(LEFT, hops={2: (13, .8)}).face(-90, (0, 1.5), (6.5, 9), way="back", strokes=())

rolls = {"dagger left": LEFT, "dagger right": RIGHT, "dagger forward": FORWARD,
         "dagger back": BACK}
