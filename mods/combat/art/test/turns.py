"""Quiet rehearsals. The catch after the fall is on the ground."""
from kit import Attitude, Motion, Move, Turn, key


def arc(height, forward):
    def point(t):
        u = max(0, min(1, (t-4)/16))
        return t, 4*height*u*(1-u), forward*u
    return tuple(point(i/4) for i in range(101))


flip = Motion(travel=arc(1.5, 2.5), turn=Turn((
    Attitude(4), Attitude(9, pitch=86, winding=True, ease="wind"),
    Attitude(15, pitch=288, winding=True),
    Attitude(20, pitch=360, winding=True, ease="strike"),
), eye=(0, -.1, .88)), edits={
    9: dict(lean=32, head=(0, 28), feet=((0, 5, 0), (0, 3, -2)), blade=(108, 8)),
    15: dict(lean=18, head=(0, -12), feet=((0, 4, -2), (0, 1, 0)), blade=(98, 12)),
})
wheel = Motion(step=(2.2, 0), over=(4, 20), travel=arc(1.35, 0), turn=Turn((
    Attitude(4), Attitude(20, roll=360, winding=True, ease="settle"),
)), edits={
    9: dict(feet=((-5, 1, 0), (4, 3, 0)), free=(-88, -50, -12, 22)),
    15: dict(feet=((-4, 3, 0), (5, 1, 0)), free=(-75, -18, -16, 30)),
})
fall = Motion(turn=Turn((
    Attitude(4), Attitude(9, pitch=-18, ease="wind"),
    Attitude(15, pitch=-90, lift=3.5, ease="wind"),
    Attitude(17, pitch=-82, lift=3, ease="strike"),
    Attitude(21, pitch=-90, lift=3.5, ease="settle"),
), pivot="feet"), edits={
    9: dict(lean=7, height=9, arm=(54, -12, 22, 54), free=(-46, -26, -14, 48)),
    15: dict(lean=1, height=10, head=(0, 24), free=(-88, 16, -15, 30)),
    20: dict(lean=2, height=10, twist=0, free=(-76, 32, -18, 40)),
    25: dict(lean=0, height=10, twist=0, arm=(62, 40, 12, 56), blade=(72, 52),
             free=(-64, 48, -18, 48)),
})
move = Move((
    key(0, "guard"),
    key(4, "guard", height=6, lean=27, head=(0, -14)),
    key(9, "guard", height=10, twist=0, lean=4, arm=(76, 18, 12, 36), blade=(8, 12)),
    key(15, "guard", "pass", height=10, twist=0, lean=2, arm=(72, 25, 10, 40), blade=(6, 10)),
    key(20, "guard", "strike", height=6, lean=30),
    key(25, "guard"),
), (9, 15), dict(flip=flip, wheel=wheel, fall=fall), quiet=True, open=True)
