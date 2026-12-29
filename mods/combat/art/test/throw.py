"""The heavy cut of clips/sword.py, but the blade leaves the hand and comes back. Only to try weapons that are out of the
hand: no sword does this. Run it after sword.py was compiled, as it takes the fist's way from there."""
from math import sin, pi
from pathlib import Path
import json
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]/"clips"))
import sword
from bake import bake, files_axes, rot, write

END, FROM = 20, 60
LEAVE, BACK = 4, 13
PATH = Path(__file__).resolve().parents[2]/"src/main/resources/data/slop_combat/slop_combat/path/sword.json"
HAND = json.loads(PATH.read_text())["tracks"]["main"]


def held(t):
    """Where the hand has the blade: its place and turn as the file counts them."""
    keys = [k for k in HAND if k[0] <= FROM+t+1e-6]
    a = keys[-1]
    b = next((k for k in HAND if k[0] > a[0]), a)
    u = (FROM+t-a[0])/(b[0]-a[0]) if b[0] > a[0] else 0
    turn = [x*(1-u)+y*u for x, y in zip(a[4:], b[4:])]
    size = sum(x*x for x in turn)**.5
    return [x*(1-u)+y*u for x, y in zip(a[1:4], b[1:4])], tuple(x/size for x in turn)


def pose(t):
    drawn = sword.pose(FROM+t)
    place, turn = held(t)
    if LEAVE < t < BACK:
        u = (t-LEAVE)/(BACK-LEAVE)
        (x, y, z), before = held(LEAVE)
        (i, j, k), after = held(BACK)
        near = u*u*(3-2*u)
        place = [x+(i-x)*near, y+(j-y)*near, z+(k-z)*near+3.5*sin(pi*u)]
        if sum(a*b for a, b in zip(before, after)) < 0:
            after = tuple(-a for a in after)
        turn = tuple(a*(1-near)+b*near for a, b in zip(before, after))
        size = sum(a*a for a in turn)**.5
        # Two whole turns about the upright line on the way.
        angle = 2*pi*2*u
        turn = rot((0, sin(angle/2), 0, sin(angle/2+pi/2)), tuple(a/size for a in turn))
    drawn["track_thrown"] = (files_axes(turn), tuple(place))
    return drawn


if __name__ == "__main__":
    write(Path(__file__).parent/"slop_combat_test/sword_throw.gltf", bake(END, pose, lambda t: sword.own(FROM+t)))
