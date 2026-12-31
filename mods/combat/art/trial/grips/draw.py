"""A slow draw to the butt, a one-handed sweep and a catch. Grip study only."""
from kit import Motion, Move
from kit.hammer import HAMMER, STYLE, hold

# The rear hand braces the butt. The forward fist slides down to meet it.
ready = dict(grip=(6, 6, 8), blade=(90, 2), slide=6, spread=-13,
             height=10, lean=9, twist=0, turn=78)
keys = (
    hold(0, **ready),
    hold(7, "wind", grip=(6, 5, 6), blade=(105, 4), slide=5, spread=-12,
         height=8.8, lean=14, twist=20, turn=78),
    hold(17, grip=(6, 8, 1), blade=(144, 24), slide=-3, spread=-5,
         height=9, lean=5, twist=55, turn=78),
    hold(21, "wind", grip=(7, 7, 6), blade=(117, 11), slide=-3, spread=-5,
         height=8.4, lean=17, twist=22, turn=78, release=(-4, 1, 0)),
    hold(25, "pass", grip=(4, 6, 10), blade=(58, 0), slide=-3, spread=-5,
         height=9, lean=18, twist=-21, turn=78, release=(-9, 1, -4)),
    hold(29, "strike", grip=(0, 7, 11), blade=(23, 7), slide=-3, spread=-5,
         height=9.5, lean=17, twist=-43, turn=78, release=(-10, 0, -4)),
    hold(36, grip=(2, 5, 10), blade=(46, -5), slide=-2, spread=-6,
         height=8, lean=21, twist=-24, turn=78, release=(-5, -1, -2)),
    hold(42, grip=(4, 5, 9), blade=(73, -6), slide=-1, spread=-7,
         height=8, lean=17, twist=-9, turn=78),
    hold(54, **ready),
)
move = Move(keys, live=(25, 29), weapon=HAMMER, style=STYLE, quiet=True,
            versions={"still": Motion()})
