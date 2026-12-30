"""The carry by what the feet do, as loops to look at and to check: every sample is tested
for the head against body and ground. The game binds rest and run through the stance file
(kit.hammer.Weapon.pack). Walk, crouch and air have no slot there yet."""
from kit import Motion, Move, key
from kit.hammer import HAMMER, STYLE

FREE = Motion(plants=(("right_toe", 0, .25, "release"), ("left_toe", 0, .25, "release")))


def loop(names, beat):
    # A drawing begins and ends on its feet in the carry. The stance holds in between.
    order = [*names, names[0]] if len(names) > 1 else [names[0], names[0]]
    keys = (key(0, "carry"), *(key(3+i*beat, name) for i, name in enumerate(order)),
            key(6+(len(order)-1)*beat, "carry"))
    # A stance strikes nothing. The kit wants a live span, so it gets a sliver.
    return Move(keys, live=(.25, .5), versions={"loop": FREE}, weapon=HAMMER, style=STYLE)


moves = {
    "rest": (loop(["carry"], 4), [3]),
    "walk": (loop(["walk", "walk2"], 5), [3, 8]),
    "run": (loop(["run", "run2"], 4), [3, 7]),
    "crouch": (loop(["crouch"], 4), [3]),
    "air": (loop(["air"], 4), [3]),
}
