"""A proposal for the press in the air. The hoist.

The head swings down past the hip, under, and up in front, and it does not stop: it climbs
and takes the fighter with it, hung beneath by both fists, stretched long, a little higher than
the jump went. It strikes on the way up. At the top it tips over backward and the fighter
drops with the head already behind: the landing is the carry."""
from kit import Motion, Move
from kit.hammer import CARRY, HAMMER, STYLE, feet, hold, phrase

# The carry, reached by going on over the top and down behind.
BACK = CARRY.blade[0]-180, 180-CARRY.blade[1]

HUNG = dict(off=-6.5, faces="across", exact=True)
keys = phrase(
    hold(0),
    # It drops from the carry, down the weapon side.
    hold(2.5, "wind", height=18, twist=50, lean=22, head=(0, 0), grip=(8, 5, -1),
         blade=(4, -158), off=-5.5, faces="across", feet=feet((4, 9, -3), (-3.5, 11, 3))),
    hold(4, "pass", height=25, twist=24, lean=10, head=(0, -10), grip=(8, 7, 4),
         blade=(2, -92), off=-6, faces="across", feet=feet((4, 15, -3), (-3.5, 17, 2))),
    # Up in front. Live.
    hold(5.5, "pass", height=30, twist=20, lean=6, bank=-8, head=(0, -24), grip=(5.5, 12, 6),
         blade=(0, -20), **HUNG, feet=feet((3.8, 19.5, -2.5), (-3.6, 21, 1))),
    hold(6.25, "pass", height=32.4, twist=-10, lean=-8, bank=-8, head=(0, -30),
         grip=(5.5, 15, 3), blade=(0, 25), **HUNG,
         feet=feet((3.7, 21.4, -2.5), (-3.6, 22.6, 1.2))),
    # Hung under it.
    hold(7, "over", height=34, twist=-20, lean=-12, bank=-8, head=(0, -34), grip=(5.5, 18, 0),
         blade=(0, 66), **HUNG, feet=feet((3.6, 22.8, -2.5), (-3.6, 23.6, 1.5))),
    hold(9, "settle", height=34.5, twist=10, lean=2, bank=-8, head=(0, -30),
         grip=(5.5, 16, 2), blade=(0, 96), **HUNG,
         feet=feet((3.6, 23.2, -3), (-3.6, 24.2, 2))),
    # It tips over backward and the fighter falls after it.
    hold(11, "wind", height=27, twist=40, lean=6, head=(-6, 0), grip=(7, 13, -3),
         blade=(0, 150), off=-5.5, faces="across", feet=feet((4, 17, -3), (-3.5, 16, 4))),
    hold(13, "pass", height=8.6, lean=16, blade=BACK, turn=CARRY.hold[1]-180, eye=CARRY.eye,
         exact=True),
    hold(15.5, "over", blade=BACK, turn=CARRY.hold[1]-180, eye=CARRY.eye, exact=True),
)
move = Move(keys, live=(4.5, 7.25), leave=11, weapon=HAMMER, style=STYLE,
            versions={"air": Motion(tuck=.01)})
