"""The ultra greatsword as the kit needs to know it, and its stock strokes as version 2 nodes.

Every preserved stroke is the stock animation file played by the game's own solver, with the
presses of a tapped chain and the stock steps, cut at the stroke's start."""
import json
import struct

from kit import ROOT
from kit.drawn import Clip, Weapon, moves, play, travel

RES = ROOT/"mods/weapons/src/main/resources"
# The 3D draft's sections, at the size of the item the game holds today: 36 pixels of the
# model from the grip to the tip along the handle's line (2.1096 blocks on a player).
DRAFT = json.loads((ROOT/"mods/weapons/art/drafts/models3d/ultra_greatsword/calibration.json")
                   .read_text())
LENGTH = 36
SIZE = LENGTH*.9375/16/2.232


def _scaled(points):
    return [[round(v*SIZE, 4) for v in p] for p in points]


CALIBRATION = dict(min=2.19, base=2.19, max=2.19,
                   sections={name: _scaled(points) for name, points in DRAFT["sections"].items()})
# The draft edge omits the heel. Follow the outline from the blade's
# first station without changing the guard, tip or the weapon draft.
HEEL = [0, .32, DRAFT["sections"]["blade"][0][2]]
TRIAL = CALIBRATION | dict(sections=CALIBRATION["sections"] | dict(
    edge=_scaled([HEEL, *DRAFT["sections"]["edge"]])))
COULTER = Weapon(
    animation=RES/"assets/slop_weapons/slop_combat/animation/ultra_greatsword.json",
    moveset=RES/"data/slop_weapons/slop_combat/moveset/ultra_greatsword.json",
    length=LENGTH, calibration=TRIAL,
    outline=tuple((z*SIZE, y*SIZE) for z, y in (
        (HEEL[2], HEEL[1]), (.556, .321), (1.341, .214), (1.911, .232), (2.232, .442), (2.15, -.04),
        (1.555, -.219), (.2, -.219))),
    thick=.13, stance="slop_weapons:ultra_greatsword", item="slop_weapons:ultra_greatsword",
    speed=4.0-3.2)  # the actual attribute value, just below .8
STOCK = json.loads(COULTER.animation.read_text())
ATTACKS = json.loads(COULTER.moveset.read_text())
WAYS = dict(forward=(0, 1), back=(0, -1), left=(1, 0), right=(-1, 0))
TAIL = 14  # a stroke nobody follows waits three ticks and takes eleven to stand


def timing(attack, speed=.8):
    """A stroke's length in ticks and the tick of the stock hit check."""
    length = attack["duration"]*20/speed
    at = attack["hit_at"]*length
    return length, max(1, int(min(at, attack["hit_ticks"]) if attack["hit_ticks"] else at))


def blow(step, way=None, heavy=False, attacks=ATTACKS):
    attack = attacks["heavy"] if heavy else attacks["light"][step]
    length, hit = timing(attack)
    return dict(step=step, hit=hit, length=length, heavy=heavy) | (dict(way=way) if way else {})


def step_of(step, way=None, heavy=False, attacks=ATTACKS):
    attack = attacks["heavy"] if heavy else attacks["light"][step]
    if "choices" in attack:
        return attack["choices"][way or attack["choices"]["usual"]]["step"]
    return attack.get("step")


def half_up(x):
    return int(x+.5)


def hop(before, ticks, speed=.26):
    """A vanilla jump begun so many ticks before the press, for so many ticks after it:
    where the fighter is at each, as (left, up, forward) from the press."""
    heights, y, v = [0], 0, .42
    while len(heights) < before+ticks+2:
        y, v = max(0, y+v), (v-.08)*.98
        heights.append(y)
        if y == 0:
            v = 0
    return [(0, heights[before+i]-0*heights[before], speed*i if heights[before+i] > 0 or i == 0
             else None) for i in range(ticks+1)]


def scene(name, strokes, lead=10, tail=TAIL):
    """A chain of strokes from rest, of which the last is cut out. A stroke is a dict of blow
    (as the solver wants it), step (the stock step or None), aim (left, forward), and air: a
    hop's places from its press. Gives the scene, the root after each tick and the blow."""
    events, places, start = [], [(0, 0, 0)]*(lead+1), lead
    heavy = blow(0, heavy=True)
    for i, stroke in enumerate(strokes):
        this, last = stroke["blow"], i == len(strokes)-1
        after = stroke.get("after") or (strokes[i+1]["blow"] if not last else None)
        if this.get("heavy"):
            hold = 6
            events += [dict(at=start+j, do="hold", since=start, hold=hold, then=this, **blow(0))
                       for j in range(hold-1)]
            start += hold-1
            places += [places[-1]]*(hold-1)
            events.append(dict(at=start, do="swing", **this))
        else:
            down = start-1 if i == 0 else start-3
            # A sudden stroke is one the stroke before knew nothing of: the solver takes the
            # body as that stroke left it, which is how a stock clip hands over in the game.
            if not (i and stroke.get("sudden")):
                events.append(dict(at=down, do="hold", since=down, hold=6, then=heavy, **this))
            events.append(dict(at=start, do="swing", **({"after": after} if after else {}),
                               **this))
        length = this["length"]
        leave = stroke.get("leave", length)
        end = half_up(start+leave)-start if not last else int(length)+tail
        base = places[-1]
        if stroke.get("air"):
            # The legs of a move in the air are drawn, and the game lifts the body: the
            # solver is told of neither, or its own jumping legs would fight the drawn ones.
            steps = [(0, 0, 0)]*(end+1)
        else:
            steps = travel(stroke.get("step"), stroke.get("hit", this["hit"]), length,
                           stroke.get("aim", (0, 1)), end)
        places += [tuple(a+b for a, b in zip((base[0], 0, base[2]), p)) for p in steps[1:]]
        if not last:
            start = half_up(start+leave)
    out = dict(name=name, ticks=len(places)-1, events=events, moves=moves(places),
               **{"from": start})
    step = strokes[-1].get("step")
    if step and step.get("dash"):
        from kit.drawn import window
        first, size = window(step, strokes[-1].get("hit", this["hit"]), this["length"])
        out["dash"] = [start+first, start+first+size]
    origin = places[start]
    rel = [(p[0]-origin[0], p[1], p[2]-origin[2]) for p in places[start:]]
    return out, rel, this


def light(step, way=None, aim=None, hit=None):
    """A stock light as a stroke. hit moves the blade's beat and leaves the step where it is."""
    this = blow(step, way)
    stroke = dict(blow=this, step=step_of(step, way), hit=this["hit"],
                  aim=aim or (WAYS[way] if way else (0, 1)))
    if hit:
        stroke["blow"] = this | dict(hit=hit)
    return stroke


def lights(last, way="forward", **changes):
    """The tapped chain up to a light, as strokes."""
    strokes = [light(i) for i in range(last)]
    strokes.append(light(last, way if last == 4 else None, **changes))
    if last == 3:
        strokes[-1]["after"] = blow(4)  # the game does not know the way before the press
    elif last < 4:
        strokes[-1]["after"] = blow(last+1)
    else:
        strokes[-1]["after"] = blow(0)
    return strokes


def heavy():
    """The stock thrust as a stroke: held six ticks, as the game asks."""
    this = blow(0, heavy=True)
    return dict(blow=this, step=step_of(0, heavy=True), hit=this["hit"])


def server_steps(places):
    """Stock sets velocity on the client. Its displacement arrives one tick later.

    After the last push ordinary ground friction carries any remaining velocity
    until the game zeros it. This rehearsal uses the stand's stone floor.
    """
    def single(x):
        return struct.unpack("f", struct.pack("f", x))[0]

    friction = single(single(.6)*single(.91))
    result = [places[0]]+places[:-1]
    last = max((i for i in range(1, len(result))
                if result[i][::2] != result[i-1][::2]), default=0)
    if not last:
        return result
    vx, vz = [b-a for a, b in zip(result[last-1][::2], result[last][::2])]
    for i in range(last+1, len(result)):
        # The previous push took its friction from the start of that tick.
        drag = single(.91) if result[i-2][1] > 0 else friction
        vx, vz = [v*drag if abs(v*drag) >= .003 else 0 for v in (vx, vz)]
        x, _, z = result[i-1]
        result[i] = x+vx, result[i][1], z+vz
    return result


def solve(chains, animation=STOCK):
    """Clips of the last stroke of each chain, by name, solved in one run of the game's solver."""
    scenes, known = [], {}
    for name, strokes in chains.items():
        made, places, this = scene(name, strokes)
        scenes.append(made)
        known[name] = places, this, strokes[-1]
    rows = play(COULTER, animation, scenes)
    clips = {}
    for name, (places, this, stroke) in known.items():
        if stroke.get("step") and not stroke.get("sudden"):
            places = server_steps(places)
        flown = tuple(p[1] for p in stroke.get("air", ())[:len(places)])
        clips[name] = Clip(rows=rows[name], places=places, live=stroke.get("live"),
                           leave=stroke.get("leave", this["length"]),
                           check=stroke.get("check", this["hit"]), air=flown)
    return clips


def preserved(carried=(), animation=STOCK):
    """The stock moves, each out of the stroke before it in a tapped chain. carried names
    (row, column) pairs: the same stroke with its stock step sent that way."""
    chains = {f"s{i+1}_still": lights(i) for i in range(4)}
    chains |= {"s5_"+way: lights(4, way) for way in WAYS}
    chains["heavy_still"] = [heavy()]
    for row, column in carried:
        chains[f"s{row}_{column}"] = lights(row-1, aim=WAYS[column])
    return solve(chains, animation)
