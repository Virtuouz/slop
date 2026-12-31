"""What every dagger move shares: the pair's ready stance and the hand shapes that recur.

The left blade leads, held forward, point up at the throat line. The right is the rear
blade, reversed in the fist by the ribs. Headings are to the right for either hand."""
from kit import Move
from kit.twin import DAGGER, body, hand, phrase, ready

# (fist, blade) of each hand.
LEAD = (-16, 22, 84), (-6, 52)
REAR = (38, 44, 104), (150, -40)
GUARD = ready(9.6, 18, 8, REAR, LEAD, feet=((0, 0, -2), (0, 0, 3)), shift=(0, 0))
STYLE = {"guard": GUARD}


def move(end, trunk, right, left, blows, versions, leave, beats, **more):
    """A dagger move from its three tracks. blows are (name, hand, from, to, share)."""
    keys = phrase(end, trunk, right, left, GUARD, [b[2:4] for b in blows])
    live = min(b[2] for b in blows), max(b[3] for b in blows)
    return Move(keys, live, versions, style=STYLE, leave=leave, kind=DAGGER, blows=tuple(blows),
                beats=tuple(beats), markers=more.pop("markers", {"blend_end": 1.5}), **more)
