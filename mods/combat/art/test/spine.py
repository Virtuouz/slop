"""A side-by-side rig study. Only the middle of the trunk changes between takes."""
from kit import Motion, Move, key

wind = dict(height=8, twist=114, lean=26, bank=-24, head=(-18, -10),
            arm=(136, 5, 12, 55), blade=(169, 44), free=(32, 12, -26, 58))
hang = dict(height=20, twist=6, lean=-78, bank=0, head=(0, -54),
            arm=(32, -81, 0, 18), blade=(160, 5), free=(-76, -81, 0, 18),
            feet=((-1, 10, -4), (1, 13, 1)))
slam = dict(height=7, twist=-12, lean=104, bank=9, head=(0, 28),
            arm=(7, 36, 10, 28), blade=(5, -7), free=(-24, 41, -6, 37))

free = (("right_toe", 0, 68, "release"),)
move = Move((
    key(0, "guard"),
    key(12, "draw", **wind),
    key(18, "draw", **wind),
    key(32, "crown", **hang),
    key(38, "crown", **hang),
    key(46, "bury", **slam),
    key(52, "bury", **slam),
    key(68, "guard"),
), live=(43, 47), versions={
    "before": Motion(plants=free),
    "after": Motion(plants=free, edits={
        12: dict(waist=(66, 12, 24)), 18: dict(waist=(66, 12, 24)),
        32: dict(waist=(4, -30, 0)), 38: dict(waist=(4, -30, 0)),
        46: dict(waist=(-6, 50, -8)), 52: dict(waist=(-6, 50, -8)),
    }),
}, off=((0, 68, "Follow the sword overhead and down."),))
