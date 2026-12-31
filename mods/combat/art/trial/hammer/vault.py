"""The press out of a sprint. The pole vault and the slam.

The run swings the head round and sets it in the ground ahead, to the weapon side. It stays
there and the haft is the pole. It leans back at the fighter, who swings through beside it
feet first with the chest to it, tips back until the trunk lies flat on the air as the haft
stands upright, and goes on past as it leans away. Nobody stands on it. Then the head tears
out of the ground and comes up behind.

The bow, two and a half ticks of it: trunk tipped far back, hips ahead, both legs straight
back, both fists behind the shoulder and the haft going on back and down from them. It is
the picture of the move. From it knees and elbows snap in, the hammer comes over the top,
and all of it goes straight down. It is live from 14.5 and lands with the fighter.

The head stays where it was set because every key of the ride is counted back from that
place, as in the finisher."""
from dataclasses import replace
from math import cos, radians, sin
from pathlib import Path
import sys

from kit import EASE, PIXEL, Motion, Move
from kit.hammer import CARRY, HAMMER, REACH, STYLE, feet, hold, onto, phrase

sys.path.insert(0, str(Path(__file__).parent))
from shared import crash, haul

# Blocks forward, between these ticks: the same span over which the kit carries free feet
# from the last step of the run to the landing, so the marks in the air mean what they say.
FAR, FROM, TO = 5, .5, 15.5
SPOT = 6, 40  # where the head is set: pixels right and ahead of where the move began
LOW = 7  # the middle of the head as it lies on the ground
LIFT = 21.5  # pixels the hips rise above the carry at the bow: what the game must lift


def gone(tick):
    """Pixels the root has travelled by this tick."""
    return FAR/PIXEL*EASE["settle"](max(0, min(1, (tick-FROM)/(TO-FROM))))


def flown(tick, up, ahead, right, left):
    """Hips this high and this far ahead of where the move began, whatever the root has done
    by then, and soles right, up and ahead of the hips. The vault's speed is drawn here."""
    forward = ahead-gone(tick)
    (a, b, c), (d, e, f) = right, left
    return dict(height=up, shift=(0, forward),
                feet=feet((a, up+b, forward+c), (d, up+e, forward+f)))


def ride(tick, stands, up, ahead, right, left, ease="pass", low=LOW, **changes):
    """A key on the pole. The head lies on its spot and the haft stands at this angle over
    the ground: under 90 it leans toward the fighter, over 90 away. The fists are where
    that puts them."""
    lean = radians(stands)
    fist = SPOT[0], low+REACH*sin(lean)-up, SPOT[1]-REACH*cos(lean)-ahead
    head = SPOT[0], low-up, SPOT[1]-ahead
    return hold(tick, ease, off=-6.5, exact=True, faces="across",
                **flown(tick, up, ahead, right, left),
                **onto(fist, head, over=stands > 90, near=(0, -90)), **changes)


# The ride: tick, the haft's angle over the ground, hips up and ahead, twist, lean, bank. Both
# fists stay on a haft that is longer than the arms, so the body can only pass the pole with
# the chest turned to it, as in the carry. Turned so, tipping back in the room is lean and
# bank together. Every row was fitted so that both arms reach.
RIDE = (
    (4, 20, 6, 9, 30, 30, -12),
    (4.5, 32, 12, 17, 50, -20, -22),
    (5, 45, 16, 21, 50, -18, -22),
    (5.5, 58, 21, 31, 70, -16, -38),
    (5.75, 64, 23, 35, 80, -8, -40),
    (6, 70, 24, 38.6, 80, -12, -50),
    (6.5, 80, 24.75, 44.6, 80, -14, -54),
    (7, 90, 25.5, 50.6, 80, -44, -76),
    (7.5, 101, 24.75, 55.6, 80, -28, -70),
    (8, 112, 24, 60.6, 80, -20, -64),
)
# Soles right, up and ahead of the hips at whole ticks of the ride.
LEGS = {4: ((4.5, -7.5, -5), (-3, -6.5, 7)), 5: ((4, -8.5, 4.5), (-3.5, -6, 7.5)),
        6: ((4, -5.5, 8.5), (-3.5, -4.5, 9)), 7: ((4, -4, 9.5), (-3.5, -5, 9)),
        8: ((4, -7, 7), (-3.5, -8.5, 5))}


def legs(tick):
    a, b = LEGS[int(tick)], LEGS[min(8, int(tick)+1)]  # between two whole ticks
    u = tick-int(tick)
    return tuple(tuple(x+(y-x)*u for x, y in zip(p, q)) for p, q in zip(a, b))


def round_again(k):
    """The same key after the haft has gone once over: its line counted one turn on."""
    heading, elevation = k.changes.get("blade", STYLE[k.pose].blade)
    return replace(k, changes=k.changes | dict(blade=(heading, elevation-360)))


BOW = dict(twist=10, lean=-50, bank=-10, head=(-8, 0), grip=(5.5, 7, -13), off=-6.3,
           faces="across", exact=True)
keys = phrase(
    hold(0),
    # Still running. The head swings out round the weapon side.
    hold(2, "wind", height=9.6, twist=40, lean=30, shift=(0, 1.5), head=(4, -8),
         grip=(8.4, 5, 6), blade=(112, 2), off=-5.5, faces="across",
         feet=feet((4.5, 3.5, 4), (-3, 0, -4))),
    hold(3, "pass", height=9.2, twist=-20, lean=20, bank=-10, shift=(1, 2), head=(8, -10),
         grip=(9, 6, 9), blade=(40, -8), off=-6, faces="across", exact=True,
         feet=feet((4.5, 0, -1), (-3, 2.5, 1))),
    # Set, ahead and to the side. From here to 8 the head lies still and the haft sweeps over
    # it: leaning back at the fighter, upright at 7, leaning away. The fighter never stands
    # on it. Chest to the pole, the hips swing through beside the fists feet first, rock
    # back until the trunk lies flat on the air over the head, and go on past.
    *(ride(*row[:4], *legs(row[0]), twist=row[4], lean=row[5], bank=row[6], head=(0, 8))
      for row in RIDE),
    # It tears out and comes up behind as the legs whip down and through.
    hold(9, "pass", **flown(9, 30.5, 66, (4, -12.5, -4.5), (-3.6, -12, -6.5)), twist=80,
         lean=-8, bank=-40, head=(0, 12), grip=(7, 2, -12), blade=(-10, -135), off=-6.4,
         faces="across", exact=True),
    hold(9.5, "pass", **flown(9.5, 31.3, 68.5, (3.9, -12.8, -7), (-3.5, -11.8, -8.5)), twist=45,
         lean=-40, bank=-32, head=(-4, 6), grip=(5.5, 5, -14), blade=(-20, -142), off=-6.4,
         faces="across", exact=True),
    # The bow: hips ahead, legs straight back, both fists behind the head and the haft going
    # on back and down from them, out to the weapon side where it does not hide the body.
    hold(10, "settle", **flown(10, 32, 71, (3.8, -13, -9.6), (-3.5, -11.5, -10.5)), **BOW,
         blade=(-18, -150)),
    hold(12.5, "pass", **flown(12.5, 31.6, 77, (3.8, -12, -9.9), (-3.5, -10.5, -10.8)),
         **BOW | dict(twist=0, lean=-58), blade=(-18, -150)),
    # Knees and elbows in. The hammer comes over the top.
    hold(14, "pass", **flown(14, 29, 80, (3.5, -5, 3), (-3.5, -6, 5.5)), twist=30, lean=30,
         head=(4, 20), grip=(5.5, 15, 4), blade=(-6, -232), off=-6.5, faces="ahead", exact=True),
    hold(14.5, "pass", **flown(14.5, 25, 81, (4, -7, .5), (-4, -8, 3.5)), twist=30, lean=30,
         head=(2, 16), grip=(5.5, 13, 7), blade=(0, -274), off=-7, faces="ahead", exact=True),
    hold(14.75, "pass", **flown(14.75, 22, 81.5, (4.5, -9, -2.5), (-4.5, -10, 1.5)), twist=30,
         lean=30, head=(0, 10), grip=(5.5, 11, 7), blade=(0, -304), off=-7.5, faces="up",
         exact=True),
    # Straight down, and the fighter with it.
    *map(round_again, (
        hold(15.5, "pass", **crash()),
        hold(16.5, "over", **crash(7.3, rise=3.5, lean=39, head=(0, 0))),
        *haul(16.5, 2.5, ease="pass"),
        hold(23.5, "over", blade=CARRY.blade, turn=CARRY.hold[1], eye=CARRY.eye, exact=True),
    )),
    calm=9,
)
# Take the ride and the bow out of the drawing and into the player step. Keep the
# feet on the ground until the pole is set. Finish the descent before the rebound.
TRAVEL = ((0, 0, 0), (.5, 0, 0), (4, 0, 9/16),
          *((t, (up-10.5)/16, ahead/16) for t, _, up, ahead, *_ in RIDE[1:]),
          (9, 20/16, 66/16), (10, LIFT/16, 71/16), (12.5, 21.1/16, 77/16),
          (14, 18.5/16, FAR), (14.75, 11.5/16, FAR), (15.5, 0, FAR), (23.5, 0, FAR))

move = Move(keys, live=(14.5, 15.75), leave=16.5, weapon=HAMMER, style=STYLE,
            markers=dict(big=0, plant=3.5, lift=8.5, slam=15.5, out=19), versions={
    "sprinting": Motion((0, FAR), over=(FROM, TO), travel=TRAVEL, fall_bonus={}, inherit_speed=True, plants=(
        ("left_toe", 0, .5), ("right_toe", 0, .5), ("right_toe", 15.5, 17),
        ("left_toe", 15.5, 17), ("left_toe", 19.5, 23.5), ("right_toe", 22.5, 23.5))),
})
