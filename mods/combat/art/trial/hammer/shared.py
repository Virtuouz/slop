"""What the hammer's moves have in common: the crown, the crash and the haul home."""
from kit.hammer import feet, hold, onto

# The head hung above the fighter, a quarter arc past the target. The scoop ends its strike
# here and the drop begins from it.
CROWN = dict(height=14.4, twist=-34, lean=-16, bank=-6, shift=(1, 0), head=(14, -24),
             grip=(3, 12.8, 4), blade=(-4, 97), off=-6.5, faces="ahead",
             feet=feet((4.5, 2.6, -6.5), (-3, 1.6, 5)))
WIDE = feet((6.5, 0, -7), (-7, 0, 5.5))
# The same crown as the haft comes up to it from behind: the same line, counted the other way.
RISEN = CROWN | dict(blade=(176, 83))
# Coming down: the fists lead on the weapon side so the butt passes the flank.
FALLING = dict(grip=(5, 11, 9), blade=(-8, 46), twist=-24)


# The ram locked ahead at the end of its run. The drop out of a sprint begins from it.
LOCK = hold(0, height=8.6, twist=-52, lean=36, bank=-6, shift=(1, 3), head=(16, -12),
            grip=(-1, 8.6, 10.5), blade=(-16, 4), off=-7.8, faces="across",
            feet=feet((5, 0, 5), (-4, 0, -4))).changes


def crash(height=7.2, ahead=9.5, rise=0, **changes):
    """Folded over the head, which lies on its face in the ground ahead."""
    return dict(height=height, twist=-14, lean=38, shift=(0, 2), head=(0, -12), off=-7,
                faces="up", feet=WIDE,
                **onto((5, 4.6, ahead), (2, 14.9+rise-height, ahead+25.3))) | changes


def haul(tick, at=3, more=2.5, ease="wind"):
    """Two keys that drag the head from the ground ahead round the weapon side to behind
    the hip. The carry follows them. Out of a rebound the head is already moving: say
    ease="pass" and it goes on at that pace instead of starting again from rest."""
    return (
        hold(tick+at, ease, height=9.4, twist=-6, lean=12, shift=(0, 1), head=(8, 4),
             grip=(6.5, 4.8, 9), blade=(62, -2), off=-6.5, faces="across",
             feet=feet((6.5, 0, -7), (-3, 0, 6.5))),
        hold(tick+at+more, "pass", height=10, twist=60, lean=12, head=(-4, 4),
             grip=(8.8, 4.4, 2.5), blade=(128, -5), off=-5, faces="across"),
    )
